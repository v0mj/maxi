package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.alchemy.VialEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Draws the thrown VialEntity from geo/alchemy_vial.geo.json: a tumbling glass flask. Same three passes and bone prefixes as
 * AlchemyRenderer (translucent body, additive glow, bloom): "glass" pale glass, "liquid" the element's colour (and a little
 * glow), "metal" brass, "cork" brown, "iron", "dark", "hot" glowing only. The catalyst (big) is the same model at 1.8x. The spin
 * is in the clip; a small Veil light in the element colour travels with it.
 */
public class VialRenderer extends GeoEntityRenderer<VialEntity> {
	/** 0 translucent body, 1 additive glow, 2 bloom. */
	private int pass;
	private int base, glass, liquid, metal, iron, cork, dark, hot;

	public VialRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<VialEntity>() {
			@Override public ResourceLocation getModelResource(VialEntity e) { return Maxi.id("geo/alchemy_vial.geo.json"); }
			@Override public ResourceLocation getTextureResource(VialEntity e) { return HolyRenderTypes.WHITE; }
			@Override public ResourceLocation getAnimationResource(VialEntity e) { return Maxi.id("animations/alchemy_vial.animation.json"); }
		});
		this.shadowRadius = 0;
	}

	@Override
	public void render(VialEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		int elem = AlchemyRenderer.elementColour(e.element());
		int hotCol = AlchemyRenderer.lighten(elem);
		int lit = LightTexture.pack(Math.max(LightTexture.block(light), 12), Math.max(LightTexture.sky(light), 12));
		for (pass = 0; pass < 3; pass++) {
			if (pass == 0) {
				glass = AlchemyRenderer.argb(AlchemyRenderer.GLASS, 0.35f);
				liquid = AlchemyRenderer.argb(elem, 0.85f);
				metal = AlchemyRenderer.argb(AlchemyRenderer.BRASS, 1f);
				iron = AlchemyRenderer.argb(AlchemyRenderer.IRON, 1f);
				cork = AlchemyRenderer.argb(AlchemyRenderer.CORK, 1f);
				dark = AlchemyRenderer.argb(AlchemyRenderer.DARK, 0.9f);
				hot = AlchemyRenderer.argb(0xFFFFFF, 0);
				base = metal;
			} else {
				float k = pass == 2 ? 0.5f : 1f;
				base = glass = metal = iron = cork = dark = 0xFF000000;
				liquid = TimeRenderer.scale(elem, k * 0.5f);
				hot = TimeRenderer.scale(hotCol, k);
			}
			super.render(e, yaw, pt, ps, buf, pass == 0 ? lit : light);
		}
		pass = 0;
		Vec3 at = e.getPosition(pt).add(0, 0.15, 0);
		HolyFxClient.lasting(e.getId(), at, 2f, 0.6f, ((elem >> 16) & 255) / 255f, ((elem >> 8) & 255) / 255f, (elem & 255) / 255f);
	}

	@Override
	public RenderType getRenderType(VialEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return switch (pass) {
			case 0 -> RenderType.entityTranslucent(tex);
			case 1 -> HolyRenderTypes.glow(tex);
			default -> HolyRenderTypes.bloom(tex);
		};
	}

	@Override
	public Color getRenderColor(VialEntity e, float pt, int light) { return Color.ofARGB((base >>> 24) & 255, (base >> 16) & 255, (base >> 8) & 255, base & 255); }

	@Override
	public void renderRecursively(PoseStack ps, VialEntity e, GeoBone bone, RenderType type, MultiBufferSource buf, VertexConsumer vc,
	                              boolean isReRender, float pt, int light, int overlay, int colour) {
		// the bone's prefix picks its colour; children without a prefix keep their parent's
		String n = bone.getName();
		if (n.startsWith("glass")) colour = glass;
		else if (n.startsWith("liquid")) colour = liquid;
		else if (n.startsWith("metal")) colour = metal;
		else if (n.startsWith("iron")) colour = iron;
		else if (n.startsWith("cork")) colour = cork;
		else if (n.startsWith("hot")) colour = hot;
		else if (n.startsWith("dark")) colour = dark;
		super.renderRecursively(ps, e, bone, type, buf, vc, isReRender, pt, light, overlay, colour);
	}

	@Override
	public void preRender(PoseStack ps, VialEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		// the catalyst flask is the same model, bigger
		if (e.big()) ps.scale(1.8f, 1.8f, 1.8f);
	}
}
