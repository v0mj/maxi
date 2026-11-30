package com.maxi.paths.fluid;

import com.maxi.fx.Fx;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Targeting;
import com.maxi.paths.earth.FlyingBlockEntity;
import com.maxi.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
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
 * A ball of real water or lava pulled out of the world: rises out of its pool, hangs behind its
 * owner, swings over the shoulder and flies. Drawn with the animated fluid textures.
 */
public class FluidOrbEntity extends Projectile {
	public static final int WATER = 0, LAVA = 1;
	public static final int IDLE = 0, RISING = 1, CHARGE = 2, FLY = 3;
	private static final EntityDataAccessor<Integer> FLUID = SynchedEntityData.defineId(FluidOrbEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(FluidOrbEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SLOT = SynchedEntityData.defineId(FluidOrbEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> SIDE = SynchedEntityData.defineId(FluidOrbEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(FluidOrbEntity.class, EntityDataSerializers.FLOAT);

	private int modeAge, chargeTicks, life = 80;
	private double pendingSpeed;
	private float damage = 6, burn = 4;
	private boolean explode;
	private Vec3 from;

	public FluidOrbEntity(EntityType<? extends FluidOrbEntity> type, Level level) {
		super(type, level);
	}

	public static FluidOrbEntity create(ServerLevel l, Entity owner, int fluid, Vec3 at, int mode, float slot, float size) {
		FluidOrbEntity o = new FluidOrbEntity(ModEntities.FLUID_ORB, l);
		o.setOwner(owner);
		o.setPos(at);
		o.from = at;
		o.entityData.set(FLUID, fluid);
		o.entityData.set(MODE, mode);
		o.entityData.set(SLOT, slot);
		o.entityData.set(SIZE, size);
		l.addFreshEntity(o);
		return o;
	}

	/** A falling or thrown orb straight away (lava rain, giant fireball). */
	public static FluidOrbEntity thrown(ServerLevel l, Entity owner, int fluid, Vec3 at, Vec3 vel, float size, float damage, float burn, boolean explode) {
		FluidOrbEntity o = create(l, owner, fluid, at, FLY, 0, size);
		o.setDeltaMovement(vel);
		o.damage = damage;
		o.burn = burn;
		o.explode = explode;
		return o;
	}

	public void charge(int ticks, float side, double speed, float damage, float burn) {
		entityData.set(MODE, CHARGE);
		entityData.set(SIDE, side);
		chargeTicks = ticks;
		pendingSpeed = speed;
		this.damage = damage;
		this.burn = burn;
		from = position();
		modeAge = 0;
	}

	public int fluid() { return entityData.get(FLUID); }
	public int mode() { return entityData.get(MODE); }
	public float slot() { return entityData.get(SLOT); }
	public float side() { return entityData.get(SIDE); }
	public float size() { return entityData.get(SIZE); }
	public boolean lava() { return fluid() == LAVA; }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(FLUID, WATER);
		b.define(MODE, IDLE);
		b.define(SLOT, 0f);
		b.define(SIDE, 1f);
		b.define(SIZE, 0.45f);
	}

	private static float smooth(float k) {
		k = Math.max(0, Math.min(1, k));
		return k * k * (3 - 2 * k);
	}

	/** Angle of an idle orb on the band that circles its owner. */
	public static double ringAngle(double time, float slot) {
		return slot * Math.PI * 2 + time * 0.035;
	}

	/** Idle orbs are pieces of a band of fluid circling the owner at waist height. */
	public static Vec3 idlePos(Vec3 owner, float yaw, float h, double time, float slot) {
		double a = ringAngle(time, slot);
		return owner.add(Math.cos(a) * 1.25, h * 0.45 + Math.sin(time * 0.08 + slot * 6) * 0.08, Math.sin(a) * 1.25);
	}

	@Override
	public void tick() {
		super.tick();
		modeAge++;
		if (mode() != FLY) {
			if (!(level() instanceof ServerLevel l)) return;
			Entity o = getOwner();
			if (o == null || !o.isAlive() || o.level() != level()) { discard(); return; }
			Vec3 idle = idlePos(o.position(), o.getYRot(), o.getBbHeight(), l.getGameTime(), slot());
			switch (mode()) {
				case RISING -> {
					Vec3 f = from == null ? position() : from;
					Vec3 up = new Vec3(f.x, Math.max(f.y + 1.2, o.getY() + 0.6), f.z);
					setPos(modeAge <= 6 ? f.lerp(up, smooth(modeAge / 6f)) : up.lerp(idle, smooth((modeAge - 6) / 7f)));
					if (modeAge >= 13) entityData.set(MODE, IDLE);
				}
				case CHARGE -> {
					Vec3 sh = com.maxi.paths.SpellProjectile.shoulder(o, side()).subtract(0, 0.2, 0);
					setPos((from == null ? position() : from).lerp(sh, smooth(modeAge / 5f)));
					if (modeAge >= chargeTicks) {
						Vec3 dir = Targeting.lookPoint(o, 64).subtract(position()).normalize();
						entityData.set(MODE, FLY);
						setDeltaMovement(dir.scale(pendingSpeed));
						l.playSound(null, blockPosition(), lava() ? SoundEvents.FIRECHARGE_USE : SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 0.8f, 1.1f);
					}
				}
				default -> setPos(idle);
			}
			if (mode() != FLY) setDeltaMovement(Vec3.ZERO);
			return;
		}
		Vec3 v = getDeltaMovement();
		if (level() instanceof ServerLevel l) {
			if (--life <= 0) { splash(l, position()); return; }
			setDeltaMovement(v.add(0, -0.025, 0));
			HitResult r = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
			if (r.getType() != HitResult.Type.MISS) { onHit(r); if (isRemoved()) return; }
			if (isInWater() && lava()) { splash(l, position()); return; }
		} else {
			if (lava()) {
				if (random.nextInt(2) == 0) level().addParticle(ParticleTypes.DRIPPING_LAVA, getX(), getY(), getZ(), 0, 0, 0);
				if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.1, getZ(), 0, 0.02, 0);
			}
		}
		setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return super.canHitEntity(e) && SpellDamage.canHit(getOwner(), e) && !(e instanceof FluidOrbEntity);
	}

	@Override
	protected void onHitEntity(EntityHitResult r) {
		if (!(level() instanceof ServerLevel l) || !(r.getEntity() instanceof LivingEntity t)) return;
		Entity owner = getOwner();
		PathType path = PathType.WATER;
		SpellDamage.hurt(t, this, owner, path, damage);
		SpellDamage.knock(t, position(), lava() ? 0.3 : 0.9, 0.25);
		if (lava()) t.igniteForSeconds(burn);
		else t.clearFire();
		splash(l, r.getLocation());
	}

	@Override
	protected void onHitBlock(BlockHitResult r) {
		if (level() instanceof ServerLevel l) splash(l, r.getLocation());
	}

	private void splash(ServerLevel l, Vec3 at) {
		if (explode) {
			l.explode(this, getOwner() == null ? null : l.damageSources().explosion(this, getOwner()), null, at.x, at.y, at.z, 2.5f * size(), true, Level.ExplosionInteraction.NONE);
		}
		if (lava()) {
			Fx.send(l, ParticleTypes.LAVA, at, (int) (6 * size() + 3), 0.3 * size(), 0);
			Fx.send(l, ParticleTypes.LARGE_SMOKE, at, 3, 0.2, 0.02);
			l.playSound(null, BlockPos.containing(at), SoundEvents.LAVA_POP, SoundSource.PLAYERS, 1f, 0.8f);
		} else {
			FluidFxEntity.splash(l, at, size(), Vec3.ZERO, false);
			l.playSound(null, BlockPos.containing(at), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.9f, 1.1f);
		}
		discard();
	}

	@Override public boolean isPickable() { return false; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
}
