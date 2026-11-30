package com.maxi.paths.bone;

import com.maxi.Config;
import com.maxi.magic.*;
import com.maxi.net.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.*;

/**
 * Bone: you command the skeleton of the world. The spine glaive (a three-blow combo of thrust, sweep and impaling
 * lunge), five spells (bone spear, bone prison, bone armour, splinter storm, impaling row), the mastery Ascension of the
 * Bone Sovereign and two secret scrolls (bone wings, bone sentinel). Resource: bone essence, won back by hitting with
 * bone, by kills and by bone that shatters. Visuals: BoneEntity (Blockbench models) + BoneFx events + vanilla debris.
 * Everything that hurts, costs or lasts is decided here on the server.
 */
public final class Ossuary {
	private Ossuary() {}

	static final int IVORY = PathType.BONE.color;
	static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.62f, 0.08f, 0.1f), 1.1f);
	static final ItemParticleOption BONE_BITS = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BONE));
	static final BlockParticleOption BONE_BLOCK = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	public static void register() {
		Skills.skill("bone_spear", 18, 100, Pose.RAISE, 14, Ossuary::spear);
		Skills.skill("bone_prison", 25, 260, Pose.PULL, 14, Ossuary::prison);
		Skills.skill("bone_armor", 30, 500, Pose.SELF, 14, Ossuary::armor);
		Skills.skill("bone_storm", 22, 180, Pose.PUSH, 16, Ossuary::storm);
		Skills.skill("bone_impale", 35, 240, Pose.SLAM, 16, Ossuary::impale);
		Skills.skill("bone_sovereign", 80, 2400, Pose.RAISE, 30, Ossuary::sovereign);
		Skills.skill("bone_wings", 30, 400, Pose.LEAP, 12, Ossuary::wings);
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
		BoneFx.send(killer.serverLevel(), BoneFx.ESSENCE, killer.position().add(0, 1, 0), 0.8f);
		BoneFx.send(killer.serverLevel(), BoneFx.SHATTER, mid(dead), 0.5f);
	}

	// ---------------------------------------------------------------- brittle bones (passive): glaive hits make the next spells cut deeper

	private static final Map<Integer, Long> BRITTLE = new HashMap<>();

	/** Every bone spell hit goes through here: brittle foes take more, every hit feeds a little essence back. */
	static boolean hurt(ServerPlayer p, LivingEntity v, Entity direct, float dmg) {
		if (BRITTLE.getOrDefault(v.getId(), 0L) > p.serverLevel().getGameTime()) dmg *= v("bone_brittle_multiplier");
		boolean hit = SpellDamage.hurt(v, direct, p, PathType.BONE, dmg);
		if (hit) gain(p, v("bone_essence_per_spell_hit"));
		return hit;
	}

	// ---------------------------------------------------------------- the look of bone breaking ground and breaking apart

	/** Bone tearing out of the ground: chunks of the ground itself, bone splinters, a crimson glint, a deep crack. */
	static void erupt(ServerLevel l, Vec3 at, float size) {
		BlockState under = l.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
		if (!under.isAir()) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), at.x, at.y + 0.2, at.z, (int) (14 + size * 16), 0.5 * size, 0.2, 0.5 * size, 0.15);
		l.sendParticles(BONE_BLOCK, at.x, at.y + 0.6 * size, at.z, (int) (6 + size * 8), 0.3 * size, 0.6 * size, 0.3 * size, 0.1);
		l.sendParticles(ParticleTypes.WHITE_ASH, at.x, at.y + 0.5, at.z, (int) (10 + size * 10), 0.6 * size, 0.5, 0.6 * size, 0.02);
		BoneFx.send(l, BoneFx.ERUPT, at, size);
		sound(l, at, SoundEvents.BONE_BLOCK_BREAK, 1.2f, 0.55f + l.random.nextFloat() * 0.15f);
		sound(l, at, SoundEvents.POINTED_DRIPSTONE_LAND, 0.9f, 0.6f);
		if (size > 0.8f) sound(l, at, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 0.5f * size, 1.4f);
	}

	/** Bone breaking apart into splinters. */
	static void shatter(ServerLevel l, Vec3 at, float size) {
		l.sendParticles(BONE_BITS, at.x, at.y, at.z, (int) (6 + size * 10), 0.25 * size, 0.25 * size, 0.25 * size, 0.18);
		l.sendParticles(BONE_BLOCK, at.x, at.y, at.z, (int) (4 + size * 8), 0.3 * size, 0.3 * size, 0.3 * size, 0.12);
		l.sendParticles(CRIMSON, at.x, at.y, at.z, (int) (2 + size * 4), 0.2 * size, 0.2 * size, 0.2 * size, 0.01);
		BoneFx.send(l, BoneFx.SHATTER, at, size);
		sound(l, at, SoundEvents.DECORATED_POT_SHATTER, 0.7f + size * 0.3f, 0.7f + l.random.nextFloat() * 0.2f);
		sound(l, at, SoundEvents.SKELETON_HURT, 0.5f, 0.5f);
	}

	// ---------------------------------------------------------------- the spine glaive

	private static final Map<UUID, Long> SWING_READY = new HashMap<>(), COMBO_AT = new HashMap<>();
	private static final Map<UUID, Integer> COMBO = new HashMap<>();
	/** Blow lengths and the tick each one lands, matching the clips glaive_0..2 (player_animations/glaive.json). */
	static final int[] BLOW_TICKS = {11, 12, 15}, BLOW_LANDS = {4, 5, 6};

	/**
	 * One blow of the glaive's combo: a straight thrust (long and narrow, through everything in line), a wide sweep,
	 * then an impaling lunge whose first victim is skewered by a spike from below. No hitstop, no shake, a nudge at most.
	 */
	public static void swing(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.BONE) || !p.getMainHandItem().isEmpty() || p.isSpectator()) return;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		if (SWING_READY.getOrDefault(p.getUUID(), 0L) > now) return;
		int step = now - COMBO_AT.getOrDefault(p.getUUID(), 0L) > 24 ? 0 : COMBO.getOrDefault(p.getUUID(), 0);
		COMBO.put(p.getUUID(), (step + 1) % 3);
		COMBO_AT.put(p.getUUID(), now);
		SWING_READY.put(p.getUUID(), now + ti(step == 2 ? "bone_m1_lunge_cooldown_ticks" : "bone_m1_cooldown_ticks"));
		Net.pose(p, (step == 1 ? Pose.SWEEP : Pose.THRUST).ordinal(), BLOW_TICKS[step], "bone_m1_" + step);
		sound(l, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 1.2f + step * 0.12f);
		boolean sov = sovereign(p);
		float dmg = v("bone_m1") * d.power(PathType.BONE) * (step == 0 ? 0.6f : step == 1 ? 0.55f : 0.85f) * (sov ? v("bone_sovereign_weapon_multiplier") : 1f);
		if (step == 2) Scheduler.after(2, () -> {
			// the lunge carries you a step forward
			Vec3 f = Targeting.flat(p.getLookAngle()).normalize().scale(0.6);
			p.setDeltaMovement(f.x, p.getDeltaMovement().y, f.z);
			p.hurtMarked = true;
		});
		Scheduler.after(BLOW_LANDS[step], () -> {
			if (!p.isAlive()) return;
			Vec3 fwd = Targeting.flat(p.getLookAngle());
			float reach = (step == 1 ? 4.0f : step == 0 ? 4.8f : 5.2f) + (sov ? 1.2f : 0f);
			double cone = step == 1 ? -0.25 : 0.72;
			List<LivingEntity> hits = new ArrayList<>();
			for (LivingEntity v : Targeting.around(p, p.position().add(0, 1, 0), reach)) {
				Vec3 to = Targeting.flat(v.position().subtract(p.position()));
				if (to.lengthSqr() > 0.01 && to.normalize().dot(fwd) < cone) continue;
				if (!SpellDamage.hurt(v, p, p, PathType.BONE, dmg)) continue;
				hits.add(v);
				SpellDamage.knock(v, p.position(), 0.1, 0.04);
				BoneFx.send(l, BoneFx.CUT, mid(v), 0.4f);
				l.sendParticles(CRIMSON, v.getX(), v.getY() + v.getBbHeight() * 0.6, v.getZ(), 4, 0.2, 0.2, 0.2, 0.01);
				if (d.unlocked.contains("bone_p_brittle")) BRITTLE.put(v.getId(), l.getGameTime() + ti("bone_brittle_ticks"));
			}
			hits.sort(Comparator.comparingDouble(v -> v.distanceToSqr(p)));
			float per = v("bone_essence_per_weapon_hit") * (d.unlocked.contains("bone_p_marrow") ? 2f : 1f);
			gain(p, per * Math.min(3, hits.size()));
			// the lunge skewers its first victim on a spike from below; the sovereign's every blow raises spikes
			if (step == 2 && !hits.isEmpty()) pillar(l, p, hits.get(0).position(), 0.5f, v("bone_m1_spike") * d.power(PathType.BONE), true, 1, false);
			if (sov) for (LivingEntity v : hits.subList(0, Math.min(3, hits.size()))) if (step != 2 || v != hits.get(0))
				pillar(l, p, v.position(), 0.45f, v("bone_m1_spike") * 0.6f * d.power(PathType.BONE), true, 2, false);
			if (!hits.isEmpty()) {
				sound(l, p.position(), SoundEvents.BONE_BLOCK_HIT, 1f, 0.8f + step * 0.1f);
				sound(l, p.position(), SoundEvents.TRIDENT_HIT, 0.8f, 0.9f + step * 0.1f);
			}
		});
	}

	// ---------------------------------------------------------------- pillars

	/**
	 * A bone pillar erupting at a point after warn ticks (with a fissure glowing as warning when cracks is set): everything
	 * standing on it is impaled and thrown up. A foe in a bone prison takes the spear's bonus and the prison breaks.
	 */
	static void pillar(ServerLevel l, ServerPlayer p, Vec3 at, float size, float dmg, boolean echo, int warn, boolean cracks) {
		Vec3 g = ground(l, at);
		if (cracks) {
			BoneEntity c = BoneEntity.spawn(l, BoneEntity.CRACKS, p, g, size * 1.5f, warn + ti("bone_pillar_ticks"));
			c.setYRot(l.random.nextFloat() * 360);
			sound(l, g, SoundEvents.SCULK_BLOCK_SPREAD, 1f, 0.6f);
		}
		Scheduler.after(Math.max(0, warn), () -> {
			if (!p.isAlive()) return;
			BoneEntity e = BoneEntity.spawn(l, BoneEntity.PILLAR, p, g, size, ti("bone_pillar_ticks"));
			e.setYRot(l.random.nextFloat() * 360);
			e.yRotO = e.getYRot();
			e.echo = echo;
			e.power = dmg;
			float r = 0.9f + size * 0.9f;
			for (LivingEntity v : Targeting.around(p, g.add(0, 0.8, 0), r)) {
				float k = 1f;
				BoneEntity cage = PRISONS.get(v.getId());
				if (cage != null && cage.isAlive()) { k = v("bone_prison_spear_multiplier"); cage.fadeOut(1); }
				if (!hurt(p, v, e, dmg * k)) continue;
				v.setDeltaMovement(v.getDeltaMovement().x * 0.3, 0.35 + size * 0.45, v.getDeltaMovement().z * 0.3);
				v.hurtMarked = true;
				v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
				l.sendParticles(CRIMSON, v.getX(), v.getY() + 0.4, v.getZ(), 8, 0.25, 0.4, 0.25, 0.01);
			}
			erupt(l, g, size);
		});
	}

	// ---------------------------------------------------------------- spells

	/** Bone spear: a massive spike of bone tears out of the ground under the foe you look at (or the spot). */
	static boolean spear(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		float range = v("bone_spear_range");
		LivingEntity t = Targeting.lookEntity(p, range);
		Vec3 at = t != null && !friend(p, t) ? t.position() : Targeting.lookPoint(p, range);
		pillar(l, p, at, 1f, v("bone_spear") * power, false, ti("bone_spear_warn_ticks"), true);
		if (sovereign(p)) for (int k = 0; k < 3; k++) {
			double a = k * Math.PI * 2 / 3 + l.random.nextDouble() * 0.5;
			pillar(l, p, at.add(Math.cos(a) * 2.2, 0, Math.sin(a) * 2.2), 0.65f, v("bone_spear") * power * 0.5f, true, ti("bone_spear_warn_ticks") + 3 + k * 2, false);
		}
		sound(l, p.position(), SoundEvents.SKELETON_AMBIENT, 1f, 0.5f);
		return true;
	}

	/** Foes held in a bone prison, by entity id. */
	private static final Map<Integer, BoneEntity> PRISONS = new HashMap<>();

	/** Bone prison: ribs curl up out of the ground and close over the foe you look at; it cannot move until they break. */
	static boolean prison(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, v("bone_prison_range"));
		if (t == null || friend(p, t)) { MagicServer.tell(p, "msg.maxi.bone.no_target"); return false; }
		List<LivingEntity> victims = new ArrayList<>(List.of(t));
		// the sovereign cages everything standing close to it too
		if (sovereign(p)) for (LivingEntity o : Targeting.around(p, t.position(), 4)) if (o != t && !friend(p, o) && victims.size() < 3) victims.add(o);
		for (LivingEntity v : victims) cage(l, p, v, power);
		sound(l, p.position(), SoundEvents.WITHER_SKELETON_AMBIENT, 1f, 0.6f);
		return true;
	}

	static void cage(ServerLevel l, ServerPlayer p, LivingEntity v, float power) {
		BoneEntity old = PRISONS.get(v.getId());
		if (old != null && old.isAlive()) old.discard();
		Vec3 g = ground(l, v.position());
		BoneEntity e = BoneEntity.spawn(l, BoneEntity.PRISON, p, g, Math.max(1f, v.getBbWidth() * 1.4f), ti("bone_prison_ticks"));
		e.setTarget(v);
		e.power = power;
		e.velocity = g;
		PRISONS.put(v.getId(), e);
		hurt(p, v, e, v("bone_prison") * power);
		v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ti("bone_prison_ticks"), 1));
		erupt(l, g, 0.8f);
		sound(l, g, SoundEvents.BONE_BLOCK_PLACE, 1.5f, 0.5f);
		sound(l, g, SoundEvents.CHAIN_PLACE, 1f, 0.5f);
	}

	/** Bone armour, by player. */
	private static final Map<UUID, BoneEntity> ARMORS = new HashMap<>();

	/** Bone armour: bones fly in and lock round your body. Each blow from a foe breaks a plate, which bursts into it. */
	static boolean armor(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int life = ti("bone_armor_ticks");
		BoneEntity old = ARMORS.remove(p.getUUID());
		if (old != null && old.isAlive()) old.discard();
		BoneEntity e = BoneEntity.spawn(l, BoneEntity.ARMOR, p, p.position(), 1f, life);
		e.follow = true;
		e.power = power;
		e.slot = ti("bone_armor_plates") + (sovereign(p) ? 2 : 0);
		ARMORS.put(p.getUUID(), e);
		p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, life, 1, false, false, true));
		BoneFx.send(l, BoneFx.SUMMON, p.position().add(0, 1.2, 0), 1f);
		sound(l, p.position(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.2f, 0.6f);
		sound(l, p.position(), SoundEvents.BONE_BLOCK_PLACE, 1.4f, 0.7f);
		sound(l, p.position(), SoundEvents.SKELETON_STEP, 1f, 0.5f);
		return true;
	}

	private static final Map<UUID, Long> PLATE_BROKEN = new HashMap<>();

	/** A foe's blow on someone in bone armour: a plate breaks off and bursts into the attacker. */
	public static void onHurt(ServerPlayer p, DamageSource src, float taken) {
		BoneEntity a = ARMORS.get(p.getUUID());
		if (a == null || !a.isAlive() || !(src.getEntity() instanceof LivingEntity att) || att == p) return;
		long now = p.serverLevel().getGameTime();
		if (PLATE_BROKEN.getOrDefault(p.getUUID(), 0L) + 6 > now) return;
		PLATE_BROKEN.put(p.getUUID(), now);
		ServerLevel l = p.serverLevel();
		a.slot--;
		Vec3 chest = p.position().add(0, 1.2, 0).add(att.position().subtract(p.position()).normalize().scale(0.5));
		shatter(l, chest, 0.7f);
		if (att.distanceTo(p) < 6) {
			hurt(p, att, a, v("bone_armor_retaliate") * a.power);
			SpellDamage.knock(att, p.position(), 0.35, 0.1);
		}
		gain(p, v("bone_essence_per_shard"));
		if (a.slot <= 0) {
			p.removeEffect(MobEffects.DAMAGE_RESISTANCE);
			a.fadeOut(3);
			sound(l, p.position(), SoundEvents.SHIELD_BREAK, 1f, 0.6f);
		}
	}

	/** Splinter storm: bone shards rise and circle you, then fire one after another at the foes around. */
	static boolean storm(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int n = ti("bone_storm_shards") * (sovereign(p) ? 2 : 1);
		for (int i = 0; i < n; i++) {
			BoneEntity s = BoneEntity.spawn(l, BoneEntity.SHARD, p, p.position().add(0, 1.2, 0), 1f, 160);
			s.setYRot(0);
			s.slot = i;
			s.wait = 14 + i * (n > 10 ? 2 : 3);
			s.power = power;
		}
		BoneFx.send(l, BoneFx.SUMMON, p.position().add(0, 1, 0), 0.8f);
		sound(l, p.position(), SoundEvents.BONE_BLOCK_BREAK, 1.2f, 1.2f);
		sound(l, p.position(), SoundEvents.SKELETON_AMBIENT, 1f, 1.4f);
		return true;
	}

	/** Impaling row: spikes of bone burst out of the ground one after another along a line ahead of you. */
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
			Vec3 side = new Vec3(-dir.z, 0, dir.x).scale((l.random.nextDouble() - 0.5) * 0.6);
			pillar(l, p, new Vec3(at.x, y, at.z).add(side), size, v("bone_impale") * power, false, 3 + k * 2, false);
		}
		sound(l, p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 0.5f, 1.6f);
		return true;
	}

	/** Sovereigns, by player. */
	private static final Map<UUID, BoneEntity> SOVEREIGNS = new HashMap<>();

	public static boolean sovereign(ServerPlayer p) {
		BoneEntity e = SOVEREIGNS.get(p.getUUID());
		return e != null && e.isAlive();
	}

	/**
	 * Ascension of the Bone Sovereign (mastery): for bone_sovereign_ticks your body turns to bone (BoneBodyLayer): a crown
	 * of floating fangs, a mantle of spines, skeletal wings, two rings of orbiting bone. The glaive grows and every blow
	 * raises spikes, every spell is greater, essence floods back, and bone formations keep erupting under your foes.
	 */
	static boolean sovereign(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int life = ti("bone_sovereign_ticks");
		BoneEntity old = SOVEREIGNS.remove(p.getUUID());
		if (old != null && old.isAlive()) old.discard();
		BoneEntity e = BoneEntity.spawn(l, BoneEntity.SOVEREIGN, p, p.position(), 1f, life);
		e.follow = true;
		e.power = power;
		SOVEREIGNS.put(p.getUUID(), e);
		p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, life, 0, false, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, life, 1, false, false, true));
		p.setDeltaMovement(p.getDeltaMovement().add(0, 0.35, 0));
		p.hurtMarked = true;
		Vec3 at = ground(l, p.position());
		// the ascension tears a ring of bone out of the ground round you
		for (int k = 0; k < 8; k++) {
			double a = k * Math.PI / 4;
			pillar(l, p, at.add(Math.cos(a) * 3.4, 0, Math.sin(a) * 3.4), 0.75f, v("bone_sovereign_formation") * power, true, 8 + (k % 2) * 3, false);
		}
		BoneEntity cr = BoneEntity.spawn(l, BoneEntity.CRACKS, p, at, 3.5f, 80);
		cr.setYRot(l.random.nextFloat() * 360);
		BoneFx.send(l, BoneFx.CROWN, p.position().add(0, 2.2, 0), 1.6f);
		Net.shake(l, p.position(), 20, 0.25f, 10);
		sound(l, p.position(), SoundEvents.WITHER_SPAWN, 0.6f, 0.6f);
		sound(l, p.position(), SoundEvents.BELL_RESONATE, 1.5f, 0.5f);
		sound(l, p.position(), SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.8f, 0.5f);
		sound(l, p.position(), SoundEvents.BONE_BLOCK_BREAK, 2f, 0.4f);
		return true;
	}

	/** Bone wings (secret): skeletal wings carry you up and let you glide; sneak in the air to dive down as a spike. */
	static boolean wings(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int life = ti("bone_wings_ticks");
		BoneEntity e = BoneEntity.spawn(l, BoneEntity.WINGS, p, p.position(), 1f, life);
		e.follow = true;
		e.power = power;
		Vec3 f = Targeting.flat(p.getLookAngle()).normalize().scale(0.7);
		p.setDeltaMovement(f.x, 1.15, f.z);
		p.hurtMarked = true;
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, life, 0, false, false, true));
		BoneFx.send(l, BoneFx.SUMMON, p.position().add(0, 1.4, 0), 0.9f);
		sound(l, p.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.2f, 1.2f);
		sound(l, p.position(), SoundEvents.BONE_BLOCK_PLACE, 1.2f, 0.8f);
		return true;
	}

	/** Bone sentinel (secret): a spine column with a horned skull tears up out of the ground and shoots shards at your foes. */
	static boolean sentinel(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 at = ground(l, Targeting.lookPoint(p, v("bone_sentinel_range")));
		BoneEntity e = BoneEntity.spawn(l, BoneEntity.SENTINEL, p, at, 1f, ti("bone_sentinel_ticks"));
		e.setYRot(p.getYRot());
		e.yRotO = e.getYRot();
		e.power = power;
		e.wait = 20;
		BoneEntity cr = BoneEntity.spawn(l, BoneEntity.CRACKS, p, at, 2f, 60);
		cr.setYRot(l.random.nextFloat() * 360);
		erupt(l, at, 1.4f);
		sound(l, at, SoundEvents.WITHER_SKELETON_AMBIENT, 1.5f, 0.5f);
		return true;
	}

	// ---------------------------------------------------------------- shards

	/** Fires a shard from where it is toward the nearest foe it can find (or along dir when there is none). */
	static void fire(ServerLevel l, ServerPlayer p, BoneEntity s, Vec3 dir, double range) {
		LivingEntity prey = Targeting.around(p, s.position(), range).stream().filter(x -> !friend(p, x))
				.min(Comparator.comparingDouble(x -> x.distanceToSqr(s))).orElse(null);
		s.prey = prey == null ? -1 : prey.getId();
		Vec3 to = prey == null ? dir : mid(prey).subtract(s.position());
		s.velocity = to.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : to.normalize().scale(1.3);
		s.wait = 0;
		sound(l, s.position(), SoundEvents.SKELETON_SHOOT, 0.8f, 1.2f + l.random.nextFloat() * 0.3f);
	}

	static BoneEntity shot(ServerLevel l, ServerPlayer p, Vec3 from, float power, double range) {
		BoneEntity s = BoneEntity.spawn(l, BoneEntity.SHARD, p, from, 1f, 80);
		s.setYRot(0);
		s.power = power;
		fire(l, p, s, p.getLookAngle(), range);
		return s;
	}

	static void shardTick(ServerLevel l, BoneEntity e, ServerPlayer p, int t) {
		if (e.wait > 0) {
			// circling the caster, a ring that tightens and rises before it fires
			double a = t * 0.32 + e.slot * Math.PI * 2 / 8, r = 1.7 - Math.min(0.4, t * 0.01), h = 1.1 + (e.slot % 2) * 0.45 + Math.sin(t * 0.3 + e.slot) * 0.12;
			e.setPos(p.position().add(Math.cos(a) * r, h, Math.sin(a) * r));
			if (--e.wait == 0) fire(l, p, e, p.getLookAngle(), 18);
			return;
		}
		if (e.velocity.lengthSqr() < 1e-4) fire(l, p, e, p.getLookAngle(), 18);
		Entity prey = e.prey >= 0 ? l.getEntity(e.prey) : null;
		if (prey instanceof LivingEntity pl && pl.isAlive()) {
			Vec3 want = mid(pl).subtract(e.position()).normalize().scale(1.3);
			e.velocity = e.velocity.scale(0.7).add(want.scale(0.3)).normalize().scale(1.3);
		}
		Vec3 pos = e.position(), next = pos.add(e.velocity);
		for (LivingEntity v : Targeting.around(p, pos.add(e.velocity.scale(0.5)), 1.0)) {
			if (friend(p, v) || !e.hit.add(v.getId())) continue;
			hurt(p, v, e, v("bone_shard") * e.power);
			SpellDamage.knock(v, pos, 0.15, 0.05);
			shatter(l, mid(v), 0.35f);
			e.discard();
			return;
		}
		if (l.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() != HitResult.Type.MISS) {
			shatter(l, pos, 0.3f);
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
			case BoneEntity.SHARD -> shardTick(l, e, p, t);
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
				if (t % 20 == 0) l.sendParticles(CRIMSON, c.x, c.y + 1.5, c.z, 3, 0.4, 0.6, 0.4, 0.01);
			}
			case BoneEntity.ARMOR -> {
				if (ARMORS.get(p.getUUID()) != e) e.discard();
			}
			case BoneEntity.SOVEREIGN -> {
				p.fallDistance = 0;
				int every = Math.max(10, ti("bone_sovereign_formation_ticks"));
				if (t > 20 && t % every == 0) {
					// bone formations: a crown of spikes erupts round the nearest foe
					LivingEntity f = Targeting.around(p, p.position(), 12).stream().filter(x -> !friend(p, x))
							.min(Comparator.comparingDouble(x -> x.distanceToSqr(p))).orElse(null);
					if (f != null) {
						pillar(l, p, f.position(), 0.8f, v("bone_sovereign_formation") * e.power, true, 4, true);
						for (int k = 0; k < 4; k++) {
							double a = k * Math.PI / 2 + l.random.nextDouble() * 0.6;
							pillar(l, p, f.position().add(Math.cos(a) * 1.7, 0, Math.sin(a) * 1.7), 0.55f, v("bone_sovereign_formation") * 0.5f * e.power, true, 6 + k, false);
						}
					}
				}
				if (t % 40 == 0) sound(l, p.position(), SoundEvents.SKELETON_AMBIENT, 0.5f, 0.4f);
			}
			case BoneEntity.WINGS -> wingsTick(l, e, p, t);
			case BoneEntity.SENTINEL -> {
				if (t < 14) return; // still rising
				if (--e.wait > 0) return;
				LivingEntity f = Targeting.around(p, e.position(), v("bone_sentinel_radius")).stream().filter(x -> !friend(p, x))
						.min(Comparator.comparingDouble(x -> x.distanceToSqr(e))).orElse(null);
				if (f == null) { e.wait = 10; return; }
				e.wait = ti("bone_sentinel_fire_ticks");
				Vec3 skull = e.position().add(0, 2.7, 0);
				Vec3 to = f.position().subtract(e.position());
				e.setYRot((float) (Math.atan2(-to.x, to.z) * 180 / Math.PI));
				BoneEntity s = shot(l, p, skull.add(to.normalize().scale(0.6)), e.power * v("bone_sentinel_shot_multiplier"), v("bone_sentinel_radius") + 2);
				s.prey = f.getId();
				l.sendParticles(CRIMSON, skull.x, skull.y, skull.z, 4, 0.2, 0.2, 0.2, 0.01);
			}
			default -> {}
		}
	}

	static void wingsTick(ServerLevel l, BoneEntity e, ServerPlayer p, int t) {
		p.fallDistance = 0;
		switch (e.wait) {
			case 0 -> { // gliding
				if (t > 8 && p.isShiftKeyDown() && !p.onGround()) {
					e.wait = 1;
					p.removeEffect(MobEffects.SLOW_FALLING);
					sound(l, p.position(), SoundEvents.PHANTOM_SWOOP, 1.5f, 0.6f);
					Net.pose(p, Pose.THRUST.ordinal(), 30, "bone_impale");
				} else if (t > 12 && p.onGround()) e.fadeOut(4);
				else if (t % 14 == 0) sound(l, p.position(), SoundEvents.ENDER_DRAGON_FLAP, 0.5f, 1.4f);
			}
			case 1 -> { // diving, point first
				Vec3 look = p.getLookAngle();
				Vec3 dir = new Vec3(look.x, Math.min(look.y, -0.65), look.z).normalize();
				p.setDeltaMovement(dir.scale(1.8));
				p.hurtMarked = true;
				l.sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 1, p.getZ(), 6, 0.3, 0.5, 0.3, 0.02);
				if (p.onGround() || p.horizontalCollision || t >= e.life() - 2) { dive(l, p, e.power); e.wait = 2; e.fadeOut(3); }
			}
			default -> {}
		}
	}

	/** The wings' dive lands: a blast of bone and a ring of spikes where you struck. */
	static void dive(ServerLevel l, ServerPlayer p, float power) {
		Vec3 at = ground(l, p.position());
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		float r = v("bone_wings_dive_radius");
		for (LivingEntity v : Targeting.around(p, at.add(0, 0.5, 0), r)) {
			if (friend(p, v)) continue;
			hurt(p, v, p, v("bone_wings_dive") * power);
			SpellDamage.knock(v, at, 0.6, 0.45);
		}
		BoneEntity cr = BoneEntity.spawn(l, BoneEntity.CRACKS, p, at, r * 0.7f, 70);
		cr.setYRot(l.random.nextFloat() * 360);
		for (int k = 0; k < 6; k++) {
			double a = k * Math.PI / 3;
			pillar(l, p, at.add(Math.cos(a) * 2.6, 0, Math.sin(a) * 2.6), 0.6f, v("bone_wings_dive") * 0.4f * power, true, 2 + k, false);
		}
		erupt(l, at, 1.5f);
		Net.pose(p, Pose.SLAM.ordinal(), 12, "bone_sentinel");
		Net.shake(l, at, 20, 0.35f, 10);
		sound(l, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.7f);
	}

	static void onEnd(ServerLevel l, BoneEntity e, Entity owner) {
		ServerPlayer p = owner instanceof ServerPlayer sp ? sp : null;
		switch (e.kind()) {
			case BoneEntity.PILLAR -> {
				shatter(l, e.position().add(0, 1.2 * e.size(), 0), e.size());
				// splintering bone (passive): the spike bursts into shards that seek the foes around
				if (p != null && !e.echo && MagicState.get(p).unlocked.contains("bone_p_splinter"))
					for (int k = 0; k < 3; k++) shot(l, p, e.position().add(0, 1.5 * e.size() + k * 0.3, 0), v("bone_splinter_multiplier"), 10);
			}
			case BoneEntity.PRISON -> {
				if (e.target() != null) PRISONS.remove(e.target().getId(), e);
				Vec3 c = e.position().add(0, 1.2, 0);
				shatter(l, c, 1.2f);
				if (p != null) {
					for (LivingEntity v : Targeting.around(p, c, 3)) if (!friend(p, v)) hurt(p, v, e, v("bone_prison_burst") * e.power);
					gain(p, v("bone_essence_per_shard"));
				}
			}
			case BoneEntity.ARMOR -> {
				if (p != null) ARMORS.remove(p.getUUID(), e);
				shatter(l, e.position().add(0, 1.2, 0), 1f);
			}
			case BoneEntity.SOVEREIGN -> {
				if (p != null) SOVEREIGNS.remove(p.getUUID(), e);
				shatter(l, e.position().add(0, 1.5, 0), 1.8f);
				sound(l, e.position(), SoundEvents.SKELETON_DEATH, 1.5f, 0.5f);
			}
			case BoneEntity.WINGS -> {
				if (p != null && e.wait == 0 && !p.onGround()) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false, true));
				shatter(l, e.position().add(0, 1.5, 0), 0.8f);
			}
			case BoneEntity.SENTINEL -> {
				shatter(l, e.position().add(0, 1.5, 0), 1.6f);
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
		PRISONS.values().removeIf(e -> !e.isAlive());
		ARMORS.values().removeIf(e -> !e.isAlive());
		SOVEREIGNS.values().removeIf(e -> !e.isAlive());
	}
}
