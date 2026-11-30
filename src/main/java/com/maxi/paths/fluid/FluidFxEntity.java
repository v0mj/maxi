package com.maxi.paths.fluid;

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
import org.joml.Vector3f;

/**
 * Visual-only fluid shapes drawn with the animated water/lava textures:
 * STREAM (a flowing jet to an end point), WAVE (a travelling wall), BUBBLE (sphere around a target),
 * COLUMN (geyser), VORTEX (spinning whirlpool).
 */
public class FluidFxEntity extends Entity {
	public static final int STREAM = 1, WAVE = 2, BUBBLE = 3, COLUMN = 4, VORTEX = 5, SPLASH = 6;

	/** A burst of micro-cubes; dir biases it into a spray, steam makes it pale. */
	public static void splash(ServerLevel l, Vec3 at, float size, Vec3 dir, boolean steam) {
		spawn(l, FluidOrbEntity.WATER, SPLASH, at, 14, size, steam ? 1 : 0, dir, -1);
	}
	private static final EntityDataAccessor<Integer> FLUID = SynchedEntityData.defineId(FluidFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(FluidFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(FluidFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(FluidFxEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(FluidFxEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(FluidFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Vector3f> VEC = SynchedEntityData.defineId(FluidFxEntity.class, EntityDataSerializers.VECTOR3);

	public FluidFxEntity(EntityType<? extends FluidFxEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** vec: STREAM = end point offset, WAVE = velocity per tick. target: BUBBLE/STREAM follow this entity (or -1). */
	public static FluidFxEntity spawn(ServerLevel l, int fluid, int kind, Vec3 at, int life, float size, float height, Vec3 vec, int target) {
		FluidFxEntity e = new FluidFxEntity(ModEntities.FLUID_FX, l);
		e.setPos(at);
		e.entityData.set(FLUID, fluid);
		e.entityData.set(KIND, kind);
		e.entityData.set(LIFE, life);
		e.entityData.set(SIZE, size);
		e.entityData.set(HEIGHT, height);
		e.entityData.set(VEC, vec.toVector3f());
		e.entityData.set(TARGET, target);
		if (kind == WAVE) e.setYRot((float) Math.toDegrees(Math.atan2(-vec.x, vec.z)));
		l.addFreshEntity(e);
		return e;
	}

	public int fluid() { return entityData.get(FLUID); }
	public int kind() { return entityData.get(KIND); }
	public int life() { return entityData.get(LIFE); }
	public float size() { return entityData.get(SIZE); }
	public float height() { return entityData.get(HEIGHT); }
	public int target() { return entityData.get(TARGET); }
	public Vec3 vec() { return new Vec3(entityData.get(VEC)); }
	public void setVec(Vec3 v) { entityData.set(VEC, v.toVector3f()); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(FLUID, 0);
		b.define(KIND, STREAM);
		b.define(LIFE, 20);
		b.define(SIZE, 1f);
		b.define(HEIGHT, 1f);
		b.define(TARGET, -1);
		b.define(VEC, new Vector3f());
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			return;
		}
		if (tickCount > life()) { discard(); return; }
		if (target() >= 0 && kind() == BUBBLE) {
			Entity t = level().getEntity(target());
			if (t == null || !t.isAlive()) { discard(); return; }
			setPos(t.position());
		}
	}

	private void clientWater() {
		Level l = level();
		switch (kind()) {
			case STREAM -> WaterFx.stream(l, position(), position().add(vec()), tickCount);
			case WAVE -> {
				Vec3 v = vec();
				Vec3 dir = v.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : v.normalize();
				WaterFx.wave(l, position().add(v.scale(tickCount)), dir, size(), height());
			}
			case BUBBLE -> {
				Entity t = l.getEntity(target());
				Vec3 c = t != null ? t.position() : position();
				WaterFx.bubble(l, c.add(0, height() * 0.5, 0), size(), tickCount);
			}
			case COLUMN -> { if (tickCount < life() - 4) WaterFx.column(l, position(), size(), height(), tickCount); }
			case VORTEX -> WaterFx.vortex(l, position(), size(), tickCount);
			default -> {}
		}
	}

	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
