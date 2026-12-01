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
		}
	}
}
