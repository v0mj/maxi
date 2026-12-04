package com.maxi.client.render;

import com.maxi.Maxi;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * The Life path's materials (docs/life-style.md, "spring-green light in old wood"). A painted model is drawn
 * {@link #solid} with its painted texture (bark, leaves, moss), lit by the world, then its {@code _glow} mask through
 * the Veil shader {@code maxi:life/sap} (assets/maxi/pinwheel/shaders/program/life/sap.*): sap that climbs the veins,
 * a slow pulse, vertex alpha = life (fills from the heart, leaves from the tips). {@link #sapBloom} is the same into
 * Veil's bloom buffer. Falls back to the vanilla emissive additive type when Veil cannot build the type.
 */
public final class LifeMaterials {
	private LifeMaterials() {}

	public static final ResourceLocation SAP = Maxi.id("life/sap"), SAP_BLOOM = Maxi.id("life/sap_bloom");

	public static RenderType solid(ResourceLocation tex) { return BoneMaterials.solid(tex); }

	public static RenderType sap(ResourceLocation glow) {
		RenderType rt = BoneMaterials.veil(SAP, glow);
		return rt != null ? rt : HolyRenderTypes.glow(glow);
	}

	public static RenderType sapBloom(ResourceLocation glow) {
		RenderType rt = BoneMaterials.veil(SAP_BLOOM, glow);
		return rt != null ? rt : HolyRenderTypes.bloom(glow);
	}

	/** The painted texture of a life model and its glow mask. */
	public static ResourceLocation tex(String model) { return Maxi.id("textures/entity/life/" + model + ".png"); }
	public static ResourceLocation glow(String model) { return Maxi.id("textures/entity/life/" + model + "_glow.png"); }
}
