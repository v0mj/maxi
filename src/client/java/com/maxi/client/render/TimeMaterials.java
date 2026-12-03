package com.maxi.client.render;

import com.maxi.Maxi;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * The Time path's materials (docs/time-style.md, "Broken Time"). Models are painted textures plus a {@code _glow} mask:
 * <ul>
 *   <li>{@link #fracture}: the {@code crack*} bones. Glow mask through {@code maxi:time/fracture}: slow pulse, blue/red
 *       chromatic fringe, dissolve by vertex alpha with a white rim. Additive;</li>
 *   <li>{@link #fractureBloom}: the same into Veil's bloom buffer (draw crack bones twice, like Bone/Light);</li>
 *   <li>{@link #glass}: the {@code glass*} bones. Painted texture (alpha = pane) through {@code maxi:time/fracture_glass}:
 *       translucent, no cull, no depth write, fringe on edges, dissolve.</li>
 * </ul>
 * {@code ink*} bones use {@link BoneMaterials#solid}. Falls back to vanilla types when Veil cannot build a type.
 */
public final class TimeMaterials {
	private TimeMaterials() {}

	public static final ResourceLocation FRACTURE = Maxi.id("time/fracture"), FRACTURE_BLOOM = Maxi.id("time/fracture_bloom"),
			GLASS = Maxi.id("time/fracture_glass");

	/** Crack light: pass the model's glow mask. */
	public static RenderType fracture(ResourceLocation glow) {
		RenderType rt = BoneMaterials.veil(FRACTURE, glow);
		return rt != null ? rt : HolyRenderTypes.glow(glow);
	}

	public static RenderType fractureBloom(ResourceLocation glow) {
		RenderType rt = BoneMaterials.veil(FRACTURE_BLOOM, glow);
		return rt != null ? rt : HolyRenderTypes.bloom(glow);
	}

	/** Glass panes: pass the model's painted texture. */
	public static RenderType glass(ResourceLocation tex) {
		RenderType rt = BoneMaterials.veil(GLASS, tex);
		return rt != null ? rt : RenderType.entityTranslucent(tex);
	}

	public static ResourceLocation tex(String model) { return Maxi.id("textures/entity/time/" + model + ".png"); }
	public static ResourceLocation glow(String model) { return Maxi.id("textures/entity/time/" + model + "_glow.png"); }
}
