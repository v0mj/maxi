package com.maxi.paths.bone;

import com.maxi.net.Net;
import com.maxi.registry.ModEntities;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Skeleton rip (bone_storm): one entity runs the whole execution on its own clock (tickCount, the same on every client
 * within ping), so caster, victim and everyone near see the same thing; the server decides every step.
 *
 *    0 ..  12  GRAB     the caster's claw closes; the victim is dragged in to PULL_DIST before them, facing them
 *   12 ..  40  EXTRACT  the victim arches back; the skeleton (a physical Ragdoll) is dragged out of the chest towards the
 *                       caster, the core first, the limbs trailing after it, with three hard tugs
 *   40         TEAR     the last wrench: the skeleton tears free and flies, the victim's body collapses (damage now)
 *   40 ..      RAGDOLL  pure physics: falls, hits the ground, bounces, settles; asleep once still
 *   64 .. 104  FINISH   the caster's final pose over it; the cutscene (caster and victim cameras) ends at CUT
 *   .. LIFE             the skeleton lies there, then crumbles into a few bones
 * The victim stays helpless (cannot move, fight or cast) until helpless(); the caster is held in place until CUT.
 * Clients: camera, rig clips and drawing from this clock and the joints it sends (Net.RipS2C).
 */
public class SkeletonRipEntity extends Entity {
	public static final int GRAB = 12, TEAR = 40, FINISH = 64, CUT = 104, LIFE = CUT + 200;
	/** How far before the caster the victim is held (blocks, at player size). */
	public static final double PULL_DIST = 2.3;

	private static final EntityDataAccessor<Integer> CASTER = SynchedEntityData.defineId(SkeletonRipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(SkeletonRipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> YAW = SynchedEntityData.defineId(SkeletonRipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DIST = SynchedEntityData.defineId(SkeletonRipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(SkeletonRipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> HELPLESS = SynchedEntityData.defineId(SkeletonRipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TORN = SynchedEntityData.defineId(SkeletonRipEntity.class, EntityDataSerializers.INT);

	/** Running rips by caster and by victim id (server): one at a time each, never two skeletons from one body. */
	private static final Map<Integer, SkeletonRipEntity> BY_ID = new HashMap<>();

	static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.55f, 0.06f, 0.08f), 0.9f);
	static final ItemParticleOption CHARRED = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.CHARCOAL));

	// server only
	private Ragdoll rag;
	private float power = 1;
	private Vec3 anchor = Vec3.ZERO, start = Vec3.ZERO, spot = Vec3.ZERO;
	private boolean mobFrozen;
	private int landedAt = -1, lastClack;

	public SkeletonRipEntity(EntityType<? extends SkeletonRipEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** Whether this entity is caught up in a rip that has not let it go yet (as caster or victim). */
	public static boolean busy(Entity e) {
		SkeletonRipEntity r = BY_ID.get(e.getId());
		return r != null && !r.isRemoved() && (r.casterId() == e.getId() ? r.tickCount < CUT : r.tickCount < r.helpless());
	}

	/** Starts the execution of victim by p. */
	static SkeletonRipEntity start(ServerLevel l, ServerPlayer p, LivingEntity v, float power, int helplessTicks) {
		SkeletonRipEntity e = new SkeletonRipEntity(ModEntities.SKELETON_RIP, l);
		Vec3 to = Ossuary.flatOr(v.position().subtract(p.position()), p.getLookAngle());
		float yaw = (float) (Math.atan2(-to.x, to.z) * Mth.RAD_TO_DEG);
		boolean boss = v instanceof com.maxi.boss.BossBase;
		double dist = v.position().subtract(p.position()).horizontalDistance();
		float size = Mth.clamp(v.getBbHeight() / 1.8f, 0.6f, 2.2f);
		double want = boss ? dist : Math.max(PULL_DIST * Math.max(1, size * 0.9), 1.6);
		e.anchor = p.position();
		e.start = v.position();
		e.spot = p.position().add(to.scale(want)).add(0, v.getY() - p.getY(), 0);
		// never drag it through a wall: then it is ripped where it stands
		if (boss || !l.noCollision(v, v.getBoundingBox().move(e.spot.subtract(v.position())))) { e.spot = v.position(); want = dist; }
		e.power = power;
		e.setPos(e.spot);
		e.entityData.set(CASTER, p.getId());
		e.entityData.set(VICTIM, v.getId());
		e.entityData.set(YAW, yaw);
		e.entityData.set(DIST, (float) want);
		e.entityData.set(SIZE, size);
		e.entityData.set(HELPLESS, TEAR + helplessTicks);
		e.entityData.set(TORN, -1);
		l.addFreshEntity(e);
		BY_ID.put(p.getId(), e);
		BY_ID.put(v.getId(), e);
		// both turn to each other, the caster stays where they stand
		p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, 4f);
		if (v instanceof Mob m && !boss && !m.isNoAi()) { m.setNoAi(true); e.mobFrozen = true; }
		v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, TEAR + helplessTicks, 9, false, false, false));
		v.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, TEAR + helplessTicks, 4, false, false, false));
		if (!(v instanceof ServerPlayer)) v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, TEAR + helplessTicks, 9, false, false, false));
		Ossuary.sound(l, v.position(), SoundEvents.WARDEN_HEARTBEAT, 1.6f, 0.6f);
		Ossuary.sound(l, p.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1f, 0.5f);
		Ossuary.sound(l, v.position(), SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.35f, 1.6f);
		return e;
	}

	public int casterId() { return entityData.get(CASTER); }
	public int victimId() { return entityData.get(VICTIM); }
	public Entity caster() { return level().getEntity(casterId()); }
	public Entity victim() { return level().getEntity(victimId()); }
	/** Way from the caster to the victim (degrees, like an entity's yaw). */
	public float yaw() { return entityData.get(YAW); }
	public float dist() { return entityData.get(DIST); }
	public float size() { return entityData.get(SIZE); }
	/** The victim is helpless until this tick of the clock. */
	public int helpless() { return entityData.get(HELPLESS); }
	/** The tick the skeleton tore free (TEAR, or earlier when the victim was lost), -1 before. */
	public int tornAt() { return entityData.get(TORN); }
	public Vec3 fwd() { float y = yaw() * Mth.DEG_TO_RAD; return new Vec3(-Mth.sin(y), 0, Mth.cos(y)); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(CASTER, -1);
		b.define(VICTIM, -1);
		b.define(YAW, 0f);
		b.define(DIST, (float) PULL_DIST);
		b.define(SIZE, 1f);
		b.define(HELPLESS, TEAR + 100);
		b.define(TORN, -1);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) return;
		ServerLevel l = (ServerLevel) level();
		int t = tickCount;
		ServerPlayer caster = caster() instanceof ServerPlayer sp && sp.isAlive() ? sp : null;
		LivingEntity victim = victim() instanceof LivingEntity le && le.isAlive() && !le.isRemoved() ? le : null;
		boolean torn = tornAt() >= 0;
		if (!torn && caster == null) { discard(); return; } // the caster is gone before the tear: nothing is ripped
		if (!torn && t < GRAB && victim == null) { discard(); return; } // lost before the hand closed on it
		if (!torn && t >= GRAB && victim == null) { tear(l, caster, null); torn = true; }
		if (t >= LIFE) { crumble(l, caster); discard(); return; }

		// hold both where the scene needs them
		if (caster != null && t < CUT && caster.position().distanceToSqr(anchor) > 0.04)
			caster.connection.teleport(anchor.x, anchor.y, anchor.z, caster.getYRot(), caster.getXRot());
		if (victim != null && t < helpless()) {
			float face = yaw() + 180;
			Vec3 at = t < GRAB ? start.lerp(spot, smooth(t / (float) GRAB)) : spot;
			if (t <= GRAB || victim.position().distanceToSqr(at) > 0.02) {
				if (victim instanceof ServerPlayer vp) vp.connection.teleport(at.x, at.y, at.z, face, 0);
				else { victim.moveTo(at.x, at.y, at.z, face, 0); victim.setYHeadRot(face); victim.setYBodyRot(face); }
				victim.setDeltaMovement(Vec3.ZERO);
			}
		}
		if (mobFrozen && t >= helpless()) { if (victim instanceof Mob m) m.setNoAi(false); mobFrozen = false; }

		if (t == GRAB && rag == null) {
			Vec3 back = fwd().scale(-1);
			rag = new Ragdoll(spot, back, size());
		}
		if (rag != null && !torn) {
			// (torn is fresh here: a victim lost this tick has torn it already)
			if (t == TEAR) tear(l, caster, victim);
			else extract(l, t, victim);
		}
		if (rag != null) {
			rag.tick(l);
			if (!rag.asleep && tornAt() >= 0 && t - tornAt() > 160) rag.asleep = true; // never twitch for ever
			setPos(rag.get(Ragdoll.PELVIS));
			if (!rag.asleep || t % 20 == 0) sync();
			landing(l, t);
		}
		fx(l, t, caster, victim);
	}

	private static float smooth(float u) { u = Mth.clamp(u, 0, 1); return u * u * (3 - 2 * u); }

	/** Extraction: the core is dragged out towards the caster with three tugs, the limbs held back in the body. */
	private void extract(ServerLevel l, int t, LivingEntity victim) {
		float u = (t - GRAB) / (float) (TEAR - GRAB);
		Vec3 toCaster = fwd().scale(-1), right = toCaster.cross(new Vec3(0, 1, 0));
		double s = size(), ease = u * u * (3 - 2 * u);
		// slow to start (it stays inside the body at first), each tug drags it further out, the last wrench at TEAR tears it free
		double out = 0.95 * s * Math.pow(ease, 1.5), lift = 0.18 * s * ease;
		for (int tug : new int[]{20, 28, 35}) if (t >= tug && t < tug + 3) out += 0.16 * s * (1 - (t - tug) / 3.0);
		// the held breath before the last wrench: the core strains and trembles in place
		if (t >= 37) out += 0.035 * s * Math.sin(t * 2.7);
		double[] weight = new double[Ragdoll.N];
		weight[Ragdoll.STERNUM] = 1; weight[Ragdoll.NECK] = 0.95; weight[Ragdoll.SH_R] = weight[Ragdoll.SH_L] = 0.9;
		weight[Ragdoll.SKULL] = u < 0.15 ? 0.4 : 0.85; weight[Ragdoll.PELVIS] = 0.65; weight[Ragdoll.HIP_R] = weight[Ragdoll.HIP_L] = 0.6;
		for (int i = 0; i < Ragdoll.N; i++) {
			Vec3 rest = rag.local(spot, toCaster, right, Ragdoll.REST[i][0], Ragdoll.REST[i][1], Ragdoll.REST[i][2]);
			boolean core = weight[i] > 0;
			Vec3 at = core ? rest.add(toCaster.scale(out * weight[i])).add(0, lift * weight[i], 0) : rest;
			rag.pin[i * 3] = at.x; rag.pin[i * 3 + 1] = at.y; rag.pin[i * 3 + 2] = at.z;
			boolean leg = i >= Ragdoll.HIP_R && !core;
			rag.pinK[i] = core ? 0.28 : leg ? 0.16 * (1 - u) : 0.1 * (1 - u) * (1 - u);
		}
	}

	/** The skeleton tears free and flies; the body it leaves behind collapses. */
	private void tear(ServerLevel l, ServerPlayer caster, LivingEntity victim) {
		entityData.set(TORN, tickCount);
		if (rag == null) rag = new Ragdoll(spot, fwd().scale(-1), size());
		java.util.Arrays.fill(rag.pinK, 0);
		// up and back towards the caster, a little to the side the cameras stand on (RipClient.Cam): it comes down before the
		// caster's right foot, in view and clear of their body
		Vec3 toCaster = fwd().scale(-1), side = fwd().cross(new Vec3(0, 1, 0));
		double k = Math.sqrt(size());
		Vec3 base = toCaster.scale(0.04).add(side.scale(0.065)).add(0, 0.26, 0).scale(k);
		for (int i = 0; i < Ragdoll.N; i++) {
			Vec3 v = base;
			// head first, feet trailing: it turns over in the air
			if (i == Ragdoll.SKULL || i == Ragdoll.NECK) v = v.add(toCaster.scale(0.07 * k)).add(0, 0.05 * k, 0);
			if (i == Ragdoll.FT_R || i == Ragdoll.FT_L || i == Ragdoll.KN_R || i == Ragdoll.KN_L) v = v.add(toCaster.scale(-0.05 * k)).add(0, -0.06 * k, 0);
			if (i == Ragdoll.HA_R || i == Ragdoll.HA_L) v = v.add(0, 0.04 * k, 0).add(side.scale((i == Ragdoll.HA_R ? -0.04 : 0.04) * k));
			rag.push(i, v);
		}
		Vec3 chest = rag.get(Ragdoll.STERNUM);
		if (victim != null && caster != null) Ossuary.hurt(caster, victim, this, Ossuary.v("bone_rip") * power);
		if (victim instanceof ServerPlayer vp) ServerPlayNetworking.send(vp, new Net.RippedS2C(helpless() - tickCount));
		l.sendParticles(Ossuary.BONE_BITS, chest.x, chest.y, chest.z, 30, 0.3, 0.4, 0.3, 0.18);
		l.sendParticles(CHARRED, chest.x, chest.y, chest.z, 12, 0.25, 0.3, 0.25, 0.14);
		l.sendParticles(CRIMSON, chest.x, chest.y, chest.z, 14, 0.35, 0.4, 0.35, 0.02);
		l.sendParticles(Ossuary.MOTES, chest.x, chest.y, chest.z, 14, 0.3, 0.35, 0.3, 0.06);
		l.sendParticles(com.maxi.fx.Fx.opt(com.maxi.registry.ModParticles.FLASH, 0xBFEFF2, 3.2f, 6, 0), chest.x, chest.y, chest.z, 1, 0, 0, 0, 0);
		Net.shockwave(l, chest, 32, 0.9f);
		Ossuary.sound(l, chest, SoundEvents.SKELETON_HURT, 2f, 0.5f);
		Ossuary.sound(l, chest, com.maxi.registry.ModSounds.BONE_CRACK, 1.6f, 0.7f);
		Ossuary.sound(l, chest, com.maxi.registry.ModSounds.BONE_RUNE, 1.2f, 0.8f);
		Ossuary.sound(l, chest, SoundEvents.BONE_BLOCK_BREAK, 1.6f, 0.5f);
		Ossuary.sound(l, chest, SoundEvents.WITHER_BREAK_BLOCK, 0.45f, 0.7f);
		Net.shake(l, chest, 10, 0.6f, 6);
	}

	/** Bones clatter on the ground: the first hard landing bursts, later knocks only rattle. */
	private void landing(ServerLevel l, int t) {
		if (tornAt() < 0 || rag.impact < 0.08) return;
		Vec3 at = rag.get(Ragdoll.PELVIS);
		if (landedAt < 0 && rag.impact > 0.18) {
			landedAt = t;
			BlockState under = l.getBlockState(BlockPos.containing(at.x, at.y - 0.3, at.z));
			if (!under.isAir()) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), at.x, at.y, at.z, 18, 0.5, 0.1, 0.5, 0.12);
			l.sendParticles(Ossuary.BONE_BITS, at.x, at.y + 0.1, at.z, 14, 0.4, 0.1, 0.4, 0.12);
			l.sendParticles(CHARRED, at.x, at.y + 0.1, at.z, 8, 0.4, 0.1, 0.4, 0.1);
			l.sendParticles(ParticleTypes.WHITE_ASH, at.x, at.y + 0.2, at.z, 16, 0.6, 0.2, 0.6, 0.02);
			Ossuary.sound(l, at, SoundEvents.BONE_BLOCK_FALL, 1.6f, 0.6f);
			Ossuary.sound(l, at, SoundEvents.SKELETON_HURT, 1.2f, 0.45f);
			l.sendParticles(Ossuary.BONE_BLOCK, at.x, at.y + 0.2, at.z, 6, 0.3, 0.1, 0.3, 0.12);
			Ossuary.sound(l, at, com.maxi.registry.ModSounds.BONE_CRACK, 1.1f, 1.1f);
			Net.shake(l, at, 8, 0.3f, 4);
			Net.shockwave(l, at, 24, 0.45f);
		} else if (t - lastClack > 3) {
			lastClack = t;
			Ossuary.sound(l, at, SoundEvents.SKELETON_STEP, (float) Math.min(1.2, rag.impact * 5), 0.7f + random.nextFloat() * 0.3f);
		}
	}

	/** Sounds and particles along the clock. */
	private void fx(ServerLevel l, int t, ServerPlayer caster, LivingEntity victim) {
		if (victim != null && t < TEAR) {
			Vec3 c = victim.position().add(0, victim.getBbHeight() * 0.62, 0).add(fwd().scale(-0.25));
			if (t >= GRAB && t % 2 == 0) l.sendParticles(Ossuary.BONE_BITS, c.x, c.y, c.z, 1, 0.15, 0.2, 0.15, 0.05);
			// the tether: a thin stream of spectral motes from the caster's claw into the chest, drawn back towards the caster
			if (t >= GRAB && caster != null) {
				Vec3 hand = caster.position().add(0, 1.35 * size(), 0).add(fwd().scale(0.75)).add(fwd().cross(new Vec3(0, 1, 0)).scale(-0.3));
				Vec3 back = hand.subtract(c);
				for (int k = 0; k < 3; k++) {
					double u = random.nextDouble();
					Vec3 at = c.add(back.scale(u)).add((random.nextDouble() - 0.5) * 0.06, (random.nextDouble() - 0.5) * 0.06, (random.nextDouble() - 0.5) * 0.06);
					Vec3 dir = back.normalize();
					l.sendParticles(Ossuary.MOTES, at.x, at.y, at.z, 0, dir.x, dir.y, dir.z, 0.05);
				}
			}
			if (t >= GRAB && t % 5 == 0) l.sendParticles(CRIMSON, c.x, c.y, c.z, 2, 0.2, 0.3, 0.2, 0);
			if (t == GRAB) {
				Ossuary.sound(l, c, SoundEvents.SKELETON_AMBIENT, 1.6f, 0.5f);
				Ossuary.sound(l, c, SoundEvents.SOUL_ESCAPE.value(), 1.4f, 0.6f);
				Ossuary.sound(l, c, com.maxi.registry.ModSounds.BONE_SUMMON, 1.1f, 1f);
				l.sendParticles(Ossuary.MOTES, c.x, c.y, c.z, 8, 0.25, 0.3, 0.25, 0.03);
			}
			for (int tug : new int[]{20, 28, 35}) if (t == tug) {
				Ossuary.sound(l, c, SoundEvents.BONE_BLOCK_BREAK, 1.3f, 0.5f + random.nextFloat() * 0.2f);
				Ossuary.sound(l, c, com.maxi.registry.ModSounds.BONE_CRACK, 1.2f, 0.8f + random.nextFloat() * 0.2f);
				Net.shake(l, c, 6, 0.15f, 3);
				Ossuary.sound(l, c, SoundEvents.WARDEN_HEARTBEAT, 1.4f, 0.7f);
				l.sendParticles(Ossuary.BONE_BITS, c.x, c.y, c.z, 8, 0.2, 0.25, 0.2, 0.12);
				l.sendParticles(CHARRED, c.x, c.y, c.z, 3, 0.2, 0.25, 0.2, 0.08);
			}
		}
		if (t == FINISH && caster != null) {
			Vec3 h = caster.position().add(0, 1.2, 0);
			Ossuary.sound(l, h, SoundEvents.SOUL_ESCAPE.value(), 1.2f, 0.5f);
			Ossuary.sound(l, h, SoundEvents.SKELETON_DEATH, 0.8f, 0.6f);
			l.sendParticles(ParticleTypes.WHITE_ASH, h.x, h.y, h.z, 20, 0.4, 0.5, 0.4, 0.02);
		}
		if (rag != null && tornAt() >= 0 && t < CUT && t % 4 == 0) {
			Vec3 at = rag.get(Ragdoll.STERNUM);
			l.sendParticles(ParticleTypes.WHITE_ASH, at.x, at.y + 0.1, at.z, 2, 0.3, 0.1, 0.3, 0.01);
		}
	}

	/** At the end of its time the skeleton falls apart into a few bones. */
	private void crumble(ServerLevel l, ServerPlayer caster) {
		if (rag == null) return;
		Vec3 at = rag.get(Ragdoll.STERNUM);
		Ossuary.shatter(l, at, 1.2f * size());
		for (int k = 0; k < 3; k++) {
			var it = new net.minecraft.world.entity.item.ItemEntity(l, at.x, at.y + 0.2, at.z, new ItemStack(Items.BONE));
			it.setDeltaMovement((random.nextDouble() - 0.5) * 0.2, 0.2, (random.nextDouble() - 0.5) * 0.2);
			l.addFreshEntity(it);
		}
		if (caster != null) Ossuary.gain(caster, Ossuary.v("bone_essence_per_shard"));
	}

	/** Sends the joints to everyone who can see the skeleton. */
	private void sync() {
		float[] p = new float[Ragdoll.N * 3];
		Vec3 o = position();
		for (int i = 0; i < Ragdoll.N; i++) {
			p[i * 3] = (float) (rag.x[i * 3] - o.x);
			p[i * 3 + 1] = (float) (rag.x[i * 3 + 1] - o.y);
			p[i * 3 + 2] = (float) (rag.x[i * 3 + 2] - o.z);
		}
		Net.RipS2C msg = new Net.RipS2C(getId(), o.x, o.y, o.z, rag.asleep, p);
		for (ServerPlayer sp : PlayerLookup.tracking(this)) ServerPlayNetworking.send(sp, msg);
	}

	@Override
	public void remove(RemovalReason reason) {
		BY_ID.values().removeIf(r -> r == this);
		if (mobFrozen && victim() instanceof Mob m) m.setNoAi(false);
		mobFrozen = false;
		super.remove(reason);
	}

	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 96 * 96; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}

	/** Server stop: per-player and per-entity state keyed by game time or entity id must not leak into the next world. */
	public static void clearState() { BY_ID.clear(); }
}
