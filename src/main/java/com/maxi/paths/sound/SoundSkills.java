package com.maxi.paths.sound;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Sound: the Resonance Overlord's six abilities. Every hit goes through Resonance.Cast (damage factors, resonance, combo,
 * interruption). Visuals: SoundFxEntity (GeckoLib models) and SoundFx particle events; sounds are vanilla only.
 */
public final class SoundSkills {
	private SoundSkills() {}

	static final int VIOLET = Resonance.VIOLET;
	private static final int BOOM_COOLDOWN = 24;

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	public static void register() {
		Skills.skill("sound_boom", 10, BOOM_COOLDOWN, Pose.PUSH, 12, SoundSkills::boom);
		Skills.skill("sound_fist", 18, 120, Pose.THRUST, 14, SoundSkills::fist);
		Skills.skill("sound_cage", 30, 320, Pose.RAISE, 16, SoundSkills::cage);
		Skills.skill("sound_break", 15, 180, Pose.SELF, 12, SoundSkills::frequencyBreak);
		Skills.skill("sound_quake", 45, 500, Pose.SLAM, 40, SoundSkills::quake);
		Skills.skill("sound_overlord", 80, 2400, Pose.RAISE, 40, SoundSkills::overlord);
	}

	// ---------------------------------------------------------------- helpers

	static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
		l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
	}

	/** Roughly where the casting hand is. */
	static Vec3 hand(ServerPlayer p) {
		return p.getEyePosition().add(p.getLookAngle().scale(0.7)).subtract(0, 0.35, 0);
	}

	/** Top of the ground under a point (or the point itself). */
	static Vec3 onGround(ServerLevel l, Vec3 c) {
		BlockPos g = Targeting.ground(l, c.x, c.y, c.z);
		return g != null && c.y - (g.getY() + 1) < 3.5 ? new Vec3(c.x, g.getY() + 1.02, c.z) : c;
	}

	static BlockState groundBlock(ServerLevel l, Vec3 c) {
		BlockPos g = Targeting.ground(l, c.x, c.y, c.z);
		return g == null ? Blocks.STONE.defaultBlockState() : l.getBlockState(g);
	}

	static Vec3 mid(Entity e) { return e.position().add(0, e.getBbHeight() * 0.5, 0); }

	static float yawOf(Vec3 d) { return (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG); }

	static float pitchOf(Vec3 d) { return (float) (-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG); }

	/** A shove along dir, softened by knock-back resistance. */
	static void push(LivingEntity e, Vec3 dir, double strength, double up) {
		double res = 1 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
		e.push(dir.x * strength * res, up * res, dir.z * strength * res);
		e.hurtMarked = true;
	}

	// ---------------------------------------------------------------- 1 sonic boom

	/** Sonic Boom: sound gathers at the hand, then a ring of pressure flies where you look and breaks on the first thing it meets. */
	static boolean boom(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Resonance.Cast cast = Resonance.cast(p, "sound_boom", power);
		boolean ov = cast.overlord();
		int charge = Math.max(1, ti("sound_boom_charge_ticks") / (ov ? 2 : 1));
		Vec3 h = hand(p);
		SoundFxEntity.spawn(l, SoundFxEntity.COMPRESS, h, charge + 2, 0.5f, -1);
		SoundFx.send(l, SoundFx.CHARGE, h, 0.5f);
		sound(l, h, SoundEvents.WARDEN_SONIC_CHARGE, 0.7f, 1.8f);
		Scheduler.after(charge, () -> releaseBoom(p, cast, ov));
		if (ov) Scheduler.after(1, () -> {
			d.cooldowns.put("sound_boom", l.getGameTime() + Math.round(BOOM_COOLDOWN * v("sound_overlord_boom_cooldown_multiplier")));
			d.dirty = true;
		});
		return true;
	}

	private static void releaseBoom(ServerPlayer p, Resonance.Cast cast, boolean ov) {
		if (!p.isAlive() || p.isRemoved()) return;
		ServerLevel l = p.serverLevel();
		Vec3 look = p.getLookAngle().normalize();
		float speed = v("sound_boom_speed") * (ov ? v("sound_overlord_boom_speed") : 1f);
		Vec3 vel = look.scale(speed), start = hand(p);
		float yaw = yawOf(look), pitch = pitchOf(look);
		SoundFx.send(l, SoundFx.RELEASE, start, 0.8f, look);
		SoundFxEntity rings = SoundFxEntity.spawn(l, SoundFxEntity.RINGS, start, 80, 0.9f, -1, 0, yaw, pitch, vel);
		sound(l, start, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.9f);
		sound(l, start, SoundEvents.BELL_RESONATE, 0.5f, 2f);
		float range = v("sound_boom_range"), mul = ov ? v("sound_overlord_boom_multiplier") : 1f;
		Set<Integer> struck = new HashSet<>(), splashed = new HashSet<>();
		Vec3[] pos = {start};
		double[] travelled = {0};
		Scheduler.repeat(1, 1, 120, i -> {
			if (p.isRemoved()) { rings.fadeOut(); return false; }
			Vec3 from = pos[0], to = from.add(vel);
			BlockHitResult bh = l.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			boolean wall = bh.getType() != HitResult.Type.MISS;
			Vec3 end = wall ? bh.getLocation() : to;
			List<LivingEntity> targets = new ArrayList<>(l.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.2),
					x -> SpellDamage.canHit(p, x) && !struck.contains(x.getId())
							&& (x.getBoundingBox().inflate(0.4).contains(from) || x.getBoundingBox().inflate(0.4).clip(from, end).isPresent())));
			targets.sort(Comparator.comparingDouble(x -> x.distanceToSqr(from)));
			boolean stop = false;
			for (LivingEntity t : targets) {
				struck.add(t.getId());
				boom(l, p, cast, mid(t), look, t, v("sound_boom") * mul, splashed, yaw, pitch);
				if (!ov) { stop = true; break; }
			}
			if (wall && !stop) {
				BlockState bs = l.getBlockState(bh.getBlockPos());
				Fx.debris(l, end, bs, 6, 0.3);
				boom(l, p, cast, end, look, null, 0, splashed, yaw, pitch);
				stop = true;
			}
			travelled[0] += vel.length();
			if (!stop && travelled[0] >= range) {
				boom(l, p, cast, end, look, null, 0, splashed, yaw, pitch);
				stop = true;
			}
			pos[0] = end.equals(to) ? to : end;
			if (stop) { rings.setPos(end); rings.fadeOut(); return false; }
			if (i % 3 == 0) SoundFx.send(l, SoundFx.TRAIL, to, 0.5f, look);
			return true;
		});
	}

	/** One break of the boom: the target (if any) takes the blow, the rest near the point the splash. */
	private static void boom(ServerLevel l, ServerPlayer p, Resonance.Cast cast, Vec3 at, Vec3 dir, LivingEntity target, float dmg, Set<Integer> splashed, float yaw, float pitch) {
		if (target != null) {
			cast.hit(target, dmg);
			push(target, dir, v("sound_boom_knockback") * 2, 0.2);
			splashed.add(target.getId());
		}
		SoundFxEntity.spawn(l, SoundFxEntity.SHOCK, at, 12, 1.6f, -1, 0, yaw, pitch, Vec3.ZERO);
		SoundFx.send(l, SoundFx.IMPACT, at, 1.6f, dir);
		float splash = v("sound_boom_splash") * (cast.overlord() ? v("sound_overlord_boom_multiplier") : 1f);
		for (LivingEntity e : Targeting.around(p, at, v("sound_boom_splash_radius"))) {
			if (e == target || !splashed.add(e.getId())) continue;
			cast.hit(e, splash);
			SpellDamage.knock(e, at, v("sound_boom_knockback"), 0.2);
		}
		sound(l, at, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.5f);
		sound(l, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 0.5f);
		sound(l, at, SoundEvents.NOTE_BLOCK_BASS.value(), 1f, 0.6f);
	}

	// ---------------------------------------------------------------- 2 vibration fist

	/** Vibration Fist: the fist hums, then lands at point-blank range; the ground carries it on in a ring. */
	static boolean fist(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Resonance.Cast cast = Resonance.cast(p, "sound_fist", power);
		boolean ov = cast.overlord();
		int windup = Math.max(1, ti("sound_fist_windup_ticks"));
		SoundFxEntity.spawn(l, SoundFxEntity.ARM, p.position(), windup + 6, 0.55f, p.getId(), 1.35f, 0, 0, Vec3.ZERO);
		sound(l, p.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.7f, 1.7f);
		for (int i = 0; i < windup; i++) {
			float pitch = 0.6f + i * 0.2f;
			if (i == 0) sound(l, p.position(), SoundEvents.NOTE_BLOCK_BASS.value(), 1f, pitch);
			else Scheduler.after(i, () -> sound(l, p.position(), SoundEvents.NOTE_BLOCK_BASS.value(), 1f, pitch));
		}
		Scheduler.after(windup, () -> strikeFist(p, cast, ov));
		return true;
	}

	private static void strikeFist(ServerPlayer p, Resonance.Cast cast, boolean ov) {
		if (!p.isAlive() || p.isRemoved()) return;
		ServerLevel l = p.serverLevel();
		double range = v("sound_fist_range");
		Vec3 fwd = Targeting.flat(p.getLookAngle());
		LivingEntity target = Targeting.lookEntity(p, range);
		if (target == null) {
			double best = Double.MAX_VALUE;
			for (LivingEntity e : Targeting.around(p, p.position(), range)) {
				Vec3 to = Targeting.flat(e.position().subtract(p.position()));
				if (to.dot(fwd) < 0.6) continue;
				double dist = e.distanceToSqr(p);
				if (dist < best) { best = dist; target = e; }
			}
		}
		Vec3 spot = target != null ? target.position() : p.position().add(fwd.scale(2.2));
		Vec3 gp = onGround(l, spot);
		BlockState gs = groundBlock(l, spot);
		if (target != null) {
			cast.hit(target, v("sound_fist"));
			push(target, fwd, 0.7, 0.2);
			Vec3 m = mid(target);
			SoundFx.send(l, SoundFx.PUNCH, m, 0.9f, fwd);
			Fx.ring(l, m, 0.4, VIOLET, 10, 0.18f, 0.06);
		} else {
			SoundFx.send(l, SoundFx.PUNCH, p.getEyePosition().add(fwd.scale(1.8)).subtract(0, 0.5, 0), 0.7f, fwd);
		}
		float br = v("sound_fist_burst_radius");
		SoundFxEntity.spawn(l, SoundFxEntity.GROUND, gp, 10, br, -1);
		for (LivingEntity e : Targeting.around(p, gp, br)) {
			if (e == target) continue;
			cast.hit(e, v("sound_fist_burst"));
			SpellDamage.knock(e, gp, 0.45, 0.15);
		}
		Fx.debris(l, gp.add(0, 0.2, 0), gs, 14, 0.9);
		Fx.dust(l, gp.add(0, 0.1, 0), gs, 6);
		sound(l, gp, SoundEvents.IRON_GOLEM_ATTACK, 1.2f, 0.6f);
		sound(l, gp, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.3f, 0.5f);
		sound(l, gp, SoundEvents.ANVIL_LAND, 0.3f, 1.7f);
		if (ov) Scheduler.after(6, () -> {
			if (p.isRemoved()) return;
			float wr = v("sound_fist_wave_radius");
			SoundFxEntity.spawn(l, SoundFxEntity.GROUND, gp, 12, wr, -1);
			for (LivingEntity e : Targeting.around(p, gp, wr)) {
				cast.hit(e, v("sound_fist_wave"));
				SpellDamage.knock(e, gp, 0.5, 0.1);
			}
			Fx.ring(l, gp.add(0, 0.2, 0), wr * 0.6, VIOLET, 20, 0.18f, 0.2);
			Fx.debris(l, gp.add(0, 0.2, 0), gs, 12, wr * 0.4);
			sound(l, gp, SoundEvents.CONDUIT_ATTACK_TARGET, 1f, 0.6f);
			sound(l, gp, SoundEvents.WARDEN_SONIC_BOOM, 0.4f, 1.6f);
		});
	}

	// ---------------------------------------------------------------- 3 resonance cage

	/** Resonance Cage: a prison of sound where you look. The wall throws back whoever leans on it, a few times. */
	static boolean cage(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Resonance.Cast cast = Resonance.cast(p, "sound_cage", power);
		boolean ov = cast.overlord();
		float r = v(ov ? "sound_cage_radius_overlord" : "sound_cage_radius");
		int dur = ti("sound_cage_ticks"), maxBounces = ti(ov ? "sound_cage_bounces_overlord" : "sound_cage_bounces");
		Vec3 c = onGround(l, Targeting.lookPoint(p, v("sound_cage_range")));
		SoundFxEntity cage = SoundFxEntity.spawn(l, SoundFxEntity.CAGE, c, dur + 12, r, -1);
		SoundFx.send(l, SoundFx.CAGE_FORM, c, r);
		sound(l, c, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1f, 1.3f);
		sound(l, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.5f, 0.7f);
		sound(l, c, SoundEvents.BELL_RESONATE, 1.2f, 1.1f);
		Set<Integer> inside = new HashSet<>();
		Map<Integer, Integer> bounces = new HashMap<>(), lastBounce = new HashMap<>();
		Map<Integer, Double> lastDist = new HashMap<>();
		double h = r + 3;
		Scheduler.repeat(1, 1, dur + 1, i -> {
			boolean over = i >= dur;
			if (over || !p.isAlive() || p.isRemoved()) {
				endCage(l, p, cast, cage, c, r, !over ? false : true);
				return false;
			}
			for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(c.x - r - 1, c.y - 1, c.z - r - 1, c.x + r + 1, c.y + h, c.z + r + 1), x -> SpellDamage.canHit(p, x))) {
				int id = e.getId();
				double dx = e.getX() - c.x, dz = e.getZ() - c.z, dist = Math.hypot(dx, dz);
				Vec3 radial = dist < 1e-3 ? new Vec3(1, 0, 0) : new Vec3(dx / dist, 0, dz / dist);
				double prev = lastDist.getOrDefault(id, dist);
				lastDist.put(id, dist);
				if (dist <= r - 0.6) inside.add(id);
				if (!inside.contains(id)) continue;
				if (dist <= r && i % 4 == 0) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 8, 1, false, false, false));
				if (dist <= r && i % 20 == 10) cast.hit(e, v("sound_cage_tick"));
				int b = bounces.getOrDefault(id, 0);
				if (b >= maxBounces || dist <= r - 0.6 || i - lastBounce.getOrDefault(id, -9) < 5) continue;
				if (dist > prev + 0.01 || dist > r) {
					Vec3 inward = radial.scale(-1);
					Vec3 vel = e.getDeltaMovement();
					e.setDeltaMovement(-vel.x * 0.6 + inward.x * 0.7, Math.max(vel.y, 0) + 0.12, -vel.z * 0.6 + inward.z * 0.7);
					e.hurtMarked = true;
					if (dist > r + 0.2) {
						double nx = c.x + radial.x * (r - 0.4), nz = c.z + radial.z * (r - 0.4);
						if (e instanceof ServerPlayer sp) sp.teleportTo(nx, e.getY(), nz); else e.setPos(nx, e.getY(), nz);
					}
					bounces.put(id, b + 1);
					lastBounce.put(id, i);
					cast.hit(e, v("sound_cage_wall"));
					cast.disrupt(e, 10);
					Vec3 wallAt = new Vec3(c.x + radial.x * r, e.getY() + e.getBbHeight() * 0.5, c.z + radial.z * r);
					Fx.send(l, Fx.opt(ModParticles.GLOW, VIOLET, 0.25f, 12, 0), wallAt, 5, 0.3, 0.02);
					sound(l, wallAt, SoundEvents.AMETHYST_BLOCK_HIT, 1.2f, 0.7f + l.random.nextFloat() * 0.3f);
					sound(l, wallAt, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.2f + l.random.nextFloat() * 0.4f);
				}
			}
			return true;
		});
		return true;
	}

	private static void endCage(ServerLevel l, ServerPlayer p, Resonance.Cast cast, SoundFxEntity cage, Vec3 c, float r, boolean burst) {
		cage.collapse(14);
		SoundFx.send(l, SoundFx.CAGE_COLLAPSE, c, r);
		sound(l, c, SoundEvents.BELL_RESONATE, 1f, 0.7f);
		sound(l, c, SoundEvents.WARDEN_SONIC_BOOM, 0.3f, 1.2f);
		if (!burst) return;
		for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(c.x - r - 1, c.y - 1, c.z - r - 1, c.x + r + 1, c.y + r + 3, c.z + r + 1),
				x -> SpellDamage.canHit(p, x) && Math.hypot(x.getX() - c.x, x.getZ() - c.z) <= r + 0.5)) {
			cast.hit(e, v("sound_cage_burst"));
			SpellDamage.knock(e, c, 0.6, 0.2);
		}
	}

	// ---------------------------------------------------------------- 4 frequency break

	/** Frequency Break: a short window that catches the next blow, then a pulse that shoves, silences and turns arrows around. */
	static boolean frequencyBreak(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Resonance.Cast cast = Resonance.cast(p, "sound_break", power);
		boolean ov = cast.overlord();
		SoundFxEntity.spawn(l, SoundFxEntity.COMPRESS, p.position(), 5, 1.4f, p.getId(), 1f, 0, 0, Vec3.ZERO);
		sound(l, p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 0.6f, 2f);
		sound(l, p.position(), SoundEvents.NOTE_BLOCK_BASS.value(), 0.9f, 1.8f);
		Resonance.openParry(p, ti("sound_break_window_ticks"));
		Scheduler.after(3, () -> {
			if (!p.isAlive() || p.isRemoved()) return;
			float rad = v("sound_break_radius");
			Vec3 at = p.position().add(0, 1, 0);
			SoundFxEntity.spawn(l, SoundFxEntity.PULSE, p.position(), 10, rad, p.getId(), 1f, 0, 0, Vec3.ZERO);
			SoundFx.send(l, SoundFx.BREAK, at, rad);
			int ticks = ti(ov ? "sound_break_disrupt_ticks_overlord" : "sound_break_disrupt_ticks");
			for (LivingEntity e : Targeting.around(p, at, rad)) {
				cast.hit(e, v("sound_break"), true, ticks);
				SpellDamage.knock(e, p.position(), v("sound_break_knockback"), 0.25);
				if (ov) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 2, false, false, true));
			}
			double pr = v("sound_break_projectile_radius");
			for (Projectile pj : l.getEntitiesOfClass(Projectile.class, new AABB(at, at).inflate(pr))) {
				Entity own = pj.getOwner();
				if (own == p || (own != null && SpellDamage.ally(p, own)) || pj.getDeltaMovement().lengthSqr() < 1e-4) continue;
				Vec3 where = pj.position();
				if (pj instanceof AbstractArrow || pj instanceof ThrowableProjectile || pj instanceof AbstractHurtingProjectile) {
					double sp = Math.max(0.8, pj.getDeltaMovement().length() * 1.1);
					pj.deflect(ProjectileDeflection.REVERSE, p, p, true);
					pj.setOwner(p);
					if (!(pj instanceof AbstractHurtingProjectile)) pj.setDeltaMovement(pj.getDeltaMovement().normalize().scale(sp));
					pj.hurtMarked = true;
					Fx.ring(l, where, 0.35, VIOLET, 8, 0.14f, 0.05);
				} else {
					Fx.burst(l, where, VIOLET, 8, 0.15, 0.2f);
					pj.discard();
				}
				sound(l, where, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.9f);
			}
			sound(l, at, SoundEvents.BELL_RESONATE, 0.9f, 1.7f);
			sound(l, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4f, 0.8f);
			sound(l, at, SoundEvents.WARDEN_SONIC_BOOM, 0.4f, 1.8f);
		});
		return true;
	}

	// ---------------------------------------------------------------- 5 worldquake

	/** Worldquake: the ground hums, then waves of pressure roll out from where you stood. */
	static boolean quake(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Resonance.Cast cast = Resonance.cast(p, "sound_quake", power);
		boolean ov = cast.overlord();
		float r = v(ov ? "sound_quake_radius_overlord" : "sound_quake_radius");
		int waves = ti(ov ? "sound_quake_waves_overlord" : "sound_quake_waves"), gap = ti("sound_quake_wave_gap_ticks"), channel = ti("sound_quake_channel_ticks");
		Vec3 c = onGround(l, p.position());
		BlockState gs = groundBlock(l, p.position());
		SoundFxEntity sigil = SoundFxEntity.spawn(l, SoundFxEntity.SIGIL, c, channel + waves * gap + 20, r, -1);
		sound(l, c, SoundEvents.WARDEN_HEARTBEAT, 1f, 0.6f);
		// the ground trembles and the note climbs
		Scheduler.repeat(1, 1, channel, i -> {
			if (!p.isAlive() || p.isRemoved()) { sigil.fadeOut(); return false; }
			if (i % 2 == 0) for (int k = 0; k < 3; k++) {
				double a = l.random.nextDouble() * Math.PI * 2, rr = Math.sqrt(l.random.nextDouble()) * r;
				Vec3 at = c.add(Math.cos(a) * rr, 0.1, Math.sin(a) * rr);
				Fx.moving(l, new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, gs), at, new Vec3(0, 0.08 + l.random.nextDouble() * 0.06, 0));
			}
			if (i % 4 == 0) sound(l, c, SoundEvents.NOTE_BLOCK_BASS.value(), 1f, 0.5f + 0.9f * i / Math.max(1, channel));
			if (i % 10 == 5) sound(l, c, SoundEvents.WARDEN_HEARTBEAT, 1f, 0.6f + 0.02f * i);
			return true;
		});
		for (int k = 0; k < waves; k++) {
			int wave = k;
			Scheduler.after(channel + k * gap, () -> quakeWave(l, p, cast, c, gs, r, wave, wave == waves - 1));
		}
		return true;
	}

	private static void quakeWave(ServerLevel l, ServerPlayer p, Resonance.Cast cast, Vec3 c, BlockState gs, float r, int k, boolean last) {
		if (p.isRemoved()) return;
		int life = 14;
		SoundFxEntity.spawn(l, SoundFxEntity.GROUND, c, life, r, -1);
		SoundFx.send(l, SoundFx.QUAKE, c, r);
		sound(l, c, SoundEvents.NOTE_BLOCK_BASS.value(), 1.2f, Math.max(0.5f, 0.8f - k * 0.1f));
		sound(l, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f + k * 0.2f, 0.5f);
		if (last) {
			sound(l, c, SoundEvents.WARDEN_SONIC_BOOM, 1f, 0.6f);
			sound(l, c, SoundEvents.ANVIL_LAND, 0.9f, 0.5f);
		} else sound(l, c, SoundEvents.ANVIL_LAND, 0.35f, 0.5f);
		Set<Integer> hit = new HashSet<>();
		Scheduler.repeat(1, 1, life, t -> {
			double front = r * (t + 1) / (double) life;
			for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(c.x - r, c.y - 2, c.z - r, c.x + r, c.y + 4, c.z + r), x -> SpellDamage.canHit(p, x))) {
				if (hit.contains(e.getId()) || Math.hypot(e.getX() - c.x, e.getZ() - c.z) > front) continue;
				hit.add(e.getId());
				cast.hit(e, v(last ? "sound_quake_final" : "sound_quake_wave"));
				if (last) SpellDamage.knock(e, c, 0.8, v("sound_quake_knockup"));
				else SpellDamage.knock(e, c, 0.25, 0.05);
			}
			if (t % 2 == 0) {
				int n = Math.max(8, (int) (front * 3));
				for (int j = 0; j < n; j++) {
					double a = j * Math.PI * 2 / n;
					if (j % 2 == 0) Fx.debris(l, c.add(Math.cos(a) * front, 0.2, Math.sin(a) * front), gs, 1, 0.15);
				}
			}
			return true;
		});
	}

	// ---------------------------------------------------------------- 6 overlord

	/** Resonance Overlord (mastery): for sound_overlord_ticks every sound ability is stronger and wider, the boom pierces. */
	static boolean overlord(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		if (Resonance.overlord(p)) return false;
		int life = ti("sound_overlord_ticks");
		SoundFxEntity e = SoundFxEntity.spawn(l, SoundFxEntity.OVERLORD, p.position(), life, 1f, p.getId());
		Resonance.OVERLORDS.put(p.getUUID(), e);
		SoundFx.send(l, SoundFx.OVERLORD, p.position(), 3f);
		sound(l, p.position(), SoundEvents.SCULK_SHRIEKER_SHRIEK, 1.5f, 0.6f);
		sound(l, p.position(), SoundEvents.BEACON_ACTIVATE, 1.5f, 0.5f);
		sound(l, p.position(), SoundEvents.BELL_RESONATE, 1.5f, 0.6f);
		UUID id = p.getUUID();
		Scheduler.repeat(20, 20, life / 20 + 1, i -> {
			boolean alive = p.isAlive() && !p.isRemoved() && e.isAlive() && Resonance.OVERLORDS.get(id) == e;
			if (!alive || (i + 1) * 20 >= life) {
				Resonance.OVERLORDS.remove(id, e);
				e.collapse(16);
				if (p.isAlive() && !p.isRemoved()) {
					MagicServer.tell(p, "msg.maxi.sound.overlord_end");
					sound(l, p.position(), SoundEvents.BEACON_DEACTIVATE, 1f, 0.8f);
				}
				return false;
			}
			SoundFxEntity.spawn(l, SoundFxEntity.GROUND, onGround(l, p.position()), 8, 2.5f, -1);
			sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 1f + 0.15f * (i % 3));
			return true;
		});
		return true;
	}
}
