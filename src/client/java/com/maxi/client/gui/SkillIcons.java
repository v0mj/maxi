package com.maxi.client.gui;

import com.maxi.magic.PathType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;

/** Every skill is shown with a vanilla item icon, like advancements. */
public final class SkillIcons {
	private static final Map<String, ItemStack> ICONS = new HashMap<>();

	static {
		put("earth_grasp", Items.DIRT); put("earth_shot", Items.COBBLESTONE); put("earth_spike", Items.POINTED_DRIPSTONE);
		put("earth_barrage", Items.GRAVEL); put("earth_skin", Items.DEEPSLATE); put("earth_wall", Items.STONE_BRICK_WALL);
		put("earth_leap", Items.PISTON); put("earth_tremor", Items.MACE); put("earth_meteor", Items.FIRE_CHARGE);
		put("earth_magma", Items.MAGMA_BLOCK); put("earth_gravity", Items.HEAVY_CORE);
		put("earth_p_stamina1", Items.GOLDEN_CARROT); put("earth_p_stamina2", Items.GOLDEN_APPLE); put("earth_p_regen", Items.GLISTERING_MELON_SLICE);
		put("earth_p_orbit1", Items.FLINT); put("earth_p_orbit2", Items.LODESTONE); put("earth_p_power", Items.ANVIL);

		put("blood_slash", Items.IRON_SWORD); put("blood_siphon", Items.GLASS_BOTTLE); put("blood_lance", Items.TRIDENT);
		put("blood_shield", Items.SHIELD); put("blood_bind", Items.CHAIN); put("blood_mist", Items.PHANTOM_MEMBRANE);
		put("blood_frenzy", Items.BLAZE_POWDER); put("blood_hemorrhage", Items.REDSTONE_BLOCK); put("blood_exsanguinate", Items.NETHER_WART);
		put("blood_geyser", Items.RED_CANDLE); put("blood_heartsight", Items.ENDER_EYE);
		put("blood_p_pool1", Items.RED_DYE); put("blood_p_pool2", Items.REDSTONE); put("blood_p_bleed", Items.SWEET_BERRIES);
		put("blood_p_range", Items.COMPASS); put("blood_p_leech", Items.SPIDER_EYE); put("blood_p_power", Items.DIAMOND_SWORD);

		put("necro_reap", Items.IRON_HOE); put("necro_raise", Items.ZOMBIE_HEAD); put("necro_bolt", Items.SOUL_LANTERN);
		put("necro_sacrifice", Items.SKELETON_SKULL); put("necro_call", Items.BELL); put("necro_curse", Items.WITHER_ROSE);
		put("necro_cage", Items.BONE_BLOCK); put("necro_corpse_burst", Items.TNT); put("necro_bossraise", Items.WITHER_SKELETON_SKULL);
		put("necro_soulstorm", Items.SOUL_CAMPFIRE); put("necro_lichveil", Items.TOTEM_OF_UNDYING);
		put("necro_p_minion1", Items.ROTTEN_FLESH); put("necro_p_minion2", Items.CREEPER_HEAD); put("necro_p_souls", Items.SOUL_SAND);
		put("necro_p_harvest", Items.DIAMOND_HOE); put("necro_p_minionhp", Items.BONE); put("necro_p_power", Items.NETHERITE_HOE);
	}

	private SkillIcons() {}

	private static void put(String id, Item item) { ICONS.put(id, new ItemStack(item)); }

	public static ItemStack of(String id) {
		return ICONS.getOrDefault(id, new ItemStack(Items.BOOK));
	}

	/** Draws the skill's own 16x16 pixel icon (textures/gui/skill/<id>.png). */
	public static void draw(net.minecraft.client.gui.GuiGraphics g, String id, int x, int y) {
		// shortcut: light_flight has no icon of its own yet (see the checklist), it borrows the dash icon
		if (id.equals("light_flight")) id = "light_dash";
		g.blit(com.maxi.Maxi.id("textures/gui/skill/" + id + ".png"), x, y, 0, 0, 16, 16, 16, 16);
	}

	public static ItemStack path(PathType p) {
		return new ItemStack(switch (p) {
			case EARTH -> Items.GRASS_BLOCK;
			case BLOOD -> Items.REDSTONE;
			case NECRO -> Items.SKELETON_SKULL;
			case WATER -> Items.WATER_BUCKET;
			case NATURE -> Items.OAK_SAPLING;
			case TIME -> Items.CLOCK;
			case LIGHT -> Items.GLOWSTONE_DUST;
		});
	}
}
