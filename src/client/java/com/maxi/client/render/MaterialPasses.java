package com.maxi.client.render;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * Nature models mix materials by bone name: bones starting with "wood" are drawn with bark, "leaf"
 * with leaves, "glow" additive with bloom. A renderer draws the model once per material and hides
 * the other materials' bones each time (bones without a prefix are structure and always kept).
 */
public final class MaterialPasses {
	private MaterialPasses() {}

	public enum Pass { WOOD, LEAF, GLOW, GLOW_BLOOM }

	public static final ResourceLocation BARK = ResourceLocation.withDefaultNamespace("textures/block/dark_oak_log.png");
	public static final ResourceLocation LEAVES = ResourceLocation.withDefaultNamespace("textures/block/azalea_leaves.png");
	public static final ResourceLocation BLOSSOM = ResourceLocation.withDefaultNamespace("textures/block/flowering_azalea_leaves.png");

	public static void showOnly(BakedGeoModel model, Pass pass) {
		String keep = switch (pass) { case WOOD -> "wood"; case LEAF -> "leaf"; default -> "glow"; };
		for (GeoBone b : model.topLevelBones()) walk(b, keep);
	}

	private static void walk(GeoBone b, String keep) {
		String n = b.getName();
		if (n.startsWith("wood") || n.startsWith("leaf") || n.startsWith("glow")) b.setHidden(!n.startsWith(keep));
		for (GeoBone c : b.getChildBones()) walk(c, keep);
	}

	public static RenderType type(Pass pass, ResourceLocation leaves) {
		return switch (pass) {
			case WOOD -> RenderType.entityCutoutNoCull(BARK);
			case LEAF -> RenderType.entityCutoutNoCull(leaves);
			case GLOW -> HolyRenderTypes.glow(HolyRenderTypes.WHITE);
			case GLOW_BLOOM -> HolyRenderTypes.bloom(HolyRenderTypes.WHITE);
		};
	}
}
