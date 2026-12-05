package com.maxi.registry;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

import java.util.List;

/** Secret scrolls, grimoires, the Second Heart and the Oblivion Mirror hide in vanilla structures. */
public final class LootInjector {
	private LootInjector() {}

	private record Rule(ResourceKey<LootTable> table, float chance, List<Item> items) {}

	public static void init() {
		List<Rule> rules = List.of(
				new Rule(BuiltInLootTables.ANCIENT_CITY, 0.08f, List.of(ModItems.SCROLL_GRAVITY, ModItems.SCROLL_LICHVEIL, ModItems.SCROLL_SOULSTORM)),
				new Rule(BuiltInLootTables.ANCIENT_CITY, 0.015f, List.of(ModItems.SECOND_HEART)),
				new Rule(BuiltInLootTables.BASTION_TREASURE, 0.10f, List.of(ModItems.SCROLL_SERVANTS, ModItems.SCROLL_BLOODRAIN)),
				new Rule(BuiltInLootTables.STRONGHOLD_LIBRARY, 0.08f, ModItems.SCROLLS),
				new Rule(BuiltInLootTables.END_CITY_TREASURE, 0.04f, List.of(ModItems.OBLIVION_MIRROR)),
				new Rule(BuiltInLootTables.END_CITY_TREASURE, 0.06f, ModItems.SCROLLS),
				new Rule(BuiltInLootTables.WOODLAND_MANSION, 0.08f, ModItems.SCROLLS),
				new Rule(BuiltInLootTables.BURIED_TREASURE, 0.06f, List.of(ModItems.SCROLL_MAGMA, ModItems.SCROLL_GRAVITY)),
				new Rule(BuiltInLootTables.DESERT_PYRAMID, 0.04f, List.of(ModItems.SCROLL_MAGMA)),
				new Rule(BuiltInLootTables.NETHER_BRIDGE, 0.06f, List.of(ModItems.SCROLL_SOULSTORM, ModItems.SCROLL_LICHVEIL)),
				new Rule(BuiltInLootTables.SIMPLE_DUNGEON, 0.04f, ModItems.SCROLLS),
				new Rule(BuiltInLootTables.SIMPLE_DUNGEON, 0.12f, List.of(ModItems.WISDOM_ELIXIR)),
				new Rule(BuiltInLootTables.ABANDONED_MINESHAFT, 0.08f, List.of(ModItems.WISDOM_ELIXIR)),
				new Rule(BuiltInLootTables.ANCIENT_CITY, 0.10f, List.of(ModItems.GREAT_WISDOM_ELIXIR)),
				new Rule(BuiltInLootTables.END_CITY_TREASURE, 0.10f, List.of(ModItems.GREAT_WISDOM_ELIXIR)),
				new Rule(BuiltInLootTables.BASTION_TREASURE, 0.12f, List.of(ModItems.GREAT_WISDOM_ELIXIR)),
				new Rule(BuiltInLootTables.DESERT_PYRAMID, 0.08f, List.of(ModItems.SCROLL_ANGELFALL, ModItems.SCROLL_AEGIS)),
				new Rule(BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS_UNIQUE, 0.05f, List.of(ModItems.SECOND_HEART)),
				new Rule(BuiltInLootTables.SHIPWRECK_TREASURE, 0.10f, List.of(ModItems.SCROLL_HOMUNCULUS, ModItems.SCROLL_ACIDRAIN)),
				new Rule(BuiltInLootTables.IGLOO_CHEST, 0.10f, List.of(ModItems.SCROLL_HOMUNCULUS, ModItems.SCROLL_ACIDRAIN)),
				new Rule(BuiltInLootTables.ANCIENT_CITY, 0.06f, List.of(ModItems.SCROLL_ACCELERATE, ModItems.SCROLL_DILATION)),
				new Rule(BuiltInLootTables.END_CITY_TREASURE, 0.06f, List.of(ModItems.SCROLL_ACCELERATE, ModItems.SCROLL_DILATION)),
				new Rule(BuiltInLootTables.JUNGLE_TEMPLE, 0.12f, List.of(ModItems.SCROLL_REBIRTH, ModItems.SCROLL_SPRING)),
				new Rule(BuiltInLootTables.TRAIL_RUINS_ARCHAEOLOGY_RARE, 0.08f, List.of(ModItems.SCROLL_REBIRTH, ModItems.SCROLL_SPRING)),
				new Rule(BuiltInLootTables.VILLAGE_PLAINS_HOUSE, 0.02f, List.of(ModItems.SCROLL_REBIRTH, ModItems.SCROLL_SPRING)),
				// Wind's scrolls: the breeze vaults of the Trial Chambers and the still air of the Ancient City
				new Rule(BuiltInLootTables.TRIAL_CHAMBERS_REWARD, 0.06f, List.of(ModItems.SCROLL_WIND_SPIRIT, ModItems.SCROLL_WIND_VACUUM)),
				new Rule(BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS, 0.10f, List.of(ModItems.SCROLL_WIND_SPIRIT, ModItems.SCROLL_WIND_VACUUM)),
				new Rule(BuiltInLootTables.ANCIENT_CITY, 0.05f, List.of(ModItems.SCROLL_WIND_SPIRIT, ModItems.SCROLL_WIND_VACUUM)),
				// Zuendung's scrolls where TNT waits (desert temples, pillager outposts); the Pulverherz only in treasure (8 %)
				new Rule(BuiltInLootTables.DESERT_PYRAMID, 0.06f, List.of(ModItems.SCROLL_FATE_RAIN, ModItems.SCROLL_FATE_TWIN)),
				new Rule(BuiltInLootTables.PILLAGER_OUTPOST, 0.06f, List.of(ModItems.SCROLL_FATE_RAIN, ModItems.SCROLL_FATE_TWIN)),
				new Rule(BuiltInLootTables.BURIED_TREASURE, 0.08f, List.of(ModItems.POWDER_HEART)),
				new Rule(BuiltInLootTables.ANCIENT_CITY, 0.08f, List.of(ModItems.POWDER_HEART)),
				new Rule(BuiltInLootTables.BASTION_TREASURE, 0.08f, List.of(ModItems.POWDER_HEART)),

				// blank grimoires
				new Rule(BuiltInLootTables.SIMPLE_DUNGEON, 0.10f, List.of(ModItems.GRIMOIRE)),
				new Rule(BuiltInLootTables.ABANDONED_MINESHAFT, 0.06f, List.of(ModItems.GRIMOIRE)),
				new Rule(BuiltInLootTables.STRONGHOLD_CORRIDOR, 0.06f, List.of(ModItems.GRIMOIRE)),
				// path grimoires: no rarity, every path has the same chance in every chest (one entry per path, weight 1)
				new Rule(BuiltInLootTables.SIMPLE_DUNGEON, 0.10f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.ABANDONED_MINESHAFT, 0.10f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.STRONGHOLD_CORRIDOR, 0.06f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.STRONGHOLD_LIBRARY, 0.12f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.DESERT_PYRAMID, 0.10f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.JUNGLE_TEMPLE, 0.10f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.IGLOO_CHEST, 0.15f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.SHIPWRECK_SUPPLY, 0.06f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.VILLAGE_PLAINS_HOUSE, 0.03f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.TRAIL_RUINS_ARCHAEOLOGY_RARE, 0.06f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.PILLAGER_OUTPOST, 0.08f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.RUINED_PORTAL, 0.04f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.BASTION_OTHER, 0.05f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.BASTION_TREASURE, 0.12f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.NETHER_BRIDGE, 0.07f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.WOODLAND_MANSION, 0.12f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.TRIAL_CHAMBERS_REWARD, 0.12f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS, 0.20f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.ANCIENT_CITY, 0.14f, ModItems.grimoires()),
				new Rule(BuiltInLootTables.END_CITY_TREASURE, 0.10f, ModItems.grimoires())
		);
		LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
			if (!source.isBuiltin()) return;
			for (Rule r : rules) {
				if (!r.table().equals(key)) continue;
				LootPool.Builder pool = LootPool.lootPool().setRolls(ConstantValue.exactly(1)).when(LootItemRandomChanceCondition.randomChance(r.chance()));
				for (Item i : r.items()) pool.add(LootItem.lootTableItem(i));
				builder.withPool(pool);
			}
		});
	}
}
