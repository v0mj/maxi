package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.bone.BoneEntity;
import com.maxi.paths.bone.BoneGlaiveItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.util.Color;

/**
 * The spine glaive in hand: ivory vertebrae, blackened grip, crimson crack down the fang (with bloom). Grows out of the
 * grip as it appears (WeaponShow.drawn), is larger for the bone sovereign, and leaves an ivory-crimson ribbon (ScytheTrail).
 */
public class BoneGlaiveRenderer extends GeoItemRenderer<BoneGlaiveItem> {
	private BonePasses.Pass pass = BonePasses.Pass.BONE;
	private ItemDisplayContext context = ItemDisplayContext.NONE;
	private int recordFor = -1;
	private float frameTime;

	public BoneGlaiveRenderer() {
		super(new GeoModel<>() {
			@Override public ResourceLocation getModelResource(BoneGlaiveItem a) { return Maxi.id("geo/bone_glaive.geo.json"); }
			@Override public ResourceLocation getTextureResource(BoneGlaiveItem a) { return BonePasses.TEX; }
			@Override public ResourceLocation getAnimationResource(BoneGlaiveItem a) { return Maxi.id("animations/bone_glaive.animation.json"); }
		});
	}

	public static void install() {
		BoneGlaiveItem.RENDER_PROVIDER = () -> new GeoRenderProvider() {
			private BoneGlaiveRenderer renderer;
			@Override public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
				if (renderer == null) renderer = new BoneGlaiveRenderer();
				return renderer;
			}
		};
	}

	@Override
	public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
		context = ctx;
		float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		frameTime = ScytheTrail.now(pt);
		var holder = BloodScytheRenderer.holder;
		boolean third = ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
		recordFor = third && holder != null && com.maxi.client.anim.WeaponSwing.recording(holder, pt) ? holder.getId() : -1;
		for (BonePasses.Pass p : BonePasses.Pass.values()) {
			if (ctx == ItemDisplayContext.GUI && (p == BonePasses.Pass.PALE_BLOOM || p == BonePasses.Pass.RED_BLOOM)) continue;
			pass = p;
			super.renderByItem(stack, ctx, ps, buf, p == BonePasses.Pass.BONE || p == BonePasses.Pass.DARK ? BonePasses.lit(light) : light, overlay);
		}
		pass = BonePasses.Pass.BONE;
		recordFor = -1;
	}

	@Override
	public RenderType getRenderType(BoneGlaiveItem a, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return BonePasses.type(pass);
	}

	@Override
	public Color getRenderColor(BoneGlaiveItem a, float pt, int light) {
		float t = (Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime()) + pt;
		return BonePasses.color(pass, 1f, 0.8f + 0.2f * (float) Math.sin(t * 0.3));
	}

	/** Whether this entity is the bone sovereign right now (its effect entity follows it). */
	static boolean sovereign(Entity p) {
		var level = Minecraft.getInstance().level;
		if (level == null || p == null) return false;
		for (var e : level.entitiesForRendering())
			if (e instanceof BoneEntity b && b.kind() == BoneEntity.SOVEREIGN && b.ownerId() == p.getId()) return true;
		return false;
	}

	@Override
	public void preRender(PoseStack ps, BoneGlaiveItem a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
		BonePasses.showOnly(model, pass);
		if (isReRender) return;
		boolean inHand = context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
		var drawnBy = context.firstPerson() ? Minecraft.getInstance().player : BloodScytheRenderer.holder;
		if (inHand && sovereign(drawnBy)) { ps.translate(0.5, 0, 0.5); ps.scale(1.35f, 1.35f, 1.35f); ps.translate(-0.5, 0, -0.5); }
		// grows out of the grip when it appears, draws back into it before it vanishes
		if (drawnBy != null) { float k = com.maxi.client.WeaponShow.drawn(drawnBy, pt); ps.scale(0.6f + 0.4f * k, k, 0.6f + 0.4f * k); }
		if (pass == BonePasses.Pass.BONE && recordFor >= 0)
			ScytheTrail.sampleWorld(recordFor, ps.last().pose(), frameTime, ScytheTrail.GLAIVE_TIP, ScytheTrail.GLAIVE_NECK, ScytheTrail.BONE);
	}
}
