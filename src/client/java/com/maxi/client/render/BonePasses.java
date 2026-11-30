package com.maxi.client.render;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.util.Color;

/**
 * Bone models mix four materials by bone-name prefix (tools/gen_bone_models.js): bone* ivory bone and dark* blackened
 * bone (the bone block texture, lit by the world), glow* a pale spectral glow and red* the crimson in the cracks
 * (additive, and again into Veil's bloom buffer). A renderer draws the model once per pass with the other materials hidden.
 */
public final class BonePasses {
	private BonePasses() {}

	public enum Pass { BONE, DARK, PALE, PALE_BLOOM, RED, RED_BLOOM }

	public static final ResourceLocation TEX = ResourceLocation.withDefaultNamespace("textures/block/bone_block_side.png");

	static String prefix(Pass p) {
		return switch (p) { case BONE -> "bone"; case DARK -> "dark"; case PALE, PALE_BLOOM -> "glow"; case RED, RED_BLOOM -> "red"; };
	}

	public static void showOnly(BakedGeoModel model, Pass pass) {
		String keep = prefix(pass);
		for (GeoBone b : model.topLevelBones()) walk(b, keep);
	}

	private static void walk(GeoBone b, String keep) {
		String n = b.getName();
		if (n.startsWith("bone") || n.startsWith("dark") || n.startsWith("glow") || n.startsWith("red")) b.setHidden(!n.startsWith(keep));
		for (GeoBone c : b.getChildBones()) walk(c, keep);
	}

	public static RenderType type(Pass pass) {
		return switch (pass) {
			case BONE, DARK -> RenderType.entityCutoutNoCull(TEX);
			case PALE, RED -> HolyRenderTypes.glow(HolyRenderTypes.WHITE);
			case PALE_BLOOM, RED_BLOOM -> HolyRenderTypes.bloom(HolyRenderTypes.WHITE);
		};
	}

	/** Tint per pass; k fades the glow (0..1), glow scales the crimson's strength. */
	public static Color color(Pass pass, float k, float glow) {
		return switch (pass) {
			case BONE -> Color.ofARGB(255, 238, 230, 212);
			case DARK -> Color.ofARGB(255, 70, 60, 58);
			case PALE -> Color.ofARGB((int) (150 * k), 255, 244, 222);
			case PALE_BLOOM -> Color.ofARGB(255, (int) (120 * k), (int) (112 * k), (int) (100 * k));
			case RED -> Color.ofARGB((int) (230 * k), 255, (int) (50 + 30 * glow), 40);
			case RED_BLOOM -> Color.ofARGB(255, (int) (190 * k * glow), (int) (14 * k * glow), (int) (16 * k * glow));
		};
	}

	/** World light for solid bone, never quite black (bone keeps a faint pallor in the dark). */
	public static int lit(int light) {
		return net.minecraft.client.renderer.LightTexture.pack(Math.max(net.minecraft.client.renderer.LightTexture.block(light), 5),
				net.minecraft.client.renderer.LightTexture.sky(light));
	}
}
