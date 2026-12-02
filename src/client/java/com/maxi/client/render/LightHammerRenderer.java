package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.light.LightHammerItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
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

/** The hammer of light in hand: glowing gold, drawn twice (world + bloom). Grows in Avatar form. */
public class LightHammerRenderer extends GeoItemRenderer<LightHammerItem> {
	private boolean bloomPass;
	private ItemDisplayContext context = ItemDisplayContext.NONE;

	public LightHammerRenderer() {
		super(new GeoModel<>() {
			@Override public ResourceLocation getModelResource(LightHammerItem a) { return Maxi.id("geo/light_hammer.geo.json"); }
			@Override public ResourceLocation getTextureResource(LightHammerItem a) { return HolyRenderTypes.WHITE; }
			@Override public ResourceLocation getAnimationResource(LightHammerItem a) { return Maxi.id("animations/light_hammer.animation.json"); }
		});
	}

	public static void install() {
		LightHammerItem.RENDER_PROVIDER = () -> new GeoRenderProvider() {
			private LightHammerRenderer renderer;
			@Override public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
				if (renderer == null) renderer = new LightHammerRenderer();
				return renderer;
			}
		};
	}

	/** The entity whose blade path is recorded this render (third person, during a blow), or -1. */
	private int recordFor = -1;
	private float frameTime;

	@Override
	public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
		long perfT0 = com.maxi.client.perf.ClientPerf.begin();
		context = ctx;
		float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		frameTime = ScytheTrail.now(pt);
		var holder = BloodScytheRenderer.holder;
		boolean third = ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || com.maxi.client.WeaponShow.rigHand;
		recordFor = third && holder != null && com.maxi.client.anim.WeaponSwing.recording(holder, pt) ? holder.getId() : -1;
		bloomPass = false;
		super.renderByItem(stack, ctx, ps, buf, light, overlay);
		if (ctx != ItemDisplayContext.GUI) {
			bloomPass = true;
			super.renderByItem(stack, ctx, ps, buf, light, overlay);
			bloomPass = false;
		}
		com.maxi.client.perf.ClientPerf.end("LightHammerRenderer.renderByItem", perfT0);
	}

	@Override
	public RenderType getRenderType(LightHammerItem a, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return bloomPass ? HolyRenderTypes.bloom(tex) : HolyRenderTypes.glow(tex);
	}

	@Override
	public Color getRenderColor(LightHammerItem a, float pt, int light) {
		return bloomPass ? Color.ofARGB(255, 170, 125, 45) : Color.ofARGB(220, 230, 180, 80);
	}

	/** In Avatar form the blade in your hands grows once more. */
	static boolean avatar() {
		var mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return false;
		return com.maxi.client.fx.HolyFxClient.awakened(mc.player.getId()); // cached per client tick, no entity scan per draw
	}

	@Override
	public void preRender(PoseStack ps, LightHammerItem a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
		if (context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || com.maxi.client.WeaponShow.rigHand) {
			if (avatar()) { ps.translate(0.5, 0, 0.5); ps.scale(1.4f, 1.4f, 1.4f); ps.translate(-0.5, 0, -0.5); }
		}
		// grows out of the grip when it appears, draws back into it before it vanishes: full length along the blade, a little in width
		var who = net.minecraft.client.Minecraft.getInstance().player;
		var drawnBy = context.firstPerson() ? who : BloodScytheRenderer.holder;
		if (drawnBy != null) { float k = com.maxi.client.WeaponShow.drawn(drawnBy, pt); ps.scale(0.6f + 0.4f * k, k, 0.6f + 0.4f * k); }
		// the gold ribbon behind the blade, sampled once per frame (first pass)
		if (!isReRender && !bloomPass && recordFor >= 0)
			ScytheTrail.sampleWorld(recordFor, ps.last().pose(), frameTime, ScytheTrail.BLADE_TIP, ScytheTrail.BLADE_NECK, true);
	}
}
