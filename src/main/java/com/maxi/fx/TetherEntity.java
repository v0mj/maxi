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

/** A visible chain between two entities (Blood Bind). Purely visual; drawn as chain-link models. */
public class TetherEntity extends Entity {
	private static final EntityDataAccessor<Integer> FROM = SynchedEntityData.defineId(TetherEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TO = SynchedEntityData.defineId(TetherEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(TetherEntity.class, EntityDataSerializers.INT);

	public TetherEntity(EntityType<? extends TetherEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static void link(ServerLevel l, Entity from, Entity to, int life) {
		TetherEntity t = new TetherEntity(ModEntities.TETHER, l);
		t.setPos(to.position());
		t.entityData.set(FROM, from.getId());
		t.entityData.set(TO, to.getId());
		t.entityData.set(LIFE, life);
		l.addFreshEntity(t);
	}

	public int from() { return entityData.get(FROM); }
	public int to() { return entityData.get(TO); }
	public int life() { return entityData.get(LIFE); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(FROM, -1);
		b.define(TO, -1);
		b.define(LIFE, 40);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) return;
		Entity a = level().getEntity(from()), b = level().getEntity(to());
		if (tickCount > life() || a == null || b == null || !a.isAlive() || !b.isAlive()) { discard(); return; }
		setPos(b.position());
	}

	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 96 * 96; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
