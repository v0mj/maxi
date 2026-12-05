package com.maxi.paths.fate;

import com.maxi.fx.Fx;
import com.maxi.fx.Sfx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.Scheduler;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Targeting;
import com.maxi.registry.ModParticles;
import com.maxi.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Zuendung path's two scroll secrets (plan 2026-12-04-bomb-path, items scroll_fate_rain / scroll_fate_twin):
 * <ul>
 *   <li><b>Bombenregen</b> (fate_rain): you raise a hand (it flares), an ember ring marks the aimed spot for fate_rain_delay_ticks
 *   (everyone sees it coming), smoke gathers high above; then fate_rain_bombs bombs fall at random spots within fate_rain_radius, a
 *   burning streak each, and go off as NORMAL blasts (a detonated mark's size).</li>
 *   <li><b>Zwillingslunte</b> (fate_twin): for fate_twin_ticks your hands burn (embers along both forearms, a fuse hiss now and
 *   then). While it lasts one more main mark may be held (BombMarks.extraLimit), and every detonation (a blast of a mark's size or
 *   more) echoes: a spark arc flies from your hand to the nearest foe within fate_twin_range and a SMALL copy pops there (at most
 *   every 4 ticks).</li>
 * </ul>
 */
public final class BombScrolls {
	private BombScrolls() {}

	static double v(String k) { return Fate.v(k); }
	static int ti(String k) { return Fate.ti(k); }

	// ---------------------------------------------------------------- life cycle

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(BombScrolls::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> endTwin(h.player.getUUID(), null));
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> TWINS.clear());
		// Zwillingslunte: one more main mark while the hands burn
		BombMarks.extraLimit = p -> twinActive(p) ? 1 : 0;
		BombBlast.listen(BombScrolls::echo);
	}

	// ---------------------------------------------------------------- Bombenregen

	/** The skill: aim, three seconds of warning, then the bombs fall. */
	public static boolean rain(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 aim = Targeting.lookPoint(p, v("fate_rain_range"));
		Vec3 c = floor(l, aim, 6, 24);
		if (c == null) c = aim;
		final Vec3 centre = c;
		double r = v("fate_rain_radius");
		int delay = ti("fate_rain_delay_ticks");
		UUID id = p.getUUID();

		// your raised hand flares (Pose.RAISE)
		Vec3 h = FateSkills.raisedHand(p);
		FateSkills.handFlash(l, h, 0.9f);
		Sfx.play(l, h, ModSounds.BOMB_FUSE, 0.9f, 0.7f);
		Sfx.play(l, centre, ModSounds.BOMB_FUSE, 1.2f, 0.6f);
		// the warning: an ember ring on the ground, flames licking inside it, smoke gathering high above
		Scheduler.repeat(0, 5, delay / 5, i -> {
			if (p.server.getPlayerList().getPlayer(id) == null) return false;
			Fx.ring(l, centre.add(0, 0.15, 0), r, 0xFF6A22, 36, 0.28f, 0);
			if (i % 2 == 0) Fx.ring(l, centre.add(0, 0.15, 0), r * 0.5, 0xFFB45A, 18, 0.2f, 0);
			Fx.send(l, ParticleTypes.SMALL_FLAME, centre.add(0, 0.2, 0), 6, r * 0.45, 0.01);
			Vec3 sky = centre.add(0, 14, 0);
			Fx.send(l, ParticleTypes.LARGE_SMOKE, sky, 10, r * 0.5, 0.01);
			Fx.send(l, ParticleTypes.CAMPFIRE_COSY_SMOKE, sky, 3, r * 0.4, 0.005);
			if (i % 4 == 0) Sfx.play(l, centre, ModSounds.BOMB_FUSE, 0.6f, 0.8f + i * 0.03f);
			return true;
		});
		int n = ti("fate_rain_bombs");
		for (int i = 0; i < n; i++) {
			double a = l.random.nextDouble() * Mth.TWO_PI, k = Math.sqrt(l.random.nextDouble()) * r;
			Vec3 spot = centre.add(Math.cos(a) * k, 0, Math.sin(a) * k);
			Vec3 hit = floor(l, spot.add(0, 4, 0), 4, 12);
			Vec3 land = hit != null ? hit : spot;
			Scheduler.after(delay + i * 3, () -> drop(p.server, id, l, land));
		}
		return true;
	}

	/** One bomb: a burning streak from high above to land (8 ticks), a whistle at the start, then a NORMAL blast. */
	private static void drop(MinecraftServer server, UUID id, ServerLevel l, Vec3 land) {
		int fall = 8;
		double h = 14;
		l.playSound(null, land.x, land.y + 6, land.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0f, 0.55f);
		Scheduler.repeat(0, 1, fall, i -> {
			double y = land.y + h * (1 - (i + 1) / (double) fall);
			Vec3 at = new Vec3(land.x, y, land.z);
			Fx.send(l, ParticleTypes.FLAME, at, 3, 0.08, 0.01);
			Fx.send(l, ParticleTypes.LARGE_SMOKE, at.add(0, 0.6, 0), 2, 0.1, 0.01);
			Fx.send(l, Fx.opt(ModParticles.GLOW, 0xFF6A22, 0.3f, 8, 0f), at, 1, 0.02, 0);
			return true;
		});
		Scheduler.after(fall, () -> {
			ServerPlayer o = server.getPlayerList().getPlayer(id);
			if (o == null || o.serverLevel() != l || !MagicState.get(o).has(PathType.FATE)) return;
			BombBlast.explode(o, l, land.add(0, 0.4, 0), (float) v("fate_mark_radius"), (float) v("fate_mark_damage"), BombBlast.Kind.NORMAL);
		});
	}

	/** The top of the floor under at (a clip down from up blocks above to down blocks below), or null. */
	static Vec3 floor(ServerLevel l, Vec3 at, double up, double down) {
		Vec3 top = at.add(0, up, 0), bottom = at.add(0, -down, 0);
		BlockHitResult hit = l.clip(new ClipContext(top, bottom, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, net.minecraft.world.phys.shapes.CollisionContext.empty()));
		return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
	}

	// ---------------------------------------------------------------- Zwillingslunte

	/** A running Zwillingslunte: when it ends, when it last echoed a blast. */
	private static final class Active {
		final long until;
		long lastEcho = Long.MIN_VALUE / 2;
		Active(long until) { this.until = until; }
	}

	private static final Map<UUID, Active> TWINS = new HashMap<>();
	/** True while an echo goes off (it is no detonation to copy again). */
	private static boolean echoing;

	/** Zwillingslunte runs for this walker. */
	public static boolean twinActive(ServerPlayer p) { return TWINS.containsKey(p.getUUID()); }

	/** The skill: your hands catch fire; a running one is renewed. */
	public static boolean twin(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		TWINS.put(p.getUUID(), new Active(l.getGameTime() + ti("fate_twin_ticks")));
		// both hands flare (Pose.SELF), a ring of embers round you, the secret bell and a fuse hiss
		for (int side = -1; side <= 1; side += 2) {
			Vec3 h = arm(p, side, 1.0);
			FateSkills.handFlash(l, h, 0.5f);
			Fx.send(l, ParticleTypes.FLAME, h, 4, 0.08, 0.02);
		}
		Vec3 c = p.position().add(0, 1.0, 0);
		Fx.ring(l, p.position().add(0, 0.2, 0), 1.6, 0xFF6A22, 28, 0.3f, 0.08);
		Fx.send(l, ParticleTypes.ELECTRIC_SPARK, c, 12, 0.6, 0.1);
		Sfx.play(l, c, ModSounds.BOMB_SECRET, 0.9f, 1.3f);
		Sfx.play(l, c, ModSounds.BOMB_FUSE, 0.7f, 1.2f);
		return true;
	}

	private static void tick(MinecraftServer server) {
		if (TWINS.isEmpty()) return;
		for (UUID id : new java.util.ArrayList<>(TWINS.keySet())) {
			Active a = TWINS.get(id);
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p == null || !p.isAlive() || !MagicState.get(p).has(PathType.FATE)) {
				endTwin(id, p != null && p.isAlive() ? p : null);
				continue;
			}
			ServerLevel l = p.serverLevel();
			long now = l.getGameTime();
			if (now >= a.until) { endTwin(id, p); continue; }
			boolean gutter = a.until - now < 60;
			// the burning forearms: embers climbing hand to elbow, a flame lick and a spark now and then
			if (now % 3 == 0) {
				for (int side = -1; side <= 1; side += 2) {
					Vec3 at = arm(p, side, l.random.nextDouble());
					Fx.send(l, Fate.EMBER, at, 1, 0.04, 0.01);
					if (!gutter && l.random.nextInt(4) == 0) Fx.send(l, ParticleTypes.SMALL_FLAME, at, 1, 0.03, 0.004);
					if (l.random.nextInt(7) == 0) Fx.send(l, ParticleTypes.ELECTRIC_SPARK, at, 1, 0.04, 0.04);
				}
			}
			// a quiet fuse hiss; the last three seconds it gutters (smoke)
			if ((now - a.until) % 40 == 0) Sfx.play(l, arm(p, 1, 1.0), ModSounds.BOMB_FUSE, 0.25f, 1.5f);
			if (gutter && now % 8 == 0) for (int side = -1; side <= 1; side += 2) Fx.send(l, ParticleTypes.SMOKE, arm(p, side, 0.5), 2, 0.05, 0.01);
		}
	}

	/**
	 * A point on a forearm (side -1 left, 1 right, both seen from the body): t 0 at the elbow, 1 at the hand. Arms hanging at the
	 * sides; a pose moves the real arm, the embers stay near it.
	 */
	static Vec3 arm(ServerPlayer p, int side, double t) {
		float y = p.yBodyRot * Mth.DEG_TO_RAD;
		Vec3 fwd = new Vec3(-Mth.sin(y), 0, Mth.cos(y)), right = new Vec3(-Mth.cos(y), 0, -Mth.sin(y));
		double h = p.getBbHeight() / 1.8;
		return p.position().add(right.scale(side * 0.38)).add(fwd.scale(0.05 + t * 0.06)).add(0, (1.05 - t * 0.35) * h, 0);
	}

	/** Ends Zwillingslunte: the hands go out in a puff of smoke (if fxAt, the walker, is given). */
	static void endTwin(UUID id, ServerPlayer fxAt) {
		if (TWINS.remove(id) == null || fxAt == null) return;
		ServerLevel l = fxAt.serverLevel();
		for (int side = -1; side <= 1; side += 2) Fx.send(l, ParticleTypes.SMOKE, arm(fxAt, side, 0.8), 4, 0.06, 0.02);
		l.playSound(null, fxAt.getX(), fxAt.getY() + 1, fxAt.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 1.2f);
	}

	/** A blast of the owner's: a detonation (a mark's size or more) echoes: a spark arc from the hand to the nearest foe, SMALL there. */
	private static void echo(ServerPlayer owner, ServerLevel l, BombBlast.Result r) {
		if (echoing) return;
		Active a = TWINS.get(owner.getUUID());
		if (a == null || r.radius() < v("fate_mark_radius") * 0.99) return;
		long now = l.getGameTime();
		if (now - a.lastEcho < 4) return;
		LivingEntity foe = nearestFoe(owner, l, owner.position(), v("fate_twin_range"), x -> r.killed().contains(x));
		if (foe == null) return;
		a.lastEcho = now;
		Vec3 from = FateSkills.hand(owner);
		Sfx.play(l, from, SoundEvents.FIRECHARGE_USE, 0.35f, 1.6f);
		Sfx.play(l, foe.position().add(0, foe.getBbHeight() * 0.5, 0), ModSounds.BOMB_MARK, 0.6f, 1.4f);
		// the arc: a spark head with an ember tail flies in a curve to the foe (8 ticks)
		int fly = 8;
		Vec3 to0 = foe.position().add(0, foe.getBbHeight() * 0.5, 0);
		double lift = 1.0 + from.distanceTo(to0) * 0.15;
		Scheduler.repeat(0, 1, fly, i -> {
			if (!foe.isAlive()) return false;
			Vec3 to = foe.position().add(0, foe.getBbHeight() * 0.5, 0);
			for (int k = 0; k < 3; k++) {
				double t = (i + k / 3.0 + 1) / fly;
				Vec3 at = from.lerp(to, t).add(0, Math.sin(t * Math.PI) * lift, 0);
				Fx.send(l, k == 2 ? Fate.SPARK : Fate.EMBER, at, 1, 0.02, 0.004);
			}
			return true;
		});
		UUID id = owner.getUUID();
		Scheduler.after(fly, () -> {
			ServerPlayer o = l.getServer().getPlayerList().getPlayer(id);
			if (o == null || o.serverLevel() != l || !foe.isAlive()) return;
			echoing = true;
			try {
				BombBlast.explode(o, l, foe.position().add(0, foe.getBbHeight() * 0.5, 0), (float) v("fate_small_radius"), (float) v("fate_small_damage"),
						BombBlast.Kind.SMALL, foe, true);
			} finally { echoing = false; }
		});
	}

	/**
	 * The foe nearest to at within range: a monster, a mob that hunts the owner, or someone who just fought them (a player too).
	 * Bodies for which skip is true do not count.
	 */
	static LivingEntity nearestFoe(ServerPlayer owner, ServerLevel l, Vec3 at, double range, java.util.function.Predicate<LivingEntity> skip) {
		LivingEntity best = null;
		double bd = range * range;
		for (LivingEntity x : l.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range),
				x -> x != owner && x.isAlive() && !x.isSpectator() && !(x instanceof ArmorStand) && SpellDamage.canHit(owner, x) && !SpellDamage.ally(owner, x))) {
			if (skip.test(x)) continue;
			boolean foe = x instanceof Enemy || x instanceof Mob m && m.getTarget() == owner || owner.getLastHurtByMob() == x || owner.getLastHurtMob() == x;
			if (!foe) continue;
			double dd = x.distanceToSqr(at);
			if (dd < bd) { bd = dd; best = x; }
		}
		return best;
	}
}
