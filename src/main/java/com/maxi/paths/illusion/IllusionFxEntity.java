package com.maxi.paths.illusion;

import com.maxi.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Visual-only illusion constructs, one GeckoLib model each (blockbench/illusion_*.bbmodel from tools/gen_illusion_models.js),
 * drawn by the client IllusionRenderer: glass surfaces translucent lavender, silver frames, a bright sheen that sweeps the
 * mirrors. kind picks model and clip; size is the radius (or scale) in blocks; target is an entity the effect stays on (the
 * crown, the mark), yOff its height above that entity's feet; yaw / pitch orient directional kinds.
 */
public class IllusionFxEntity extends Entity implements GeoEntity {
	/** SHARDS: mirror fragments bursting out or folding together (clone formation, shattering). FOLD: a tall mirror pane that
	 *  folds shut where you vanish and unfolds where you appear (Phantom Step). PRISON: the ring of floating mirror panels (size =
	 *  radius). CROWN: the mastery's floating mirror crown, orbiting fragments and eye glints (on target). SIGIL: the mark of
	 *  Reality Misdirection, a geometric mirror rune turning over the target (on target). SHATTER: the prison breaking apart. */
	public static final int SHARDS = 0, FOLD = 1, PRISON = 2, CROWN = 3, SIGIL = 4, SHATTER = 5;
	/** Model file (geo/illusion_<model>.geo.json) per kind. */
	public static final String[] MODEL = {"shards", "fold", "prison", "crown", "sigil", "shards"};

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(IllusionFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(IllusionFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(IllusionFxEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(IllusionFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> YOFF = SynchedEntityData.defineId(IllusionFxEntity.class, EntityDataSerializers.FLOAT);
	/** Collapse: the clip "end" plays (the cage breaking, the crown fading) from this tick on (-1: not yet). */
	private static final EntityDataAccessor<Integer> END_AT = SynchedEntityData.defineId(IllusionFxEntity.class, EntityDataSerializers.INT);

	private static final RawAnimation LOOP_CLIP = RawAnimation.begin().thenPlay("form").thenLoop("loop");
	private static final RawAnimation END_CLIP = RawAnimation.begin().thenPlayAndHold("end");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public IllusionFxEntity(EntityType<? extends IllusionFxEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static IllusionFxEntity spawn(ServerLevel l, int kind, Vec3 at, int life, float size, int target) {
		return spawn(l, kind, at, life, size, target, 0, 0, 0, Vec3.ZERO);
	}

	public static IllusionFxEntity spawn(ServerLevel l, int kind, Vec3 at, int life, float size, int target, float yOff, float yaw, float pitch, Vec3 velocity) {
		IllusionFxEntity e = new IllusionFxEntity(ModEntities.ILLUSION_FX, l);
		e.setPos(at);
		e.setYRot(yaw);
		e.yRotO = yaw;
		e.setXRot(pitch);
		e.xRotO = pitch;
		e.setDeltaMovement(velocity);
		e.entityData.set(KIND, kind);
		e.entityData.set(LIFE, life);
		e.entityData.set(SIZE, size);
		e.entityData.set(TARGET, target);
		e.entityData.set(YOFF, yOff);
		l.addFreshEntity(e);
		return e;
	}

	public int kind() { return entityData.get(KIND); }
	public int life() { return entityData.get(LIFE); }
	public float size() { return entityData.get(SIZE); }
	public int target() { return entityData.get(TARGET); }
	public float yOff() { return entityData.get(YOFF); }
	public int endAt() { return entityData.get(END_AT); }
	public void setSize(float s) { entityData.set(SIZE, s); }

	/** Ends the effect a few ticks from now (lets it shrink away) and stops it travelling. */
	public void fadeOut() {
		entityData.set(LIFE, Math.min(life(), tickCount + 6));
		setDeltaMovement(Vec3.ZERO);
	}

	/** Plays the "end" clip (cage collapse, crown fading) and removes the effect after ticks. */
	public void collapse(int ticks) {
		if (endAt() >= 0) return;
		entityData.set(END_AT, tickCount);
		entityData.set(LIFE, tickCount + ticks);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, SHARDS);
		b.define(LIFE, 100);
		b.define(SIZE, 1f);
		b.define(TARGET, -1);
		b.define(YOFF, 0f);
		b.define(END_AT, -1);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = getDeltaMovement();
		if (v.lengthSqr() > 0) setPos(position().add(v));
		if (level().isClientSide) return;
		if (tickCount > life()) { discard(); return; }
		if (target() >= 0) {
			Entity t = level().getEntity(target());
			if (t == null || !t.isAlive()) { discard(); return; }
			setPos(t.position());
		}
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		// every model has "form" (once) then "loop"; collapsing kinds play "end"
		controllers.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(endAt() >= 0 ? END_CLIP : LOOP_CLIP)));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
