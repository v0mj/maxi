package com.maxi.paths.bone;

import com.maxi.Config;
import com.maxi.magic.*;
import com.maxi.net.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Bone: you command the skeleton of the world, in plain vanilla bone. Left click throws small bone spears (every third
 * throw a fan of three); five spells (bone spear, skeleton rip, bone prison, bone wall, impaling row), the mastery
 * Bone Sovereign and two secret scrolls (bone vault, bone sentinel). Resource: bone essence, won back by hitting with
 * bone, by kills and by bone that breaks. Visuals: BoneEntity (vanilla-style Blockbench models) + vanilla particles and
 * sounds. Everything that hurts, costs or lasts is decided here on the server.
 */
public final class Ossuary {
	private Ossuary() {}

	static final ItemParticleOption BONE_BITS = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BONE));
	static final BlockParticleOption BONE_BLOCK = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	public static void register() {
		Skills.skill("bone_spear", 18, 100, Pose.RAISE, 14, Ossuary::spear);
		Skills.skill("bone_prison", 25, 260, Pose.PULL, 14, Ossuary::prison);
		Skills.skill("bone_armor", 25, 300, Pose.SLAM, 14, Ossuary::wall);
		Skills.skill("bone_storm", 30, 400, Pose.NONE, 36, Ossuary::rip);
		Skills.skill("bone_impale", 35, 240, Pose.SLAM, 16, Ossuary::impale);
		Skills.skill("bone_sovereign", 80, 2400, Pose.RAISE, 30, Ossuary::sovereign);
		Skills.skill("bone_wings", 30, 300, Pose.LEAP, 12, Ossuary::vault);
		Skills.skill("bone_sentinel", 40, 900, Pose.SLAM, 16, Ossuary::sentinel);
	}

	static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
		l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
	}

	static boolean friend(ServerPlayer p, LivingEntity e) { return e == p || SpellDamage.ally(p, e); }

	static Vec3 mid(LivingEntity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }

	/** The ground under a point (top of the solid block below), or the point itself over a void. */
	static Vec3 ground(ServerLevel l, Vec3 at) {
		BlockPos g = Targeting.ground(l, at.x, at.y + 1, at.z);
		return g == null ? at : new Vec3(at.x, g.getY() + 1.0, at.z);
	}

	static List<LivingEntity> foes(ServerPlayer p, Vec3 c, double r) {
		List<LivingEntity> out = new ArrayList<>(Targeting.around(p, c, r));
		out.removeIf(e -> friend(p, e));
		return out;
	}

	// ---------------------------------------------------------------- essence

	/** Adds bone essence (only for someone on the bone path). */
	public static void gain(ServerPlayer p, float amount) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.BONE) || amount <= 0) return;
		d.essence = Math.min(d.maxEssence(), d.essence + amount);
		d.dirty = true;
	}

	/** A kill by a bone walker: the marrow of the dead flows into them. */
	public static void onKill(ServerPlayer killer, LivingEntity dead) {
		if (!MagicState.get(killer).has(PathType.BONE)) return;
		gain(killer, v("bone_essence_per_kill"));
		killer.serverLevel().sendParticles(BONE_BITS, dead.getX(), dead.getY() + dead.getBbHeight() * 0.5, dead.getZ(), 8, 0.25, 0.3, 0.25, 0.08);
	}

	// ---------------------------------------------------------------- brittle bones (passive): spear hits make the next spells cut deeper

	private static final Map<Integer, Long> BRITTLE = new HashMap<>();

	/** Every bone spell hit goes through here: brittle foes take more, every hit feeds a little essence back. */
	static boolean hurt(ServerPlayer p, LivingEntity v, Entity direct, float dmg) {
		if (BRITTLE.getOrDefault(v.getId(), 0L) > p.serverLevel().getGameTime()) dmg *= v("bone_brittle_multiplier");
		boolean hit = SpellDamage.hurt(v, direct, p, PathType.BONE, dmg);
		if (hit) gain(p, v("bone_essence_per_spell_hit"));
		return hit;
	}

	// ---------------------------------------------------------------- the look of bone breaking ground and breaking apart (vanilla particles)

	/** Bone tearing out of the ground: chunks of the ground itself and of bone, a puff of ash. */
	static void erupt(ServerLevel l, Vec3 at, float size) {
		BlockState under = l.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
		if (!under.isAir()) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), at.x, at.y + 0.2, at.z, (int) (12 + size * 14), 0.5 * size, 0.2, 0.5 * size, 0.15);
		l.sendParticles(BONE_BLOCK, at.x, at.y + 0.6 * size, at.z, (int) (6 + size * 8), 0.3 * size, 0.6 * size, 0.3 * size, 0.1);
		l.sendParticles(ParticleTypes.WHITE_ASH, at.x, at.y + 0.5, at.z, (int) (6 + size * 8), 0.6 * size, 0.5, 0.6 * size, 0.02);
		sound(l, at, SoundEvents.BONE_BLOCK_BREAK, 1.2f, 0.55f + l.random.nextFloat() * 0.15f);
		sound(l, at, SoundEvents.POINTED_DRIPSTONE_LAND, 0.9f, 0.6f);
		if (size > 0.8f) sound(l, at, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 0.4f * size, 1.4f);
	}

	/** Bone breaking apart. */
	static void shatter(ServerLevel l, Vec3 at, float size) {
		l.sendParticles(BONE_BITS, at.x, at.y, at.z, (int) (5 + size * 8), 0.25 * size, 0.25 * size, 0.25 * size, 0.15);
		l.sendParticles(BONE_BLOCK, at.x, at.y, at.z, (int) (4 + size * 8), 0.3 * size, 0.3 * size, 0.3 * size, 0.1);
		sound(l, at, SoundEvents.BONE_BLOCK_BREAK, 0.7f + size * 0.3f, 0.9f + l.random.nextFloat() * 0.2f);
		sound(l, at, SoundEvents.SKELETON_HURT, 0.4f, 0.6f);
	}

	// ---------------------------------------------------------------- left click: thrown bone spears

	private static final Map<UUID, Long> THROW_READY = new HashMap<>(), COMBO_AT = new HashMap<>();
	private static final Map<UUID, Integer> COMBO = new HashMap<>();

	/** Game time each player started drawing back a throw (left click held). */
	private static final Map<UUID, Long> CHARGE_AT = new HashMap<>();

	static Vec3 hand(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		return p.getEyePosition().add(look.scale(0.5)).subtract(0, 0.3, 0).add(new Vec3(-look.z, 0, look.x).normalize().scale(0.4));
	}

	/**
	 * Left click pressed: the arm draws back with a bone spear. Held, the throw charges (bone gathers in the hand); let go
	 * (release) to throw. A tap is a quick throw.
	 */
	public static void startCharge(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.BONE) || !p.getMainHandItem().isEmpty() || p.isSpectator() || ripped(p)) return;
		ServerLevel l = p.serverLevel();
		UUID id = p.getUUID();
		if (THROW_READY.getOrDefault(id, 0L) > l.getGameTime() || CHARGE_AT.containsKey(id)) return;
		CHARGE_AT.put(id, l.getGameTime());
		int max = ti("bone_m1_charge_max_ticks");
		Scheduler.repeat(0, 1, max + 60, i -> {
			Long at = CHARGE_AT.get(id);
			if (at == null || !p.isAlive()) { CHARGE_AT.remove(id); return false; }
			long held = l.getGameTime() - at;
			if (held >= 5 && held % 8 == 5) Net.pose(p, Pose.THRUST.ordinal(), 12, "bone_m1_charge");
			if (held >= 5 && held % 3 == 0) {
				Vec3 h = hand(p);
				l.sendParticles(BONE_BITS, h.x, h.y, h.z, 1 + (int) Math.min(3, held / 10), 0.05, 0.05, 0.05, 0.02);
			}
			if (held == max) {
				sound(l, p.position(), SoundEvents.BONE_BLOCK_HIT, 1f, 1.8f);
				sound(l, p.position(), SoundEvents.SKELETON_STEP, 1f, 0.6f);
			}
			if (held >= max + 50) { release(p); return false; } // held far too long: it flies anyway
			return true;
		});
	}

	/** Left click let go: the throw, stronger the longer it was charged. */
	public static void release(ServerPlayer p) {
		Long at = CHARGE_AT.remove(p.getUUID());
		if (at == null || !p.isAlive()) return;
		int max = ti("bone_m1_charge_max_ticks");
		long held = p.serverLevel().getGameTime() - at;
		throwSpears(p, held < 6 ? 0f : Math.min(1f, (held - 6) / (float) Math.max(1, max - 6)));
	}


	/**
	 * One throw. Quick (charge 0): one small bone spear, every third throw a fan of three. Charged (0..1): up to five spears
	 * in a fan, harder, faster and further, the full charge piercing. The sovereign's spears pierce more.
	 */
	public static void throwSpears(ServerPlayer p, float charge) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.BONE) || p.isSpectator()) return;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		int step = now - COMBO_AT.getOrDefault(p.getUUID(), 0L) > 30 ? 0 : COMBO.getOrDefault(p.getUUID(), 0);
		COMBO.put(p.getUUID(), (step + 1) % 3);
		COMBO_AT.put(p.getUUID(), now);
		boolean sov = sovereign(p);
		int count = charge > 0 ? 1 + Math.round(charge * 4) : (step == 2 || sov ? 3 : 1);
		THROW_READY.put(p.getUUID(), now + ti(count > 1 ? "bone_m1_fan_cooldown_ticks" : "bone_m1_cooldown_ticks"));
		Net.pose(p, Pose.THRUST.ordinal(), 9, "bone_m1");
		float dmg = v("bone_m1") * d.power(PathType.BONE) * (1 + charge * 1.5f) * (sov ? v("bone_sovereign_weapon_multiplier") : 1f) * (charge == 0 && count > 1 ? 0.8f : 1f);
		float speed = v("bone_javelin_speed") * (1 + charge * 0.8f);
		int pierce = (charge >= 1 ? 2 : 0) + (sov ? 2 : 0);
		// the spears leave the hand a few ticks into the throw
		Scheduler.after(3, () -> {
			if (!p.isAlive()) return;
			Vec3 look = p.getLookAngle();
			// an arm's length ahead, a little right and low: never inside the thrower's own view
			Vec3 from = p.getEyePosition().add(look.scale(1.1)).subtract(0, 0.2, 0).add(new Vec3(-look.z, 0, look.x).normalize().scale(0.3));
			for (int k = 0; k < count; k++) {
				float off = (k - (count - 1) / 2f) * (charge > 0 ? 7 : 9);
				BoneEntity j = BoneEntity.spawn(l, BoneEntity.JAVELIN, p, from, 1f + charge * 0.3f, 60 + (int) (charge * 30));
				j.velocity = look.yRot((float) Math.toRadians(-off)).scale(speed);
				aim(j);
				j.power = dmg;
				j.pierce = pierce;
				j.echo = true; // thrown: feeds the spear-hit essence and brittleness
			}
			sound(l, from, SoundEvents.TRIDENT_THROW.value(), 0.6f + charge * 0.5f, 1.5f - charge * 0.4f + l.random.nextFloat() * 0.2f);
			sound(l, from, SoundEvents.SKELETON_SHOOT, 0.5f, 1.3f);
		});
	}

	// ---------------------------------------------------------------- pillars

	/**
	 * A bone pillar erupting at a point after warn ticks (the ground crumbles there as a warning): everything standing on
	 * it is impaled and thrown up. A foe in a bone prison takes the spear's bonus and the prison breaks.
	 */
	static void pillar(ServerLevel l, ServerPlayer p, Vec3 at, float size, float dmg, boolean echo, int warn) {
		Vec3 g = ground(l, at);
		BlockState under = l.getBlockState(BlockPos.containing(g.x, g.y - 0.5, g.z));
		if (warn > 2 && !under.isAir()) {
			Scheduler.repeat(0, 2, warn / 2, i -> {
				l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), g.x, g.y + 0.1, g.z, 4, 0.35 * size, 0.05, 0.35 * size, 0.05);
				return true;
			});
			sound(l, g, SoundEvents.GRAVEL_BREAK, 0.8f, 0.6f);
		}
		Scheduler.after(Math.max(0, warn), () -> {
			if (!p.isAlive()) return;
			BoneEntity e = BoneEntity.spawn(l, BoneEntity.PILLAR, p, g, size, ti("bone_pillar_ticks"));
			e.setYRot(Math.round(l.random.nextFloat() * 4) * 90f + (l.random.nextBoolean() ? 0 : 22.5f));
			e.yRotO = e.getYRot();
			e.echo = echo;
			e.power = dmg;
			for (LivingEntity v : foes(p, g.add(0, 0.8, 0), 0.9f + size * 0.9f)) {
				float k = 1f;
				BoneEntity cage = PRISONS.get(v.getId());
				if (cage != null && cage.isAlive()) { k = v("bone_prison_spear_multiplier"); cage.fadeOut(1); }
				if (!hurt(p, v, e, dmg * k)) continue;
				v.setDeltaMovement(v.getDeltaMovement().x * 0.3, 0.35 + size * 0.45, v.getDeltaMovement().z * 0.3);
				v.hurtMarked = true;
				v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
			}
			erupt(l, g, size);
		});
	}

	// ---------------------------------------------------------------- spells

	/** Bone spear: a pillar of bone tears out of the ground under the foe you look at (or the spot). */
	static boolean spear(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		float range = v("bone_spear_range");
		LivingEntity t = Targeting.lookEntity(p, range);
		Vec3 at = t != null && !friend(p, t) ? t.position() : Targeting.lookPoint(p, range);
		pillar(l, p, at, 1f, v("bone_spear") * power, false, ti("bone_spear_warn_ticks"));
		if (sovereign(p)) for (int k = 0; k < 3; k++) {
			double a = k * Math.PI * 2 / 3 + l.random.nextDouble() * 0.5;
			pillar(l, p, at.add(Math.cos(a) * 2.2, 0, Math.sin(a) * 2.2), 0.65f, v("bone_spear") * power * 0.5f, true, ti("bone_spear_warn_ticks") + 3 + k * 2);
		}
		sound(l, p.position(), SoundEvents.SKELETON_AMBIENT, 1f, 0.5f);
		return true;
	}

	/** Foes held in a bone prison, by entity id. */
	private static final Map<Integer, BoneEntity> PRISONS = new HashMap<>();

	/** Bone prison: ribs of bone curl up out of the ground and close over the foe you look at; it cannot move until they break. */
	static boolean prison(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, v("bone_prison_range"));
		if (t == null || friend(p, t)) { MagicServer.tell(p, "msg.maxi.bone.no_target"); return false; }
		List<LivingEntity> victims = new ArrayList<>(List.of(t));
		if (sovereign(p)) for (LivingEntity o : foes(p, t.position(), 4)) if (o != t && victims.size() < 3) victims.add(o);
		for (LivingEntity v : victims) cage(l, p, v, power);
		sound(l, p.position(), SoundEvents.WITHER_SKELETON_AMBIENT, 1f, 0.6f);
		return true;
	}

	static void cage(ServerLevel l, ServerPlayer p, LivingEntity v, float power) {
		BoneEntity old = PRISONS.get(v.getId());
		if (old != null && old.isAlive()) old.discard();
		Vec3 g = ground(l, v.position());
		BoneEntity e = BoneEntity.spawn(l, BoneEntity.PRISON, p, g, Math.max(1f, v.getBbWidth() * 1.4f), ti("bone_prison_ticks"));
		e.setYRot(0);
		e.setTarget(v);
		e.power = power;
		e.velocity = g;
		PRISONS.put(v.getId(), e);
		hurt(p, v, e, v("bone_prison") * power);
		v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ti("bone_prison_ticks"), 1));
		erupt(l, g, 0.8f);
		sound(l, g, SoundEvents.BONE_BLOCK_PLACE, 1.5f, 0.5f);
	}

	/**
	 * Bone wall: a curved wall of bone tears up out of the ground a few steps before you. Foes standing there are thrown
	 * back, projectiles from the front break on it (each one feeds essence), it crumbles after a few seconds.
	 */
	static boolean wall(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 look = Targeting.flat(p.getLookAngle());
		if (look.lengthSqr() < 1e-4) return false;
		look = look.normalize();
		int half = sovereign(p) ? 3 : 2;
		float yaw = p.getYRot();
		for (int k = -half; k <= half; k++) {
			Vec3 dir = look.yRot((float) Math.toRadians(-k * 17));
			Vec3 at = ground(l, p.position().add(dir.scale(v("bone_wall_distance"))));
			float segYaw = yaw + k * 17;
			int delay = Math.abs(k) * 2;
			Scheduler.after(delay, () -> {
				if (!p.isAlive()) return;
				BoneEntity e = BoneEntity.spawn(l, BoneEntity.WALL, p, at, 1f, ti("bone_wall_ticks"));
				e.setYRot(segYaw);
				e.yRotO = segYaw;
				e.power = power;
				for (LivingEntity v : foes(p, at.add(0, 0.8, 0), 1.3)) {
					hurt(p, v, e, v("bone_wall") * power);
					SpellDamage.knock(v, p.position(), 0.9, 0.35);
				}
				erupt(l, at, 0.9f);
			});
		}
		sound(l, p.position(), SoundEvents.BONE_BLOCK_PLACE, 1.6f, 0.6f);
		return true;
	}

	/** Game time until which each entity has no skeleton (bone_storm: skeleton rip), by entity id. */
	private static final Map<Integer, Long> RIPPED = new HashMap<>();

	/** Whether this player has had their skeleton ripped out and is still helpless. */
	public static boolean ripped(ServerPlayer p) { return RIPPED.getOrDefault(p.getId(), 0L) > p.serverLevel().getGameTime(); }

	/**
	 * Skeleton rip: you reach out to the foe you look at and tear its skeleton out of it, a short cutscene circling it.
	 * The skeleton (a real skeleton model, tools/gen_bone_models.js) is dragged out to you, twitches and collapses into
	 * bones; the foe, its skeleton gone, is helpless for a while: it cannot move or fight (a player also cannot cast, sees
	 * red at the edges of the screen and "Skeleton removed").
	 */
	static boolean rip(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, v("bone_rip_range"));
		if (t == null || friend(p, t)) { MagicServer.tell(p, "msg.maxi.bone.no_target"); return false; }
		boolean boss = t instanceof com.maxi.boss.BossBase;
		int ticks = (int) (ti("bone_rip_ticks") * (sovereign(p) ? 1.5f : 1f) * (boss ? 0.4f : 1f));
		Net.pose(p, Pose.PULL.ordinal(), 36, "bone_rip");
		// the camera circles the space between you and the foe: the skeleton's way to you is in view
		Net.cutscene(p, p.position().add(t.position()).scale(0.5), 46);
		RIPPED.put(t.getId(), l.getGameTime() + ticks + 12);
		// frozen the moment the hand closes on it
		t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12 + ticks, 9, false, false, true));
		t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 12 + ticks, 9, false, false, true));
		t.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 12 + ticks, 4, false, false, true));
		if (t instanceof net.minecraft.world.entity.Mob m && !boss && !m.isNoAi()) {
			m.setNoAi(true);
			Scheduler.after(12 + ticks, () -> { if (m.isAlive()) m.setNoAi(false); });
		}
		if (t instanceof ServerPlayer vp) net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(vp, new Net.RippedS2C(12 + ticks));
		sound(l, t.position(), SoundEvents.WARDEN_HEARTBEAT, 1.5f, 0.6f);
		// the yank: the skeleton tears out and is dragged to you
		Scheduler.after(12, () -> {
			if (!p.isAlive() || !t.isAlive()) return;
			Vec3 to = p.position().add(Targeting.flat(p.getLookAngle()).normalize().scale(1.7)).add(0, 0.15, 0);
			BoneEntity e = BoneEntity.spawn(l, BoneEntity.RIP, p, t.position(), Math.max(0.8f, t.getBbHeight() / 1.95f), 62);
			Vec3 face = p.position().subtract(t.position());
			e.setYRot((float) (Math.atan2(-face.x, face.z) * 180 / Math.PI));
			e.yRotO = e.getYRot();
			e.from = t.position();
			e.to = to;
			hurt(p, t, e, v("bone_rip") * power);
			l.sendParticles(BONE_BITS, t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), 24, 0.3, 0.5, 0.3, 0.15);
			l.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), 16, 0.3, 0.4, 0.3, 0.3);
			sound(l, t.position(), SoundEvents.SKELETON_HURT, 2f, 0.5f);
			sound(l, t.position(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1f, 0.7f);
			sound(l, t.position(), SoundEvents.BONE_BLOCK_BREAK, 1.5f, 0.5f);
		});
		return true;
	}

	/** Impaling row: pillars of bone burst out of the ground one after another along a line ahead of you. */
	static boolean impale(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 dir = Targeting.flat(p.getLookAngle());
		if (dir.lengthSqr() < 1e-4) return false;
		dir = dir.normalize();
		float len = v("bone_impale_length") * (sovereign(p) ? 1.5f : 1f);
		int count = Math.max(1, (int) (len / 1.6));
		double y = p.getY();
		for (int k = 0; k < count; k++) {
			Vec3 at = p.position().add(dir.scale(1.8 + k * 1.6));
			BlockPos g = Targeting.ground(l, at.x, y + 1, at.z);
			if (g == null || Math.abs(g.getY() + 1 - y) > 2.5) break; // a wall or a drop: the row stops there
			y = g.getY() + 1;
			float size = 0.55f + 0.5f * k / Math.max(1, count - 1);
			pillar(l, p, new Vec3(at.x, y, at.z), size, v("bone_impale") * power, false, 3 + k * 2);
		}
		sound(l, p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 0.5f, 1.6f);
		return true;
	}

	/** Game time until which each player is the bone sovereign. */
	private static final Map<UUID, Long> SOVEREIGNS = new HashMap<>();

	public static boolean sovereign(ServerPlayer p) { return SOVEREIGNS.getOrDefault(p.getUUID(), 0L) > p.serverLevel().getGameTime(); }

	/**
	 * Bone Sovereign (mastery): for bone_sovereign_ticks bone answers you. A ring of pillars tears out of the ground round
	 * you; every throw is a fan of three that pierces, every spell is greater, essence flows back three times as fast, and
	 * pillars keep bursting up under the nearest foe.
	 */
	static boolean sovereign(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int life = ti("bone_sovereign_ticks");
		UUID id = p.getUUID();
		long until = l.getGameTime() + life;
		SOVEREIGNS.put(id, until);
		p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, life, 0, false, true, true));
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, life, 1, false, true, true));
		Vec3 at = ground(l, p.position());
		for (int k = 0; k < 8; k++) {
			double a = k * Math.PI / 4;
			pillar(l, p, at.add(Math.cos(a) * 3.4, 0, Math.sin(a) * 3.4), 0.8f, v("bone_sovereign_formation") * power, true, 6 + (k % 2) * 3);
		}
		l.sendParticles(BONE_BLOCK, p.getX(), p.getY() + 0.2, p.getZ(), 40, 2, 0.2, 2, 0.15);
		sound(l, p.position(), SoundEvents.WITHER_SPAWN, 0.5f, 0.7f);
		sound(l, p.position(), SoundEvents.BONE_BLOCK_BREAK, 2f, 0.4f);
		// pillars keep bursting up under the nearest foe while it lasts
		int every = Math.max(10, ti("bone_sovereign_formation_ticks"));
		Scheduler.repeat(every, every, life / every, i -> {
			if (!p.isAlive() || SOVEREIGNS.getOrDefault(id, 0L) != until) return false;
			LivingEntity f = foes(p, p.position(), 12).stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(p))).orElse(null);
			if (f != null) {
				pillar(l, p, f.position(), 0.8f, v("bone_sovereign_formation") * power, true, 4);
				for (int k = 0; k < 3; k++) {
					double a = k * Math.PI * 2 / 3 + l.random.nextDouble() * 0.6;
					pillar(l, p, f.position().add(Math.cos(a) * 1.7, 0, Math.sin(a) * 1.7), 0.55f, v("bone_sovereign_formation") * 0.5f * power, true, 6 + k);
				}
			}
			return true;
		});
		return true;
	}

	/**
	 * Bone vault (secret): a pillar of bone bursts up under your feet and throws you high into the air; you fall slowly,
	 * and sneaking in the air drives you down like a spike, with a ring of pillars where you land.
	 */
	static boolean vault(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 at = ground(l, p.position());
		BoneEntity e = BoneEntity.spawn(l, BoneEntity.PILLAR, p, at, 0.9f, 30);
		e.echo = true;
		erupt(l, at, 1f);
		Vec3 f = Targeting.flat(p.getLookAngle()).normalize().scale(0.6);
		p.setDeltaMovement(f.x, v("bone_vault_up"), f.z);
		p.hurtMarked = true;
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, ti("bone_vault_ticks"), 0, false, false, true));
		sound(l, p.position(), SoundEvents.BONE_BLOCK_PLACE, 1.5f, 0.6f);
		int[] state = {0};
		Scheduler.repeat(1, 1, ti("bone_vault_ticks"), i -> {
			if (!p.isAlive()) return false;
			p.fallDistance = 0;
			if (state[0] == 0) {
				if (i > 8 && p.isShiftKeyDown() && !p.onGround()) {
					state[0] = 1;
					p.removeEffect(MobEffects.SLOW_FALLING);
					sound(l, p.position(), SoundEvents.PHANTOM_SWOOP, 1.5f, 0.6f);
					Net.pose(p, Pose.THRUST.ordinal(), 30, "bone_impale");
					return true;
				}
				return !(i > 12 && p.onGround());
			}
			Vec3 look = p.getLookAngle();
			Vec3 dir = new Vec3(look.x, Math.min(look.y, -0.65), look.z).normalize();
			p.setDeltaMovement(dir.scale(1.8));
			p.hurtMarked = true;
			l.sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 1, p.getZ(), 4, 0.3, 0.5, 0.3, 0.02);
			if (p.onGround() || p.horizontalCollision) { dive(l, p, power); return false; }
			return true;
		});
		return true;
	}

	/** The vault's dive lands: a blast of bone and a ring of pillars where you struck. */
	static void dive(ServerLevel l, ServerPlayer p, float power) {
		Vec3 at = ground(l, p.position());
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		float r = v("bone_wings_dive_radius");
		for (LivingEntity v : foes(p, at.add(0, 0.5, 0), r)) {
			hurt(p, v, p, v("bone_wings_dive") * power);
			SpellDamage.knock(v, at, 0.6, 0.45);
		}
		for (int k = 0; k < 6; k++) {
			double a = k * Math.PI / 3;
			pillar(l, p, at.add(Math.cos(a) * 2.6, 0, Math.sin(a) * 2.6), 0.6f, v("bone_wings_dive") * 0.4f * power, true, 1 + k);
		}
		erupt(l, at, 1.5f);
		Net.pose(p, Pose.SLAM.ordinal(), 12, "bone_sentinel");
		Net.shake(l, at, 20, 0.3f, 8);
		sound(l, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.7f);
	}

	/** Bone sentinel (secret): a column of bone with a skeleton skull tears up out of the ground and shoots bone spears at your foes. */
	static boolean sentinel(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 at = ground(l, Targeting.lookPoint(p, v("bone_sentinel_range")));
		BoneEntity e = BoneEntity.spawn(l, BoneEntity.SENTINEL, p, at, 1f, ti("bone_sentinel_ticks"));
		e.setYRot(p.getYRot());
		e.yRotO = e.getYRot();
		e.power = power;
		e.wait = 20;
		erupt(l, at, 1.3f);
		sound(l, at, SoundEvents.WITHER_SKELETON_AMBIENT, 1.5f, 0.5f);
		return true;
	}

	// ---------------------------------------------------------------- javelins

	/** Aims a javelin from where it is at the nearest foe it can find (or along dir when there is none). */
	static void fire(ServerLevel l, ServerPlayer p, BoneEntity s, Vec3 dir, double range) {
		LivingEntity prey = foes(p, s.position(), range).stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(s))).orElse(null);
		s.prey = prey == null ? -1 : prey.getId();
		Vec3 to = prey == null ? dir : mid(prey).subtract(s.position());
		s.velocity = to.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : to.normalize().scale(1.3);
		s.wait = 0;
		aim(s);
		sound(l, s.position(), SoundEvents.SKELETON_SHOOT, 0.8f, 1.2f + l.random.nextFloat() * 0.3f);
	}

	/** A homing javelin fired from a point (sentinel shots, splinters). */
	static BoneEntity shot(ServerLevel l, ServerPlayer p, Vec3 from, float dmg, double range) {
		BoneEntity s = BoneEntity.spawn(l, BoneEntity.JAVELIN, p, from, 0.8f, 80);
		s.homing = true;
		s.power = dmg;
		fire(l, p, s, p.getLookAngle(), range);
		return s;
	}

	/** Points a javelin along its velocity (synced rotation: the client draws it point first, steady, without guessing). */
	static void aim(BoneEntity e) {
		Vec3 v = e.velocity;
		if (v.lengthSqr() < 1e-6) return;
		e.setYRot((float) (Math.atan2(-v.x, v.z) * 180 / Math.PI));
		e.setXRot((float) (-Math.atan2(v.y, v.horizontalDistance()) * 180 / Math.PI));
	}

	static void javelinTick(ServerLevel l, BoneEntity e, ServerPlayer p, int t) {
		if (e.wait > 0) {
			// a storm spear circling the caster, a ring that tightens and rises before it fires
			double a = t * 0.32 + e.slot * Math.PI * 2 / 8, r = 1.7 - Math.min(0.4, t * 0.01), h = 1.1 + (e.slot % 2) * 0.45;
			e.setPos(p.position().add(Math.cos(a) * r, h, Math.sin(a) * r));
			if (--e.wait == 0) fire(l, p, e, p.getLookAngle(), 18);
			return;
		}
		if (e.velocity.lengthSqr() < 1e-4) fire(l, p, e, p.getLookAngle(), 18);
		Entity prey = e.prey >= 0 ? l.getEntity(e.prey) : null;
		if (e.homing && prey instanceof LivingEntity pl && pl.isAlive()) {
			Vec3 want = mid(pl).subtract(e.position()).normalize().scale(1.3);
			e.velocity = e.velocity.scale(0.7).add(want.scale(0.3)).normalize().scale(1.3);
		} else if (!e.homing) e.velocity = e.velocity.add(0, -0.03, 0); // a thrown spear drops a little
		aim(e);
		Vec3 pos = e.position(), next = pos.add(e.velocity);
		// a charged spear covers several blocks a tick: test the whole way it flies this tick against every hitbox, in order
		List<LivingEntity> struck = new ArrayList<>(l.getEntitiesOfClass(LivingEntity.class, new AABB(pos, next).inflate(1.0),
				x -> x.isAlive() && !friend(p, x) && SpellDamage.canHit(p, x) && !e.hit.contains(x.getId())
						&& (x.getBoundingBox().inflate(0.3).contains(pos) || x.getBoundingBox().inflate(0.3).clip(pos, next).isPresent())));
		struck.sort(Comparator.comparingDouble(x -> x.distanceToSqr(pos)));
		for (LivingEntity v : struck) {
			e.hit.add(v.getId());
			if (e.echo) {
				// a thrown spear: spear-hit essence (twice with the marrow passive), brittle bones
				MagicData d = MagicState.get(p);
				if (SpellDamage.hurt(v, e, p, PathType.BONE, e.power)) {
					gain(p, v("bone_essence_per_weapon_hit") * (d.unlocked.contains("bone_p_marrow") ? 2f : 1f));
					if (d.unlocked.contains("bone_p_brittle")) BRITTLE.put(v.getId(), l.getGameTime() + ti("bone_brittle_ticks"));
				}
			} else hurt(p, v, e, e.power);
			SpellDamage.knock(v, pos, 0.15 + e.velocity.length() * 0.05, 0.05);
			shatter(l, mid(v), 0.3f);
			if (e.pierce-- <= 0) { e.discard(); return; }
		}
		if (l.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() != HitResult.Type.MISS) {
			shatter(l, pos, 0.25f);
			e.discard();
			return;
		}
		e.setPos(next);
	}

	// ---------------------------------------------------------------- lasting effects

	static void tickEffect(ServerLevel l, BoneEntity e, Entity owner) {
		if (!(owner instanceof ServerPlayer p)) return;
		int t = e.tickCount;
		switch (e.kind()) {
			case BoneEntity.JAVELIN -> javelinTick(l, e, p, t);
			case BoneEntity.PRISON -> {
				if (!(e.target() instanceof LivingEntity v) || !v.isAlive()) { e.fadeOut(2); return; }
				// held in the middle of the cage: pulled back whenever it tries to leave
				Vec3 c = e.velocity;
				if (Targeting.flat(v.position().subtract(c)).length() > 0.45) {
					if (v instanceof ServerPlayer sp) sp.teleportTo(c.x, v.getY(), c.z);
					else v.setPos(c.x, v.getY(), c.z);
				}
				v.setDeltaMovement(0, Math.min(0, v.getDeltaMovement().y), 0);
				v.hurtMarked = true;
			}
			case BoneEntity.WALL -> {
				// projectiles from foes break on the wall; foes are kept out
				AABB box = e.getBoundingBox().inflate(0.9, 1.4, 0.9).move(0, 0.8, 0);
				for (Projectile pr : l.getEntitiesOfClass(Projectile.class, box)) {
					if (pr.getOwner() == p || pr.getOwner() instanceof LivingEntity o && friend(p, o)) continue;
					shatter(l, pr.position(), 0.3f);
					pr.discard();
					gain(p, v("bone_essence_per_shard") * 0.5f);
					sound(l, pr.position(), SoundEvents.SHIELD_BLOCK, 1f, 0.8f);
				}
				if (t % 4 == 0) for (LivingEntity v : foes(p, e.position().add(0, 0.8, 0), 1.0)) SpellDamage.knock(v, p.position(), 0.4, 0.1);
			}
			case BoneEntity.RIP -> {
				float u = Math.min(1f, t / 16f), k = 1 - (1 - u) * (1 - u) * (1 - u);
				e.setPos(e.from.lerp(e.to, k).add(0, Math.sin(u * Math.PI) * 0.6, 0));
				if (t == 16) sound(l, e.position(), SoundEvents.SKELETON_AMBIENT, 1.5f, 0.5f);
				if (t == 46) sound(l, e.position(), SoundEvents.SKELETON_DEATH, 1.5f, 0.7f);
			}
			case BoneEntity.SENTINEL -> {
				if (t < 14) return; // still rising
				if (--e.wait > 0) return;
				LivingEntity f = foes(p, e.position(), v("bone_sentinel_radius")).stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(e))).orElse(null);
				if (f == null) { e.wait = 10; return; }
				e.wait = ti("bone_sentinel_fire_ticks");
				Vec3 to = f.position().subtract(e.position());
				e.setYRot((float) (Math.atan2(-to.x, to.z) * 180 / Math.PI));
				Vec3 skull = e.position().add(0, 2.2, 0);
				BoneEntity s = shot(l, p, skull.add(Targeting.flat(to).normalize().scale(0.5)), v("bone_shard") * e.power * v("bone_sentinel_shot_multiplier"), v("bone_sentinel_radius") + 2);
				s.prey = f.getId();
			}
			default -> {}
		}
	}

	static void onEnd(ServerLevel l, BoneEntity e, Entity owner) {
		ServerPlayer p = owner instanceof ServerPlayer sp ? sp : null;
		switch (e.kind()) {
			case BoneEntity.PILLAR -> {
				shatter(l, e.position().add(0, 1.2 * e.size(), 0), e.size());
				// splintering bone (passive): the pillar bursts into spears that seek the foes around
				if (p != null && !e.echo && MagicState.get(p).unlocked.contains("bone_p_splinter"))
					for (int k = 0; k < 3; k++) shot(l, p, e.position().add(0, 1.5 * e.size() + k * 0.3, 0), v("bone_shard") * v("bone_splinter_multiplier") * MagicState.get(p).power(PathType.BONE), 10);
			}
			case BoneEntity.PRISON -> {
				if (e.target() != null) PRISONS.remove(e.target().getId(), e);
				Vec3 c = e.position().add(0, 1.2, 0);
				shatter(l, c, 1.2f);
				if (p != null) {
					for (LivingEntity v : foes(p, c, 3)) hurt(p, v, e, v("bone_prison_burst") * e.power);
					gain(p, v("bone_essence_per_shard"));
				}
			}
			case BoneEntity.WALL -> shatter(l, e.position().add(0, 0.8, 0), 0.9f);
			case BoneEntity.RIP -> {
				shatter(l, e.position().add(0, 0.4, 0), 1.2f);
				// what is left of it: a few bones on the ground
				for (int k = 0; k < 3; k++) {
					var it = new net.minecraft.world.entity.item.ItemEntity(l, e.getX(), e.getY() + 0.3, e.getZ(), new ItemStack(Items.BONE));
					it.setDeltaMovement((l.random.nextDouble() - 0.5) * 0.2, 0.2, (l.random.nextDouble() - 0.5) * 0.2);
					l.addFreshEntity(it);
				}
				if (p != null) gain(p, v("bone_essence_per_shard"));
			}
			case BoneEntity.SENTINEL -> {
				shatter(l, e.position().add(0, 1.5, 0), 1.4f);
				if (p != null) gain(p, v("bone_essence_per_shard") * 2);
				sound(l, e.position(), SoundEvents.SKELETON_DEATH, 1.2f, 0.6f);
			}
			default -> {}
		}
	}

	/** Every second: essence seeps back (three times as fast for the sovereign); stale marks are forgotten. */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.BONE)) return;
		float rate = v("bone_essence_regen") * (d.unlocked.contains("bone_p_regen") ? 2f : 1f) * (sovereign(p) ? 3f : 1f);
		d.essence = Math.min(d.maxEssence(), d.essence + rate * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
		long now = p.serverLevel().getGameTime();
		BRITTLE.values().removeIf(u -> u < now);
		RIPPED.values().removeIf(u -> u < now);
		PRISONS.values().removeIf(e -> !e.isAlive());
		SOVEREIGNS.values().removeIf(u -> u < now);
	}
}
