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
	/** The entity whose hand is being drawn (set by ItemInHandLayerMixin), or null (first person, GUI, ground). */
	public static net.minecraft.world.entity.LivingEntity holder;
	/** This render's swing turn of the scythe in its own axes (degrees: pitch, bank about the shaft, yaw), or null. */
	private float[] swing;
	/** The swinging entity whose blade path is recorded this render (third person), or -1. */
	private int recordFor = -1;
	private boolean recordView;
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
		boolean firstPerson = ctx == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
		boolean thirdPerson = ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
		net.minecraft.world.entity.Entity who = thirdPerson ? holder : firstPerson ? mc.player : null;
		swing = who == null ? null : com.maxi.client.anim.ScytheSwing.item(who, pt, firstPerson);
		boolean rec = who != null && com.maxi.client.anim.ScytheSwing.recording(who, pt);
		recordFor = rec && thirdPerson ? who.getId() : -1;
		recordView = rec && firstPerson;
		for (MaterialPasses.Pass p : MaterialPasses.Pass.values()) {
			if (p == MaterialPasses.Pass.GLOW_BLOOM && ctx == ItemDisplayContext.GUI) continue;
			pass = p;
			super.renderByItem(stack, ctx, ps, buf, light, overlay);
		}
		pass = MaterialPasses.Pass.WOOD;
		swing = null;
		recordFor = -1;
		recordView = false;
		// first person: the ribbon lives in the hand's view space and is drawn in the same pass
		if (firstPerson) ScytheTrail.renderView(buf, pt);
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
		// super.preRender already moved the origin onto the shaft line (0.5, 0.51, 0.5): turns here pivot on the shaft
		if (swing != null) {
			ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(swing[1])); // bank about the shaft (and the back swing's half turn)
			ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(swing[0])); // pitch: blade tilts up on the wind-up, dips in the cut
			ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(swing[2])); // yaw: the shaft whips through across the cut
		}
		if (grown) ps.scale(1.45f, 1.45f, 1.45f);
		// record the blade's path once per frame (first pass) for the ribbon trail
		if (pass == MaterialPasses.Pass.WOOD) {
			if (recordFor >= 0) ScytheTrail.sampleWorld(recordFor, ps.last().pose(), frameTime);
			else if (recordView) ScytheTrail.sampleView(ps.last().pose(), frameTime);
		}
	}
}
