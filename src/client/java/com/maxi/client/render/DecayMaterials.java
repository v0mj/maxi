package com.maxi.client.render;

import com.maxi.Maxi;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * The Decay path's materials (docs/decay-style.md): a painted model drawn with {@link BoneMaterials#solid}, then its
 * {@code _glow} mask through the Veil shader {@code maxi:decay/corruption} (assets/maxi/pinwheel/shaders/program/decay/):
 * veins that beat, slow creep, dissolve by vertex alpha with a sickly edge. {@link #corruption} adds light (veins, cracks,
 * eyes), {@link #smoke} blends (spore and toxic clouds: mask alpha < 1 = soft volume). Falls back to the vanilla glow
 * when Veil cannot build the type.
 */
public final class DecayMaterials {
	private DecayMaterials() {}

	public static final ResourceLocation CORRUPTION = Maxi.id("decay/corruption"), CORRUPTION_BLOOM = Maxi.id("decay/corruption_bloom"),
			SMOKE = Maxi.id("decay/smoke"), BRAND = Maxi.id("decay/brand");

	public static RenderType corruption(ResourceLocation glow) {
		RenderType rt = BoneMaterials.veil(CORRUPTION, glow);
		return rt != null ? rt : HolyRenderTypes.glow(glow);
	}

	public static RenderType corruptionBloom(ResourceLocation glow) {
		RenderType rt = BoneMaterials.veil(CORRUPTION_BLOOM, glow);
		return rt != null ? rt : HolyRenderTypes.bloom(glow);
	}

	/**
	 * Curse marks drawn on or right over a creature's skin (brand, cracks): opaque glowing pixels that write depth with a polygon
	 * offset, so the creature's own skin, flushed later in the frame, cannot paint over them (additive layers would be lost).
	 */
	public static RenderType brand(ResourceLocation glow) {
		RenderType rt = BoneMaterials.veil(BRAND, glow);
		return rt != null ? rt : RenderType.eyes(glow);
	}

	public static RenderType smoke(ResourceLocation glow) {
		RenderType rt = BoneMaterials.veil(SMOKE, glow);
		return rt != null ? rt : RenderType.entityTranslucentEmissive(glow);
	}

	public static ResourceLocation tex(String model) { return Maxi.id("textures/entity/decay_" + model + ".png"); }
	public static ResourceLocation glow(String model) { return Maxi.id("textures/entity/decay_" + model + "_glow.png"); }
}
