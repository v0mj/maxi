package com.maxi.paths.light;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.net.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Light, in the style of a lazy admiral made of light: thin lasers from a fingertip that blow up
 * where they land, kicks at the speed of light, a hail of light bullets, a sword of light,
 * vanishing into light and reappearing far away.
 */
public final class LightSkills {
	static final int COL = PathType.LIGHT.color;

	private LightSkills() {}

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	public static void register() {
		Skills.skill("light_ray", 10, 14, Pose.THRUST, 8, LightSkills::ray);
		Skills.skill("light_flash", 15, 120, Pose.SELF, 10, LightSkills::flash);
		Skills.skill("light_dash", 14, 50, Pose.THRUST, 8, LightSkills::kick);
		Skills.skill("light_prism", 30, 200, Pose.PUSH, 30, LightSkills::hail);
		Skills.skill("light_mirror", 18, 80, Pose.SELF, 8, LightSkills::mirror);
		Skills.skill("light_lance", 25, 100, Pose.SWEEP, 14, LightSkills::sword);
		Skills.skill("light_dawn", 30, 400, Pose.RAISE, 16, LightSkills::dawn);
		Skills.channel("light_beam", 6, 80, Pose.THRUST, 100, LightSkills::beamHold);
		Skills.skill("light_sun", 80, 2400, Pose.RAISE, 30, LightSkills::sun);
		Skills.skill("light_halo", 30, 600, Pose.SELF, 12, LightSkills::halo);
		Skills.skill("light_veil", 30, 600, Pose.SELF, 12, LightSkills::veil);
		Skills.skill("light_flight", 25, 300, Pose.RAISE, 10, LightSkills::flight);
	}

	/** Light refills by itself, quickly in bright places, slowly in the dark. */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.LIGHT)) return;
		float rate = d.unlocked.contains("light_p_regen") ? v("light_regen_upgraded") : v("light_regen");
		float bright = Math.max(0.25f, p.serverLevel().getMaxLocalRawBrightness(p.blockPosition()) / 15f);
		d.light = Math.min(d.maxLight(), d.light + rate * bright * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
	}

	static boolean undead(Entity e) { return e.getType().is(EntityTypeTags.UNDEAD); }

	/** Light damage: undead burn and, with the passive, take more. */
	static void burn(LivingEntity t, Entity direct, ServerPlayer p, float amount) {
		if (undead(t)) {
			t.igniteForSeconds(3);
			if (MagicState.get(p).unlocked.contains("light_p_holy")) amount *= v("light_holy_multiplier");
		}
		SpellDamage.hurt(t, direct, p, PathType.LIGHT, amount);
	}

	/** The fingertip of the casting hand. */
	static Vec3 finger(ServerPlayer p) {
		float yaw = p.yBodyRot * ((float) Math.PI / 180f);
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		return p.getEyePosition().add(p.getLookAngle().scale(0.6)).add(right.scale(0.3)).subtract(0, 0.3, 0);
	}

	/** Everything a straight segment passes through. */
	static List<LivingEntity> along(Entity owner, Vec3 a, Vec3 b, double r) {
		Vec3 d = b.subtract(a);
		double len = d.length();
		if (len < 1e-3) return List.of();
		Vec3 dir = d.scale(1 / len);
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : owner.level().getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(r + 1), x -> SpellDamage.canHit(owner, x))) {
			Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(a);
			double t = c.dot(dir);
			if (t < 0 || t > len) continue;
			if (c.subtract(dir.scale(t)).length() < r + e.getBbWidth() * 0.5 + (e.getBbHeight() > 1 ? 0.4 : 0)) out.add(e);
		}
		return out;
	}

	/** A ray from a point along dir, stopping at the first block (or bouncing, with the passive). */
	static List<Vec3> trace(ServerLevel l, Entity owner, Vec3 from, Vec3 dir, double range, int bounces) {
		List<Vec3> pts = new ArrayList<>();
		pts.add(from);
		Vec3 at = from;
		for (int i = 0; i <= bounces && range > 0.5; i++) {
			Vec3 end = at.add(dir.scale(range));
			BlockHitResult hit = l.clip(new ClipContext(at, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
			if (hit.getType() == HitResult.Type.MISS) { pts.add(end); break; }
			Vec3 h = hit.getLocation();
			pts.add(h);
			range -= h.distanceTo(at);
			Direction f = hit.getDirection();
			Vec3 n = new Vec3(f.getStepX(), f.getStepY(), f.getStepZ());
			dir = dir.subtract(n.scale(2 * dir.dot(n)));
			at = h.add(dir.scale(0.05));
		}
		return pts;
	}

	/** Where light lands it explodes: a flash, a burst of sparks, a push, damage all round. */
	static void blast(ServerLevel l, ServerPlayer p, Entity direct, Vec3 at, float radius, float dmg, Set<LivingEntity> skip) {
		LightEntity.spawn(l, LightEntity.BLAST, p, at, radius, 12, null);
		for (LivingEntity e : Targeting.around(p, at, radius)) {
			if (skip != null && skip.contains(e)) continue;
			burn(e, direct, p, dmg * (float) (1 - 0.5 * e.position().distanceTo(at) / Math.max(radius, 0.1)));
			SpellDamage.knock(e, at, 0.5 + radius * 0.15, 0.25);
		}
		Fx.send(l, ParticleTypes.END_ROD, at, (int) (8 + radius * 8), radius * 0.35, 0.18);
		// the ground takes it: chunks fly up, dust rolls out, the spot is burnt with glowing cracks
		BlockPos below = BlockPos.containing(at.x, at.y - 0.2, at.z);
		for (int i = 0; i < 3 && l.getBlockState(below).isAir(); i++) below = below.below();
		var ground = l.getBlockState(below);
		if (!ground.isAir() && at.y - (below.getY() + 1) < 2) {
			Vec3 on = new Vec3(at.x, below.getY() + 1.02, at.z);
			Fx.debris(l, on, ground, (int) (10 + radius * 10), radius * 0.4);
			if (radius >= 1.4f) Fx.dustRing(l, on.add(0, 0.1, 0), radius * 0.6, 16, 0.12 + radius * 0.03);
			LightEntity.spawn(l, LightEntity.SCORCH, p, on, radius, 70, null);
		}
		if (radius >= 1.8f) Net.shake(l, at, 10 + radius * 4, 0.12f + radius * 0.05f, 6);
		l.playSound(null, BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.35f + radius * 0.15f, 1.6f);
	}

	/** A lens of light laid on the ground under at (facing like the owner), lasting life ticks. */
	static void domain(ServerLevel l, ServerPlayer p, Vec3 at, float radius, int life) {
		BlockPos g = Targeting.ground(l, at.x, at.y + 1, at.z);
		Vec3 on = g == null ? at : new Vec3(at.x, g.getY() + 1.03, at.z);
		LightEntity.spawn(l, LightEntity.DOMAIN, p, on, radius, life, null);
	}

	static void laser(ServerLevel l, ServerPlayer p, Vec3 from, Vec3 dir, double range, int bounces, float dmg) {
		List<Vec3> pts = trace(l, p, from, dir, range, bounces);
		Set<LivingEntity> hit = new HashSet<>();
		for (int i = 0; i + 1 < pts.size(); i++) hit.addAll(along(p, pts.get(i), pts.get(i + 1), 0.3));
		LightEntity.spawn(l, LightEntity.BEAM, p, pts.get(0), 1, 10, pts);
		for (LivingEntity e : hit) burn(e, p, p, dmg);
		blast(l, p, p, pts.get(pts.size() - 1), 1.8f, dmg * 0.6f, hit);
	}

	/** Light finger: a thin laser from the fingertip that blows up where it lands. */
	static boolean ray(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int bounces = d.unlocked.contains("light_p_bounce") ? 2 : 0;
		laser(l, p, finger(p), p.getLookAngle(), Config.dmg("light_ray_range"), bounces, v("light_ray") * power);
		l.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7f, 2f);
		l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 1.8f);
		return true;
	}

	static boolean flash(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		float r = v("light_flash_radius");
		LightEntity.spawn(l, LightEntity.FLASH, p, p.position().add(0, 1, 0), r, 16, null);
		domain(l, p, p.position(), r * 0.8f, 30);
		int blind = ti("light_flash_blind_ticks");
		for (LivingEntity e : Targeting.around(p, p.position(), r)) {
			e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blind, 0));
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, blind, 2));
			if (e instanceof Mob m && m.getTarget() == p) m.setTarget(null);
			burn(e, p, p, v("light_flash") * power);
		}
		l.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 2f, 2f);
		l.playSound(null, p.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1f, 1.6f);
		return true;
	}

	/** Light-speed kick: you are beside the target before it can blink, and kick it away in a blast. */
	static boolean kick(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		double range = Config.dmg("light_dash_distance") * 2;
		LivingEntity t = Targeting.lookEntity(p, range);
		Vec3 start = p.position().add(0, 1, 0);
		Vec3 feet;
		if (t != null) {
			Vec3 dir = Targeting.flat(t.position().subtract(p.position()));
			feet = t.position().subtract(dir.scale(t.getBbWidth() * 0.5 + 0.9));
		} else {
			Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
			BlockHitResult hit = l.clip(new ClipContext(eye, eye.add(look.scale(range * 0.6)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			Vec3 end = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(range * 0.6)) : hit.getLocation().subtract(look.scale(0.7));
			feet = end.subtract(0, p.getEyeHeight(), 0);
		}
		Vec3 end = feet.add(0, 1, 0);
		LightEntity.spawn(l, LightEntity.DASH, p, start, 1, 16, List.of(start, end));
		for (LivingEntity e : along(p, start, end, 0.8)) if (e != t) burn(e, p, p, v("light_dash") * power * 0.5f);
		p.teleportTo(feet.x, feet.y, feet.z);
		p.fallDistance = 0;
		if (t != null) {
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, t.getEyePosition());
			burn(t, p, p, v("light_dash") * power);
			Vec3 push = Targeting.flat(t.position().subtract(p.position())).scale(2.4).add(0, 0.55, 0);
			t.setDeltaMovement(push);
			t.hurtMarked = true;
			blast(l, p, p, t.position().add(0, t.getBbHeight() * 0.5, 0), 2.2f, v("light_dash") * power * 0.4f, Set.of(t));
			Net.shake(l, t.position(), 14, 0.35f, 6);
		}
		l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5f, 2f);
		l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.5f, 0.8f);
		return true;
	}

	/** Light hail: a stream of light bullets from all round you rains onto the spot you look at. */
	static boolean hail(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		float dmg = v("light_prism_ray") * power;
		domain(l, p, Targeting.lookPoint(p, 40), 5f, 60);
		Scheduler.repeat(0, 1, 26, i -> {
			if (!p.isAlive()) return false;
			Vec3 target = Targeting.lookPoint(p, 40);
			Vec3 look = p.getLookAngle(), side = Targeting.flat(new Vec3(-look.z, 0, look.x));
			for (int k = 0; k < 2; k++) {
				// bullets leave from a fan of points round your shoulders
				double fan = (l.random.nextDouble() - 0.5) * 2.4, up = 0.6 + l.random.nextDouble() * 1.6;
				Vec3 from = p.position().add(side.scale(fan)).add(0, up, 0).add(look.scale(0.4));
				Vec3 to = target.add((l.random.nextDouble() - 0.5) * 5, (l.random.nextDouble() - 0.5) * 1.5, (l.random.nextDouble() - 0.5) * 5);
				BlockHitResult hit = l.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
				Vec3 land = hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
				int travel = Math.max(2, (int) Math.ceil(from.distanceTo(land) / 3.5));
				LightEntity.spawn(l, LightEntity.BOLT, p, from, travel, travel + 2, List.of(from, land));
				Scheduler.after(travel, () -> {
					for (LivingEntity e : along(p, from, land, 0.3)) burn(e, p, p, dmg * 0.5f);
					blast(l, p, p, land, 1.4f, dmg, null);
				});
			}
			if (i % 3 == 0) l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.5f + l.random.nextFloat() * 0.5f);
			return true;
		});
		return true;
	}

	/** Mirror step: you turn into light and reappear far away where you looked. */
	static boolean mirror(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		double range = Config.dmg("light_lance_range") * 1.3;
		BlockHitResult hit = l.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(range)) : hit.getLocation().subtract(look.scale(0.8));
		Vec3 feet = end.subtract(0, p.getEyeHeight(), 0);
		Vec3 a = p.position().add(0, 1, 0), b = feet.add(0, 1, 0);
		LightEntity.spawn(l, LightEntity.MIRROR, p, p.position(), 1.4f, 16, null);
		LightEntity.spawn(l, LightEntity.BEAM, p, a, 1, 10, List.of(a, b));
		p.teleportTo(feet.x, feet.y, feet.z);
		p.fallDistance = 0;
		LightEntity.spawn(l, LightEntity.MIRROR, p, feet, 1.4f, 16, null);
		Fx.send(l, ParticleTypes.END_ROD, b, 20, 0.5, 0.08);
		l.playSound(null, BlockPos.containing(a), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.5f, 1.4f);
		l.playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.5f, 1.8f);
		return true;
	}

	/**
	 * Puts the light sword in your main hand. Whatever you held moves into the inventory; any other
	 * light sword you carry is taken away, so there is only ever one. False when there is no room.
	 */
	public static boolean giveSword(ServerPlayer p) {
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(com.maxi.registry.ModItems.LIGHT_SWORD)) inv.setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
		net.minecraft.world.item.ItemStack held = p.getMainHandItem();
		if (!held.isEmpty()) {
			net.minecraft.world.item.ItemStack copy = held.copy();
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
			if (!inv.add(copy)) { p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, copy); return false; }
		}
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.maxi.registry.ModItems.LIGHT_SWORD));
		LightEntity.spawn(p.serverLevel(), LightEntity.FLASH, p, p.getEyePosition().add(p.getLookAngle().scale(0.8)).subtract(0, 0.4, 0), 0.8f, 10, null);
		p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 2f);
		return true;
	}

	/** Sword of light: without it in hand, it forms there; with it, a wide sweep round in front of you. */
	static boolean sword(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		if (!p.getMainHandItem().is(com.maxi.registry.ModItems.LIGHT_SWORD)) {
			if (!giveSword(p)) { MagicServer.tell(p, "msg.maxi.light.no_room"); return false; }
			return true;
		}
		LightEntity e = LightEntity.spawn(l, LightEntity.SWORD, p, p.position(), v("light_lance_radius") + 1, 16, null);
		domain(l, p, p.position().add(Targeting.flat(p.getLookAngle()).scale(2)), 4.5f, 30);
		e.follow = true;
		e.power = power;
		l.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2f, 2f);
		Scheduler.after(5, () -> l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.5f, 0.7f));
		return true;
	}

	static boolean dawn(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		float r = v("light_dawn_radius");
		LightEntity e = LightEntity.spawn(l, LightEntity.DAWN, p, p.position(), r, 70, null);
		domain(l, p, p.position(), r * 0.7f, 70);
		e.follow = true;
		for (Player pl : l.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(r))) {
			pl.heal(v("light_dawn_heal"));
			pl.addEffect(new MobEffectInstance(MobEffects.REGENERATION, ti("light_dawn_regen_ticks"), 1));
			pl.removeEffect(MobEffects.POISON);
			pl.removeEffect(MobEffects.WITHER);
		}
		Fx.send(l, ParticleTypes.END_ROD, p.position().add(0, 1, 0), 30, r * 0.3, 0.05);
		l.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 2f, 1.2f);
		l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 2f, 0.8f);
		return true;
	}

	private static final Map<UUID, LightEntity> BEAMS = new HashMap<>();

	/** Held laser: burns along its length and keeps blowing up where it hits. */
	static boolean beamHold(ServerPlayer p, MagicData d, float power, int t) {
		ServerLevel l = p.serverLevel();
		if (t > 0 && !MagicServer.upkeep(p, d, PathType.LIGHT, v("light_beam_upkeep"))) { BEAMS.remove(p.getUUID()); return false; }
		LightEntity e = BEAMS.get(p.getUUID());
		if (e == null || !e.isAlive()) {
			e = LightEntity.spawn(l, LightEntity.CHANNEL, p, p.position(), 1, 6, null);
			e.follow = true;
			BEAMS.put(p.getUUID(), e);
			l.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2f, 1.8f);
		}
		e.setLife(e.tickCount + 5);
		if (t % 4 == 0) {
			Vec3 a = finger(p);
			List<Vec3> pts = trace(l, p, a, p.getLookAngle(), Config.dmg("light_beam_range"), 0);
			Vec3 end = pts.get(pts.size() - 1);
			Set<LivingEntity> hit = new HashSet<>(along(p, a, end, 0.4));
			for (LivingEntity v : hit) burn(v, p, p, v("light_beam_tick") * power);
			if (t % 8 == 0) blast(l, p, p, end, 1.5f, v("light_beam_tick") * power, hit);
		}
		if (t % 10 == 0) l.playSound(null, p.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 1.5f, 1.9f);
		return true;
	}

	static boolean sun(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		LightEntity e = LightEntity.spawn(l, LightEntity.SUN, p, p.position(), 1.4f, ti("light_sun_ticks"), null);
		domain(l, p, p.position(), 11f, ti("light_sun_ticks"));
		e.follow = true;
		e.power = power;
		Net.shake(l, p.position(), 24, 0.25f, 20);
		l.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 3f, 0.5f);
		l.playSound(null, p.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 2f, 1.2f);
		return true;
	}

	static boolean halo(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		LightEntity e = LightEntity.spawn(l, LightEntity.HALO, p, p.position(), 1.8f, ti("light_halo_ticks"), null);
		e.follow = true;
		e.power = power;
		l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 2f, 1.5f);
		return true;
	}

	static boolean veil(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int dur = ti("light_veil_ticks");
		p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, dur, 0, false, false, true));
		for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> m.getTarget() == p)) m.setTarget(null);
		LightEntity.spawn(l, LightEntity.FLASH, p, p.position().add(0, 1, 0), 1.6f, 14, null);
		l.playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.5f, 0.7f);
		return true;
	}

	private static final Map<UUID, Long> SLASH_READY = new HashMap<>();
	private static final Map<UUID, Integer> SLASH_SIDE = new HashMap<>();

	/** A swing of the light sword: a quick cut of light, alternating sides. */
	public static void slash(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.LIGHT) || !p.getMainHandItem().is(com.maxi.registry.ModItems.LIGHT_SWORD) || p.isSpectator()) return;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		if (SLASH_READY.getOrDefault(p.getUUID(), 0L) > now) return;
		SLASH_READY.put(p.getUUID(), now + 8);
		int side = -SLASH_SIDE.getOrDefault(p.getUUID(), -1);
		SLASH_SIDE.put(p.getUUID(), side);
		float reach = 3.4f;
		LightEntity e = LightEntity.spawn(l, LightEntity.SLASH, p, p.position(), reach * side, 8, null);
		e.follow = true;
		Vec3 fwd = p.getLookAngle();
		for (LivingEntity v : Targeting.around(p, p.getEyePosition(), reach + 0.5)) {
			Vec3 to = v.position().add(0, v.getBbHeight() * 0.5, 0).subtract(p.getEyePosition()).normalize();
			if (to.dot(fwd) < 0.4) continue;
			burn(v, e, p, v("light_m1") * d.power(PathType.LIGHT));
			SpellDamage.knock(v, p.position(), 0.5, 0.15);
			Fx.send(l, ParticleTypes.END_ROD, v.position().add(0, v.getBbHeight() * 0.5, 0), 6, 0.25, 0.08);
		}
		l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9f, 1.5f + l.random.nextFloat() * 0.2f);
		l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.9f);
	}

	private static final Map<UUID, LightEntity> FORMS = new HashMap<>();

	/** Light flight: you become pure light and fly; cast again to land early. */
	static boolean flight(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		LightEntity old = FORMS.get(p.getUUID());
		if (old != null && old.isAlive()) { old.setLife(old.tickCount + 1); return true; }
		int dur = ti("light_flight_ticks");
		LightEntity e = LightEntity.spawn(l, LightEntity.FORM, p, p.position(), 1, dur, null);
		e.follow = true;
		e.power = power;
		FORMS.put(p.getUUID(), e);
		var ab = p.getAbilities();
		ab.mayfly = true;
		ab.flying = true;
		ab.setFlyingSpeed(v("light_flight_speed"));
		p.onUpdateAbilities();
		p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, dur, 0, false, false, false));
		p.setDeltaMovement(p.getDeltaMovement().add(0, 0.6, 0));
		p.hurtMarked = true;
		LightEntity.spawn(l, LightEntity.FLASH, p, p.position().add(0, 1, 0), 2.5f, 12, null);
		l.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.5f, 1.6f);
		l.playSound(null, p.blockPosition(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.4f, 2f);
		return true;
	}

	static void endFlight(ServerPlayer p) {
		FORMS.remove(p.getUUID());
		var ab = p.getAbilities();
		if (!p.isCreative() && !p.isSpectator()) { ab.mayfly = false; ab.flying = false; }
		ab.setFlyingSpeed(0.05f);
		p.onUpdateAbilities();
		p.removeEffect(MobEffects.INVISIBILITY);
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false, true));
		p.fallDistance = 0;
		LightEntity.spawn(p.serverLevel(), LightEntity.FLASH, p, p.position().add(0, 1, 0), 2.0f, 12, null);
		p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.2f, 1.8f);
	}

	/** Server behaviour of the lasting effects, once per tick. */
	static void tickEffect(ServerLevel l, LightEntity e, Entity owner) {
		if (!(owner instanceof ServerPlayer p)) return;
		int t = e.tickCount;
		switch (e.kind()) {
			case LightEntity.SWORD -> {
				// the blade sweeps from your right to your left between ticks 3 and 9
				if (t < 3 || t > 9) return;
				float reach = e.size();
				Vec3 c = p.position().add(0, 1, 0), fwd = Targeting.flat(p.getLookAngle());
				for (LivingEntity v : Targeting.around(p, c, reach)) {
					if (e.swept.contains(v.getId())) continue;
					Vec3 to = Targeting.flat(v.position().subtract(p.position()));
					if (to.dot(fwd) < -0.1) continue;
					e.swept.add(v.getId());
					burn(v, e, p, v("light_lance") * e.power);
					SpellDamage.knock(v, p.position(), 1.4, 0.35);
					Fx.send(l, ParticleTypes.END_ROD, v.position().add(0, v.getBbHeight() * 0.5, 0), 10, 0.3, 0.1);
				}
			}
			case LightEntity.SUN -> {
				Vec3 sun = p.position().add(0, 4.5, 0);
				if (t >= 24 && t < e.life() - 8) {
					List<LivingEntity> foes = Targeting.around(p, p.position(), v("light_sun_radius"));
					foes.removeIf(x -> x instanceof Player);
					Vec3 to;
					if (!foes.isEmpty()) {
						LivingEntity f = foes.get(l.random.nextInt(foes.size()));
						to = f.position().add(0, f.getBbHeight() * 0.5, 0);
					} else {
						double a = l.random.nextDouble() * Math.PI * 2, r = 4 + l.random.nextDouble() * 10;
						BlockPos g = Targeting.ground(l, p.getX() + Math.cos(a) * r, p.getY(), p.getZ() + Math.sin(a) * r);
						to = g == null ? sun.add(Math.cos(a) * r, -5, Math.sin(a) * r) : Vec3.atCenterOf(g).add(0, 0.5, 0);
					}
					Vec3 land = to;
					int travel = Math.max(2, (int) Math.ceil(sun.distanceTo(land) / 4));
					LightEntity.spawn(l, LightEntity.BOLT, p, sun, travel, travel + 2, List.of(sun, land));
					float dmg = v("light_sun_ray") * e.power;
					Scheduler.after(travel, () -> blast(l, p, e, land, 1.6f, dmg, null));
				}
				if (t == e.life() - 1) {
					for (LivingEntity f : Targeting.around(p, p.position(), v("light_sun_radius") * 0.6)) burn(f, e, p, v("light_sun_burst") * e.power);
					LightEntity.spawn(l, LightEntity.FLASH, p, sun, v("light_sun_radius") * 0.6f, 18, null);
					Net.shake(l, p.position(), 30, 0.6f, 14);
					l.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2f, 0.8f);
				}
			}
			case LightEntity.FORM -> {
				p.fallDistance = 0;
				if (t % 5 == 0) for (LivingEntity v : Targeting.around(p, p.position().add(0, 1, 0), 1.6)) burn(v, e, p, v("light_flight_touch") * e.power);
				if (t >= e.life() - 1) endFlight(p);
			}
			case LightEntity.HALO -> {
				if (t % 10 != 0) return;
				for (LivingEntity v : Targeting.around(p, p.position(), e.size() + 0.9)) {
					double hd = Math.hypot(v.getX() - p.getX(), v.getZ() - p.getZ());
					if (hd < e.size() - 1.0) continue;
					burn(v, e, p, v("light_halo_tick") * e.power);
				}
			}
			default -> {}
		}
	}
}
