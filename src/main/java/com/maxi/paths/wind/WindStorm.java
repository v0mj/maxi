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
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Wind path's two hidden secrets (Skills.HIDDEN; they awaken through a deed, WindSecrets):
 * <ul>
 *   <li><b>Schallbruch</b> (wind_sonic): needs full momentum and uses it up. A clap breaks the sound barrier: a cone 14 blocks long
 *       and 40 degrees wide, 16 damage, knockback 3; jade rings fly along the cone. Players hit see a brief white flash and hear a
 *       high ring (no long muffling).</li>
 *   <li><b>Sturmkrone</b> (wind_crown): a storm cloud rides above the walker for 20 s; each combo hit (WindForm.onComboHit) strikes
 *       the target with lightning that only shows (LightningBolt visual-only: no fire, no charged creepers) and does its own 6 damage.</li>
 * </ul>
 */
public final class WindStorm {
	private WindStorm() {}

	/** The jade lightning's colours. */
	private static final int JADE = WindFxEntity.JADE, PALE = WindFxEntity.PALE_JADE;
	/** Game ticks into the clap pose when the hands meet (clip wind_sonic: clap at ~0.34 of its second, stretched over SONIC_POSE ticks). */
	public static final int SONIC_POSE = 14, SONIC_CLAP = 5;
	/** A target struck by the crown is not struck again this soon; at most this many strikes per walker and tick; the vanilla bolt
	 *  (and its thunder) at most this often per walker, the strikes between show only the jade light. */
	private static final int CROWN_TARGET_GAP = 6, CROWN_PER_TICK = 3, CROWN_BOLT_GAP = 5;

	private static final class Crown {
		final ServerPlayer p;
		final long end;
		final WindFxEntity cloud;
		final Map<Integer, Long> struck = new HashMap<>();
		long tick, lastBolt = Long.MIN_VALUE;
		int inTick;
		Crown(ServerPlayer p, long end, WindFxEntity cloud) { this.p = p; this.end = end; this.cloud = cloud; }
	}

	private static final Map<UUID, Crown> CROWNS = new HashMap<>();

	static void clear() { CROWNS.clear(); }

	/** Logout and death: the crown is gone (its cloud follows the walker and fades with them). */
	static void forget(ServerPlayer p) {
		Crown c = CROWNS.remove(p.getUUID());
		if (c != null && !c.cloud.isRemoved()) c.cloud.fadeOut();
	}

	/** Ends a running crown at once (dev demos start each scene fresh). */
	public static void stopCrown(ServerPlayer p) { forget(p); }

	// ---------------------------------------------------------------- Schallbruch

	static boolean sonic(ServerPlayer p, MagicData d, float pw) {
		ServerLevel l = p.serverLevel();
		if (d.momentum < d.maxMomentum()) {
			// not enough speed in you: the clap only puffs
			p.displayClientMessage(Component.translatable("msg.maxi.wind.sonic_momentum"), true);
			Wind.sound(l, Wind.hand(p), SoundEvents.BREEZE_DEFLECT, 0.6f, 0.6f);
			Fx.send(l, net.minecraft.core.particles.ParticleTypes.POOF, Wind.hand(p), 3, 0.08, 0.01);
			return false;
		}
		d.stormReady = false;
		d.momentum = 0;
		d.momentumFullTicks = 0;
		d.dirty = true;
		// the hands draw in the air (the clap comes a few ticks into the pose)
		Wind.sound(l, p.getEyePosition(), SoundEvents.BREEZE_INHALE, 0.9f, 1.4f);
		Scheduler.after(SONIC_CLAP, () -> { if (p.isAlive() && !p.isRemoved()) boom(p, pw); });
		return true;
	}

	private static void boom(ServerPlayer p, float pw) {
		ServerLevel l = p.serverLevel();
		Vec3 eye = p.getEyePosition(), dir = p.getLookAngle();
		double range = Wind.v("wind_sonic_range");
		double cos = Math.cos(Math.toRadians(Wind.v("wind_sonic_cone_degrees") / 2));
		float dmg = (float) (Wind.v("wind_sonic") * pw);
		double kb = Wind.v("wind_sonic_knockback") * pw;
		Vec3 clap = Wind.hand(p).add(dir.scale(0.3));
		// the crack, then the boom rolling away
		Wind.sound(l, clap, ModSounds.WIND_BOOM, 1.6f, 1.0f);
		Wind.sound(l, clap, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.2f, 1.6f);
		Wind.sound(l, clap, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f, 0.6f);
		Fx.send(l, net.minecraft.core.particles.ParticleTypes.FLASH, clap, 1, 0, 0);
		Fx.send(l, net.minecraft.core.particles.ParticleTypes.GUST, clap, 1, 0, 0);
		// jade rings fly along the cone, growing as it widens
		float yaw = p.getYRot(), pitch = 90 + p.getXRot();
		for (int i = 0; i < 3; i++) {
			int k = i;
			Scheduler.after(1 + i * 2, () -> {
				double at = 1.5 + k * 3.5;
				float s = (float) (0.45 + k * 0.45);
				WindFxEntity.spawn(l, WindFxEntity.Kind.RING, eye.add(dir.scale(at)), s, 12, p).facing(yaw, pitch).motion(dir.scale(0.9));
			});
		}
		for (int i = 0; i < 6; i++) {
			double at = 1.0 + i * 2.3, rad = 0.6 + at * Math.tan(Math.acos(cos));
			l.sendParticles(new GlowOptions(ModParticles.WIND_RING, WindFxEntity.PAINTED, (float) (rad * 1.2), 10 + i, 0f), eye.x + dir.x * at, eye.y + dir.y * at, eye.z + dir.z * at, 0, dir.x, dir.y, dir.z, 1.0);
		}
		// air streaks rush down the cone
		for (int i = 0; i < 24; i++) {
			Vec3 off = new Vec3(l.random.nextGaussian(), l.random.nextGaussian(), l.random.nextGaussian()).scale(0.35);
			Fx.moving(l, new GlowOptions(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 1.4f, 14, 0f), eye.add(dir.scale(1.2)).add(off), dir.scale(0.9 + l.random.nextDouble() * 0.5).add(off.scale(0.15)));
		}
		AABB box = p.getBoundingBox().expandTowards(dir.scale(range)).inflate(range * 0.4);
		for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, box, x -> x.isAlive() && SpellDamage.canHit(p, x))) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double dist = to.length();
			if (dist > range + e.getBbWidth() * 0.5 || dist < 1e-3 || to.normalize().dot(dir) < cos) continue;
			if (!p.hasLineOfSight(e)) continue;
			if (!SpellDamage.hurt(e, null, p, PathType.WIND, dmg)) continue;
			boolean player = e instanceof Player;
			double k = kb * (player ? Wind.v("wind_pvp_knockback_multiplier") : 1.0) * (1 - e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
			e.push(dir.x * k, 0.35 + Math.max(0, dir.y) * k * 0.4, dir.z * k);
			e.hurtMarked = true;
			Fx.send(l, new GlowOptions(ModParticles.WIND_PUFF, WindFxEntity.AIR_WHITE, 1.5f, 12, 0f), e.getBoundingBox().getCenter(), 3, 0.2, 0.05);
			if (e instanceof ServerPlayer sp) flash(sp);
		}
	}

	/** A hit player: a brief white flash right before their eyes and a high ring in their ears. */
	private static void flash(ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		Vec3 at = sp.getEyePosition().add(sp.getLookAngle().scale(0.4));
		l.sendParticles(sp, new GlowOptions(ModParticles.FLASH, 0xFFFFFF, 6f, 6, 0f), true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		sp.playNotifySound(SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.6f, 2.0f);
		sp.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8f, 2.0f);
	}

	// ---------------------------------------------------------------- Sturmkrone

	static boolean crown(ServerPlayer p, MagicData d, float pw) {
		if (CROWNS.containsKey(p.getUUID())) { p.displayClientMessage(Component.translatable("msg.maxi.wind.crown_active"), true); return false; }
		ServerLevel l = p.serverLevel();
		int ticks = (int) Wind.v("wind_crown_ticks");
		WindFxEntity cloud = WindFxEntity.follow(l, WindFxEntity.Kind.CLOUD, p, 3.3f, 1.2f, ticks);
		CROWNS.put(p.getUUID(), new Crown(p, l.getGameTime() + ticks, cloud));
		Vec3 top = p.position().add(0, 3.3, 0);
		Wind.sound(l, top, ModSounds.WIND_THUNDER, 0.8f, 0.8f);
		Wind.sound(l, top, ModSounds.WIND_HOWL, 0.8f, 0.7f);
		Wind.sound(l, p.position(), SoundEvents.BREEZE_CHARGE, 0.6f, 0.6f);
		// air drawn up from the hands into the gathering cloud
		for (int i = 0; i < 10; i++) {
			double a = i * Math.PI / 5;
			Vec3 from = p.position().add(Math.cos(a) * 0.9, 1.2, Math.sin(a) * 0.9);
			Fx.moving(l, new GlowOptions(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 1.3f, 16, 0f), from, new Vec3(-Math.sin(a) * 0.1, 0.16, Math.cos(a) * 0.1));
		}
		Fx.send(l, new GlowOptions(ModParticles.WIND_PUFF, WindFxEntity.STORM_GREY, 2.5f, 26, 0f), top, 6, 0.8, 0.02);
		return true;
	}

	static void tick(MinecraftServer server) {
		if (CROWNS.isEmpty()) return;
		for (Crown c : new ArrayList<>(CROWNS.values())) {
			ServerPlayer p = c.p;
			long now = p.serverLevel().getGameTime();
			if (p.isRemoved() || !p.isAlive() || !MagicState.get(p).has(PathType.WIND) || now >= c.end || c.cloud.isRemoved()) {
				CROWNS.remove(p.getUUID());
				if (!c.cloud.isRemoved()) c.cloud.fadeOut();
				if (p.isAlive() && !p.isRemoved()) Wind.sound(p.serverLevel(), p.position().add(0, 3, 0), ModSounds.WIND_HOWL, 0.5f, 0.6f);
				continue;
			}
			// a distant roll now and then
			if ((c.end - now) % 80 == 40) Wind.sound(p.serverLevel(), p.position().add(0, 3, 0), ModSounds.WIND_THUNDER, 0.3f, 0.7f);
			if (now % 40 == 0) c.struck.values().removeIf(t -> now - t > CROWN_TARGET_GAP);
		}
	}

	/** A combo hit under the crown: lightning from the cloud onto the target (WindForm.onComboHit). */
	static void crownHit(ServerPlayer p, LivingEntity target) {
		Crown c = CROWNS.get(p.getUUID());
		if (c == null || c.cloud.isRemoved() || !(p.level() instanceof ServerLevel l) || target.level() != l) return;
		long now = l.getGameTime();
		if (c.tick != now) { c.tick = now; c.inTick = 0; }
		Long last = c.struck.get(target.getId());
		if (c.inTick >= CROWN_PER_TICK || (last != null && now - last < CROWN_TARGET_GAP)) return;
		c.inTick++;
		c.struck.put(target.getId(), now);
		Vec3 at = target.position();
		LightningBolt bolt = now - c.lastBolt >= CROWN_BOLT_GAP ? EntityType.LIGHTNING_BOLT.create(l) : null;
		if (bolt != null) {
			c.lastBolt = now;
			bolt.moveTo(at.x, at.y, at.z);
			bolt.setVisualOnly(true);
			l.addFreshEntity(bolt);
		}
		c.cloud.flash();
		// a jade thread of light from the cloud down to the target, a jade flash and a ring where it lands
		Vec3 from = c.cloud.position();
		Vec3 path = at.add(0, target.getBbHeight() * 0.6, 0).subtract(from);
		int n = 10;
		for (int i = 0; i <= n; i++) {
			Vec3 q = from.add(path.scale(i / (double) n)).add(i == 0 || i == n ? Vec3.ZERO : new Vec3(l.random.nextGaussian() * 0.15, 0, l.random.nextGaussian() * 0.15));
			Fx.send(l, new GlowOptions(ModParticles.GLOW, i % 2 == 0 ? JADE : PALE, 0.9f, 8, 0f), q, 1, 0.02, 0);
		}
		Fx.flash(l, at.add(0, 1, 0), JADE, 3.5f);
		l.sendParticles(new GlowOptions(ModParticles.WIND_RING, WindFxEntity.PAINTED, 2.4f, 12, 0f), at.x, at.y + 0.1, at.z, 0, 0, 1, 0, 1.0);
		Wind.sound(l, at, ModSounds.WIND_THUNDER, 1.4f, 1.2f);
		float pw = MagicState.get(p).power(PathType.WIND);
		SpellDamage.hurt(target, null, p, PathType.WIND, (float) (Wind.v("wind_crown_lightning") * pw));
	}
}
