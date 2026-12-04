package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.nature.DruidStaffItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.util.Color;

/**
 * The druid's staff in hand, painted like the grove (docs/life-style.md): its texture lit by the world, then the sap
 * glow mask and the same mask into Veil's bloom (LifeMaterials). No bloom in a GUI slot.
 */
public class DruidStaffRenderer extends GeoItemRenderer<DruidStaffItem> {
	private static final int SOLID = 0, SAP = 1, SAP_BLOOM = 2;
	private int pass = SOLID;

	public DruidStaffRenderer() {
		super(new GeoModel<DruidStaffItem>() {
			@Override public ResourceLocation getModelResource(DruidStaffItem a) { return Maxi.id("geo/druid_staff.geo.json"); }
			@Override public ResourceLocation getTextureResource(DruidStaffItem a) { return LifeMaterials.tex("staff"); }
			@Override public ResourceLocation getAnimationResource(DruidStaffItem a) { return Maxi.id("animations/druid_staff.animation.json"); }
		});
	}

	public static void install() {
		DruidStaffItem.RENDER_PROVIDER = () -> new GeoRenderProvider() {
			private DruidStaffRenderer renderer;
			@Override public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
				if (renderer == null) renderer = new DruidStaffRenderer();
				return renderer;
			}
		};
	}

	@Override
	public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
		for (int p = SOLID; p <= SAP_BLOOM; p++) {
			if (p == SAP_BLOOM && ctx == ItemDisplayContext.GUI) continue;
			pass = p;
			super.renderByItem(stack, ctx, ps, buf, light, overlay);
		}
		pass = SOLID;
	}

	@Override
	public RenderType getRenderType(DruidStaffItem a, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return switch (pass) {
			case SOLID -> LifeMaterials.solid(LifeMaterials.tex("staff"));
			case SAP -> LifeMaterials.sap(LifeMaterials.glow("staff"));
			default -> LifeMaterials.sapBloom(LifeMaterials.glow("staff"));
		};
	}

	@Override
	public Color getRenderColor(DruidStaffItem a, float pt, int light) {
		// sap: vertex alpha is the shader's life, always full on the staff; bloom a little softer than the sap
		return switch (pass) {
			case SAP -> Color.ofARGB(255, 255, 255, 255);
			case SAP_BLOOM -> Color.ofARGB(255, 180, 180, 180);
			default -> Color.WHITE;
		};
	}

	@Override
	public void preRender(PoseStack ps, DruidStaffItem a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
		// grows out of the hand when it appears, draws back into it before it vanishes
		var who = net.minecraft.client.Minecraft.getInstance().player;
		var drawnBy = BloodScytheRenderer.holder != null ? BloodScytheRenderer.holder : who;
		if (!isReRender && drawnBy != null) { float k = com.maxi.client.WeaponShow.drawn(drawnBy, pt); ps.scale(0.6f + 0.4f * k, k, 0.6f + 0.4f * k); }
	}
}
