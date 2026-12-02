package com.maxi.paths.sound;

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
 * Visual-only sound effects, one GeckoLib model each (blockbench/sound_*.bbmodel from tools/gen_sound_models.js), drawn
 * glowing by the client SoundRenderer. kind picks model, clip and colours; size is the radius (or scale) in blocks; target
 * is an entity the effect stays on (the overlord's crown, the fist's rings), yOff its height above that entity's feet.
 * The facing (yaw / pitch, degrees, Minecraft convention) orients directional kinds (the travelling boom, the impact cone).
 * A velocity given at spawn moves the effect in a straight line on server and clients alike (the travelling boom).
 */
public class SoundFxEntity extends Entity implements GeoEntity {
	/** RINGS: the travelling sonic boom (concentric rings along the flight line). SHOCK: the directional impact cone.
	 *  COMPRESS: rings collapsing into a point (gathering at the hand, the start of Frequency Break). GROUND: a flat pressure
	 *  ring racing out over the ground (fist, quake waves). CAGE: the acoustic prison. SIGIL: the quake's resonance circle.
	 *  OVERLORD: the mastery crown, orbit rings, bracers and fragments (on target). ARM: vibrating rings round the fist (on
	 *  target, uses the rings model). PULSE: the frequency pulse sphere expanding. */
	public static final int RINGS = 0, SHOCK = 1, COMPRESS = 2, GROUND = 3, CAGE = 4, SIGIL = 5, OVERLORD = 6, ARM = 7, PULSE = 8;
	/** Model file (geo/sound_<model>.geo.json) per kind. */
	public static final String[] MODEL = {"rings", "shock", "compress", "ground", "cage", "sigil", "overlord", "rings", "pulse"};

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SoundFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(SoundFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(SoundFxEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(SoundFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> YOFF = SynchedEntityData.defineId(SoundFxEntity.class, EntityDataSerializers.FLOAT);
	/** Collapse: the clip "end" plays (the cage breaking, the crown fading) from this tick on (-1: not yet). */
	private static final EntityDataAccessor<Integer> END_AT = SynchedEntityData.defineId(SoundFxEntity.class, EntityDataSerializers.INT);

	private static final RawAnimation LOOP_CLIP = RawAnimation.begin().thenPlay("form").thenLoop("loop");
	private static final RawAnimation END_CLIP = RawAnimation.begin().thenPlayAndHold("end");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public SoundFxEntity(EntityType<? extends SoundFxEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static SoundFxEntity spawn(ServerLevel l, int kind, Vec3 at, int life, float size, int target) {
		return spawn(l, kind, at, life, size, target, 0, 0, 0, Vec3.ZERO);
	}

	public static SoundFxEntity spawn(ServerLevel l, int kind, Vec3 at, int life, float size, int target, float yOff, float yaw, float pitch, Vec3 velocity) {
		SoundFxEntity e = new SoundFxEntity(ModEntities.SOUND_FX, l);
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
		b.define(KIND, RINGS);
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
