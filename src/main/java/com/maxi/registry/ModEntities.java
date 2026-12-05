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
	/** A thrown alchemist's vial (or the Catalyst flask). */
	public static final EntityType<com.maxi.paths.alchemy.VialEntity> VIAL = reg("vial",
			EntityType.Builder.<com.maxi.paths.alchemy.VialEntity>of(com.maxi.paths.alchemy.VialEntity::new, MobCategory.MISC).sized(0.3f, 0.3f).noSave().clientTrackingRange(8).updateInterval(1));
	/** Visual-only alchemy constructs (cauldron, circle, stone, statue shell, puddle, homunculus flask). */
	public static final EntityType<com.maxi.paths.alchemy.AlchemyFxEntity> ALCHEMY_FX = reg("alchemy_fx",
			EntityType.Builder.<com.maxi.paths.alchemy.AlchemyFxEntity>of(com.maxi.paths.alchemy.AlchemyFxEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(2));
	public static final EntityType<com.maxi.paths.nature.GroveEntity> GROVE = reg("grove",
			EntityType.Builder.<com.maxi.paths.nature.GroveEntity>of(com.maxi.paths.nature.GroveEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.blood.NightEntity> NIGHT = reg("night",
			EntityType.Builder.<com.maxi.paths.blood.NightEntity>of(com.maxi.paths.blood.NightEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.time.TimeFxEntity> TIME_FX = reg("time_fx",
			EntityType.Builder.<com.maxi.paths.time.TimeFxEntity>of(com.maxi.paths.time.TimeFxEntity::new, MobCategory.MISC).sized(1f, 1f).noSave().clientTrackingRange(10).updateInterval(2));
	/** Visual-only wind effects (tornado, sickle, ward, vacuum, cloud, ring, gust), plan 2026-12-03-wind-path. */
	public static final EntityType<com.maxi.paths.wind.WindFxEntity> WIND_FX = reg("wind_fx",
			EntityType.Builder.<com.maxi.paths.wind.WindFxEntity>of(com.maxi.paths.wind.WindFxEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().fireImmune().clientTrackingRange(10).updateInterval(1));
	/** Wind Task 4: the Windgeist (scroll secret) and Sturmgestalt's invisible marker that carries the wind body to every client. */
	public static final EntityType<com.maxi.paths.wind.WindSpirit> WIND_SPIRIT = reg("wind_spirit",
			EntityType.Builder.<com.maxi.paths.wind.WindSpirit>of(com.maxi.paths.wind.WindSpirit::new, MobCategory.MISC).sized(0.8f, 2.2f).noSave().fireImmune().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.wind.WindFormEntity> WIND_FORM = reg("wind_form",
			EntityType.Builder.<com.maxi.paths.wind.WindFormEntity>of(com.maxi.paths.wind.WindFormEntity::new, MobCategory.MISC).sized(0.1f, 0.1f).noSave().fireImmune().clientTrackingRange(10).updateInterval(2));
	public static final EntityType<com.maxi.paths.light.HolyEntity> HOLY = reg("holy",
			EntityType.Builder.<com.maxi.paths.light.HolyEntity>of(com.maxi.paths.light.HolyEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.bone.BoneEntity> BONE = reg("bone",
			EntityType.Builder.<com.maxi.paths.bone.BoneEntity>of(com.maxi.paths.bone.BoneEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.bone.SkeletonRipEntity> SKELETON_RIP = reg("skeleton_rip",
			EntityType.Builder.<com.maxi.paths.bone.SkeletonRipEntity>of(com.maxi.paths.bone.SkeletonRipEntity::new, MobCategory.MISC).sized(0.6f, 0.4f).noSave().clientTrackingRange(10).updateInterval(1));
	/** Zuendung (Task 2): Suchbombe's beetle, Luftblasen's bubble, Splittermuenze's coin. */
	public static final EntityType<com.maxi.paths.fate.SeekerBomb> BOMB_SEEKER = reg("bomb_seeker",
			EntityType.Builder.<com.maxi.paths.fate.SeekerBomb>of(com.maxi.paths.fate.SeekerBomb::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().fireImmune().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.fate.BubbleBomb> BOMB_BUBBLE = reg("bomb_bubble",
			EntityType.Builder.<com.maxi.paths.fate.BubbleBomb>of(com.maxi.paths.fate.BubbleBomb::new, MobCategory.MISC).sized(0.4f, 0.4f).noSave().fireImmune().clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.maxi.paths.fate.BombCoin> BOMB_COIN = reg("bomb_coin",
			EntityType.Builder.<com.maxi.paths.fate.BombCoin>of(com.maxi.paths.fate.BombCoin::new, MobCategory.MISC).sized(0.25f, 0.25f).noSave().fireImmune().clientTrackingRange(8).updateInterval(1));
	public static final EntityType<com.maxi.paths.bone.BoneOvergrowthEntity> BONE_OVERGROWTH = reg("bone_overgrowth",
			EntityType.Builder.<com.maxi.paths.bone.BoneOvergrowthEntity>of(com.maxi.paths.bone.BoneOvergrowthEntity::new, MobCategory.MISC).sized(0.3f, 0.3f).noSave().clientTrackingRange(10).updateInterval(2));
	/** The Mirror path's parry disc (paths/mirror/MirrorParry). */
	public static final EntityType<com.maxi.paths.mirror.MirrorDiscEntity> MIRROR_DISC = reg("mirror_disc",
			EntityType.Builder.<com.maxi.paths.mirror.MirrorDiscEntity>of(com.maxi.paths.mirror.MirrorDiscEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().fireImmune().clientTrackingRange(10).updateInterval(1));
	/** A chrome double of a Mirror walker (paths/mirror/MirrorDoubles). */
	public static final EntityType<com.maxi.paths.mirror.MirrorDouble> MIRROR_DOUBLE = reg("mirror_double",
			EntityType.Builder.<com.maxi.paths.mirror.MirrorDouble>of(com.maxi.paths.mirror.MirrorDouble::new, MobCategory.MISC).sized(0.6f, 1.8f).noSave().fireImmune().clientTrackingRange(10).updateInterval(1));
	/** A test piece of chrome for the dev demos (mirror_chrome). */
	public static final EntityType<com.maxi.paths.mirror.MirrorShowEntity> MIRROR_SHOW = reg("mirror_show",
			EntityType.Builder.<com.maxi.paths.mirror.MirrorShowEntity>of(com.maxi.paths.mirror.MirrorShowEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().fireImmune().clientTrackingRange(16).updateInterval(20));
	/** Task 4 (mirror skills): a piece of standing chrome (wall, lance, cabinet panel, flow puddle, reflection, crown) and the flying blade. */
	public static final EntityType<com.maxi.paths.mirror.MirrorFormEntity> MIRROR_FORM = reg("mirror_form",
			EntityType.Builder.<com.maxi.paths.mirror.MirrorFormEntity>of(com.maxi.paths.mirror.MirrorFormEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).noSave().fireImmune().clientTrackingRange(16).updateInterval(1));
	public static final EntityType<com.maxi.paths.mirror.MirrorShard> MIRROR_SHARD = reg("mirror_shard",
			EntityType.Builder.<com.maxi.paths.mirror.MirrorShard>of(com.maxi.paths.mirror.MirrorShard::new, MobCategory.MISC).sized(0.3f, 0.3f).noSave().fireImmune().clientTrackingRange(10).updateInterval(1));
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
