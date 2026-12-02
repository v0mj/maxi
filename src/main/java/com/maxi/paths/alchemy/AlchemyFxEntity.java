package com.maxi.paths.alchemy;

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
 * Visual-only alchemy constructs, one GeckoLib model each (blockbench/alchemy_*.bbmodel from tools/gen_alchemy_models.js),
 * drawn by the client AlchemyRenderer: glass translucent, liquids in the colour of their element, brass and iron solid, glowing
 * bits bright. kind picks model and clip; size is the radius (or scale) in blocks; target is an entity the effect stays on (the
 * stone over the alchemist, a statue shell round a petrified foe, the homunculus beside its master), yOff its height above that
 * entity's feet. element (0 acid, 1 flame, 2 frost, 3 volatile, -1 none) tints the liquid.
 */
public class AlchemyFxEntity extends Entity implements GeoEntity {
	/** CAULDRON: the witch's cauldron, bubbling and steaming. CIRCLE: a transmutation circle on the ground (size = radius).
	 *  STONE: the Philosopher's Stone hovering over the alchemist with its rings (on target). STATUE: a cracked stone shell closing
	 *  round a petrified creature (on target, size = its height). PUDDLE: a spreading pool of reacting liquid (burning slime,
	 *  acid; size = radius). HOMUNCULUS: the little glass flask-creature at its master's side (on target). CLOUD: the acid rain
	 *  cloud (size = radius). */
	public static final int CAULDRON = 0, CIRCLE = 1, STONE = 2, STATUE = 3, PUDDLE = 4, HOMUNCULUS = 5, CLOUD = 6;
	/** Model file (geo/alchemy_<model>.geo.json) per kind. */
	public static final String[] MODEL = {"cauldron", "circle", "stone", "statue", "puddle", "homunculus", "cloud"};

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(AlchemyFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(AlchemyFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(AlchemyFxEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(AlchemyFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> YOFF = SynchedEntityData.defineId(AlchemyFxEntity.class, EntityDataSerializers.FLOAT);
	/** Collapse: the clip "end" plays (the cage breaking, the crown fading) from this tick on (-1: not yet). */
	private static final EntityDataAccessor<Integer> ELEMENT = SynchedEntityData.defineId(AlchemyFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> END_AT = SynchedEntityData.defineId(AlchemyFxEntity.class, EntityDataSerializers.INT);

	private static final RawAnimation LOOP_CLIP = RawAnimation.begin().thenPlay("form").thenLoop("loop");
	private static final RawAnimation END_CLIP = RawAnimation.begin().thenPlayAndHold("end");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public AlchemyFxEntity(EntityType<? extends AlchemyFxEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static AlchemyFxEntity spawn(ServerLevel l, int kind, Vec3 at, int life, float size, int target) {
		return spawn(l, kind, at, life, size, target, 0, 0, 0, Vec3.ZERO);
	}

	public static AlchemyFxEntity spawn(ServerLevel l, int kind, Vec3 at, int life, float size, int target, float yOff, float yaw, float pitch, Vec3 velocity) {
		AlchemyFxEntity e = new AlchemyFxEntity(ModEntities.ALCHEMY_FX, l);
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
	public int element() { return entityData.get(ELEMENT); }
	public void setElement(int e) { entityData.set(ELEMENT, e); }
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
		b.define(KIND, CAULDRON);
		b.define(LIFE, 100);
		b.define(SIZE, 1f);
		b.define(TARGET, -1);
		b.define(YOFF, 0f);
		b.define(END_AT, -1);
		b.define(ELEMENT, -1);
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
