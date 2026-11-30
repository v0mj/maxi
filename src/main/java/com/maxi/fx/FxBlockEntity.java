package com.maxi.fx;

import com.maxi.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A purely visual block that bursts out of the ground, holds, and sinks back (spikes, tremor rings,
 * pillars, bone cages). No collision, never saved, never drops.
 */
public class FxBlockEntity extends Entity {
	private static final EntityDataAccessor<BlockState> STATE = SynchedEntityData.defineId(FxBlockEntity.class, EntityDataSerializers.BLOCK_STATE);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(FxBlockEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(FxBlockEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(FxBlockEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> GLOW = SynchedEntityData.defineId(FxBlockEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> MODEL = SynchedEntityData.defineId(FxBlockEntity.class, EntityDataSerializers.INT);
	/** Custom Blockbench models (0 = plain block model of the state). */
	public static final int BLOCK = 0, SPIKE = 1, SLAB = 2, BONE = 3, CRESCENT = 4, BUMP = 5;

	public FxBlockEntity(EntityType<? extends FxBlockEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** pos = ground surface point; height = how far the block's top rises above it. */
	public static FxBlockEntity spawn(ServerLevel level, Vec3 pos, BlockState state, int life, float height, float scale, boolean glow) {
		FxBlockEntity e = new FxBlockEntity(ModEntities.FX_BLOCK, level);
		e.setPos(pos);
		e.setYRot(level.random.nextFloat() * 360f);
		e.entityData.set(STATE, state);
		e.entityData.set(LIFE, life);
		e.entityData.set(HEIGHT, height);
		e.entityData.set(SCALE, scale);
		e.entityData.set(GLOW, glow);
		level.addFreshEntity(e);
		return e;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(STATE, Blocks.STONE.defaultBlockState());
		b.define(LIFE, 20);
		b.define(HEIGHT, 1f);
		b.define(SCALE, 1f);
		b.define(GLOW, false);
		b.define(MODEL, BLOCK);
	}

	public BlockState state() { return entityData.get(STATE); }
	public int life() { return entityData.get(LIFE); }
	public float height() { return entityData.get(HEIGHT); }
	public float scale() { return entityData.get(SCALE); }
	public boolean glow() { return entityData.get(GLOW); }
	public int model() { return entityData.get(MODEL); }

	/** A tapering spike textured like the given block (no real block is placed). height in blocks. */
	public static FxBlockEntity spike(ServerLevel level, Vec3 bottom, BlockState look, int life, float height, float width) {
		FxBlockEntity e = new FxBlockEntity(ModEntities.FX_BLOCK, level);
		e.setPos(bottom);
		e.setYRot(level.random.nextFloat() * 360f);
		e.entityData.set(STATE, look);
		e.entityData.set(LIFE, life);
		e.entityData.set(HEIGHT, height);
		e.entityData.set(SCALE, width);
		e.entityData.set(MODEL, SPIKE);
		level.addFreshEntity(e);
		return e;
	}

	/** The ground block itself is shoved up by height and drops back into its own spot. */
	public static FxBlockEntity bump(ServerLevel level, Vec3 bottom, BlockState state, int life, float height) {
		FxBlockEntity e = new FxBlockEntity(ModEntities.FX_BLOCK, level);
		e.setPos(bottom);
		e.entityData.set(STATE, state);
		e.entityData.set(LIFE, life);
		e.entityData.set(HEIGHT, height);
		e.entityData.set(MODEL, BUMP);
		level.addFreshEntity(e);
		return e;
	}

	/** Spawns one of the custom models (spike, slab, bone) bursting out of the ground. */
	public static FxBlockEntity model(ServerLevel level, Vec3 pos, int model, int life, float scale) {
		return model(level, pos, model, life, scale, level.random.nextFloat() * 360f);
	}

	public static FxBlockEntity model(ServerLevel level, Vec3 pos, int model, int life, float scale, float yaw) {
		FxBlockEntity e = new FxBlockEntity(ModEntities.FX_BLOCK, level);
		e.setPos(pos);
		e.setYRot(yaw);
		e.entityData.set(LIFE, life);
		e.entityData.set(SCALE, scale);
		e.entityData.set(MODEL, model);
		level.addFreshEntity(e);
		return e;
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide && tickCount > life()) discard();
	}

	@Override public boolean isPickable() { return false; }
	@Override public boolean isPushable() { return false; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
