package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.blood.BloodScytheItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.util.Color;

/** The blood scythe in hand: dark shaft, blood-red blade and a glowing edge (with bloom); grown for the vampire lord. */
public class BloodScytheRenderer extends GeoItemRenderer<BloodScytheItem> {
	private MaterialPasses.Pass pass = MaterialPasses.Pass.WOOD;
	private boolean grown;
	/** The entity whose hand is being drawn (set by ItemInHandLayerMixin), or null (first-person view-model, GUI, ground). */
	public static net.minecraft.world.entity.LivingEntity holder;
	/** The swinging entity whose blade path is recorded this render, or -1. */
	private int recordFor = -1;
	private boolean firstPersonPass;
	private float frameTime;

	public BloodScytheRenderer() {
		super(new GeoModel<BloodScytheItem>() {
			@Override public ResourceLocation getModelResource(BloodScytheItem a) { return Maxi.id("geo/blood_scythe.geo.json"); }
			@Override public ResourceLocation getTextureResource(BloodScytheItem a) { return MaterialPasses.NIGHT_DARK; }
			@Override public ResourceLocation getAnimationResource(BloodScytheItem a) { return Maxi.id("animations/blood_scythe.animation.json"); }
		});
	}

	public static void install() {
		BloodScytheItem.RENDER_PROVIDER = () -> new GeoRenderProvider() {
			private BloodScytheRenderer renderer;
			@Override public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
				if (renderer == null) renderer = new BloodScytheRenderer();
				return renderer;
			}
		};
	}

	@Override
	public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
		grown = stack.has(DataComponents.CUSTOM_MODEL_DATA) && ctx != ItemDisplayContext.GUI;
		var mc = net.minecraft.client.Minecraft.getInstance();
		float pt = mc.getTimer().getGameTimeDeltaPartialTick(false);
		frameTime = ScytheTrail.now(pt);
		// blows are body animations (the scythe turns through PAL's right_item bone), also in first person
		boolean thirdPerson = ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || com.maxi.client.WeaponShow.rigHand;
		firstPersonPass = ctx == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
		recordFor = thirdPerson && holder != null && com.maxi.client.anim.WeaponSwing.recording(holder, pt) ? holder.getId() : -1;
		for (MaterialPasses.Pass p : MaterialPasses.Pass.values()) {
			if (p == MaterialPasses.Pass.GLOW_BLOOM && ctx == ItemDisplayContext.GUI) continue;
			pass = p;
			super.renderByItem(stack, ctx, ps, buf, light, overlay);
		}
		pass = MaterialPasses.Pass.WOOD;
		recordFor = -1;
	}

	@Override
	public RenderType getRenderType(BloodScytheItem a, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return MaterialPasses.type(pass, MaterialPasses.NIGHT_DARK, MaterialPasses.NIGHT_RED);
	}

	@Override
	public Color getRenderColor(BloodScytheItem a, float pt, int light) {
		return switch (pass) {
			case GLOW -> Color.ofARGB(230, 255, 50, 60);
			case GLOW_BLOOM -> Color.ofARGB(255, grown ? 230 : 170, 16, 26);
			default -> Color.WHITE;
		};
	}

	@Override
	public void preRender(PoseStack ps, BloodScytheItem a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
		MaterialPasses.showOnly(model, pass);
		if (isReRender) return;
		if (grown) ps.scale(1.45f, 1.45f, 1.45f);
		// grows out of the hand when it appears, draws back into it before it vanishes
		var drawnBy = firstPersonPass ? net.minecraft.client.Minecraft.getInstance().player : holder;
		if (drawnBy != null) { float k = com.maxi.client.WeaponShow.drawn(drawnBy, pt); ps.scale(0.6f + 0.4f * k, k, 0.6f + 0.4f * k); }
		// record the blade's path once per frame (first pass) for the ribbon trail
		if (pass == MaterialPasses.Pass.WOOD && recordFor >= 0) ScytheTrail.sampleWorld(recordFor, ps.last().pose(), frameTime);
	}
}
