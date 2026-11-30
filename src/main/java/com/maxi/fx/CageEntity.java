package com.maxi.fx;

import com.maxi.registry.ModEntities;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** Bone cage that builds itself around a creature (sized to it), holds, then crumbles. Visual only. */
public class CageEntity extends Entity {
	private static final EntityDataAccessor<Float> W = SynchedEntityData.defineId(CageEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> H = SynchedEntityData.defineId(CageEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(CageEntity.class, EntityDataSerializers.INT);

	public CageEntity(EntityType<? extends CageEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static void around(ServerLevel l, LivingEntity t, int life) {
		CageEntity c = new CageEntity(ModEntities.CAGE, l);
		c.setPos(t.position());
		c.setYRot(t.getYRot());
		c.entityData.set(W, t.getBbWidth() + 0.7f);
		c.entityData.set(H, t.getBbHeight() + 0.35f);
		c.entityData.set(LIFE, life);
		l.addFreshEntity(c);
	}

	public float width() { return entityData.get(W); }
	public float height() { return entityData.get(H); }
	public int life() { return entityData.get(LIFE); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(W, 1.3f);
		b.define(H, 2.2f);
		b.define(LIFE, 80);
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel l) {
			if (tickCount == life() - 10) {
				Fx.debris(l, position().add(0, height() / 2, 0), Blocks.BONE_BLOCK.defaultBlockState(), 30, width() * 0.4);
				l.playSound(null, blockPosition(), SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 1.5f, 0.7f);
			}
			if (tickCount > life()) discard();
		}
	}

	@Override public boolean isPickable() { return false; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
