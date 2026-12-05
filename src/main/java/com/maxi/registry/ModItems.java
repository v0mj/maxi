package com.maxi.registry;

import com.maxi.Maxi;
import com.maxi.boss.RitualItem;
import com.maxi.item.*;
import com.maxi.magic.PathType;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import java.util.List;

public final class ModItems {
	private static final List<Item> ALL = new ArrayList<>();

	/** The blank grimoire (id kept from the old universal one, so those turn into blank ones). */
	public static final Item GRIMOIRE = reg("grimoire", new GrimoireItem(props().rarity(Rarity.UNCOMMON)));
	/** One grimoire per path: reading it awakens that path. */
	public static final Map<PathType, Item> GRIMOIRES = new EnumMap<>(PathType.class);
	static {
		for (PathType p : PathType.values()) GRIMOIRES.put(p, reg("grimoire_" + p.id, new PathGrimoireItem(props(), p)));
	}
	/** The Handbook of the Paths: a guide every player gets once on first join (HandbookItem.giveOnce). */
	public static final Item HANDBOOK = reg("handbook", new HandbookItem(props().rarity(Rarity.UNCOMMON)));
	public static final Item OBLIVION_MIRROR = reg("oblivion_mirror", new OblivionMirrorItem(props().rarity(Rarity.EPIC)));
	public static final Item SECOND_HEART = reg("second_heart", new SecondHeartItem(props().rarity(Rarity.EPIC)));
	public static final Item LIGHT_HAMMER = reg("light_hammer", new com.maxi.paths.light.LightHammerItem(props().rarity(Rarity.EPIC)));
	public static final Item DRUID_STAFF = reg("druid_staff", new com.maxi.paths.nature.DruidStaffItem(props().rarity(Rarity.EPIC)));
	public static final Item BLOOD_SCYTHE = reg("blood_scythe", new com.maxi.paths.blood.BloodScytheItem(props().rarity(Rarity.EPIC)));
	public static final Item WISDOM_ELIXIR = reg("wisdom_elixir", new com.maxi.item.WisdomElixirItem(props().rarity(Rarity.UNCOMMON), 2));
	public static final Item GREAT_WISDOM_ELIXIR = reg("great_wisdom_elixir", new com.maxi.item.WisdomElixirItem(props().rarity(Rarity.RARE), 3));

	public static final Item SCROLL_MAGMA = reg("scroll_earth_magma", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.EARTH, "earth_magma"));
	public static final Item SCROLL_GRAVITY = reg("scroll_earth_gravity", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.EARTH, "earth_gravity"));
	public static final Item SCROLL_SERVANTS = reg("scroll_blood_servants", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.BLOOD, "blood_servants"));
	public static final Item SCROLL_BLOODRAIN = reg("scroll_blood_rain", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.BLOOD, "blood_rain"));
	public static final Item SCROLL_SOULSTORM = reg("scroll_necro_soulstorm", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.NECRO, "necro_soulstorm"));
	public static final Item SCROLL_LICHVEIL = reg("scroll_necro_lichveil", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.NECRO, "necro_lichveil"));
	public static final Item SCROLL_HOMUNCULUS = reg("scroll_alchemy_homunculus", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.ALCHEMY, "alchemy_homunculus"));
	public static final Item SCROLL_ACIDRAIN = reg("scroll_alchemy_acidrain", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.ALCHEMY, "alchemy_acidrain"));
	public static final Item SCROLL_REBIRTH = reg("scroll_nature_rebirth", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.NATURE, "nature_rebirth"));
	public static final Item SCROLL_ACCELERATE = reg("scroll_time_accelerate", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.TIME, "time_accelerate"));
	public static final Item SCROLL_DILATION = reg("scroll_time_dilation", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.TIME, "time_dilation"));
	public static final Item SCROLL_SPRING = reg("scroll_nature_spring", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.NATURE, "nature_spring"));

	public static final Item EARTH_HEART = reg("earth_heart", new RitualItem(props().rarity(Rarity.RARE), RitualItem.Kind.EARTH));
	public static final Item BLOOD_CHALICE = reg("blood_chalice", new RitualItem(props().rarity(Rarity.RARE), RitualItem.Kind.BLOOD));
	public static final Item DEATH_BELL = reg("death_bell", new RitualItem(props().rarity(Rarity.RARE), RitualItem.Kind.NECRO));
	public static final Item PRIMORDIAL_STONE = reg("primordial_stone", new RitualItem(props().rarity(Rarity.EPIC), RitualItem.Kind.URGRUND));

	public static final Item STONE_CORE = reg("stone_core", new Item(new Item.Properties().rarity(Rarity.RARE)));
	public static final Item BLOOD_ROSE = reg("blood_rose", new Item(new Item.Properties().rarity(Rarity.RARE)));
	public static final Item BONE_CROWN = reg("bone_crown", new Item(new Item.Properties().rarity(Rarity.RARE)));

	public static final Item SCROLL_ANGELFALL = reg("scroll_light_angelfall", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.LIGHT, "light_angelfall"));
	public static final Item SCROLL_AEGIS = reg("scroll_light_aegis", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.LIGHT, "light_aegis"));
	public static final Item SCROLL_BONE_WINGS = reg("scroll_bone_wings", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.BONE, "bone_wings"));
	public static final Item SCROLL_BONE_SENTINEL = reg("scroll_bone_sentinel", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.BONE, "bone_sentinel"));
	public static final Item SCROLL_WIND_SPIRIT = reg("scroll_wind_spirit", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.WIND, "wind_spirit"));
	public static final Item SCROLL_WIND_VACUUM = reg("scroll_wind_vacuum", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.WIND, "wind_vacuum"));
	// Zuendung (bomb path, Task 3): the two scroll secrets and the Pulverherz (treasure only; eating it awakens fate_heart)
	public static final Item SCROLL_FATE_RAIN = reg("scroll_fate_rain", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.FATE, "fate_rain"));
	public static final Item SCROLL_FATE_TWIN = reg("scroll_fate_twin", new SecretScrollItem(props().rarity(Rarity.RARE), PathType.FATE, "fate_twin"));
	public static final Item POWDER_HEART = reg("powder_heart", new PowderHeartItem(PowderHeartItem.props()));
	public static final List<Item> SCROLLS = List.of(SCROLL_WIND_SPIRIT, SCROLL_WIND_VACUUM, SCROLL_FATE_RAIN, SCROLL_FATE_TWIN, SCROLL_BONE_WINGS, SCROLL_BONE_SENTINEL, SCROLL_ANGELFALL, SCROLL_AEGIS, SCROLL_MAGMA, SCROLL_GRAVITY, SCROLL_SERVANTS, SCROLL_BLOODRAIN, SCROLL_SOULSTORM, SCROLL_LICHVEIL, SCROLL_HOMUNCULUS, SCROLL_ACIDRAIN, SCROLL_REBIRTH, SCROLL_SPRING, SCROLL_ACCELERATE, SCROLL_DILATION);

	private ModItems() {}

	private static Item.Properties props() { return new Item.Properties().stacksTo(1); }

	private static Item reg(String id, Item item) {
		ALL.add(item);
		return Registry.register(BuiltInRegistries.ITEM, Maxi.id(id), item);
	}

	public static Item grimoire(PathType p) { return GRIMOIRES.get(p); }

	/** Every path's grimoire: all paths are equally likely wherever a grimoire drops. */
	public static List<Item> grimoires() { return List.copyOf(GRIMOIRES.values()); }

	/** One path's grimoire, every path with the same chance. */
	public static Item randomGrimoire(net.minecraft.util.RandomSource r) {
		PathType[] all = PathType.values();
		return GRIMOIRES.get(all[r.nextInt(all.length)]);
	}

	public static List<Item> scrolls(PathType p) {
		return SCROLLS.stream().filter(i -> ((SecretScrollItem) i).path == p).toList();
	}

	public static void init() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Maxi.id("main"), FabricItemGroup.builder()
				.title(Component.translatable("itemGroup.maxi"))
				.icon(() -> new ItemStack(GRIMOIRE))
				.displayItems((params, out) -> ALL.forEach(out::accept))
				.build());
	}
}
