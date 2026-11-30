package com.maxi.paths.blood;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.registry.ModEffects;
import com.maxi.registry.ModEntities;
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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/**
 * A blood leech: flies (or crawls) to a creature, latches on and drinks. Every second it drains a
 * little health and pumps the blood back to its owner. Hemorrhage makes all latched leeches burst
 * for damage that grows with how much they drank.
 */
public class LeechEntity extends Projectile {
	public static final int FLY = 0, LATCHED = 1;
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(LeechEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> HOST = SynchedEntityData.defineId(LeechEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> FAT = SynchedEntityData.defineId(LeechEntity.class, EntityDataSerializers.FLOAT);

	private int life = (int) com.maxi.Config.dmg("blood_leech_lifetime_ticks"), latchedFor;
	private float drank, power = 1;
	private double ox, oy, oz;

	public LeechEntity(EntityType<? extends LeechEntity> type, Level level) {
		super(type, level);
	}

	public static LeechEntity throwAt(ServerLevel l, Entity owner, Vec3 from, Vec3 vel, float power) {
		LeechEntity e = new LeechEntity(ModEntities.LEECH, l);
		e.setOwner(owner);
		e.setPos(from);
		e.setDeltaMovement(vel);
		e.power = power;
		l.addFreshEntity(e);
		return e;
	}

	/** Spawned straight onto a host (Leech Carapace counter, Leech Flood). */
	public static LeechEntity onto(ServerLevel l, Entity owner, LivingEntity host, float power) {
		LeechEntity e = throwAt(l, owner, host.position().add(0, host.getBbHeight() * 0.6, 0), Vec3.ZERO, power);
		e.latch(host);
		return e;
	}

	public int state() { return entityData.get(STATE); }
	public int host() { return entityData.get(HOST); }
	public float fat() { return entityData.get(FAT); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(STATE, FLY);
		b.define(HOST, -1);
		b.define(FAT, 0f);
	}

	private void latch(LivingEntity t) {
		entityData.set(STATE, LATCHED);
		entityData.set(HOST, t.getId());
		double a = random.nextDouble() * Math.PI * 2;
		double r = t.getBbWidth() * 0.5 + 0.02;
		ox = Math.cos(a) * r;
		oz = Math.sin(a) * r;
		oy = t.getBbHeight() * (0.3 + random.nextDouble() * 0.5);
		latchedFor = 0;
		setDeltaMovement(Vec3.ZERO);
		level().playSound(null, t.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 1.2f, 0.6f);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel l)) {
			if (state() == FLY) {
				Vec3 v = getDeltaMovement();
				setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
			}
			return;
		}
		if (--life <= 0) { drop(l); return; }
		if (state() == LATCHED) {
			Entity he = l.getEntity(host());
			if (!(he instanceof LivingEntity h) || !h.isAlive()) { drop(l); return; }
			setPos(h.getX() + ox, h.getY() + oy, h.getZ() + oz);
			setYRot((float) Math.toDegrees(Math.atan2(ox, -oz)));
			latchedFor++;
			if (latchedFor % Math.max(1, (int) com.maxi.Config.dmg("blood_leech_drink_interval_ticks")) == 0) drink(l, h);
			return;
		}
		Vec3 v = getDeltaMovement().add(0, -0.045, 0);
		setDeltaMovement(v.scale(0.98));
		HitResult r = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
		if (r instanceof EntityHitResult eh && eh.getEntity() instanceof LivingEntity t) { latch(t); return; }
		if (r.getType() == HitResult.Type.BLOCK) {
			// on the ground it crawls to the nearest creature within reach, or dries up
			LivingEntity near = l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3), x -> canHitEntity(x)).stream()
					.min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
			if (near != null) setDeltaMovement(near.position().add(0, 0.6, 0).subtract(position()).normalize().scale(0.5).add(0, 0.25, 0));
			else { drop(l); return; }
		}
		setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
		if (v.horizontalDistanceSqr() > 1e-4) setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
	}

	private void drink(ServerLevel l, LivingEntity h) {
		Entity owner = getOwner();
		float bite = (float) com.maxi.Config.dmg("blood_leech_bite_per_second") * power;
		if (!SpellDamage.hurt(h, this, owner, PathType.BLOOD, bite)) return;
		BloodSkills.bleed(h, owner, 1, 60);
		drank += bite;
		entityData.set(FAT, Math.min(1f, drank / 12f));
		Fx.bloodSplash(l, position(), 2, 0.08);
		if (owner instanceof ServerPlayer p) {
			MagicData d = MagicState.get(p);
			if (d.has(PathType.BLOOD)) {
				d.blood = Math.min(d.maxBlood(), d.blood + (float) com.maxi.Config.dmg("blood_leech_blood_per_bite"));
				d.dirty = true;
				if (d.unlocked.contains("blood_p_leech")) p.heal((float) com.maxi.Config.dmg("blood_leech_heal_per_bite"));
			}
		}
		if (latchedFor % 40 == 0) l.playSound(null, h.blockPosition(), SoundEvents.HONEY_DRINK, SoundSource.PLAYERS, 0.7f, 0.5f);
	}

	/** Hemorrhage: pop, dealing damage scaled by what it drank. Returns true if it was latched. */
	public boolean burst(ServerLevel l, float power) {
		Entity he = state() == LATCHED ? l.getEntity(host()) : null;
		Vec3 at = position();
		if (he instanceof LivingEntity h) {
			SpellDamage.hurt(h, this, getOwner(), PathType.BLOOD, ((float) com.maxi.Config.dmg("blood_leech_burst_base") + drank * (float) com.maxi.Config.dmg("blood_leech_burst_per_drank")) * power);
			if (ModEffects.canBleed(h)) BloodSkills.bleed(h, getOwner(), 2, 120);
		}
		Fx.bloodSplash(l, at, 16, 0.35);
		l.playSound(null, net.minecraft.core.BlockPos.containing(at), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.3f, 0.7f);
		discard();
		return he != null;
	}

	private void drop(ServerLevel l) {
		Fx.bloodSplash(l, position(), 5, 0.1);
		discard();
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return super.canHitEntity(e) && e instanceof LivingEntity le && ModEffects.canBleed(le) && SpellDamage.canHit(getOwner(), e);
	}

	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 96 * 96; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
