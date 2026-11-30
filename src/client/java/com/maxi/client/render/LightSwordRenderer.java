package com.maxi.client.render;

import com.maxi.paths.light.LightSwordItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.util.Color;

/**
 * The light sword in hand: the Blockbench blade laid along the diagonal of a vanilla sword sprite,
 * so the vanilla "handheld" display transforms in its item JSON hold it like a sword. It is drawn
 * additive and full-bright, so it reads as a blade of light.
 */
public class LightSwordRenderer extends GeoItemRenderer<LightSwordItem> {
	static final ResourceLocation TEX = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

	public LightSwordRenderer() {
		super(new GeoModel<>() {
			@Override public ResourceLocation getModelResource(LightSwordItem a) { return com.maxi.Maxi.id("geo/light_sword.geo.json"); }
			@Override public ResourceLocation getTextureResource(LightSwordItem a) { return TEX; }
			@Override public ResourceLocation getAnimationResource(LightSwordItem a) { return com.maxi.Maxi.id("animations/light_sword.animation.json"); }
		});
	}

	public static void install() {
		LightSwordItem.RENDER_PROVIDER = () -> new GeoRenderProvider() {
			private LightSwordRenderer renderer;
			@Override
			public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
				if (renderer == null) renderer = new LightSwordRenderer();
				return renderer;
			}
		};
	}

	@Override
	public RenderType getRenderType(LightSwordItem a, ResourceLocation texture, MultiBufferSource buf, float pt) {
		return RenderType.eyes(texture);
	}

	private int tint = 0xFFFFF0;
	private float bright = 1;

	@Override
	public Color getRenderColor(LightSwordItem a, float pt, int light) {
		return Color.ofARGB(255, (int) (((tint >> 16) & 255) * bright), (int) (((tint >> 8) & 255) * bright), (int) ((tint & 255) * bright));
	}

	/**
	 * Like the prism: three additive passes, a wide warm shell, a golden rim and the white-hot body.
	 * The light piles up and burns out to white, so you see a blade of light with a golden edge.
	 */
	@Override
	public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
		float[][] passes = {{1.16f, 0xFFAE3A, 0.25f}, {1.07f, 0xFFE14A, 0.55f}, {1f, 0xFFFFF0, 1f}};
		for (float[] p : passes) {
			ps.pushPose();
			// grow each shell round the middle of the blade (it lies along the sprite's diagonal)
			ps.translate(0.66f, 0.66f, 0.5f);
			ps.scale(p[0], p[0], p[0]);
			ps.translate(-0.66f, -0.66f, -0.5f);
			tint = (int) p[1];
			bright = p[2];
			super.renderByItem(stack, ctx, ps, buf, light, overlay);
			ps.popPose();
		}
	}

	@Override
	public void preRender(PoseStack ps, LightSwordItem a, BakedGeoModel model, MultiBufferSource buf, VertexConsumer vc, boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
		if (isReRender) return;
		// undo the centring; put the grip where a sword sprite has its handle and point the blade along the diagonal
		ps.translate(-0.5f, -0.51f, -0.5f);
		ps.translate(0.2f, 0.2f, 0.5f);
		ps.mulPose(Axis.ZP.rotationDegrees(-45));
		ps.scale(0.5f, 0.5f, 0.5f);
	}
}
