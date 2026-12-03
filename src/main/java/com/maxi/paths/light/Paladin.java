package com.maxi.paths.light;

import com.maxi.Config;
import com.maxi.magic.*;
import com.maxi.net.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Light: the holy paladin with a hammer of light. Heavy, solemn, every blow lands with weight.
 * Hammer combo on left click, five spells (leap, consecrate, throw, judgement, bastion) and the
 * mastery Avatar of Light. Visuals: HolyEntity (Blockbench models) + LightFx events.
 */
public final class Paladin {
	private Paladin() {}

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	public static void register() {
		Skills.skill("light_leap", 20, 140, Pose.LEAP, 10, Paladin::leap);
		Skills.skill("light_consecrate", 30, 300, Pose.SLAM, 16, Paladin::consecrate);
		Skills.skill("light_throw", 15, 100, Pose.THRUST, 12, Paladin::throwHammer);
		Skills.skill("light_judgement", 35, 240, Pose.RAISE, 18, Paladin::judgement);
		Skills.skill("light_bastion", 40, 600, Pose.SLAM, 16, Paladin::bastion);
		Skills.skill("light_avatar", 80, 2400, Pose.RAISE, 30, Paladin::avatar);
		Skills.skill("light_angelfall", 40, 400, Pose.LEAP, 14, Paladin::angelfall);
		Skills.skill("light_aegis", 25, 300, Pose.PUSH, 12, Paladin::aegis);
	}

	static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
		l.playSound(null, BlockPos.containing(at), s, SoundSource.PLAYERS, vol, pitch);
	}

	static boolean undead(LivingEntity e) { return e.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD); }

	/** Holy damage: undead also catch fire (and take more with the passive). */
	static void smite(LivingEntity t, Entity direct, ServerPlayer p, float amount, boolean canEcho) {
		if (undead(t)) {
			t.igniteForSeconds(3);
			if (MagicState.get(p).unlocked.contains("light_p_holy")) amount *= v("light_holy_multiplier");
		}
		SpellDamage.hurt(t, direct, p, PathType.LIGHT, amount);
	}

	/** A ring of force from a point: damage falling off with distance, everything thrown out and up. */
	static void shockwave(ServerLevel l, ServerPlayer p, Vec3 at, float r, float dmg, boolean canEcho) {
		for (LivingEntity e : Targeting.around(p, at, r)) {
			double k = 1 - 0.4 * e.position().distanceTo(at) / Math.max(r, 0.1);
			smite(e, p, p, dmg * (float) k, canEcho);
			SpellDamage.knock(e, at, 0.7 + r * 0.08, 0.45);
		}
		LightFx.impact(l, at, r);
		Net.shake(l, at, 16 + r * 2, 0.2f + r * 0.05f, 8);
	}

	static Vec3 groundUnder(ServerLevel l, Vec3 at) {
		BlockPos g = Targeting.ground(l, at.x, at.y + 1, at.z);
		return g == null ? at : new Vec3(at.x, g.getY() + 1.02, at.z);
	}

	// ---------------------------------------------------------------- hammer

	private static final Map<UUID, Long> SWING_READY = new HashMap<>();
	private static final Map<UUID, Integer> COMBO = new HashMap<>();
	private static final Map<UUID, Long> COMBO_AT = new HashMap<>();

	/** Blow lengths and the tick the cut lands, matching the clips blade_0..2 (animations/player_rig.animation.json). */
	// the cuts themselves take their time (smooth); the next one may start long before the last has settled (cooldowns)
	static final int[] BLOW_TICKS = {12, 12, 15}, BLOW_LANDS = {4, 4, 5};

	/**
	 * One blow of the light blade's fast three-hit combo: a diagonal cut, a backhand, an overhead cut straight down.
	 * Every cut hits everything in its arc, a little softer than one heavy blow (light_m1 x 0.55 / 0.55 / 0.7).
	 */
	public static void swing(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.LIGHT) || !p.getMainHandItem().isEmpty() || p.isSpectator()) return;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		if (SWING_READY.getOrDefault(p.getUUID(), 0L) > now) return;
		int step = now - COMBO_AT.getOrDefault(p.getUUID(), 0L) > 24 ? 0 : COMBO.getOrDefault(p.getUUID(), 0);
		COMBO.put(p.getUUID(), (step + 1) % 3);
		COMBO_AT.put(p.getUUID(), now);
		SWING_READY.put(p.getUUID(), now + ti(step == 2 ? "light_blade_spin_cooldown_ticks" : "light_blade_cooldown_ticks"));
		Net.pose(p, (step == 1 ? Pose.SWEEP : Pose.SLAM).ordinal(), BLOW_TICKS[step], "light_m1_" + step);
		sound(l, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.5f + step * 0.15f);

		float dmg = v("light_m1") * d.power(PathType.LIGHT) * (step == 2 ? 0.7f : 0.55f);
		Scheduler.after(BLOW_LANDS[step], () -> {
			if (!p.isAlive()) return;
			Vec3 fwd = Targeting.flat(p.getLookAngle());
			float reach = step == 2 ? 3.9f : 3.6f;
			boolean any = false;
			for (LivingEntity v : Targeting.around(p, p.position().add(0, 1, 0), reach)) {
				Vec3 to = Targeting.flat(v.position().subtract(p.position()));
				// the side cuts sweep a wide arc in front, the overhead cut a narrower one
				if (to.lengthSqr() > 0.01 && to.normalize().dot(fwd) < (step == 2 ? 0.3 : -0.2)) continue;
				smite(v, p, p, dmg, true);
				// a clean cut: a nudge, a few sparks, no blast
				SpellDamage.knock(v, p.position(), 0.12, 0.05);
				LightFx.impact(l, v.position().add(0, v.getBbHeight() * 0.5, 0), 0.15f);
				any = true;
			}
			if (AVATARS.containsKey(p.getUUID())) beam(p, dmg * 1.3f);
			if (step == 2 && any && d.unlocked.contains("light_p_combo_heal")) { p.heal(v("light_combo_heal")); LightFx.heal(l, p.position().add(0, 1, 0), 0.8f); }
			if (any) sound(l, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.8f);
			sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5f, 1.4f + step * 0.2f);
		});
	}

	// ---------------------------------------------------------------- spells

	/**
	 * Flash step: you cross light_step_distance blocks in the blink of an eye (stopping short of walls) and every foe
	 * along the line is cut; a trail of light hangs where you were, a small sigil where you stop.
	 */
	static boolean leap(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 from = p.position(), look = Targeting.flat(p.getLookAngle());
		if (look.lengthSqr() < 1e-4) return false;
		double dist = v("light_step_distance"), w = v("light_step_width");
		Vec3 to = from;
		for (double s = 0.5; s <= dist; s += 0.5) {
			Vec3 t = from.add(look.scale(s));
			if (!l.noCollision(p, p.getBoundingBox().move(t.subtract(from)))) break;
			to = t;
		}
		Vec3 path = to.subtract(from);
		double len = path.length();
		for (LivingEntity v : Targeting.around(p, from.add(path.scale(0.5)).add(0, 1, 0), len / 2 + w + 1)) {
			// distance of the foe from the line you crossed
			Vec3 rel = v.position().subtract(from);
			double along = len < 1e-3 ? 0 : Math.max(0, Math.min(len, rel.dot(path) / len));
			Vec3 near = len < 1e-3 ? from : from.add(path.scale(along / len));
			if (Targeting.flat(v.position().subtract(near)).length() > w) continue;
			smite(v, p, p, v("light_leap") * power, true);
			v.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0));
			LightFx.impact(l, v.position().add(0, v.getBbHeight() * 0.5, 0), 0.15f);
		}
		for (double s = 0; s <= len; s += 1.5) LightFx.impact(l, from.add(look.scale(s)).add(0, 1, 0), 0.12f);
		sound(l, from, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2f, 1.6f);
		p.teleportTo(to.x, to.y, to.z);
		p.fallDistance = 0;
		sound(l, to, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 1.7f);
		sound(l, to, SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 1.8f);
		// awakened, you step again almost at once (set after MagicServer has put the normal cooldown)
		if (AVATARS.containsKey(p.getUUID())) Scheduler.after(1, () -> d.cooldowns.put("light_leap", l.getGameTime() + 15));
		return true;
	}

	static void land(ServerPlayer p, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 at = groundUnder(l, p.position());
		float r = v("light_leap_radius");
		shockwave(l, p, at, r, v("light_leap") * power, true);
		HolyEntity.spawn(l, HolyEntity.CRACKS, p, at, r, 80);
		Net.pose(p, Pose.SLAM.ordinal(), 10, "light_leap_land");
		Net.shake(l, at, 24, 0.5f, 12);
		sound(l, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2f, 0.7f);
		sound(l, at, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.8f);
	}

	/** Consecrate: the hammer strikes the ground and a circle of runes heals allies and burns foes. */
	static boolean consecrate(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 at = groundUnder(l, p.position().add(Targeting.flat(p.getLookAngle()).scale(1.2)));
		HolyEntity e = HolyEntity.spawn(l, HolyEntity.CONSECRATE, p, at, v("light_consecrate_radius"), ti("light_consecrate_ticks"));
		e.power = power;
		// the blade drawn in a full circle round you: everything near is cut (no blast, no knock-back) before the runes settle
		for (LivingEntity v : Targeting.around(p, p.position().add(0, 1, 0), 4.5)) {
			smite(v, p, p, v("light_consecrate_slam") * power, true);
			LightFx.impact(l, v.position().add(0, v.getBbHeight() * 0.5, 0), 0.15f);
		}
		sound(l, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 1.6f);
		sound(l, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 1.4f);
		sound(l, at, SoundEvents.BELL_RESONATE, 1.5f, 1.2f);
		return true;
	}

	/** Hammer throw: the hammer spins out to where you look and comes back, hitting on both ways. */
	static boolean throwHammer(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		double range = v("light_throw_range");
		BlockHitResult hit = l.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(range)) : hit.getLocation().subtract(look.scale(0.6));
		HolyEntity e = HolyEntity.spawn(l, HolyEntity.HAMMER, p, eye.add(look.scale(0.8)).subtract(0, 0.3, 0), 1f, 100);
		e.target = end;
		e.power = power;
		sound(l, p.position(), SoundEvents.TRIDENT_THROW.value(), 1.2f, 0.6f);
		return true;
	}

	/** Judgement: a warning circle where you look, then a pillar of light from the sky. */
	static boolean judgement(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 at = groundUnder(l, Targeting.lookPoint(p, v("light_judgement_range")));
		judgementAt(l, p, at, v("light_judgement_radius"), power, 20, false);
		sound(l, p.position(), SoundEvents.BEACON_POWER_SELECT, 1.5f, 0.8f);
		return true;
	}

	/** A judgement that strikes warn ticks after it appears (the pillar itself shows for 20 more). */
	static void judgementAt(ServerLevel l, ServerPlayer p, Vec3 at, float r, float power, int warn, boolean echo) {
		HolyEntity e = HolyEntity.spawn(l, HolyEntity.JUDGEMENT, p, groundUnder(l, at), r, warn + 20);
		e.power = power;
		e.echo = echo;
	}

	/** Bastion: a dome of light shields your allies, keeps foes out and throws everything back when it ends. */
	static boolean bastion(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		float r = v("light_bastion_radius");
		int life = ti("light_bastion_ticks");
		HolyEntity e = HolyEntity.spawn(l, HolyEntity.BASTION, p, p.position(), r, life);
		e.follow = true;
		e.power = power;
		for (Player pl : l.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(r))) {
			pl.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, life, 1));
			pl.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, life, 0));
		}
		sound(l, p.position(), SoundEvents.BEACON_ACTIVATE, 2f, 0.7f);
		sound(l, p.position(), SoundEvents.BELL_RESONATE, 1.5f, 0.9f);
		return true;
	}

	private static final Map<UUID, HolyEntity> AVATARS = new HashMap<>();

	/** Avatar of Light: wings of light, a giant hammer, every hit calls a small judgement. */
	/**
	 * Awakening of light (mastery): for light_avatar_ticks your body becomes light (a glowing figure with a halo,
	 * orbiting light and rings round you). Light rains wherever you look, every blade cut also fires a beam of light
	 * straight ahead, and flash step is ready again almost at once.
	 */
	static boolean avatar(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int life = ti("light_avatar_ticks");
		HolyEntity e = HolyEntity.spawn(l, HolyEntity.AWAKEN, p, p.position(), 1f, life);
		e.follow = true;
		e.power = power;
		AVATARS.put(p.getUUID(), e);
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, life, 2, false, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.JUMP, life, 1, false, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, life, 0, false, false, true));
		LightFx.impact(l, p.position().add(0, 1, 0), 2f);
		sound(l, p.position(), SoundEvents.BEACON_ACTIVATE, 3f, 0.6f);
		sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 2f, 0.7f);
		sound(l, p.position(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.5f, 1.4f);
		// a rain of light where you look: three bolts every 0.6 s
		UUID id = p.getUUID();
		Scheduler.repeat(10, 12, Math.max(1, life / 12), i -> {
			if (!p.isAlive() || AVATARS.get(id) != e || !e.isAlive()) return false;
			Vec3 c = Targeting.lookPoint(p, 18);
			for (int k = 0; k < 3; k++) {
				double a = l.random.nextDouble() * Math.PI * 2, r = 1 + l.random.nextDouble() * 3.5;
				lightBolt(l, p, groundUnder(l, c.add(Math.cos(a) * r, 0, Math.sin(a) * r)), power * v("light_avatar_echo"), k * 3);
			}
			return true;
		});
		return true;
	}

	/** One drop of the rain of light: a thin streak falling from the sky over three ticks, a small hit where it lands. */
	static void lightBolt(ServerLevel l, ServerPlayer p, Vec3 at, float power, int delay) {
		for (int f = 0; f < 3; f++) {
			int frame = f;
			Scheduler.after(delay + f, () -> {
				for (double h = 12 - frame * 4; h > 8 - frame * 4; h -= 1) LightFx.impact(l, at.add(0, h, 0), 0.06f);
			});
		}
		Scheduler.after(delay + 3, () -> {
			if (!p.isAlive()) return;
			for (LivingEntity v : Targeting.around(p, at.add(0, 0.8, 0), 1.3)) smite(v, p, p, v("light_judgement") * power, false);
			LightFx.impact(l, at.add(0, 0.2, 0), 0.25f);
			sound(l, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.6f + l.random.nextFloat() * 0.4f);
		});
	}

	/** In the awakening every cut also fires a beam of light: everything on the line ahead, up to 24 blocks, is hit. */
	static void beam(ServerPlayer p, float dmg) {
		ServerLevel l = p.serverLevel();
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		BlockHitResult hit = l.clip(new ClipContext(eye, eye.add(look.scale(24)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(24)) : hit.getLocation();
		Vec3 path = end.subtract(eye);
		double len = path.length();
		// only what the beam can touch is searched for (the centre of a target must be within 1.1 of the line): the same targets as the
		// sphere round the beam's middle, without looking through a 27-block cube for a thin line
		for (LivingEntity v : Targeting.around(p, eye.add(path.scale(0.5)), len / 2 + 1.5, new net.minecraft.world.phys.AABB(eye, end).inflate(1.2))) {
			Vec3 mid = v.position().add(0, v.getBbHeight() * 0.5, 0), rel = mid.subtract(eye);
			double along = Math.max(0, Math.min(len, rel.dot(path) / len));
			if (mid.distanceTo(eye.add(path.scale(along / len))) > 1.1) continue;
			smite(v, p, p, dmg, false);
		}
		for (double s = 1; s <= len; s += 0.8) LightFx.impact(l, eye.add(look.scale(s)).subtract(0, 0.25, 0), 0.1f);
		LightFx.impact(l, end, 0.5f);
		sound(l, p.position(), SoundEvents.BEACON_POWER_SELECT, 0.6f, 2f);
	}

	/** Angelfall (secret): up into the sky on wings of light, then down as a comet where you looked. */
	static boolean angelfall(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 target = groundUnder(l, Targeting.lookPoint(p, v("light_angelfall_range")));
		HolyEntity wings = HolyEntity.spawn(l, HolyEntity.AVATAR, p, p.position(), 1f, 80);
		wings.follow = true;
		p.setDeltaMovement(0, 2.0, 0);
		p.hurtMarked = true;
		LightFx.impact(l, p.position(), 1.2f);
		sound(l, p.position(), SoundEvents.BEACON_ACTIVATE, 1.5f, 1.4f);
		sound(l, p.position(), SoundEvents.ELYTRA_FLYING, 0.6f, 1.6f);
		Scheduler.repeat(1, 1, 100, i -> {
			if (!p.isAlive()) return false;
			p.fallDistance = 0;
			if (i < 12) return true; // still rising
			if (i == 12) sound(l, p.position(), SoundEvents.PHANTOM_SWOOP, 1.5f, 0.6f);
			Vec3 to = target.subtract(p.position());
			if ((i > 14 && p.onGround()) || to.length() < 1.6 || i == 99) {
				angelImpact(p, power);
				wings.setLife(wings.tickCount + 2);
				return false;
			}
			p.setDeltaMovement(to.normalize().scale(Math.min(2.6, to.length())));
			p.hurtMarked = true;
			return true;
		});
		return true;
	}

	static void angelImpact(ServerPlayer p, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 at = groundUnder(l, p.position());
		float r = v("light_angelfall_radius");
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		shockwave(l, p, at, r, v("light_angelfall") * power, true);
		HolyEntity.spawn(l, HolyEntity.CRACKS, p, at, r, 120);
		judgementAt(l, p, at, r * 0.6f, power * 0.5f, 1, true);
		Net.pose(p, Pose.SLAM.ordinal(), 12, "light_leap_land");
		Net.shake(l, at, 40, 0.8f, 16);
		sound(l, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.5f, 0.6f);
		sound(l, at, SoundEvents.GENERIC_EXPLODE.value(), 1.5f, 0.7f);
		sound(l, at, SoundEvents.BELL_RESONATE, 1.5f, 0.8f);
	}

	/** Holy shield (secret): a tower shield of light before you turns every projectile from the front back on its shooter. */
	static boolean aegis(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		HolyEntity e = HolyEntity.spawn(l, HolyEntity.AEGIS, p, p.position(), 1f, ti("light_aegis_ticks"));
		e.follow = true;
		sound(l, p.position(), SoundEvents.BEACON_ACTIVATE, 1.2f, 1.2f);
		sound(l, p.position(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.2f, 0.8f);
		return true;
	}

	// ---------------------------------------------------------------- lasting effects

	static void tickEffect(ServerLevel l, HolyEntity e, Entity owner) {
		if (!(owner instanceof ServerPlayer p)) return;
		int t = e.tickCount;
		switch (e.kind()) {
			case HolyEntity.CONSECRATE -> {
				if (t % 10 != 0) return;
				float r = e.size();
				for (LivingEntity v : l.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(r, 2, r))) {
					if (Math.hypot(v.getX() - e.getX(), v.getZ() - e.getZ()) > r) continue;
					if (v == p || SpellDamage.ally(p, v)) {
						if (v.getHealth() < v.getMaxHealth()) { v.heal(v("light_consecrate_heal")); LightFx.heal(l, v.position().add(0, 1, 0), 0.5f); }
					} else if (SpellDamage.canHit(p, v)) {
						smite(v, e, p, v("light_consecrate_tick") * e.power * (undead(v) ? 2f : 1f), false);
					}
				}
				if (t % 40 == 0) sound(l, e.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.8f);
			}
			case HolyEntity.HAMMER -> {
				Vec3 pos = e.position();
				Vec3 goal = e.returning ? p.position().add(0, 1.1, 0) : e.target;
				Vec3 to = goal.subtract(pos);
				double speed = e.returning ? 1.5 : 1.2;
				if (!e.returning && to.length() < 1.0) { e.returning = true; e.hit.clear(); sound(l, pos, SoundEvents.ANVIL_LAND, 0.6f, 1.5f); return; }
				if (e.returning && to.length() < 1.3) { sound(l, p.position(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1f, 0.8f); e.discard(); return; }
				Vec3 next = pos.add(to.normalize().scale(Math.min(speed, to.length())));
				if (!e.returning && !l.getBlockState(BlockPos.containing(next)).getCollisionShape(l, BlockPos.containing(next)).isEmpty()) {
					e.returning = true;
					e.hit.clear();
					LightFx.impact(l, pos, 0.8f);
					return;
				}
				e.setPos(next);
				for (LivingEntity v : Targeting.around(p, next, 1.4)) {
					if (!e.hit.add(v.getId())) continue;
					smite(v, e, p, v("light_throw") * e.power, true);
					SpellDamage.knock(v, next, 0.6, 0.2);
					LightFx.impact(l, v.position().add(0, v.getBbHeight() * 0.5, 0), 0.6f);
					sound(l, next, SoundEvents.PLAYER_ATTACK_STRONG, 1f, 0.7f);
				}
				if (t % 5 == 0) sound(l, next, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 0.6f);
			}
			case HolyEntity.JUDGEMENT -> {
				int strike = e.life() - 20;
				if (t == strike) {
					float r = e.size();
					for (LivingEntity v : Targeting.around(p, e.position(), r)) {
						smite(v, e, p, v("light_judgement") * e.power, false);
						v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ti("light_judgement_stun_ticks"), 4));
						v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ti("light_judgement_stun_ticks"), 1));
					}
					LightFx.judge(l, e.position(), r);
					Net.shake(l, e.position(), 24 + r * 2, e.echo ? 0.2f : 0.5f, 10);
					sound(l, e.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, e.echo ? 0.6f : 1.5f, 1.3f);
					sound(l, e.position(), SoundEvents.BELL_BLOCK, e.echo ? 0.5f : 1.2f, 0.6f);
					if (!e.echo && MagicState.get(p).unlocked.contains("light_p_double"))
						Scheduler.after(10, () -> judgementAt(l, p, e.position(), r, e.power * v("light_double_multiplier"), 8, true));
				}
			}
			case HolyEntity.BASTION -> {
				float r = e.size();
				for (LivingEntity v : Targeting.around(p, e.position(), r)) {
					Vec3 out = Targeting.flat(v.position().subtract(e.position()));
					out = out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize();
					v.setDeltaMovement(out.scale(0.4).add(0, 0.1, 0));
					v.hurtMarked = true;
					if (t % 10 == 0) smite(v, e, p, v("light_bastion_tick") * e.power, false);
				}
				if (t == e.life() - 1) {
					shockwave(l, p, e.position(), r + 2, v("light_bastion_burst") * e.power, false);
					sound(l, e.position(), SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 1.2f);
				}
			}
			case HolyEntity.AEGIS -> {
				Vec3 look = Targeting.flat(p.getLookAngle()), c = p.position().add(0, 1.2, 0);
				for (var pr : l.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, p.getBoundingBox().inflate(4))) {
					if (pr.getOwner() == p) continue;
					Vec3 rel = pr.position().subtract(c);
					if (rel.dot(look) < 0 || pr.getDeltaMovement().dot(rel) >= 0) continue; // behind you, or already flying away
					Entity shooter = pr.getOwner();
					double speed = pr.getDeltaMovement().length();
					pr.deflect(net.minecraft.world.entity.projectile.ProjectileDeflection.REVERSE, p, p, true); // now yours
					// vanilla only turns it round at half speed: send it straight back at whoever loosed it
					if (shooter != null && shooter.isAlive() && shooter.level() == l && shooter.distanceToSqr(p) < 64 * 64) {
						Vec3 to = shooter.position().add(0, shooter.getBbHeight() * 0.6, 0).subtract(pr.position());
						pr.shoot(to.x, to.y + to.horizontalDistance() * 0.05, to.z, (float) Math.max(speed, 1.6), 0);
					}
					LightFx.impact(l, pr.position(), 0.4f);
					sound(l, pr.position(), SoundEvents.SHIELD_BLOCK, 1.2f, 1.2f);
					sound(l, pr.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.6f);
				}
			}
			case HolyEntity.AVATAR -> p.fallDistance = 0;
			case HolyEntity.AWAKEN -> {
				p.fallDistance = 0;
				if (t >= e.life() - 1) AVATARS.remove(p.getUUID());
			}
			default -> {}
		}
	}

	/** Every second: light refills (faster in bright places). */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.LIGHT)) return;
		float bright = p.serverLevel().getMaxLocalRawBrightness(p.blockPosition()) / 15f;
		float rate = d.unlocked.contains("light_p_regen") ? v("light_regen_upgraded") : v("light_regen");
		d.light = Math.min(d.maxLight(), d.light + rate * (0.4f + 0.6f * bright) * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
		HolyEntity a = AVATARS.get(p.getUUID());
		if (a != null && !a.isAlive()) AVATARS.remove(p.getUUID());
	}

	/** Server stop: per-player and per-entity state keyed by game time or entity id must not leak into the next world. */
	public static void clearState() { SWING_READY.clear(); COMBO.clear(); COMBO_AT.clear(); AVATARS.clear(); }
}
