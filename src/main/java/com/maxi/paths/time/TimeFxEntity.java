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

/** Visual-only time effects: BUBBLE (slow field), CLOCK (giant clock face on the ground), CRYSTAL (stasis around a target). */
public class TimeFxEntity extends Entity {
	public static final int BUBBLE = 0, CLOCK = 1, CRYSTAL = 2;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(TimeFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(TimeFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(TimeFxEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(TimeFxEntity.class, EntityDataSerializers.INT);

	public TimeFxEntity(EntityType<? extends TimeFxEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static TimeFxEntity spawn(ServerLevel l, int kind, Vec3 at, int life, float size, int target) {
		TimeFxEntity e = new TimeFxEntity(ModEntities.TIME_FX, l);
		e.setPos(at);
		e.entityData.set(KIND, kind);
		e.entityData.set(LIFE, life);
		e.entityData.set(SIZE, size);
		e.entityData.set(TARGET, target);
		l.addFreshEntity(e);
		return e;
	}

	public int kind() { return entityData.get(KIND); }
	public int life() { return entityData.get(LIFE); }
	public float size() { return entityData.get(SIZE); }
	public int target() { return entityData.get(TARGET); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, BUBBLE);
		b.define(LIFE, 100);
		b.define(SIZE, 4f);
		b.define(TARGET, -1);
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

	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
