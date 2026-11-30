package com.maxi.paths.nature;

import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.paths.earth.EarthSkills;
import com.maxi.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A hand of moss, grass and leaves that grows out of the ground under a creature, closes its
 * fingers round it and holds it up. While the owner keeps holding the skill the hand follows their
 * aim; on release it hurls the creature where they look. The mastery variant is a giant fist that
 * rises and slams down.
 */
public class GrassHandEntity extends Entity {
	public static final int GROW = 0, HOLD = 1, SINK = 2, SLAM = 3;
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(GrassHandEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(GrassHandEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(GrassHandEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> CURL = SynchedEntityData.defineId(GrassHandEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(GrassHandEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Vector3f> PALM = SynchedEntityData.defineId(GrassHandEntity.class, EntityDataSerializers.VECTOR3);

	private int phaseAge;
	private float power = 1;
	private Vec3 slamAt;

	public GrassHandEntity(EntityType<? extends GrassHandEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static GrassHandEntity grab(ServerLevel l, ServerPlayer owner, LivingEntity target, float power) {
		GrassHandEntity h = new GrassHandEntity(ModEntities.GRASS_HAND, l);
		BlockPos g = Targeting.ground(l, target.getX(), target.getY(), target.getZ());
		Vec3 base = g == null ? target.position() : Vec3.atBottomCenterOf(g.above());
		h.setPos(base);
		h.entityData.set(OWNER, owner.getId());
		h.entityData.set(TARGET, target.getId());
		h.entityData.set(SCALE, Math.max(1f, Math.max(target.getBbWidth(), target.getBbHeight() * 0.6f) / 0.9f));
		h.entityData.set(PALM, base.subtract(0, 0.5, 0).toVector3f());
		h.power = power;
		l.addFreshEntity(h);
		EarthSkills.waveRing(l, owner, base, 2, 0, 0.4f);
		l.playSound(null, BlockPos.containing(base), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.5f, 0.6f);
		l.playSound(null, BlockPos.containing(base), SoundEvents.BIG_DRIPLEAF_TILT_DOWN, SoundSource.PLAYERS, 1.5f, 0.6f);
		return h;
	}

	/** Mastery: a giant closed fist rises behind the point and slams it. */
	public static GrassHandEntity titan(ServerLevel l, ServerPlayer owner, Vec3 at, float power) {
		GrassHandEntity h = new GrassHandEntity(ModEntities.GRASS_HAND, l);
		Vec3 dir = Targeting.flat(at.subtract(owner.position()));
		Vec3 base = at.subtract(dir.scale(5));
		BlockPos g = Targeting.ground(l, base.x, at.y + 1, base.z);
		if (g != null) base = Vec3.atBottomCenterOf(g.above());
		h.setPos(base);
		h.entityData.set(OWNER, owner.getId());
		h.entityData.set(TARGET, -1);
		h.entityData.set(PHASE, SLAM);
		h.entityData.set(SCALE, 2.6f);
		h.entityData.set(CURL, 1f);
		h.entityData.set(PALM, base.subtract(0, 1, 0).toVector3f());
		h.slamAt = at;
		h.power = power;
		l.addFreshEntity(h);
		EarthSkills.waveRing(l, owner, base, 3, 0, 0.5f);
		Net.shake(l, base, 30, 0.5f, 20);
		l.playSound(null, BlockPos.containing(base), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 2.5f, 0.4f);
		return h;
	}

	public int owner() { return entityData.get(OWNER); }
	public int target() { return entityData.get(TARGET); }
	public int phase() { return entityData.get(PHASE); }
	public float curl() { return entityData.get(CURL); }
	public float scale() { return entityData.get(SCALE); }
	public Vec3 palm() { return new Vec3(entityData.get(PALM)); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(OWNER, -1);
		b.define(TARGET, -1);
		b.define(PHASE, GROW);
		b.define(CURL, 0f);
		b.define(SCALE, 1f);
		b.define(PALM, new Vector3f());
	}

	private void phase(int p) { entityData.set(PHASE, p); phaseAge = 0; }

	private static float smooth(float k) { k = Math.max(0, Math.min(1, k)); return k * k * (3 - 2 * k); }

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel l)) return;
		phaseAge++;
		Entity o = l.getEntity(owner());
		Entity te = target() >= 0 ? l.getEntity(target()) : null;
		LivingEntity t = te instanceof LivingEntity le && le.isAlive() ? le : null;
		Vec3 base = position();
		float s = scale();
		switch (phase()) {
			case GROW -> {
				if (t == null || !(o instanceof ServerPlayer)) { phase(SINK); return; }
				Vec3 under = t.position().subtract(0, 0.15 * s, 0);
				Vec3 from = base.subtract(0, 0.6, 0);
				entityData.set(PALM, from.lerp(under.add(0, 0.25, 0), smooth(phaseAge / 7f)).toVector3f());
				entityData.set(CURL, smooth((phaseAge - 4) / 6f));
				if (phaseAge >= 4) hold(t);
				if (phaseAge >= 10) phase(HOLD);
			}
			case HOLD -> {
				MagicData d = o instanceof ServerPlayer sp ? MagicState.get(sp) : null;
				if (t == null || d == null) { phase(SINK); return; }
				boolean held = MagicServer.channelling((ServerPlayer) o);
				int maxHold = d.unlocked.contains("nature_p_grip") ? 140 : 90;
				if (!held || phaseAge > maxHold) { throwTarget(l, (ServerPlayer) o, t, d); phase(SINK); return; }
				// the hand follows the owner's aim, within reach of its roots
				double reach = d.unlocked.contains("nature_p_grip") ? 7 : 5;
				Vec3 want = Targeting.lookPoint(o, 14);
				Vec3 off = want.subtract(base);
				if (off.length() > reach) off = off.normalize().scale(reach);
				if (off.y < 1.5 * s) off = new Vec3(off.x, 1.5 * s, off.z);
				Vec3 palm = palm().lerp(base.add(off), 0.18);
				entityData.set(PALM, palm.toVector3f());
				hold(t);
				if (phaseAge % 20 == 0) SpellDamage.hurt(t, this, o, PathType.NATURE, 1.5f * power);
				if (phaseAge % 15 == 0) l.playSound(null, t.blockPosition(), SoundEvents.AZALEA_LEAVES_STEP, SoundSource.PLAYERS, 1f, 0.6f);
			}
			case SLAM -> {
				Vec3 up = base.add(Targeting.flat(slamAt == null ? Vec3.ZERO : slamAt.subtract(base)).scale(1.5)).add(0, 6.5, 0);
				Vec3 at = slamAt == null ? base : slamAt;
				if (phaseAge <= 14) entityData.set(PALM, base.subtract(0, 1, 0).lerp(up, smooth(phaseAge / 14f)).toVector3f());
				else {
					float k = smooth((phaseAge - 14) / 4f);
					entityData.set(PALM, up.lerp(at.add(0, 0.6 * s, 0), k).toVector3f());
					if (phaseAge == 18) {
						for (LivingEntity v : Targeting.around(o == null ? this : o, at, 4.5)) {
							SpellDamage.hurt(v, this, o, PathType.NATURE, (float) com.maxi.Config.dmg("nature_titan") * power);
							SpellDamage.knock(v, at, 1.0, 0.9);
						}
						EarthSkills.waveRing(l, o == null ? this : o, at, 6, 0, 0.8f);
						Net.shake(l, at, 40, 1.4f, 25);
						Fx.debris(l, at.add(0, 0.5, 0), Blocks.MOSS_BLOCK.defaultBlockState(), 30, 2);
						l.playSound(null, BlockPos.containing(at), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 3f, 0.5f);
						l.playSound(null, BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.5f, 0.6f);
					}
					if (phaseAge >= 26) phase(SINK);
				}
			}
			default -> {
				entityData.set(CURL, Math.max(0, curl() - 0.2f));
				entityData.set(PALM, palm().lerp(base.subtract(0, 1.5 * s, 0), 0.12).toVector3f());
				if (phaseAge > 16) discard();
			}
		}
	}

	private void hold(LivingEntity t) {
		Vec3 p = palm().add(0, 0.15 * scale(), 0);
		t.setDeltaMovement(Vec3.ZERO);
		t.fallDistance = 0;
		if (t instanceof ServerPlayer sp) sp.teleportTo(p.x, p.y, p.z);
		else t.moveTo(p.x, p.y, p.z, t.getYRot(), t.getXRot());
		t.hurtMarked = true;
	}

	private void throwTarget(ServerLevel l, ServerPlayer o, LivingEntity t, MagicData d) {
		Vec3 look = o.getLookAngle();
		double force = d.unlocked.contains("nature_p_grip") ? 2.6 : 2.0;
		t.setDeltaMovement(look.scale(force).add(0, 0.35, 0));
		t.hurtMarked = true;
		l.playSound(null, t.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.5f, 0.7f);
		float pw = power;
		// slam damage when the thrown creature hits the ground or a wall
		Scheduler.repeat(3, 1, 60, i -> {
			if (!t.isAlive()) return false;
			if (t.onGround() || t.horizontalCollision) {
				SpellDamage.hurt(t, o, o, PathType.NATURE, (6 + (float) t.getDeltaMovement().length() * 4) * pw);
				Fx.debris(l, t.position(), Blocks.DIRT.defaultBlockState(), 14, 0.5);
				l.playSound(null, t.blockPosition(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 1.2f, 0.8f);
				return false;
			}
			t.fallDistance = 0;
			return true;
		});
	}

	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
