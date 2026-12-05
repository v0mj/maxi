package com.maxi.client.gui;

import com.maxi.magic.PathType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;

/** Skill icons: the skill's own pixel icon where one exists, a vanilla item otherwise (like advancements). */
public final class SkillIcons {
	private static final Map<String, ItemStack> ICONS = new HashMap<>();

	static {
		put("earth_grasp", Items.DIRT); put("earth_shot", Items.COBBLESTONE); put("earth_spike", Items.POINTED_DRIPSTONE);
		put("earth_barrage", Items.GRAVEL); put("earth_skin", Items.DEEPSLATE); put("earth_wall", Items.STONE_BRICK_WALL);
		put("earth_leap", Items.PISTON); put("earth_tremor", Items.MACE); put("earth_meteor", Items.FIRE_CHARGE);
		put("earth_magma", Items.MAGMA_BLOCK); put("earth_gravity", Items.HEAVY_CORE);
		put("earth_p_stamina1", Items.GOLDEN_CARROT); put("earth_p_stamina2", Items.GOLDEN_APPLE); put("earth_p_regen", Items.GLISTERING_MELON_SLICE);
		put("earth_p_orbit1", Items.FLINT); put("earth_p_orbit2", Items.LODESTONE); put("earth_p_power", Items.ANVIL);

		put("blood_bats", Items.PHANTOM_MEMBRANE); put("blood_drain", Items.GLASS_BOTTLE); put("blood_moon", Items.RED_STAINED_GLASS);
		put("blood_chains", Items.CHAIN); put("blood_cloak", Items.BLACK_BANNER); put("blood_lord", Items.NETHERITE_HOE);
		put("blood_servants", Items.WITHER_SKELETON_SKULL); put("blood_rain", Items.RED_CANDLE);
		put("blood_p_pool1", Items.RED_DYE); put("blood_p_pool2", Items.REDSTONE); put("blood_p_bleed", Items.SWEET_BERRIES);
		put("blood_p_leech", Items.SPIDER_EYE); put("blood_p_crit", Items.DIAMOND_SWORD); put("blood_p_wave", Items.IRON_HOE); put("blood_p_power", Items.NETHER_STAR);

		put("necro_reap", Items.IRON_HOE); put("necro_raise", Items.ZOMBIE_HEAD); put("necro_bolt", Items.SOUL_LANTERN);
		put("necro_sacrifice", Items.SKELETON_SKULL); put("necro_call", Items.BELL); put("necro_curse", Items.WITHER_ROSE);
		put("necro_cage", Items.BONE_BLOCK); put("necro_corpse_burst", Items.TNT); put("necro_bossraise", Items.WITHER_SKELETON_SKULL);
		put("necro_soulstorm", Items.SOUL_CAMPFIRE); put("necro_lichveil", Items.TOTEM_OF_UNDYING);
		put("necro_p_minion1", Items.ROTTEN_FLESH); put("necro_p_minion2", Items.CREEPER_HEAD); put("necro_p_souls", Items.SOUL_SAND);
		put("necro_p_harvest", Items.DIAMOND_HOE); put("necro_p_minionhp", Items.BONE); put("necro_p_power", Items.NETHERITE_HOE);

		// vanilla stand-ins, only shown while a skill has no pixel icon of its own (CLAUDE.md rule 1: never a missing texture)
		put("light_leap", Items.MACE); put("light_consecrate", Items.BELL); put("light_throw", Items.TRIDENT);
		put("light_judgement", Items.LIGHTNING_ROD); put("light_bastion", Items.BEACON); put("light_avatar", Items.TOTEM_OF_UNDYING);
		put("light_angelfall", Items.ELYTRA); put("light_aegis", Items.SHIELD);
		put("light_p_cap1", Items.GLOWSTONE_DUST); put("light_p_cap2", Items.GLOWSTONE); put("light_p_regen", Items.SUNFLOWER);
		put("light_p_combo_heal", Items.GOLDEN_APPLE); put("light_p_double", Items.GOLDEN_SWORD); put("light_p_holy", Items.END_CRYSTAL);
		put("light_p_power", Items.NETHER_STAR);
		put("bone_spear", Items.POINTED_DRIPSTONE); put("bone_prison", Items.IRON_BARS); put("bone_armor", Items.SKELETON_SKULL);
		put("bone_storm", Items.BONE); put("bone_impale", Items.BONE_BLOCK); put("bone_sovereign", Items.WITHER_SKELETON_SKULL);
		put("bone_wings", Items.PHANTOM_MEMBRANE); put("bone_sentinel", Items.SKELETON_SPAWN_EGG);
		put("bone_p_cap1", Items.BONE_MEAL); put("bone_p_cap2", Items.BONE_BLOCK); put("bone_p_regen", Items.GLISTERING_MELON_SLICE);
		put("bone_p_marrow", Items.RABBIT_STEW); put("bone_p_brittle", Items.FLINT); put("bone_p_splinter", Items.ARROW);
		put("bone_p_power", Items.NETHERITE_SCRAP);
		put("nature_root_grip", Items.HANGING_ROOTS); put("nature_lifetree", Items.FLOWERING_AZALEA); put("nature_thornwall", Items.CACTUS);
		put("nature_blossom", Items.PINK_PETALS); put("nature_giant", Items.MOSS_BLOCK); put("nature_grove", Items.OAK_LOG);
		put("nature_rebirth", Items.SPORE_BLOSSOM); put("nature_spring", Items.CHERRY_SAPLING);
		put("nature_p_cap1", Items.HONEY_BOTTLE); put("nature_p_cap2", Items.HONEYCOMB); put("nature_p_regen", Items.BONE_MEAL);
		put("nature_p_heal", Items.GLOW_BERRIES); put("nature_p_seeds", Items.WHEAT_SEEDS); put("nature_p_roots", Items.ROOTED_DIRT);
		put("nature_p_power", Items.EMERALD);

		// Zuendung (Fate): vanilla stand-ins, only shown while textures/gui/skill/fate_*.png is missing
		put("fate_blast", Items.FIRE_CHARGE); put("fate_combo", Items.BLAZE_POWDER); put("fate_bomb", Items.TNT); put("fate_seeker", Items.SILVERFISH_SPAWN_EGG);
		put("fate_bubbles", Items.HEART_OF_THE_SEA); put("fate_jump", Items.FIREWORK_ROCKET); put("fate_chain", Items.CHAIN);
		put("fate_coin", Items.GOLD_NUGGET); put("fate_loop", Items.CLOCK); put("fate_rain", Items.FIRE_CHARGE); put("fate_twin", Items.STRING);
		put("fate_silent", Items.GRAY_DYE); put("fate_creeper", Items.CREEPER_HEAD); put("fate_heart", Items.HEART_OF_THE_SEA);
		put("fate_clock", Items.RECOVERY_COMPASS); put("fate_ember", Items.MAGMA_CREAM); put("fate_fuse", Items.FLINT_AND_STEEL);
		put("fate_p_powder", Items.GUNPOWDER); put("fate_p_short", Items.STRING); put("fate_p_proof", Items.OBSIDIAN);
		put("fate_p_glow", Items.BLAZE_POWDER); put("fate_p_second", Items.TNT_MINECART); put("fate_p_bubbles", Items.GLASS_BOTTLE);
		put("fate_p_shrapnel", Items.IRON_NUGGET); put("fate_p_master", Items.NETHER_STAR);

		// Mirror: vanilla stand-ins until textures/gui/skill/mirror_*.png exist (SkillIcons.draw falls back to these, never a missing texture)
		put("mirror_parry", Items.SHIELD); put("mirror_copy", Items.FILLED_MAP); put("mirror_doubles", Items.ARMOR_STAND);
		put("mirror_shards", Items.IRON_SWORD); put("mirror_wall", Items.IRON_BLOCK); put("mirror_lance", Items.END_ROD);
		put("mirror_prison", Items.TINTED_GLASS); put("mirror_flow", Items.WATER_BUCKET); put("mirror_liquid", Items.NETHERITE_CHESTPLATE);
		put("mirror_bloom", Items.AMETHYST_CLUSTER);
		put("mirror_p_cap1", Items.IRON_NUGGET); put("mirror_p_cap2", Items.IRON_INGOT); put("mirror_p_regen", Items.AMETHYST_SHARD);
		put("mirror_p_window", Items.BELL); put("mirror_p_third", Items.GLASS_PANE); put("mirror_p_fourth", Items.GLASS);
		put("mirror_p_skin", Items.CHAINMAIL_CHESTPLATE); put("mirror_p_memory", Items.WRITABLE_BOOK);

		// Wind: vanilla stand-ins until textures/gui/skill/wind_*.png exist (SkillIcons.draw falls back to these, never a missing texture)
		put("wind_palm", Items.WIND_CHARGE); put("wind_dash", Items.FEATHER); put("wind_ward", Items.BREEZE_ROD);
		put("wind_breath", Items.GLASS_BOTTLE); put("wind_sickle", Items.PHANTOM_MEMBRANE); put("wind_tornado", Items.HEAVY_CORE);
		put("wind_burst", Items.MACE); put("wind_form", Items.ELYTRA); put("wind_spirit", Items.ALLAY_SPAWN_EGG);
		put("wind_vacuum", Items.ENDER_EYE); put("wind_sonic", Items.GOAT_HORN); put("wind_crown", Items.LIGHTNING_ROD);
		put("wind_p_cap", Items.TURTLE_HELMET); put("wind_p_feather", Items.LEATHER_BOOTS); put("wind_p_tailwind", Items.SUGAR);
		put("wind_p_stillness", Items.POTION); put("wind_p_power", Items.TRIDENT);
	}

	/** Whether textures/gui/skill/<id>.png exists, looked up once per id (cleared on resource reload is not needed: icons only get added). */
	private static final Map<String, Boolean> HAS_PNG = new HashMap<>();

	private SkillIcons() {}

	private static void put(String id, Item item) { ICONS.put(id, new ItemStack(item)); }

	public static ItemStack of(String id) {
		return ICONS.getOrDefault(id, new ItemStack(Items.BOOK));
	}

	/** Draws the skill's own 16x16 pixel icon (textures/gui/skill/<id>.png), or its vanilla item while that file does not exist yet. */
	public static void draw(net.minecraft.client.gui.GuiGraphics g, String id, int x, int y) {
		var tex = com.maxi.Maxi.id("textures/gui/skill/" + id + ".png");
		boolean png = HAS_PNG.computeIfAbsent(id, k -> net.minecraft.client.Minecraft.getInstance().getResourceManager().getResource(tex).isPresent());
		if (png) g.blit(tex, x, y, 0, 0, 16, 16, 16, 16);
		else g.renderItem(of(id), x, y);
	}

	public static ItemStack path(PathType p) {
		return new ItemStack(switch (p) {
			case EARTH -> Items.GRASS_BLOCK;
			case BLOOD -> Items.REDSTONE;
			case NECRO -> Items.SKELETON_SKULL;
			case ALCHEMY -> Items.BREWING_STAND;
			case NATURE -> Items.OAK_SAPLING;
			case TIME -> Items.CLOCK;
			case LIGHT -> Items.GLOWSTONE_DUST;
			case BONE -> Items.BONE;
			case FATE -> Items.TNT; // stand-in until the path has its own icon
			case MIRROR -> Items.IRON_INGOT; // stand-in until the path has its own icon
			case WIND -> Items.FEATHER; // stand-in until the path has its own icon
		});
	}
}
