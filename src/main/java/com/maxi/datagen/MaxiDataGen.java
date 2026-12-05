package com.maxi.datagen;

import com.maxi.Maxi;
import com.maxi.magic.PathType;
import com.maxi.registry.ModItems;
import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;
import net.fabricmc.fabric.api.datagen.v1.FabricDataOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricAdvancementProvider;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricModelProvider;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.models.BlockModelGenerators;
import net.minecraft.data.models.ItemModelGenerators;
import net.minecraft.data.models.model.ModelLocationUtils;
import net.minecraft.data.models.model.ModelTemplates;
import net.minecraft.data.models.model.TextureMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Data generation (gradlew runDatagen, writes src/main/generated): the item models of the grimoires and the advancement tab. */
public final class MaxiDataGen implements DataGeneratorEntrypoint {
	@Override
	public void onInitializeDataGenerator(FabricDataGenerator gen) {
		var pack = gen.createPack();
		pack.addProvider(Models::new);
		pack.addProvider(Advancements::new);
	}

	private static final class Models extends FabricModelProvider {
		Models(FabricDataOutput out) { super(out); }

		@Override
		public void generateBlockStateModels(BlockModelGenerators g) {}

		@Override
		public void generateItemModels(ItemModelGenerators g) {
			g.generateFlatItem(ModItems.GRIMOIRE, ModelTemplates.FLAT_ITEM);
			ModItems.GRIMOIRES.forEach((p, i) -> g.generateFlatItem(i, ModelTemplates.FLAT_ITEM));
			// the Alchemist's secret scrolls (0.30.0); the older scrolls keep their hand-written models
			g.generateFlatItem(ModItems.SCROLL_HOMUNCULUS, ModelTemplates.FLAT_ITEM);
			g.generateFlatItem(ModItems.SCROLL_ACIDRAIN, ModelTemplates.FLAT_ITEM);
			g.generateFlatItem(ModItems.HANDBOOK, ModelTemplates.FLAT_ITEM);
			// Zuendung (bomb path): its scroll secrets and the Pulverherz
			g.generateFlatItem(ModItems.SCROLL_FATE_RAIN, ModelTemplates.FLAT_ITEM);
			g.generateFlatItem(ModItems.SCROLL_FATE_TWIN, ModelTemplates.FLAT_ITEM);
			g.generateFlatItem(ModItems.POWDER_HEART, ModelTemplates.FLAT_ITEM);
		}
	}

	/**
	 * The "Maxi" tab. All criteria are the impossible trigger: com.maxi.magic.MaxiAdvancements.award grants them from code.
	 * Titles and descriptions are lang keys advancements.maxi.<id>.title / .description (tools/gen_lang.py).
	 */
	private static final class Advancements extends FabricAdvancementProvider {
		private static final ResourceLocation BG = ResourceLocation.withDefaultNamespace("textures/block/deepslate_tiles.png");

		Advancements(FabricDataOutput out, CompletableFuture<HolderLookup.Provider> lookup) { super(out, lookup); }

		@Override
		public void generateAdvancement(HolderLookup.Provider lookup, Consumer<AdvancementHolder> out) {
			AdvancementHolder root = add(out, null, "root", ModItems.GRIMOIRE, AdvancementType.TASK, true, false, false);
			AdvancementHolder awakened = add(out, root, "awakened", Items.ENCHANTED_BOOK, AdvancementType.TASK, true, true, false);
			for (PathType p : PathType.values()) {
				AdvancementHolder path = add(out, awakened, "path_" + p.id, ModItems.grimoire(p), AdvancementType.TASK, true, true, false);
				if (p == PathType.WIND) {
					add(out, path, "wind_sonic", Items.GOAT_HORN, AdvancementType.CHALLENGE, true, true, true);
					add(out, path, "wind_crown", Items.LIGHTNING_ROD, AdvancementType.CHALLENGE, true, true, true);
				}
			}
			add(out, awakened, "hybrid", Items.ENDER_EYE, AdvancementType.GOAL, true, true, false);
			AdvancementHolder l10 = add(out, awakened, "level_10", Items.EXPERIENCE_BOTTLE, AdvancementType.TASK, true, true, false);
			AdvancementHolder l25 = add(out, l10, "level_25", Items.NETHER_STAR, AdvancementType.GOAL, true, true, false);
			add(out, l25, "mastery", Items.TOTEM_OF_UNDYING, AdvancementType.CHALLENGE, true, true, false);
			AdvancementHolder scroll = add(out, root, "scroll", ModItems.SCROLL_MAGMA, AdvancementType.TASK, true, true, false);
			add(out, scroll, "scroll_all", ModItems.SCROLL_BONE_WINGS, AdvancementType.GOAL, true, true, false);
			AdvancementHolder ritual = add(out, root, "ritual", ModItems.EARTH_HEART, AdvancementType.TASK, true, true, false);
			add(out, ritual, "boss_colossus", ModItems.STONE_CORE, AdvancementType.GOAL, true, true, false);
			add(out, ritual, "boss_countess", ModItems.BLOOD_ROSE, AdvancementType.GOAL, true, true, false);
			add(out, ritual, "boss_king", ModItems.BONE_CROWN, AdvancementType.GOAL, true, true, false);
			add(out, ritual, "boss_urgrund", ModItems.PRIMORDIAL_STONE, AdvancementType.CHALLENGE, true, true, false);
		}

		private static AdvancementHolder add(Consumer<AdvancementHolder> out, AdvancementHolder parent, String id, ItemLike icon, AdvancementType type, boolean toast, boolean chat, boolean hidden) {
			Advancement.Builder b = Advancement.Builder.advancement();
			if (parent != null) b.parent(parent);
			b.display(new ItemStack(icon), Component.translatable("advancements.maxi." + id + ".title"), Component.translatable("advancements.maxi." + id + ".description"),
					parent == null ? BG : null, type, toast, chat, hidden);
			b.addCriterion("done", CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance()));
			return b.save(out, Maxi.id(id).toString());
		}
	}
}
