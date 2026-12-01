package com.maxi.paths.earth;

import com.maxi.fx.Fx;
import com.maxi.fx.GlowOptions;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

/** A real terrain block torn loose: rises, orbits its owner, then flies as a projectile. */
public class FlyingBlockEntity extends Projectile {
	public static final int ORBIT = 0, FLYING = 1, RISING = 2, CHARGE = 3, SWALLOW = 4;
	private static final EntityDataAccessor<BlockState> STATE = SynchedEntityData.defineId(FlyingBlockEntity.class, EntityDataSerializers.BLOCK_STATE);
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(FlyingBlockEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> OWNER_ID = SynchedEntityData.defineId(FlyingBlockEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SLOT = SynchedEntityData.defineId(FlyingBlockEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> MAGMA = SynchedEntityData.defineId(FlyingBlockEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(FlyingBlockEntity.class, EntityDataSerializers.FLOAT);

	private Vec3 riseFrom;
	private int modeAge;
	private float damage = 6;
	private int flyLife = 80;
	private int chargeTicks;
	private float side = 1;
	private double pendingSpeed;
	private float pendingDamage;
	private boolean pendingMagma;
	private Vec3 chargeFrom;
	private boolean fromGround;
	/** SWALLOW: the black hole it falls into (EventHorizonEntity), where it started, and how long the fall takes. */
	private int holeId = -1, swallowTicks = 14;
	private Vec3 swallowFrom;

	public FlyingBlockEntity(EntityType<? extends FlyingBlockEntity> type, Level level) {
		super(type, level);
	}

	public static FlyingBlockEntity orbiting(ServerLevel level, Entity owner, Vec3 from, BlockState state, float slot) {
		FlyingBlockEntity e = new FlyingBlockEntity(ModEntities.FLYING_BLOCK, level);
		e.setOwner(owner);
		e.setPos(from);
		e.riseFrom = from;
		e.entityData.set(STATE, state);
		e.entityData.set(MODE, RISING);
		e.entityData.set(OWNER_ID, owner.getId());
		e.entityData.set(SLOT, slot);
		level.addFreshEntity(e);
		return e;
	}

	/** A block torn out by Event Horizon: it spirals into the hole, shrinking, and is gone at its core. */
	public static FlyingBlockEntity swallowed(ServerLevel level, Entity owner, Vec3 from, BlockState state, Entity hole, int ticks) {
		FlyingBlockEntity e = new FlyingBlockEntity(ModEntities.FLYING_BLOCK, level);
		e.setOwner(owner);
		e.setPos(from.subtract(0, 0.4, 0));
		e.swallowFrom = e.position();
		e.entityData.set(STATE, state);
		e.entityData.set(MODE, SWALLOW);
		e.entityData.set(OWNER_ID, owner.getId());
		e.entityData.set(SIZE, 0.8f);
		e.holeId = hole.getId();
		e.swallowTicks = ticks;
		level.addFreshEntity(e);
		return e;
	}

	/** A thrown boulder straight away (bosses). */
	public static FlyingBlockEntity thrown(ServerLevel level, Entity owner, Vec3 from, BlockState state, Vec3 velocity, float damage, float size) {
		FlyingBlockEntity e = new FlyingBlockEntity(ModEntities.FLYING_BLOCK, level);
		e.setOwner(owner);
		e.setPos(from);
		e.entityData.set(STATE, state);
		e.entityData.set(MODE, FLYING);
		e.entityData.set(OWNER_ID, owner.getId());
		e.entityData.set(SIZE, size);
		e.damage = damage;
		e.setDeltaMovement(velocity);
		level.addFreshEntity(e);
		return e;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(STATE, Blocks.STONE.defaultBlockState());
		b.define(MODE, ORBIT);
		b.define(OWNER_ID, -1);
		b.define(SLOT, 0f);
		b.define(MAGMA, false);
		b.define(SIZE, 0.8f);
	}

	public BlockState state() { return entityData.get(STATE); }
	public int mode() { return entityData.get(MODE); }
	public int ownerId() { return entityData.get(OWNER_ID); }
	public float slot() { return entityData.get(SLOT); }
	public boolean magma() { return entityData.get(MAGMA); }
	public float size() { return entityData.get(SIZE); }
	public boolean orbiting() { return mode() == ORBIT || mode() == RISING; }

	/**
	 * Where an idle block hangs: in a fan behind the owner's back, following where they look.
	 * Shared by server and client renderer so it stays smooth. Returns the block's centre.
	 */
	public static Vec3 orbitPos(Vec3 owner, float yawDeg, float ownerHeight, double time, float slot) {
		double yaw = Math.toRadians(yawDeg);
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
		Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
		double a = Math.toRadians((slot - 0.5) * 150);
		int row = ((int) (slot * 997)) % 2;
		Vec3 dir = fwd.scale(-Math.cos(a)).add(right.scale(Math.sin(a)));
		double bob = Math.sin(time * 0.05 + slot * 11) * 0.07;
		return owner.add(dir.scale(1.05 + row * 0.35)).add(0, ownerHeight * 0.62 + row * 0.55 + Math.cos(a) * 0.15 + bob, 0);
	}

	/**
	 * The block swings round behind its owner, hangs over their shoulder for a moment, then fires
	 * at wherever the owner is aiming at that instant.
	 */
	public void charge(int ticks, float side, double speed, float damage, boolean magma) {
		entityData.set(MODE, CHARGE);
		entityData.set(MAGMA, magma);
		chargeTicks = ticks;
		this.side = side;
		pendingSpeed = speed;
		pendingDamage = damage;
		pendingMagma = magma;
		chargeFrom = position();
		Entity o = getOwner();
		fromGround = o != null && chargeFrom.y < o.getY() + 0.8;
		if (fromGround) chargeTicks = Math.max(chargeTicks, 14);
		modeAge = 0;
		EarthOrbit.forget(this);
	}

	private static float smooth(float k) {
		k = Math.max(0, Math.min(1, k));
		return k * k * (3 - 2 * k);
	}

	/** Two-phase path: rise straight up clear of the ground (6 ticks), then glide to the target (6 ticks). */
	private Vec3 liftThen(Vec3 from, Vec3 target, int age, Entity owner) {
		double clearY = Math.max(from.y + 1.3, (owner == null ? from.y : owner.getY()) + 0.6);
		Vec3 lifted = new Vec3(from.x, clearY, from.z);
		if (age <= 6) return from.lerp(lifted, smooth(age / 6f));
		return lifted.lerp(target, smooth((age - 6) / 6f));
	}

	private Vec3 hoverPoint(Entity owner) {
		Vec3 flat = com.maxi.magic.Targeting.flat(owner.getLookAngle());
		Vec3 right = new Vec3(-flat.z, 0, flat.x);
		double bob = Math.sin((tickCount + getId()) * 0.35) * 0.08;
		return owner.position().subtract(flat.scale(0.9)).add(right.scale(side * 1.0)).add(0, owner.getBbHeight() + 0.35 + bob, 0);
	}

	public void launch(Vec3 target, double speed, float damage, boolean magma) {
		Vec3 c = position().add(0, size() / 2, 0);
		Vec3 dir = target.subtract(c).normalize();
		entityData.set(MODE, FLYING);
		entityData.set(MAGMA, magma);
		this.damage = damage;
		setDeltaMovement(dir.scale(speed));
		modeAge = 0;
		EarthOrbit.forget(this);
	}

	@Override
	public void tick() {
		super.tick();
		modeAge++;
		if (level() instanceof ServerLevel l) {
			Entity owner = getOwner();
			if (mode() == SWALLOW) {
				Entity hole = l.getEntity(holeId);
				if (!(hole instanceof com.maxi.paths.shadow.EventHorizonEntity h) || h.ended()) { shatter(l, position()); return; }
				float k = Math.min(1f, modeAge / (float) swallowTicks), ease = k * k * (3 - 2 * k);
				Vec3 core = h.corePos().subtract(0, 0.4 * (1 - k), 0);
				// a spiral fall: it swings round the core as it closes in
				Vec3 to = core.subtract(swallowFrom), side = new Vec3(-to.z, 0, to.x).normalize();
				double swing = Math.sin(k * Math.PI) * (0.9 + 0.12 * to.length()) * (1 - k * 0.5);
				setPos(swallowFrom.lerp(core, ease).add(side.scale(swing)));
				entityData.set(SIZE, 0.8f * (1 - 0.8f * k));
				setDeltaMovement(Vec3.ZERO);
				if (k >= 1) {
					// swallowed: a few crumbs at the core, no full break cloud (a hole eats many of these)
					l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, state()), core.x, core.y, core.z, 3, 0.1, 0.1, 0.1, 0.02);
					discard();
				}
				return;
			}
			if (mode() == CHARGE) {
				if (owner == null || !owner.isAlive() || owner.level() != level()) { shatter(l, position()); return; }
				Vec3 hover = hoverPoint(owner).subtract(0, size() / 2, 0);
				Vec3 from = chargeFrom == null ? position() : chargeFrom;
				if (fromGround) setPos(liftThen(from, hover, modeAge, owner));
				else {
					float k = Math.min(1f, modeAge / 5f);
					setPos(from.lerp(hover, k * k * (3 - 2 * k)));
				}
				setDeltaMovement(Vec3.ZERO);
				if (modeAge >= chargeTicks) {
					Vec3 aim = com.maxi.magic.Targeting.lookPoint(owner, 48).add(random.nextGaussian() * 0.25, random.nextGaussian() * 0.2, random.nextGaussian() * 0.25);
					launch(aim, pendingSpeed, pendingDamage, pendingMagma);
					l.playSound(null, blockPosition(), net.minecraft.sounds.SoundEvents.BREEZE_SHOOT, net.minecraft.sounds.SoundSource.PLAYERS, 0.9f, 0.6f + random.nextFloat() * 0.3f);
				}
				return;
			}
			if (mode() != FLYING) {
				if (owner == null || !owner.isAlive() || owner.level() != level()) { shatter(l, position()); return; }
				double t = l.getGameTime();
				Vec3 target = orbitPos(owner.position(), owner.getYRot(), owner.getBbHeight(), t, slot()).subtract(0, size() / 2, 0);
				if (mode() == RISING) {
					if (riseFrom == null) riseFrom = position();
					setPos(liftThen(riseFrom, target, modeAge, owner));
					if (modeAge >= 14) entityData.set(MODE, ORBIT);
				} else setPos(target);
				setDeltaMovement(Vec3.ZERO);
				return;
			}
			if (--flyLife <= 0) { shatter(l, position()); return; }
			setDeltaMovement(getDeltaMovement().add(0, -0.02, 0));
			HitResult r = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
			if (r.getType() != HitResult.Type.MISS) { onHit(r); if (isRemoved()) return; }
		} else if (mode() == FLYING) trail();
		if (mode() == FLYING) {
			Vec3 v = getDeltaMovement();
			setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
		}
	}

	private void trail() {
		Vec3 p = position().add(0, size() / 2, 0);
		if (tickCount % 3 == 0) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state()), p.x, p.y, p.z, 0, 0, 0);
		if (tickCount % 4 == 0) level().addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, state()), p.x, p.y, p.z, 0, 0, 0);
		if (magma()) {
			level().addParticle(new GlowOptions(ModParticles.GLOW, 0xFF8A2A, 0.5f, 10, 0), p.x, p.y, p.z, 0, 0, 0);
			if (tickCount % 2 == 0) level().addParticle(ParticleTypes.FLAME, p.x, p.y, p.z, 0, 0.02, 0);
		}
	}

	/** Harder blocks hit harder: dirt ~0.8x, stone ~1.1x, deepslate ~1.45x, obsidian ~3.1x. */
	public static float hardness(BlockState s) {
		float h = Math.max(0, s.getBlock().defaultDestroyTime());
		return (float) (0.55 + 0.45 * (Math.log(1 + h) / Math.log(2)));
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return super.canHitEntity(e) && SpellDamage.canHit(getOwner(), e) && !(e instanceof FlyingBlockEntity);
	}

	@Override
	protected void onHitEntity(EntityHitResult r) {
		if (!(level() instanceof ServerLevel l) || !(r.getEntity() instanceof LivingEntity t)) return;
		float hard = hardness(state());
		SpellDamage.hurt(t, this, getOwner(), PathType.EARTH, damage * hard + (magma() ? (float) com.maxi.Config.dmg("earth_magma_bonus") : 0));
		SpellDamage.knock(t, position(), 0.5 + 0.25 * hard, 0.3);
		if (hard > 2f) l.playSound(null, t.blockPosition(), net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 0.6f);
		if (magma()) t.igniteForSeconds(4);
		shatter(l, r.getLocation());
	}

	@Override
	protected void onHitBlock(BlockHitResult r) {
		if (level() instanceof ServerLevel l) {
			// big boulders also clip anything standing next to the impact
			if (size() > 1.2f) for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.8), e -> SpellDamage.canHit(getOwner(), e))) {
				SpellDamage.hurt(t, this, getOwner(), PathType.EARTH, damage * 0.6f);
				SpellDamage.knock(t, position(), 0.8, 0.4);
			}
			shatter(l, r.getLocation());
		}
	}

	public void shatter(ServerLevel l, Vec3 at) {
		l.levelEvent(2001, BlockPos.containing(at), net.minecraft.world.level.block.Block.getId(state()));
		if (magma()) Fx.burst(l, at, 0xFF7A20, 10, 0.3, 0.3f);
		l.playSound(null, at.x, at.y, at.z, state().getSoundType().getBreakSound(), SoundSource.PLAYERS, 1.2f, 0.7f);
		EarthOrbit.forget(this);
		discard();
	}

	@Override public boolean isPickable() { return false; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
}
