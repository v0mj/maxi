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
	public static final EntityType<com.maxi.paths.nature.GroveEntity> GROVE = reg("grove",
			EntityType.Builder.<com.maxi.paths.nature.GroveEntity>of(com.maxi.paths.nature.GroveEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.blood.NightEntity> NIGHT = reg("night",
			EntityType.Builder.<com.maxi.paths.blood.NightEntity>of(com.maxi.paths.blood.NightEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.time.TimeFxEntity> TIME_FX = reg("time_fx",
			EntityType.Builder.<com.maxi.paths.time.TimeFxEntity>of(com.maxi.paths.time.TimeFxEntity::new, MobCategory.MISC).sized(1f, 1f).noSave().clientTrackingRange(10).updateInterval(2));
	public static final EntityType<com.maxi.paths.illusion.IllusionFxEntity> ILLUSION_FX = reg("illusion_fx",
			EntityType.Builder.<com.maxi.paths.illusion.IllusionFxEntity>of(com.maxi.paths.illusion.IllusionFxEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(1));
	/** An illusory double of a player (Illusion path): drawn with its owner's skin, armour and held items. */
	public static final EntityType<com.maxi.paths.illusion.CloneEntity> CLONE = reg("clone",
			EntityType.Builder.<com.maxi.paths.illusion.CloneEntity>of(com.maxi.paths.illusion.CloneEntity::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.light.HolyEntity> HOLY = reg("holy",
			EntityType.Builder.<com.maxi.paths.light.HolyEntity>of(com.maxi.paths.light.HolyEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.bone.BoneEntity> BONE = reg("bone",
			EntityType.Builder.<com.maxi.paths.bone.BoneEntity>of(com.maxi.paths.bone.BoneEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.bone.SkeletonRipEntity> SKELETON_RIP = reg("skeleton_rip",
			EntityType.Builder.<com.maxi.paths.bone.SkeletonRipEntity>of(com.maxi.paths.bone.SkeletonRipEntity::new, MobCategory.MISC).sized(0.6f, 0.4f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.decay.DecayEntity> DECAY = reg("decay",
			EntityType.Builder.<com.maxi.paths.decay.DecayEntity>of(com.maxi.paths.decay.DecayEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.bone.BoneOvergrowthEntity> BONE_OVERGROWTH = reg("bone_overgrowth",
			EntityType.Builder.<com.maxi.paths.bone.BoneOvergrowthEntity>of(com.maxi.paths.bone.BoneOvergrowthEntity::new, MobCategory.MISC).sized(0.3f, 0.3f).noSave().clientTrackingRange(10).updateInterval(2));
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
		FabricDefaultAttributeRegistry.register(CLONE, com.maxi.paths.illusion.CloneEntity.attributes());
		FabricDefaultAttributeRegistry.register(BLOOD_COUNTESS, BloodCountess.attributes());
		FabricDefaultAttributeRegistry.register(BONE_KING, BoneKing.attributes());
		FabricDefaultAttributeRegistry.register(URGRUND, Urgrund.attributes());
	}
}
