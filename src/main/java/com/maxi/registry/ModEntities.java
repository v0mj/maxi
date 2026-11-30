package com.maxi.registry;

import com.maxi.Maxi;
import com.maxi.boss.*;
import com.maxi.fx.FxBlockEntity;
import com.maxi.paths.SpellProjectile;
import com.maxi.paths.earth.FlyingBlockEntity;
import com.maxi.paths.earth.MeteorEntity;
import com.maxi.paths.necro.CorpseEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
	public static final EntityType<FlyingBlockEntity> FLYING_BLOCK = reg("flying_block",
			EntityType.Builder.<FlyingBlockEntity>of(FlyingBlockEntity::new, MobCategory.MISC).sized(0.8f, 0.8f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<FxBlockEntity> FX_BLOCK = reg("fx_block",
			EntityType.Builder.<FxBlockEntity>of(FxBlockEntity::new, MobCategory.MISC).sized(1f, 1f).noSave().clientTrackingRange(10).updateInterval(20));
	public static final EntityType<com.maxi.fx.TetherEntity> TETHER = reg("tether",
			EntityType.Builder.<com.maxi.fx.TetherEntity>of(com.maxi.fx.TetherEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(2));
	public static final EntityType<com.maxi.fx.CageEntity> CAGE = reg("cage",
			EntityType.Builder.<com.maxi.fx.CageEntity>of(com.maxi.fx.CageEntity::new, MobCategory.MISC).sized(1f, 1f).noSave().clientTrackingRange(10).updateInterval(20));
	public static final EntityType<com.maxi.paths.fluid.FluidOrbEntity> FLUID_ORB = reg("fluid_orb",
			EntityType.Builder.<com.maxi.paths.fluid.FluidOrbEntity>of(com.maxi.paths.fluid.FluidOrbEntity::new, MobCategory.MISC).sized(0.6f, 0.6f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.fluid.FluidFxEntity> FLUID_FX = reg("fluid_fx",
			EntityType.Builder.<com.maxi.paths.fluid.FluidFxEntity>of(com.maxi.paths.fluid.FluidFxEntity::new, MobCategory.MISC).sized(1f, 1f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.nature.GrassHandEntity> GRASS_HAND = reg("grass_hand",
			EntityType.Builder.<com.maxi.paths.nature.GrassHandEntity>of(com.maxi.paths.nature.GrassHandEntity::new, MobCategory.MISC).sized(1f, 1f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.nature.NatureHandEntity> NATURE_HAND = reg("nature_hand",
			EntityType.Builder.<com.maxi.paths.nature.NatureHandEntity>of(com.maxi.paths.nature.NatureHandEntity::new, MobCategory.MISC).sized(1f, 1f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.blood.LeechEntity> LEECH = reg("leech",
			EntityType.Builder.<com.maxi.paths.blood.LeechEntity>of(com.maxi.paths.blood.LeechEntity::new, MobCategory.MISC).sized(0.3f, 0.2f).noSave().clientTrackingRange(8).updateInterval(1));
	public static final EntityType<com.maxi.paths.time.TimeFxEntity> TIME_FX = reg("time_fx",
			EntityType.Builder.<com.maxi.paths.time.TimeFxEntity>of(com.maxi.paths.time.TimeFxEntity::new, MobCategory.MISC).sized(1f, 1f).noSave().clientTrackingRange(10).updateInterval(2));
	public static final EntityType<com.maxi.paths.light.LightEntity> LIGHT = reg("light",
			EntityType.Builder.<com.maxi.paths.light.LightEntity>of(com.maxi.paths.light.LightEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<MeteorEntity> METEOR = reg("meteor",
			EntityType.Builder.<MeteorEntity>of(MeteorEntity::new, MobCategory.MISC).sized(3f, 3f).noSave().clientTrackingRange(16).updateInterval(1));
	public static final EntityType<SpellProjectile> SPELL = reg("spell",
			EntityType.Builder.<SpellProjectile>of(SpellProjectile::new, MobCategory.MISC).sized(0.4f, 0.4f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<CorpseEntity> CORPSE = reg("corpse",
			EntityType.Builder.<CorpseEntity>of(CorpseEntity::new, MobCategory.MISC).sized(1f, 0.4f).noSave().clientTrackingRange(8));
	public static final EntityType<StoneColossus> STONE_COLOSSUS = reg("stone_colossus",
			EntityType.Builder.of(StoneColossus::new, MobCategory.MONSTER).sized(2.6f, 4.4f).fireImmune().clientTrackingRange(12));
	public static final EntityType<BloodCountess> BLOOD_COUNTESS = reg("blood_countess",
			EntityType.Builder.of(BloodCountess::new, MobCategory.MONSTER).sized(0.7f, 2.0f).clientTrackingRange(12));
	public static final EntityType<BoneKing> BONE_KING = reg("bone_king",
			EntityType.Builder.of(BoneKing::new, MobCategory.MONSTER).sized(0.8f, 2.0f).fireImmune().clientTrackingRange(12));
	public static final EntityType<Urgrund> URGRUND = reg("urgrund",
			EntityType.Builder.of(Urgrund::new, MobCategory.MONSTER).sized(1.6f, 5.2f).fireImmune().clientTrackingRange(16));

	private ModEntities() {}

	private static <T extends Entity> EntityType<T> reg(String id, EntityType.Builder<T> b) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, Maxi.id(id), b.build(Maxi.ID + ":" + id));
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(STONE_COLOSSUS, StoneColossus.attributes());
		FabricDefaultAttributeRegistry.register(BLOOD_COUNTESS, BloodCountess.attributes());
		FabricDefaultAttributeRegistry.register(BONE_KING, BoneKing.attributes());
		FabricDefaultAttributeRegistry.register(URGRUND, Urgrund.attributes());
	}
}
