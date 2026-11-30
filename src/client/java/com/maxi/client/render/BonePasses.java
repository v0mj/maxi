package com.maxi.client.render;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * Bone models are plain vanilla bone (tools/gen_bone_models.js): bones named bone* carry the bone block's side texture,
 * end* its top (the ring of a cut bone). A renderer draws the model once per texture with the other bones hidden.
 */
public final class BonePasses {
	private BonePasses() {}

	public enum Pass { SIDE, END }

	public static final ResourceLocation SIDE = ResourceLocation.withDefaultNamespace("textures/block/bone_block_side.png");
	public static final ResourceLocation END = ResourceLocation.withDefaultNamespace("textures/block/bone_block_top.png");

	public static void showOnly(BakedGeoModel model, Pass pass) {
		String keep = pass == Pass.SIDE ? "bone" : "end";
		for (GeoBone b : model.topLevelBones()) walk(b, keep);
	}

	private static void walk(GeoBone b, String keep) {
		String n = b.getName();
		if (n.startsWith("bone") || n.startsWith("end")) b.setHidden(!n.startsWith(keep));
		for (GeoBone c : b.getChildBones()) walk(c, keep);
	}

	public static RenderType type(Pass pass) {
		return RenderType.entityCutoutNoCull(pass == Pass.SIDE ? SIDE : END);
	}
}
