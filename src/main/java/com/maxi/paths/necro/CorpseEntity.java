package com.maxi.paths.necro;

import com.maxi.fx.GlowOptions;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** What a slain mob leaves behind for a necromancer to raise. Lasts a minute. */
public class CorpseEntity extends Entity {
	private static final EntityDataAccessor<String> TYPE = SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Boolean> BOSS = SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.BOOLEAN);
	public static final int LIFE = 1200;

	public CorpseEntity(EntityType<? extends CorpseEntity> type, Level level) {
		super(type, level);
	}

	public static CorpseEntity of(ServerLevel l, LivingEntity dead, boolean boss) {
		CorpseEntity c = new CorpseEntity(ModEntities.CORPSE, l);
		c.setPos(dead.position());
		c.setYRot(dead.getYRot());
		c.entityData.set(TYPE, BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString());
		c.entityData.set(BOSS, boss);
		l.addFreshEntity(c);
		return c;
	}

	public EntityType<?> mobType() {
		return BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.tryParse(entityData.get(TYPE))).orElse(null);
	}

	public boolean boss() { return entityData.get(BOSS); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(TYPE, "minecraft:zombie");
		b.define(BOSS, false);
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide) {
			if (tickCount > LIFE) discard();
		} else if (random.nextInt(boss() ? 2 : 8) == 0) {
			level().addParticle(new GlowOptions(ModParticles.SOUL, 0x5CFFB4, 0.3f, 30, -0.03f),
					getX() + random.nextGaussian() * 0.4, getY() + 0.2, getZ() + random.nextGaussian() * 0.4, 0, 0.02, 0);
		}
	}

	@Override public boolean isPickable() { return false; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}

	@SuppressWarnings("unused")
	private static Entity unused() { return null; }
}
