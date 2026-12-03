package com.maxi.paths.mirror;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * One test piece of chrome for the dev demos (/maxi demo show mirror_chrome, mirror_chrome_hole; MirrorDoublesDemo): a Mirror model
 * (puddle, disc, blade ...) or, for shape PLAYER, the owner's own image in a mirror standing in front of them. Not living, not saved;
 * it is drawn by MirrorShowRenderer in the chrome material, with the form front and the liquid-ness that its slot in the row gives
 * it (the row steps from a hard blade to flowing metal and from half formed to whole). It removes itself after a few minutes.
 */
public class MirrorShowEntity extends Entity implements GeoEntity {
	/** The shapes, in the order of the row. Each is the model geo/mirror_NAME (PLAYER: the owner's mirror image). */
	public static final String[] SHAPES = {"puddle", "disc", "blade", "panel", "wall", "lance", "arm_blade", "splash", "player"};
	public static final int PLAYER = 8;
	/** How far the mirror of a PLAYER piece is from the owner at spawn: the image stands where this entity does. */
	public static final double MIRROR_DISTANCE = 6.0;
	/** The life of a piece in ticks. */
	private static final int LIFE = 6000;

	private static final EntityDataAccessor<Integer> SHAPE = SynchedEntityData.defineId(MirrorShowEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(MirrorShowEntity.class, EntityDataSerializers.INT);
	/** Where in the form cycle this piece starts (0..1), and the ripple (0 hard .. 1 flowing). */
	private static final EntityDataAccessor<Float> PHASE = SynchedEntityData.defineId(MirrorShowEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> LIQUID = SynchedEntityData.defineId(MirrorShowEntity.class, EntityDataSerializers.FLOAT);
	/** Holes on (the mastery body test). */
	private static final EntityDataAccessor<Boolean> HOLES = SynchedEntityData.defineId(MirrorShowEntity.class, EntityDataSerializers.BOOLEAN);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public MirrorShowEntity(EntityType<? extends MirrorShowEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	public int shape() { return entityData.get(SHAPE); }
	public int ownerId() { return entityData.get(OWNER); }
	public float phase() { return entityData.get(PHASE); }
	public float liquid() { return entityData.get(LIQUID); }
	public boolean holes() { return entityData.get(HOLES); }

	/** Sets the piece up right after creating it. */
	public MirrorShowEntity setup(int shape, int ownerId, float phase, float liquid, boolean holes) {
		entityData.set(SHAPE, shape);
		entityData.set(OWNER, ownerId);
		entityData.set(PHASE, phase);
		entityData.set(LIQUID, liquid);
		entityData.set(HOLES, holes);
		return this;
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide && tickCount > LIFE) discard();
	}

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(IDLE)));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(SHAPE, 0);
		b.define(OWNER, -1);
		b.define(PHASE, 0f);
		b.define(LIQUID, 0.4f);
		b.define(HOLES, false);
	}

	/** The wall and the lance are wide, and the player image stands off to the side of its mirror. */
	@Override
	public net.minecraft.world.phys.AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(4.0, 2.5, 4.0); }

	@Override public boolean isPickable() { return false; }
	@Override public boolean isPushable() { return false; }
	@Override public boolean isAttackable() { return false; }
	@Override public boolean hurt(DamageSource source, float amount) { return false; }
	@Override public boolean isInvulnerableTo(DamageSource source) { return true; }
	@Override public boolean canUsePortal(boolean allowPassengers) { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
