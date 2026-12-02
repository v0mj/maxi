package com.maxi.datagen;

import com.maxi.registry.ModItems;
import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;
import net.fabricmc.fabric.api.datagen.v1.FabricDataOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricModelProvider;
import net.minecraft.data.models.BlockModelGenerators;
import net.minecraft.data.models.ItemModelGenerators;
import net.minecraft.data.models.model.ModelTemplates;

/** Data generation (gradlew runDatagen, writes src/main/generated): the item models of the grimoires. */
public final class MaxiDataGen implements DataGeneratorEntrypoint {
	@Override
	public void onInitializeDataGenerator(FabricDataGenerator gen) {
		gen.createPack().addProvider(Models::new);
	}

	private static final class Models extends FabricModelProvider {
		Models(FabricDataOutput out) { super(out); }

		@Override
		public void generateBlockStateModels(BlockModelGenerators g) {}

		@Override
		public void generateItemModels(ItemModelGenerators g) {
			g.generateFlatItem(ModItems.GRIMOIRE, ModelTemplates.FLAT_ITEM);
			ModItems.GRIMOIRES.values().forEach(i -> g.generateFlatItem(i, ModelTemplates.FLAT_ITEM));
			// the Alchemist's secret scrolls (0.30.0); the older scrolls keep their hand-written models
			g.generateFlatItem(ModItems.SCROLL_HOMUNCULUS, ModelTemplates.FLAT_ITEM);
			g.generateFlatItem(ModItems.SCROLL_ACIDRAIN, ModelTemplates.FLAT_ITEM);
		}
	}
}
