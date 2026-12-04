package com.maxi.paths.wind;

import com.maxi.fx.Fx;
import com.maxi.fx.GlowOptions;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import com.maxi.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.function.Consumer;

/**
 * The Wind path's blows (plan 2026-12-03-wind-path, Task 3): the bare-hand combo Luftstoss, Windsprung, Wirbelwand, Windsichel,
 * Wirbelsturm, Druckwelle, each with its storm version (Wind.consumeStorm at the cast); Federfall and the dash's safe landing.
 * Atemraub lives in {@link WindBreath}. Every combo blow that lands calls WindForm.onComboHit (Sturmgestalt, Sturmkrone: Task 4). Bodies are pushed, lifted and spun, never cut; nothing breaks blocks.
 * <p>
 * Every clip of the player rig is 1 s long with its strike at 40 %: the pose is played over {@code ticks} and the air leaves the
 * hand {@link #strike}(ticks) later. Damage and knockback scale with the path power (Herr der Winde +25 %); knockback against
 * players x0.7.
 */
public final class WindCombat {
	private WindCombat() {}

	// ---------------------------------------------------------------- shared

	static double v(String k) { return Wind.v(k); }
	static int ti(String k) { return (int) Math.round(Wind.v(k)); }

	/** Ticks from the start of a pose to its strike (the clips strike at 40 %). */
	static int strike(int poseTicks) { return Math.max(1, Math.round(poseTicks * 0.4f)); }

	static GlowOptions glow(net.minecraft.core.particles.ParticleType<GlowOptions> t, int color, float size, int life, float gravity) {
		return new GlowOptions(t, color, size, life, gravity);
	}

	/** One particle with an exact velocity, always sent (Fx.moving thins out at random: rings and key puffs must arrive). */
	static void exact(ServerLevel l, ParticleOptions o, Vec3 at, Vec3 vel) {
		double s = vel.length();
		if (s < 1e-5) l.sendParticles(o, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		else l.sendParticles(o, at.x, at.y, at.z, 0, vel.x / s, vel.y / s, vel.z / s, s);
	}

	/** A flat expanding ring of air: normal = which way it faces, radius = how wide it ends. */
	static void ring(ServerLevel l, Vec3 at, Vec3 normal, float radius, int life) {
		exact(l, glow(ModParticles.WIND_RING, WindFxEntity.PAINTED, radius, life, 0), at, normal.normalize());
	}

	static void sound(ServerLevel l, Vec3 at, net.minecraft.sounds.SoundEvent s, float vol, float pitch) { Wind.sound(l, at, s, vol, pitch); }

	static boolean hit(ServerPlayer p, LivingEntity x, float amount) {
		return SpellDamage.hurt(x, p, p, PathType.WIND, amount);
	}

	/** Pushes x along dir (flattened) by strength and up by up; players x0.7, knockback resistance counts. */
	static void knock(LivingEntity x, Vec3 dir, double strength, double up) {
		double f = x instanceof Player ? v("wind_pvp_knockback_multiplier") : 1;
		double res = 1 - x.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
		if (res <= 0) return;
		Vec3 d = Targeting.flat(dir);
		x.push(d.x * strength * f * res, up * f * res, d.z * strength * f * res);
		x.hurtMarked = true;
	}

	/** Living things p may hit whose (inflated) box the segment a..b touches. */
	static List<LivingEntity> along(ServerPlayer p, Vec3 a, Vec3 b, double r) {
		AABB box = new AABB(a, b).inflate(r + 1);
		return p.level().getEntitiesOfClass(LivingEntity.class, box, x -> !x.isSpectator() && SpellDamage.canHit(p, x)
				&& (x.getBoundingBox().inflate(r).contains(a) || x.getBoundingBox().inflate(r).clip(a, b).isPresent()));
	}

	static Vec3 mid(LivingEntity x) { return x.position().add(0, x.getBbHeight() * 0.5, 0); }

	/** Ground height (feet) under at, or at.y when there is none near. */
	static double groundY(ServerLevel l, Vec3 at) {
		BlockPos g = Targeting.ground(l, at.x, at.y, at.z);
		return g == null ? at.y : g.getY() + 1;
	}

	/**
	 * Flies a wind effect from from along dir at speed for ticks and strikes what it passes (once each), up to maxHits; stops at
	 * a solid block. The effect drifts by itself (WindFxEntity.motion); this follows the same path a tick at a time.
	 */
	static void fly(ServerPlayer p, WindFxEntity fx, Vec3 from, Vec3 dir, double speed, int ticks, double radius, int maxHits, Consumer<LivingEntity> onHit) {
		ServerLevel l = p.serverLevel();
		Vec3 step = dir.normalize().scale(speed);
		Set<Integer> done = new HashSet<>();
		Scheduler.repeat(0, 1, ticks, i -> {
			if (!fx.isAlive()) return false;
			Vec3 a = from.add(step.scale(i)), b = a.add(step);
			BlockHitResult bh = l.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			boolean blocked = bh.getType() != HitResult.Type.MISS;
			if (blocked) b = bh.getLocation();
			for (LivingEntity x : along(p, a, b, radius)) {
				if (!done.add(x.getId())) continue;
				onHit.accept(x);
				if (done.size() >= maxHits) { stop(l, fx, b); return false; }
			}
			if (blocked) { stop(l, fx, b); return false; }
			if (i == ticks - 1) fx.fadeOut();
			return true;
		});
	}

	/** A flown effect ends: it slows to a drift and disperses in a puff of air. */
	private static void stop(ServerLevel l, WindFxEntity fx, Vec3 at) {
		fx.motion(fx.getDeltaMovement().scale(0.08));
		fx.fadeOut();
		Fx.send(l, ParticleTypes.SMALL_GUST, at, 1, 0, 0);
		for (int k = 0; k < 6; k++) Fx.moving(l, glow(ModParticles.WIND_PUFF, WindFxEntity.AIR_WHITE, 0.9f, 12, 0), at,
				new Vec3(l.random.nextGaussian(), l.random.nextGaussian() * 0.5, l.random.nextGaussian()).scale(0.12));
	}

	/** A small swirl of wisps and a jade leaf where a blow lands. */
	static void impact(ServerLevel l, Vec3 at, Vec3 dir) {
		Vec3 d = dir.normalize();
		for (int k = 0; k < 5; k++) {
			Vec3 jit = new Vec3(l.random.nextGaussian(), l.random.nextGaussian(), l.random.nextGaussian()).scale(0.2);
			Fx.moving(l, glow(ModParticles.WIND_WISP, k % 2 == 0 ? WindFxEntity.AIR_WHITE : WindFxEntity.PALE_JADE, 0.8f, 10, 0), at.add(jit), d.scale(0.25).add(jit.scale(0.3)));
		}
		Fx.moving(l, glow(ModParticles.WIND_LEAF, WindFxEntity.PAINTED, 1f, 24, -0.01f), at, d.scale(0.2).add(0, 0.12, 0));
	}

	// ---------------------------------------------------------------- Luftstoss (left-click combo)

	/** Combo step (0, 1, 2), when the last blow was struck, and when the next may be. */
	private static final Map<UUID, Integer> COMBO = new HashMap<>();
	private static final Map<UUID, Long> COMBO_AT = new HashMap<>();
	private static final Map<UUID, Long> PALM_READY = new HashMap<>();

	/**
	 * One blow of the three-hit combo: 1 a palm blast (a fast air ball), 2 a kick sickle (a flat sickle through two in a row),
	 * 3 a two-hand push (a cone, you slide back). Storm on the third: the hurricane push (twice the reach, it lifts).
	 */
	static void palm(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.WIND) || !d.unlocked.contains("wind_palm") || p.isSpectator() || !p.isAlive() || WindBreath.choked(p)) return;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		UUID id = p.getUUID();
		if (now < PALM_READY.getOrDefault(id, 0L)) return;
		int step = now - COMBO_AT.getOrDefault(id, -1000L) > ti("wind_palm_combo_reset_ticks") ? 0 : COMBO.getOrDefault(id, 0);
		COMBO.put(id, (step + 1) % 3);
		COMBO_AT.put(id, now);
		boolean storm = step == 2 && Wind.consumeStorm(p);
		int ticks = switch (step) { case 0 -> 8; case 1 -> 9; default -> storm ? 14 : 12; };
		PALM_READY.put(id, now + (step == 2 ? 12 : 7));
		Net.pose(p, Pose.PUSH.ordinal(), ticks, "wind_palm_" + (step + 1));
		float pw = d.power(PathType.WIND);
		// the palms draw their circle: air gathers at the hand before the strike
		Vec3 h0 = Wind.hand(p);
		Fx.moving(l, glow(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 0.6f, 6, 0), h0.add(p.getLookAngle().scale(-0.3)), p.getLookAngle().scale(0.08));
		Scheduler.after(strike(ticks), () -> {
			if (!p.isAlive()) return;
			switch (step) {
				case 0 -> palmBlast(p, pw);
				case 1 -> kickSickle(p, pw);
				default -> push(p, pw, storm);
			}
		});
	}

	/** Blow 1: a fast ball of air from the palm. */
	private static void palmBlast(ServerPlayer p, float pw) {
		ServerLevel l = p.serverLevel();
		Vec3 from = Wind.hand(p), dir = p.getLookAngle();
		double speed = 1.3;
		WindFxEntity ball = WindFxEntity.spawn(l, WindFxEntity.Kind.GUST, from, 1.6f, 10, p).motion(dir.scale(speed)).facing(p.getYRot(), p.getXRot());
		sound(l, from, ModSounds.WIND_WHOOSH, 0.7f, 1.5f + l.random.nextFloat() * 0.1f);
		sound(l, from, SoundEvents.BREEZE_SHOOT, 0.35f, 1.6f);
		exact(l, glow(ModParticles.WIND_PUFF, WindFxEntity.AIR_WHITE, 0.8f, 8, 0), from, dir.scale(0.1));
		boolean[] any = {false};
		fly(p, ball, from, dir, speed, 9, 0.6, 1, x -> {
			hit(p, x, (float) v("wind_palm_1") * pw);
			WindForm.onComboHit(p, x);
			knock(x, dir, v("wind_palm_1_knockback") * pw, 0.15);
			impact(l, mid(x), dir);
			sound(l, mid(x), ModSounds.WIND_GUST, 0.6f, 1.4f);
			if (!any[0]) { any[0] = true; Wind.gainMomentum(p, (float) v("wind_momentum_per_combo_hit")); }
		});
	}

	/** Blow 2: a flat sickle of air off the kicking foot, through two foes in a row. */
	private static void kickSickle(ServerPlayer p, float pw) {
		ServerLevel l = p.serverLevel();
		Vec3 look = p.getLookAngle();
		Vec3 from = p.position().add(0, 0.9, 0).add(Targeting.flat(look).scale(0.6));
		double speed = 1.1;
		WindFxEntity s = WindFxEntity.spawn(l, WindFxEntity.Kind.SICKLE, from, 0.5f, 12, p).motion(look.scale(speed)).facing(p.getYRot(), p.getXRot());
		sound(l, from, ModSounds.WIND_WHOOSH, 0.8f, 1.25f);
		sound(l, from, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 1.5f);
		boolean[] any = {false};
		fly(p, s, from, look, speed, 10, 0.7, ti("wind_palm_2_hits"), x -> {
			hit(p, x, (float) v("wind_palm_2") * pw);
			WindForm.onComboHit(p, x);
			knock(x, look, 0.4 * pw, 0.1);
			impact(l, mid(x), look);
			Fx.send(l, ParticleTypes.SWEEP_ATTACK, mid(x), 1, 0, 0);
			if (!any[0]) { any[0] = true; Wind.gainMomentum(p, (float) v("wind_momentum_per_combo_hit")); }
		});
	}

	/** Blow 3: both palms push a cone of air; you slide back. Storm: the hurricane push, twice as far, and it lifts. */
	private static void push(ServerPlayer p, float pw, boolean storm) {
		ServerLevel l = p.serverLevel();
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), hand = Wind.hand(p);
		double range = v(storm ? "wind_palm_storm_range" : "wind_palm_3_range");
		double cos = storm ? 0.5 : 0.62; // ~60 / ~52 degrees either side
		boolean any = false;
		for (LivingEntity x : Targeting.around(p, eye, range + 1)) {
			Vec3 to = mid(x).subtract(eye);
			double dist = to.length();
			if (dist > range + x.getBbWidth() * 0.5 || (dist > 1.2 && to.normalize().dot(look) < cos)) continue;
			hit(p, x, (float) v("wind_palm_3") * pw);
			WindForm.onComboHit(p, x);
			double fall = 1 - 0.4 * dist / range; // nearer ones fly further
			knock(x, to, v("wind_palm_3_knockback") * pw * fall * (storm ? 1.25 : 1), storm ? 1.0 : 0.3);
			impact(l, mid(x), look);
			any = true;
		}
		if (any) Wind.gainMomentum(p, (float) v("wind_momentum_per_combo_hit"));
		// you slide back on the push
		Vec3 back = Targeting.flat(look).scale(storm ? -0.9 : -0.55);
		p.push(back.x, 0.05, back.z);
		p.hurtMarked = true;

		sound(l, hand, ModSounds.WIND_GUST, 1f, storm ? 0.8f : 1.1f);
		sound(l, hand, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), storm ? 0.9f : 0.5f, storm ? 0.7f : 1.1f);
		if (storm) { sound(l, hand, ModSounds.WIND_BOOM, 0.9f, 1.2f); Net.shake(l, hand, 10, 0.35f, 7); }
		ring(l, hand.add(look.scale(0.4)), look, storm ? 2.6f : 1.4f, 10);
		if (storm) { ring(l, hand.add(look.scale(3)), look, 4f, 12); ring(l, hand.add(look.scale(6)), look, 5.5f, 14); }
		// a cone of streaming air
		int n = storm ? 26 : 14;
		Vec3 right = Targeting.flat(new Vec3(-look.z, 0, look.x)), up = right.cross(look).normalize();
		for (int k = 0; k < n; k++) {
			double a = l.random.nextDouble() * Mth.TWO_PI, r = l.random.nextDouble() * (storm ? 0.5 : 0.35);
			Vec3 dir = look.add(right.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r)).normalize();
			Fx.moving(l, glow(ModParticles.WIND_WISP, k % 3 == 0 ? WindFxEntity.PALE_JADE : WindFxEntity.AIR_WHITE, storm ? 1.3f : 1f, storm ? 16 : 10, 0), hand, dir.scale(storm ? 0.75 : 0.5));
		}
		for (int k = 0; k < (storm ? 6 : 2); k++)
			Fx.moving(l, glow(ModParticles.WIND_LEAF, WindFxEntity.PAINTED, 1f, 30, -0.01f), hand, look.scale(0.5 + l.random.nextDouble() * 0.3).add(0, 0.1, 0));
		Fx.send(l, ParticleTypes.GUST, hand.add(look.scale(range * 0.5)), 1, 0, 0);
	}

	// ---------------------------------------------------------------- Windsprung

	/** Until when each wind walker lands softly after a dash. */
	private static final Map<UUID, Long> NOFALL = new HashMap<>();

	/** Dash 8 blocks the way you look (0.25 s); in the air a second jump upward. Storm: three in a row, foes passed fly up. */
	static boolean dash(ServerPlayer p, MagicData d, float pw) {
		boolean storm = Wind.consumeStorm(p);
		ServerLevel l = p.serverLevel();
		int n = storm ? ti("wind_dash_storm_count") : 1, gap = ti("wind_dash_ticks") + 3;
		NOFALL.put(p.getUUID(), l.getGameTime() + ti("wind_dash_nofall_ticks") + (long) n * gap);
		Set<Integer> lifted = new HashSet<>();
		for (int k = 0; k < n; k++) {
			int kk = k;
			Runnable go = () -> {
				if (!p.isAlive()) return;
				if (kk > 0) Net.pose(p, Pose.LEAP.ordinal(), 8, "wind_dash");
				dashOnce(p, storm, pw, lifted);
			};
			if (k == 0) go.run(); else Scheduler.after(k * gap, go);
		}
		Wind.gainMomentum(p, (float) v("wind_momentum_per_dash"));
		return true;
	}

	private static void dashOnce(ServerPlayer p, boolean storm, float pw, Set<Integer> lifted) {
		ServerLevel l = p.serverLevel();
		int ticks = ti("wind_dash_ticks");
		double speed = v("wind_dash_distance") / ticks;
		Vec3 look = p.getLookAngle();
		boolean air = !p.onGround();
		Vec3 flat = Targeting.flat(look);
		// on the ground along the look (a little up when looking up); in the air a second jump: forward and upward.
		// The server does not simulate a player's fall, so the vertical speed is worked out here tick by tick (gravity, drag).
		Vec3 vel = flat.scale(air ? speed * 0.7 : speed);
		double vy0 = air ? 0.85 : Mth.clamp(look.y * speed, 0.0, 0.42);
		Vec3 start = p.position();
		sound(l, start, ModSounds.WIND_WHOOSH, 0.9f, 1.15f + l.random.nextFloat() * 0.1f);
		sound(l, start, SoundEvents.BREEZE_JUMP, 0.5f, 1.3f);
		Fx.send(l, ParticleTypes.SMALL_GUST, start.add(0, 0.2, 0), 1, 0, 0);
		// a swirl of air rings round the body for the length of the dash
		WindFxEntity.follow(l, WindFxEntity.Kind.GUST, p, 0.9f, 2.8f, ticks + 4);
		if (air) {
			// the air step under the feet
			ring(l, start, new Vec3(0, 1, 0), 1.6f, 10);
			sound(l, start, ModSounds.WIND_GUST, 0.6f, 1.5f);
		} else for (int k = 0; k < 4; k++) Fx.moving(l, glow(ModParticles.WIND_PUFF, WindFxEntity.AIR_WHITE, 1.1f, 14, 0), start.add(0, 0.15, 0),
				flat.scale(-0.12).add(l.random.nextGaussian() * 0.05, 0.03, l.random.nextGaussian() * 0.05));
		Scheduler.repeat(0, 1, ticks + 1, i -> {
			if (!p.isAlive()) return false;
			if (i == ticks) {
				// out of the dash: keep a little of the speed
				p.setDeltaMovement(p.getDeltaMovement().scale(0.35));
				p.hurtMarked = true;
				return false;
			}
			double vy = vy0;
			for (int k = 0; k < i; k++) vy = (vy - 0.08) * 0.98;
			Vec3 now = new Vec3(vel.x, vy, vel.z);
			p.setDeltaMovement(now);
			p.hurtMarked = true;
			p.fallDistance = 0;
			Vec3 at = p.position().add(0, 1, 0);
			for (int k = 0; k < 2; k++) Fx.moving(l, glow(ModParticles.WIND_WISP, k == 0 ? WindFxEntity.AIR_WHITE : WindFxEntity.PALE_JADE, 1.1f, 10, 0),
					at.add(l.random.nextGaussian() * 0.3, l.random.nextGaussian() * 0.4, l.random.nextGaussian() * 0.3), now.scale(-0.08));
			if (storm) for (LivingEntity x : Targeting.around(p, at, 2.2)) {
				if (!lifted.add(x.getId())) continue;
				knock(x, x.position().subtract(p.position()), 0.2, 1.1 * pw);
				Vec3 m = mid(x);
				Fx.send(l, ParticleTypes.SMALL_GUST, m, 1, 0, 0);
				for (int k = 0; k < 6; k++) {
					double a = k * Mth.TWO_PI / 6;
					Fx.moving(l, glow(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 1f, 14, 0), x.position().add(Math.cos(a) * 0.6, 0.1, Math.sin(a) * 0.6), new Vec3(-Math.sin(a) * 0.15, 0.35, Math.cos(a) * 0.15));
				}
				sound(l, m, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.6f, 1.3f);
				Wind.gainMomentum(p, (float) v("wind_momentum_per_skill_hit"));
			}
			return true;
		});
	}

	// ---------------------------------------------------------------- Wirbelwand

	private static final class Ward {
		final long until; final boolean storm; final WindFxEntity fx; final Set<Integer> turned = new HashSet<>();
		Ward(long until, boolean storm, WindFxEntity fx) { this.until = until; this.storm = storm; this.fx = fx; }
	}
	private static final Map<UUID, Ward> WARDS = new HashMap<>();

	/** 4 s an air vortex round you: shots are flung aside, melee attackers pushed back. Storm: shots fly back at their shooter. */
	static boolean ward(ServerPlayer p, MagicData d, float pw) {
		boolean storm = Wind.consumeStorm(p);
		ServerLevel l = p.serverLevel();
		int ticks = ti("wind_ward_ticks"), delay = strike(10);
		Ward old = WARDS.remove(p.getUUID());
		if (old != null && old.fx.isAlive()) old.fx.fadeOut();
		sound(l, p.position(), SoundEvents.BREEZE_INHALE, 0.6f, 1.2f);
		Scheduler.after(delay, () -> {
			if (!p.isAlive()) return;
			WindFxEntity fx = WindFxEntity.follow(l, WindFxEntity.Kind.WARD, p, 0f, 1f, ticks);
			WARDS.put(p.getUUID(), new Ward(l.getGameTime() + ticks, storm, fx));
			Vec3 c = p.position();
			sound(l, c, ModSounds.WIND_GUST, 0.9f, 0.9f);
			sound(l, c, SoundEvents.BREEZE_WHIRL, 0.8f, storm ? 0.8f : 1.1f);
			ring(l, c.add(0, 0.1, 0), new Vec3(0, 1, 0), 2.6f, 12);
			for (int k = 0; k < 12; k++) {
				double a = k * Mth.TWO_PI / 12;
				Fx.moving(l, glow(ModParticles.WIND_WISP, k % 2 == 0 ? WindFxEntity.AIR_WHITE : WindFxEntity.PALE_JADE, 1.2f, 16, 0),
						c.add(Math.cos(a) * 1.2, 0.2, Math.sin(a) * 1.2), new Vec3(-Math.sin(a) * 0.3, 0.12, Math.cos(a) * 0.3));
			}
		});
		return true;
	}

	static boolean warded(ServerPlayer p) {
		Ward w = WARDS.get(p.getUUID());
		return w != null && w.until > p.serverLevel().getGameTime();
	}

	private static void tickWard(ServerPlayer p, Ward w) {
		ServerLevel l = p.serverLevel();
		double r = v("wind_ward_radius");
		Vec3 c = p.position().add(0, 1, 0);
		for (Projectile pr : l.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(r + 1.2))) {
			if (w.turned.contains(pr.getId()) || pr.getOwner() == p || com.maxi.paths.necro.Minions.allied(pr.getOwner(), p)) continue;
			if (pr instanceof com.maxi.paths.SpellProjectile sp && sp.mode() != com.maxi.paths.SpellProjectile.FLY) continue;
			if (pr instanceof AbstractArrow ar && ar.onGround()) continue;
			Vec3 vel = pr.getDeltaMovement();
			if (vel.lengthSqr() < 0.01 || c.subtract(pr.position()).dot(vel) <= 0) continue; // not coming at us
			w.turned.add(pr.getId());
			double speed = vel.length();
			Vec3 nv;
			Entity shooter = pr.getOwner();
			if (w.storm && shooter != null && shooter.isAlive() && shooter.distanceTo(p) < 64) {
				// back at the one who loosed it
				Vec3 to = shooter.position().add(0, shooter.getBbHeight() * 0.6, 0).subtract(pr.position());
				nv = to.normalize().scale(Math.max(1.6, speed * 1.1)).add(0, to.horizontalDistance() * 0.006, 0);
				pr.setOwner(p);
			} else {
				// flung aside: sideways round the vortex, a little up
				Vec3 side = vel.cross(new Vec3(0, 1, 0));
				if (side.lengthSqr() < 1e-4) side = new Vec3(1, 0, 0);
				side = side.normalize();
				if (side.dot(pr.position().subtract(c)) < 0) side = side.scale(-1);
				nv = side.scale(speed * 0.85).add(vel.normalize().scale(speed * 0.2)).add(0, 0.25, 0);
			}
			pr.setDeltaMovement(nv);
			pr.hasImpulse = true;
			Vec3 at = pr.position();
			Fx.send(l, ParticleTypes.SMALL_GUST, at, 1, 0, 0);
			Fx.moving(l, glow(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 1f, 10, 0), at, nv.normalize().scale(0.3));
			sound(l, at, ModSounds.WIND_WHOOSH, 0.6f, 1.6f + l.random.nextFloat() * 0.2f);
			Wind.gainMomentum(p, (float) v("wind_momentum_per_skill_hit"));
		}
	}

	/** A melee blow on a warded walker: the attacker is thrown back (the blow still lands). */
	private static void wardMelee(ServerPlayer p, DamageSource src) {
		if (!warded(p) || !(src.getEntity() instanceof LivingEntity att) || src.getDirectEntity() != att || att == p || att.distanceTo(p) > 5) return;
		ServerLevel l = p.serverLevel();
		float pw = MagicState.get(p).power(PathType.WIND);
		knock(att, att.position().subtract(p.position()), v("wind_ward_push") * pw, 0.35);
		Vec3 at = mid(att);
		impact(l, at, att.position().subtract(p.position()));
		Fx.send(l, ParticleTypes.GUST, at, 1, 0, 0);
		sound(l, at, ModSounds.WIND_GUST, 0.8f, 1.2f);
		Wind.gainMomentum(p, (float) v("wind_momentum_per_skill_hit"));
	}

	// ---------------------------------------------------------------- Windsichel

	/** A big jade crescent, 30 blocks, through everything in its way. Storm: a fan of three. */
	static boolean sickle(ServerPlayer p, MagicData d, float pw) {
		boolean storm = Wind.consumeStorm(p);
		ServerLevel l = p.serverLevel();
		sound(l, Wind.hand(p), SoundEvents.BREEZE_INHALE, 0.5f, 1.5f);
		Scheduler.after(strike(12), () -> {
			if (!p.isAlive()) return;
			int n = storm ? ti("wind_sickle_storm_count") : 1;
			Vec3 look = p.getLookAngle();
			Vec3 from = p.getEyePosition().add(look.scale(1.2)).add(0, -0.3, 0);
			double speed = 1.0, range = v("wind_sickle_range");
			float scale = (float) (v("wind_sickle_size") / 2.5);
			boolean[] any = {false};
			for (int k = 0; k < n; k++) {
				float off = (k - (n - 1) / 2f) * 14f;
				Vec3 dir = look.yRot((float) Math.toRadians(-off));
				WindFxEntity s = WindFxEntity.spawn(l, WindFxEntity.Kind.SICKLE, from, scale, (int) (range / speed) + 4, p)
						.motion(dir.scale(speed)).facing(p.getYRot() + off, p.getXRot());
				fly(p, s, from, dir, speed, (int) (range / speed), 1.1 * scale, Integer.MAX_VALUE, x -> {
					hit(p, x, (float) v("wind_sickle") * pw);
					knock(x, dir, 0.45 * pw, 0.15);
					Vec3 m = mid(x);
					impact(l, m, dir);
					Fx.send(l, ParticleTypes.SWEEP_ATTACK, m, 1, 0, 0);
					sound(l, m, ModSounds.WIND_GUST, 0.7f, 1.3f);
					if (!any[0]) { any[0] = true; Wind.gainMomentum(p, (float) v("wind_momentum_per_skill_hit")); }
				});
			}
			sound(l, from, ModSounds.WIND_WHOOSH, 1f, storm ? 0.85f : 1f);
			sound(l, from, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.8f);
			ring(l, from, look, storm ? 1.3f : 0.8f, 8);
		});
		return true;
	}

	// ---------------------------------------------------------------- Wirbelsturm

	/**
	 * A tornado wanders the way you look for 8 s: it pulls in what stands within 5 blocks, lifts and spins what is inside, and
	 * throws them out at the end. Storm: twice the size, it throws everyone high.
	 */
	static boolean tornado(ServerPlayer p, MagicData d, float pw) {
		boolean storm = Wind.consumeStorm(p);
		ServerLevel l = p.serverLevel();
		sound(l, p.position(), SoundEvents.BREEZE_INHALE, 0.8f, 0.7f);
		Scheduler.after(strike(16), () -> {
			if (!p.isAlive()) return;
			float scale = storm ? (float) v("wind_tornado_storm_scale") : 1f;
			int ticks = ti("wind_tornado_ticks");
			Vec3 flat = Targeting.flat(p.getLookAngle());
			Vec3 at = p.position().add(flat.scale(3 + scale));
			at = new Vec3(at.x, groundY(l, at.add(0, 1, 0)), at.z);
			WindFxEntity fx = WindFxEntity.spawn(l, WindFxEntity.Kind.TORNADO, at, scale, ticks + WindFxEntity.Kind.TORNADO.endTicks, p)
					.motion(flat.scale(v("wind_tornado_speed")));
			sound(l, at, ModSounds.WIND_HOWL, 1.2f, storm ? 0.7f : 0.9f);
			sound(l, at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.8f, 0.6f);
			ring(l, at.add(0, 0.1, 0), new Vec3(0, 1, 0), 3f * scale, 14);
			double pull = v("wind_tornado_pull_radius") * scale, height = v("wind_tornado_height") * scale, inner = 1.4 * scale;
			Set<Integer> caught = new HashSet<>();
			boolean[] any = {false};
			Scheduler.repeat(0, 1, ticks + 1, i -> {
				if (!fx.isAlive() || !p.isAlive()) return false;
				Vec3 c = fx.position();
				// keep to the ground
				if (i % 4 == 0) {
					double gy = groundY(l, c.add(0, 1, 0));
					if (Math.abs(gy - c.y) > 0.05 && Math.abs(gy - c.y) < 3) fx.setPos(c.x, gy, c.z);
				}
				List<LivingEntity> in = l.getEntitiesOfClass(LivingEntity.class, new AABB(c.x - pull, c.y - 1, c.z - pull, c.x + pull, c.y + height, c.z + pull),
						x -> !x.isSpectator() && SpellDamage.canHit(p, x));
				if (i == ticks) {
					// the end: everyone caught is thrown out
					for (LivingEntity x : in) {
						if (!caught.contains(x.getId())) continue;
						Vec3 out = x.position().subtract(c);
						if (out.horizontalDistanceSqr() < 0.01) out = new Vec3(l.random.nextGaussian(), 0, l.random.nextGaussian());
						x.setDeltaMovement(Vec3.ZERO);
						knock(x, out, 1.6 * pw, storm ? 2.0 * pw : 0.7);
						impact(l, mid(x), out);
					}
					sound(l, c, ModSounds.WIND_BOOM, storm ? 1.2f : 0.9f, storm ? 0.8f : 1.1f);
					Fx.send(l, ParticleTypes.GUST, c.add(0, 1.5 * scale, 0), 1, 0, 0);
					ring(l, c.add(0, 0.2, 0), new Vec3(0, 1, 0), 4f * scale, 14);
					fx.fadeOut();
					return false;
				}
				for (LivingEntity x : in) {
					Vec3 rel = x.position().subtract(c);
					double dh = Math.sqrt(rel.x * rel.x + rel.z * rel.z);
					if (dh > pull) continue;
					Vec3 inward = dh < 1e-3 ? Vec3.ZERO : new Vec3(-rel.x / dh, 0, -rel.z / dh);
					Vec3 tangent = new Vec3(-inward.z, 0, inward.x);
					double f = x instanceof Player ? v("wind_pvp_knockback_multiplier") : 1;
					double res = Math.max(0.25, 1 - x.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
					if (dh > inner && !caught.contains(x.getId())) {
						// pulled in, already turning with the funnel
						x.setDeltaMovement(x.getDeltaMovement().add(inward.scale(0.11 * f * res)).add(tangent.scale(0.05 * f * res)));
					} else {
						// inside: lifted and spun round the core
						if (caught.add(x.getId())) {
							Fx.send(l, ParticleTypes.SMALL_GUST, mid(x), 1, 0, 0);
							sound(l, mid(x), ModSounds.WIND_WHOOSH, 0.6f, 0.9f);
							if (!any[0]) { any[0] = true; Wind.gainMomentum(p, (float) v("wind_momentum_per_skill_hit")); }
						}
						double ty = c.y + 1.2 + 2.0 * scale + Math.sin((i + x.getId()) * 0.15) * 0.6 * scale;
						double ring = 0.8 * scale;
						Vec3 spin = tangent.scale(0.38 * Math.sqrt(scale)).add(inward.scale(Mth.clamp((dh - ring) * 0.25, -0.3, 0.6)));
						x.setDeltaMovement(spin.x * f * res + x.getDeltaMovement().x * 0.2, (ty - x.getY()) * 0.15 + 0.07, spin.z * f * res + x.getDeltaMovement().z * 0.2);
						x.fallDistance = 0;
						if (i % 10 == 0) hit(p, x, (float) (v("wind_tornado_damage") * 0.5) * pw);
					}
					x.hurtMarked = true;
				}
				return true;
			});
		});
		return true;
	}

	// ---------------------------------------------------------------- Druckwelle

	/** A stomp: a ring of air 8 blocks out, it throws everything outward. Storm: a second, wider ring throws them up. */
	static boolean burst(ServerPlayer p, MagicData d, float pw) {
		boolean storm = Wind.consumeStorm(p);
		ServerLevel l = p.serverLevel();
		sound(l, p.position(), SoundEvents.BREEZE_INHALE, 0.6f, 0.9f);
		Scheduler.after(strike(14), () -> {
			if (!p.isAlive()) return;
			wave(p, pw, v("wind_burst_radius"), v("wind_burst_knockback") * pw, 0.45, false);
			if (storm) Scheduler.after(8, () -> { if (p.isAlive()) wave(p, pw, v("wind_burst_radius") * 1.4, 0.8 * pw, 1.4 * pw, true); });
		});
		return true;
	}

	private static void wave(ServerPlayer p, float pw, double radius, double out, double up, boolean second) {
		ServerLevel l = p.serverLevel();
		Vec3 c = p.position();
		// the ring model grows 1 -> 3 (16 px radius): it ends at the burst radius
		WindFxEntity.spawn(l, WindFxEntity.Kind.RING, c.add(0, 0.05, 0), (float) (radius / 3), 20, p);
		boolean any = false;
		for (LivingEntity x : Targeting.around(p, c, radius)) {
			if (Math.abs(x.getY() - c.y) > 3) continue;
			hit(p, x, (float) v("wind_burst") * pw);
			Vec3 dir = x.position().subtract(c);
			if (dir.horizontalDistanceSqr() < 0.01) dir = new Vec3(l.random.nextGaussian(), 0, l.random.nextGaussian());
			knock(x, dir, out, up);
			impact(l, mid(x), dir);
			any = true;
		}
		if (any) Wind.gainMomentum(p, (float) v("wind_momentum_per_skill_hit"));
		sound(l, c, ModSounds.WIND_BOOM, 1.1f, second ? 1.25f : 0.95f);
		sound(l, c, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.9f, second ? 0.9f : 0.6f);
		Net.shake(l, c, radius + 6, second ? 0.3f : 0.45f, 8);
		ring(l, c.add(0, 0.15, 0), new Vec3(0, 1, 0), (float) radius, 16);
		Fx.send(l, ParticleTypes.GUST, c.add(0, 0.4, 0), 1, 0, 0);
		int n = 16;
		for (int k = 0; k < n; k++) {
			double a = k * Mth.TWO_PI / n;
			Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
			Fx.moving(l, glow(ModParticles.WIND_PUFF, WindFxEntity.AIR_WHITE, 1.4f, 18, 0), c.add(dir.scale(0.6)).add(0, 0.2, 0), dir.scale(radius / 18).add(0, second ? 0.15 : 0.02, 0));
			if (k % 2 == 0) Fx.moving(l, glow(ModParticles.WIND_LEAF, WindFxEntity.PAINTED, 1f, 30, -0.01f), c.add(dir).add(0, 0.3, 0), dir.scale(0.35).add(0, second ? 0.4 : 0.12, 0));
			if (k % 4 == 0) Fx.send(l, ParticleTypes.SMALL_GUST, c.add(dir.scale(radius * 0.8)).add(0, 0.3, 0), 1, 0, 0);
		}
	}

	// ---------------------------------------------------------------- passives, ticks, cleanup

	/** Federfall (no fall damage on the path) and the soft landing after a Windsprung. */
	static boolean allowDamage(LivingEntity e, DamageSource src, float amount) {
		if (!(e instanceof ServerPlayer p)) return true;
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.WIND)) return true;
		if (src.is(DamageTypeTags.IS_FALL)) {
			if (d.unlocked.contains("wind_p_feather") || NOFALL.getOrDefault(p.getUUID(), 0L) > p.serverLevel().getGameTime()) {
				if (amount >= 2) {
					// caught by the air: a soft puff round the feet
					ServerLevel l = p.serverLevel();
					Vec3 c = p.position().add(0, 0.1, 0);
					ring(l, c, new Vec3(0, 1, 0), 1.8f, 10);
					for (int k = 0; k < 8; k++) {
						double a = k * Mth.TWO_PI / 8;
						Fx.moving(l, glow(ModParticles.WIND_PUFF, WindFxEntity.AIR_WHITE, 1f, 14, 0), c, new Vec3(Math.cos(a) * 0.18, 0.02, Math.sin(a) * 0.18));
					}
					sound(l, c, ModSounds.WIND_GUST, 0.5f, 1.4f);
				}
				return false;
			}
			return true;
		}
		wardMelee(p, src);
		return true;
	}

	/** Every server tick: the wards. */
	static void tick(MinecraftServer server) {
		if (WARDS.isEmpty()) return;
		for (Iterator<Map.Entry<UUID, Ward>> it = WARDS.entrySet().iterator(); it.hasNext(); ) {
			var en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			Ward w = en.getValue();
			if (p == null || !p.isAlive() || w.until <= p.serverLevel().getGameTime()) { it.remove(); continue; }
			tickWard(p, w);
		}
	}

	static void forget(UUID id) { COMBO.remove(id); COMBO_AT.remove(id); PALM_READY.remove(id); NOFALL.remove(id); WARDS.remove(id); }
	static void clear() { COMBO.clear(); COMBO_AT.clear(); PALM_READY.clear(); NOFALL.clear(); WARDS.clear(); }
}
