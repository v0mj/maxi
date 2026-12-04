package com.maxi.paths.wind;

import com.maxi.fx.Fx;
import com.maxi.fx.GlowOptions;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.Scheduler;
import com.maxi.magic.SpellDamage;
import com.maxi.registry.ModParticles;
import com.maxi.registry.ModSounds;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntPredicate;

/**
 * Sturmgestalt (wind_form, the mastery; plan 2026-12-03-wind-path): for 20 s the body is jade wind.
 * <ul>
 *   <li>The look: a WindFormEntity rides on the walker; every client that sees them draws the body as wind from it (WindBodyLayer).</li>
 *   <li>Free flight: the server grants mayfly and always takes it back (end, death, logout, path reset, server stop); after a flight
 *       the walker falls without damage until they land.</li>
 *   <li>Projectiles fly through the body ({@link #passThrough}, WindProjectileMixin): no damage, no bounce.</li>
 *   <li>Each combo hit leaves a small tornado (2 s) at the target ({@link #onComboHit}, called by the combo).</li>
 *   <li>Breath does not drain: it is topped up every tick.</li>
 * </ul>
 * This class also owns the server tick, logout, death and stop hooks of the other Task 4 pieces (WindStorm, WindVacuum, WindSpirit).
 */
public final class WindForm {
	private WindForm() {}

	private static final class St {
		final ServerPlayer p;
		final long start, end;
		final boolean prevMayfly;
		WindFormEntity marker;
		St(ServerPlayer p, long start, long end, boolean prevMayfly) { this.p = p; this.start = start; this.end = end; this.prevMayfly = prevMayfly; }
	}

	private static final Map<UUID, St> ACTIVE = new HashMap<>();
	/** Walkers who came out of the form in the air: no fall damage until they land (or the game time given). */
	private static final Map<UUID, Long> GRACE = new HashMap<>();
	/** Projectile id -> game time it last went through a wind body: one puff per shot. */
	private static final Map<Integer, Long> PASSED = new HashMap<>();
	/** Target id -> game time its last small tornado ends: one at a time. */
	private static final Map<Integer, Long> TWISTED = new HashMap<>();
	private static boolean inited;

	/** Set by the client (WindBodyClient): whether this player (entity id) is a wind body now, so shots fly through there too. */
	public static volatile IntPredicate clientForm;

	public static void init() {
		if (inited) return;
		inited = true;
		ServerTickEvents.END_SERVER_TICK.register(WindForm::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
			ServerPlayer p = h.player;
			St s = ACTIVE.remove(p.getUUID());
			if (s != null) strip(s, false);
			GRACE.remove(p.getUUID());
			WindStorm.forget(p);
			WindSpirit.removeAll(p);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
			if (!(e instanceof ServerPlayer p)) return;
			St s = ACTIVE.remove(p.getUUID());
			if (s != null) strip(s, false);
			WindStorm.forget(p);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			// flight is saved with the player: take it back before the world is written
			for (St s : new ArrayList<>(ACTIVE.values())) strip(s, false);
			ACTIVE.clear();
			GRACE.clear();
			PASSED.clear();
			TWISTED.clear();
			WindStorm.clear();
			WindVacuum.clear();
			WindSpirit.clear();
		});
	}

	// ---------------------------------------------------------------- what other code asks

	/** Whether this walker's body is wind now. */
	public static boolean active(Entity e) { return e instanceof ServerPlayer p && ACTIVE.containsKey(p.getUUID()); }

	/** Ends a running form at once, the way it ends when its time is up (dev demos start each scene fresh). */
	public static void stop(ServerPlayer p) {
		St s = ACTIVE.remove(p.getUUID());
		if (s != null) strip(s, true);
	}

	/**
	 * THE COMBO HOOK: the bare-hand combo (WindSkills.palm, Task 3) calls this once for every creature one of its blows hits.
	 * Sturmgestalt leaves a small tornado at the target; Sturmkrone strikes it with jade lightning; a Windgeist takes it as its target.
	 * Cheap when none of them runs.
	 */
	public static void onComboHit(ServerPlayer p, LivingEntity target) {
		if (target == null || !target.isAlive()) return;
		if (ACTIVE.containsKey(p.getUUID())) twister(p, target);
		WindStorm.crownHit(p, target);
		WindSpirit.noteTarget(p, target);
	}

	// ---------------------------------------------------------------- the cast

	static boolean cast(ServerPlayer p, MagicData d, float pw) {
		if (ACTIVE.containsKey(p.getUUID())) { p.displayClientMessage(Component.translatable("msg.maxi.wind.form_active"), true); return false; }
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		int ticks = (int) Wind.v("wind_form_ticks");
		boolean free = !p.isCreative() && !p.isSpectator();
		St s = new St(p, now, now + ticks, p.getAbilities().mayfly);
		s.marker = WindFormEntity.spawn(l, p, now, s.end);
		ACTIVE.put(p.getUUID(), s);
		GRACE.remove(p.getUUID());
		if (free) { p.getAbilities().mayfly = true; p.onUpdateAbilities(); }
		// the air lifts you a little as it takes the body
		p.setDeltaMovement(p.getDeltaMovement().add(0, 0.45, 0));
		p.hurtMarked = true;
		d.breath = d.maxBreath();
		d.dirty = true;
		Vec3 at = p.position();
		Wind.sound(l, at, ModSounds.WIND_GUST, 1.0f, 0.8f);
		Wind.sound(l, at, SoundEvents.BREEZE_CHARGE, 0.8f, 0.7f);
		Wind.sound(l, at, ModSounds.WIND_HOWL, 0.7f, 1.2f);
		Fx.send(l, ParticleTypes.GUST, at.add(0, 0.3, 0), 1, 0, 0);
		// whole after a second: the whoosh as the spiral closes over the head
		Scheduler.after(WindFormEntity.FORM_TICKS, () -> {
			if (ACTIVE.get(p.getUUID()) != s) return;
			Wind.sound(l, p.position(), ModSounds.WIND_WHOOSH, 0.9f, 0.9f);
			Wind.sound(l, p.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.5f, 1.3f);
		});
		return true;
	}

	// ---------------------------------------------------------------- every tick

	private static void tick(MinecraftServer server) {
		if (!ACTIVE.isEmpty()) {
			for (St s : new ArrayList<>(ACTIVE.values())) {
				ServerPlayer p = s.p;
				MagicData d = MagicState.get(p);
				long now = p.serverLevel().getGameTime();
				if (p.isRemoved() || !p.isAlive() || !d.has(PathType.WIND) || now >= s.end) {
					ACTIVE.remove(p.getUUID());
					strip(s, true);
					continue;
				}
				// flight stays granted (a game mode change or another skill must not take it away while the form lasts)
				if (!p.isCreative() && !p.isSpectator() && !p.getAbilities().mayfly) { p.getAbilities().mayfly = true; p.onUpdateAbilities(); }
				p.fallDistance = 0;
				// breath does not drain
				float max = d.maxBreath();
				if (d.breath < max) { d.breath = max; if (now % 4 == 0) d.dirty = true; }
				// the look rides with the walker into a new world (a portal): a fresh marker there, already whole
				if (s.marker == null || s.marker.isRemoved() || s.marker.level() != p.level())
					s.marker = WindFormEntity.spawn(p.serverLevel(), p, Math.min(s.start, now - WindFormEntity.FORM_TICKS), s.end);
				// a soft howl while it lasts
				if ((now - s.start) % 60 == 30) Wind.sound(p.serverLevel(), p.position(), ModSounds.WIND_HOWL, 0.35f, 1.3f);
			}
		}
		if (!GRACE.isEmpty()) {
			GRACE.entrySet().removeIf(en -> {
				ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
				if (p == null || !p.isAlive()) return true;
				p.fallDistance = 0;
				return p.onGround() || p.isInWater() || p.serverLevel().getGameTime() > en.getValue();
			});
		}
		if (server.getTickCount() % 100 == 0 && (!PASSED.isEmpty() || !TWISTED.isEmpty())) {
			long t = server.overworld().getGameTime();
			PASSED.values().removeIf(v -> t - v > 100);
			TWISTED.values().removeIf(v -> t > v);
		}
		WindStorm.tick(server);
		WindVacuum.tick(server);
	}

	/**
	 * The form is over: the body disperses into wisps, flight is taken back (unless the game mode grants it, or the walker could fly
	 * before), a walker in the air falls without damage until they land. loud: the end's sound and puff (not on logout or death).
	 */
	private static void strip(St s, boolean loud) {
		ServerPlayer p = s.p;
		if (s.marker != null && !s.marker.isRemoved()) {
			if (loud) s.marker.fadeOut();
			else s.marker.discard();
		}
		if (!p.isCreative() && !p.isSpectator()) {
			boolean wasFlying = p.getAbilities().flying;
			p.getAbilities().mayfly = s.prevMayfly;
			if (!s.prevMayfly) p.getAbilities().flying = false;
			p.onUpdateAbilities();
			if (wasFlying && !s.prevMayfly && p.isAlive()) {
				p.fallDistance = 0;
				GRACE.put(p.getUUID(), p.serverLevel().getGameTime() + 600);
			}
		}
		if (!loud || !p.isAlive()) return;
		ServerLevel l = p.serverLevel();
		Vec3 at = p.position().add(0, 1, 0);
		Wind.sound(l, at, ModSounds.WIND_GUST, 0.9f, 0.6f);
		Wind.sound(l, at, SoundEvents.BREEZE_DEFLECT, 0.6f, 0.8f);
		Fx.send(l, ParticleTypes.CLOUD, at, 10, 0.5, 0.05);
	}

	// ---------------------------------------------------------------- projectiles

	/**
	 * A projectile that reaches a wind body flies through it (WindProjectileMixin on Projectile.hitTargetOrDeflectSelf): the hit is
	 * not handled and the shot goes on. The server puffs a little air where it went through, once per shot; the client only asks.
	 */
	public static boolean passThrough(Entity target, Projectile proj, EntityHitResult hit) {
		if (!(target instanceof Player) || proj.getOwner() == target) return false;
		if (proj.level().isClientSide) {
			IntPredicate c = clientForm;
			return c != null && c.test(target.getId());
		}
		if (!(target instanceof ServerPlayer p) || !ACTIVE.containsKey(p.getUUID())) return false;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		Long last = PASSED.put(proj.getId(), now);
		if (last == null || now - last > 6) {
			Vec3 at = hit.getLocation();
			Vec3 v = proj.getDeltaMovement();
			Vec3 dir = v.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : v.normalize();
			Fx.moving(l, new GlowOptions(ModParticles.WIND_PUFF, WindFxEntity.AIR_WHITE, 1.2f, 12, 0f), at, dir.scale(0.1));
			Fx.moving(l, new GlowOptions(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 1.2f, 12, 0f), at, dir.scale(0.25));
			Wind.sound(l, at, ModSounds.WIND_WHOOSH, 0.5f, 1.6f);
		}
		return true;
	}

	// ---------------------------------------------------------------- the small tornado of a combo hit

	/** A small tornado (2 s) at the target: it pulls it in, lifts it a little and turns it, a little damage each half second. */
	private static void twister(ServerPlayer p, LivingEntity target) {
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		Long busy = TWISTED.get(target.getId());
		if (busy != null && busy > now) return;
		int ticks = (int) Wind.v("wind_form_tornado_ticks");
		TWISTED.put(target.getId(), now + ticks);
		float scale = (float) Wind.v("wind_form_tornado_scale");
		Vec3 c = target.position();
		WindFxEntity.spawn(l, WindFxEntity.Kind.TORNADO, c, scale, ticks, p);
		Wind.sound(l, c, ModSounds.WIND_HOWL, 0.6f, 1.5f);
		Wind.sound(l, c, SoundEvents.BREEZE_WHIRL, 0.6f, 1.4f);
		float pw = MagicState.get(p).power(PathType.WIND);
		float dmg = (float) (Wind.v("wind_form_tornado_damage") * pw / 2.0); // per half second
		boolean boss = WindVacuum.bossLike(target);
		Scheduler.repeat(1, 1, ticks, i -> {
			if (!target.isAlive() || target.level() != l) return false;
			if (!boss) {
				Vec3 to = c.subtract(target.position());
				double ang = i * 0.5;
				Vec3 swirl = new Vec3(-Math.sin(ang), 0, Math.cos(ang)).scale(0.08);
				double up = target.getY() < c.y + 1.3 ? 0.09 : 0.0;
				Vec3 v = target.getDeltaMovement();
				target.setDeltaMovement(v.x * 0.5 + to.x * 0.2 + swirl.x, Math.max(v.y, up), v.z * 0.5 + to.z * 0.2 + swirl.z);
				target.fallDistance = 0;
				if (target instanceof ServerPlayer) target.hurtMarked = i % 4 == 0;
				else target.hurtMarked = true;
				target.setYRot(target.getYRot() + 25);
			}
			if (i % 10 == 9) SpellDamage.hurt(target, null, p, PathType.WIND, dmg);
			if (i == ticks - 1 && !boss) {
				// it throws the target out at the end
				SpellDamage.knock(target, p.position(), 0.6 * pw * (target instanceof Player ? Wind.v("wind_pvp_knockback_multiplier") : 1.0), 0.25);
			}
			return true;
		});
	}
}
