package com.maxi.client.render;

import com.maxi.Maxi;
import foundry.veil.api.client.render.rendertype.VeilRenderType;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * The Bone path's materials (docs/bone-style.md). A painted model is drawn twice:
 * <ul>
 *   <li>{@link #solid}: its painted texture (ivory, stone, charcoal, gold), lit by the world like any block;</li>
 *   <li>{@link #spectral}: its {@code _glow} mask through the Veil shader {@code maxi:bone/spectral}
 *       (assets/maxi/pinwheel/shaders/program/bone/spectral.*): rune shimmer, fresnel rim on ghost parts, dissolve by
 *       vertex alpha. {@link #spectralBloom} is the same into Veil's bloom buffer, for the few cores that should bloom.</li>
 * </ul>
 * If Veil cannot build the render type (shader failed to compile, resource reload in progress) the vanilla emissive
 * additive type from {@link HolyRenderTypes} stands in, so the glow never disappears or crashes the frame.
 */
public final class BoneMaterials {
	private BoneMaterials() {}

	public static final ResourceLocation SPECTRAL = Maxi.id("bone/spectral"), SPECTRAL_BLOOM = Maxi.id("bone/spectral_bloom");
	private static final Map<ResourceLocation, RenderType> SOLID = new HashMap<>();

	public static RenderType solid(ResourceLocation tex) {
		return SOLID.computeIfAbsent(tex, RenderType::entityCutoutNoCull);
	}

	public static RenderType spectral(ResourceLocation glow) {
		RenderType rt = veil(SPECTRAL, glow);
		return rt != null ? rt : HolyRenderTypes.glow(glow);
	}

	public static RenderType spectralBloom(ResourceLocation glow) {
		RenderType rt = veil(SPECTRAL_BLOOM, glow);
		return rt != null ? rt : HolyRenderTypes.bloom(glow);
	}

	private static boolean warned;

	private static RenderType veil(ResourceLocation id, ResourceLocation tex) {
		try {
			RenderType rt = VeilRenderType.get(id, tex.toString());
			if (rt == null && !warned) { warned = true; Maxi.LOG.warn("Bone material {} unavailable, using the vanilla glow", id); }
			return rt;
		} catch (RuntimeException ex) {
			if (!warned) { warned = true; Maxi.LOG.warn("Bone material {} failed: {}", id, ex.toString()); }
			return null;
		}
	}

	/** The painted texture of a bone model and its glow mask. */
	public static ResourceLocation tex(String model) { return Maxi.id("textures/entity/bone/" + model + ".png"); }
	public static ResourceLocation glow(String model) { return Maxi.id("textures/entity/bone/" + model + "_glow.png"); }
}
