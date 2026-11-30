package com.maxi.registry;

import com.maxi.Maxi;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class ModTags {
	/** Natural blocks Earth magic may move: no ores, no containers, nothing players built. */
	public static final TagKey<Block> EARTH_BENDABLE = TagKey.create(Registries.BLOCK, Maxi.id("earthbendable"));

	private ModTags() {}
}
