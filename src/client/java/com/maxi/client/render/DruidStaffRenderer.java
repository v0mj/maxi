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

/** The druid's staff in hand: bark, leaves and a glowing crystal (with bloom), one pass each. */
public class DruidStaffRenderer extends GeoItemRenderer<DruidStaffItem> {
	private MaterialPasses.Pass pass = MaterialPasses.Pass.WOOD;

	public DruidStaffRenderer() {
		super(new GeoModel<DruidStaffItem>() {
			@Override public ResourceLocation getModelResource(DruidStaffItem a) { return Maxi.id("geo/druid_staff.geo.json"); }
			@Override public ResourceLocation getTextureResource(DruidStaffItem a) { return MaterialPasses.BARK; }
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
		for (MaterialPasses.Pass p : MaterialPasses.Pass.values()) {
			if (p == MaterialPasses.Pass.GLOW_BLOOM && ctx == ItemDisplayContext.GUI) continue;
			pass = p;
			super.renderByItem(stack, ctx, ps, buf, light, overlay);
		}
		pass = MaterialPasses.Pass.WOOD;
	}

	@Override
	public RenderType getRenderType(DruidStaffItem a, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return MaterialPasses.type(pass, MaterialPasses.LEAVES);
	}

	@Override
	public Color getRenderColor(DruidStaffItem a, float pt, int light) {
		return switch (pass) {
			case GLOW -> Color.ofARGB(220, 170, 255, 120);
			case GLOW_BLOOM -> Color.ofARGB(255, 90, 170, 60);
			default -> Color.WHITE;
		};
	}

	@Override
	public void preRender(PoseStack ps, DruidStaffItem a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
		MaterialPasses.showOnly(model, pass);
		// grows out of the hand when it appears, draws back into it before it vanishes
		var who = net.minecraft.client.Minecraft.getInstance().player;
		var drawnBy = BloodScytheRenderer.holder != null ? BloodScytheRenderer.holder : who;
		if (!isReRender && drawnBy != null) { float k = com.maxi.client.WeaponShow.drawn(drawnBy, pt); ps.scale(0.6f + 0.4f * k, k, 0.6f + 0.4f * k); }
	}
}
