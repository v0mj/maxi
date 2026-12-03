package com.maxi.paths.time;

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
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Visual-only time effects, one GeckoLib model each (blockbench/time_*.bbmodel from tools/gen_time_shatter.js).
 * kind picks model, clip and colours (client TimeRenderer); size is the radius in blocks; target is an entity the
 * effect stays on (stasis prisms, echo shards, ...), yOff its height above that entity's feet.
 */
public class TimeFxEntity extends Entity implements GeoEntity {
	public static final int SLOW = 0, STOP = 1, STASIS = 2, GEARS = 3, REWIND = 4, ECHO = 5, RIFT = 6, HASTE = 7,
			FORESIGHT = 8, AGE = 9, DILATION = 10, DOME = 11;
	/** Model file (geo/time_<model>.geo.json) per kind. */
	public static final String[] MODEL = {"pane_dome", "shatter_star", "prism", "streak", "reassemble", "orbit_shards", "crack", "orbit_shards", "orbit_shards", "reassemble", "pane_dome", "pane_dome"};

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(TimeFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(TimeFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(TimeFxEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(TimeFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> YOFF = SynchedEntityData.defineId(TimeFxEntity.class, EntityDataSerializers.FLOAT);

	/** The shards snap out (3 ticks), then the model loops (REWIND: flies the other way round); the last 6 ticks it shatters away. */
	private static final RawAnimation LOOP_CLIP = RawAnimation.begin().then("rise", Animation.LoopType.PLAY_ONCE).then("loop", Animation.LoopType.LOOP);
	private static final RawAnimation REWIND_CLIP = RawAnimation.begin().then("rise", Animation.LoopType.PLAY_ONCE).then("rewind", Animation.LoopType.LOOP);
	private static final RawAnimation END_CLIP = RawAnimation.begin().then("end", Animation.LoopType.PLAY_ONCE);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public TimeFxEntity(EntityType<? extends TimeFxEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static TimeFxEntity spawn(ServerLevel l, int kind, Vec3 at, int life, float size, int target) {
		return spawn(l, kind, at, life, size, target, 0, 0);
	}

	public static TimeFxEntity spawn(ServerLevel l, int kind, Vec3 at, int life, float size, int target, float yOff, float yaw) {
		TimeFxEntity e = new TimeFxEntity(ModEntities.TIME_FX, l);
		e.setPos(at);
		e.setYRot(yaw);
		e.yRotO = yaw;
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
	/** Ends the effect a few ticks from now (lets it shrink away). */
	public void fadeOut() { entityData.set(LIFE, Math.min(life(), tickCount + 6)); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, SLOW);
		b.define(LIFE, 100);
		b.define(SIZE, 4f);
		b.define(TARGET, -1);
		b.define(YOFF, 0f);
	}

	@Override
	public void tick() {
		super.tick();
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
		// rise, then loop (the rewinding reassembly plays its "rewind" clip), then end
		controllers.add(new AnimationController<>(this, "main", 0, s ->
				s.setAndContinue(life() - tickCount <= 6 ? END_CLIP : kind() == REWIND ? REWIND_CLIP : LOOP_CLIP)));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
