package com.maxi.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import foundry.veil.api.client.render.VeilRenderSystem;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * Render types for the Light paladin's glowing Blockbench models: an additive pass into the world
 * and the same geometry again into Veil's bloom buffer, so everything holy glows past its edges.
 * (Subclass only to reach RenderType's protected state shards.)
 */
public final class HolyRenderTypes extends RenderType {
	private HolyRenderTypes() { super("", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {}); }

	/** Plain white: the model colour comes entirely from the tint. */
	public static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

	private static final Map<ResourceLocation, RenderType> GLOW = new HashMap<>(), BLOOM = new HashMap<>();

	public static RenderType glow(ResourceLocation tex) {
		return GLOW.computeIfAbsent(tex, t -> create("maxi_holy_glow", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true,
				CompositeState.builder()
						.setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
						.setTextureState(new TextureStateShard(t, false, false))
						.setTransparencyState(ADDITIVE_TRANSPARENCY)
						.setCullState(NO_CULL)
						.setWriteMaskState(COLOR_WRITE)
						.setOverlayState(OVERLAY)
						.createCompositeState(false)));
	}

	public static RenderType bloom(ResourceLocation tex) {
		return BLOOM.computeIfAbsent(tex, t -> create("maxi_holy_bloom", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true,
				CompositeState.builder()
						.setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
						.setTextureState(new TextureStateShard(t, false, false))
						.setTransparencyState(ADDITIVE_TRANSPARENCY)
						.setCullState(NO_CULL)
						.setWriteMaskState(COLOR_WRITE)
						.setOverlayState(OVERLAY)
						.setOutputState(VeilRenderSystem.BLOOM_SHARD)
						.createCompositeState(false)));
	}
}
