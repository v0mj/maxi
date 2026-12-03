package com.maxi.client.render;

import com.maxi.Maxi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.ThrownPotion;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

/**
 * The look of a flat sprite shot of a Mirror copy (a fireball, a thrown potion), whose own picture is only a flat quad: a blob of liquid
 * chrome, the droplet of the mirror_blade model (no blade) at 0.8 blocks, turning and pulsing, in place of the sprite. Drawn by
 * MirrorChromeEntityMixin inside the chrome scope of the shot, with the pose stack at the entity.
 */
public final class MirrorBlob {
	private MirrorBlob() {}

	/** Does this shot get a blob? (Model shots, such as skulls, arrows and wind charges, are chrome as they are.) */
	public static boolean wants(Entity e) { return e instanceof Fireball || e instanceof ThrownPotion; }

	private static final class Anim implements GeoAnimatable {
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		@Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
		@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
		@Override public double getTick(Object o) { return RenderUtil.getCurrentTick(); }
	}

	private static final Anim ANIM = new Anim();

	private static final GeoObjectRenderer<Anim> PASS = new GeoObjectRenderer<>(new GeoModel<Anim>() {
		@Override public ResourceLocation getModelResource(Anim a) { return Maxi.id("geo/mirror_blade.geo.json"); }
		@Override public ResourceLocation getTextureResource(Anim a) { return Maxi.id("textures/entity/mirror_blade.png"); }
		@Override public ResourceLocation getAnimationResource(Anim a) { return Maxi.id("animations/mirror_blade.animation.json"); }
	}) {
		@Override
		public void preRender(PoseStack ps, Anim a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
		                      boolean isReRender, float pt, int light, int overlay, int colour) {
			super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
			ps.translate(-0.5f, -0.51f, -0.5f); // the object renderer centres on a block; the droplet's middle is the origin
		}

		@Override
		public void renderRecursively(PoseStack ps, Anim a, GeoBone bone, RenderType rt, MultiBufferSource buf, VertexConsumer vc,
		                              boolean isReRender, float pt, int light, int overlay, int colour) {
			if (bone.getName().equals("edge")) return; // the blade is not wanted, only the droplet
			super.renderRecursively(ps, a, bone, rt, buf, vc, isReRender, pt, light, overlay, colour);
		}

		@Override
		public RenderType getRenderType(Anim a, ResourceLocation t, @Nullable MultiBufferSource buf, float pt) { return MirrorMaterials.chrome(t); }
	};

	/**
	 * How big the droplet is drawn for this shot: the model's droplet is about 0.2 blocks across, so 4 makes a blob of about 0.8 blocks
	 * (a small fireball), 5 a big fireball, 3 a potion.
	 */
	private static float scaleOf(Entity e) {
		if (e instanceof LargeFireball) return 5f;
		if (e instanceof Fireball) return 4f;
		return 3f;
	}

	/**
	 * Draws the blob of e (the pose stack is at e's position, camera relative) into buf, which is the open chrome scope. It replaces the sprite:
	 * a lump of liquid metal, three copies of the droplet turned against each other so it reads round, always fully lit.
	 */
	public static void draw(Entity e, PoseStack ps, MultiBufferSource buf, float pt, int light) {
		float t = e.tickCount + pt;
		float size = scaleOf(e) * (1f + 0.08f * Mth.sin(t * 0.9f + e.getId()));
		ps.pushPose();
		ps.translate(0, e.getBbHeight() * 0.5, 0);
		ps.mulPose(Axis.YP.rotationDegrees(t * 14f));
		ps.mulPose(Axis.XP.rotationDegrees(t * 9f));
		ps.scale(size, size, size);
		for (int k = 0; k < 3; k++) {
			ps.pushPose();
			if (k == 1) ps.mulPose(Axis.YP.rotationDegrees(45f));
			if (k == 2) { ps.mulPose(Axis.XP.rotationDegrees(45f)); ps.mulPose(Axis.ZP.rotationDegrees(45f)); }
			PASS.render(ps, ANIM, buf, null, null, LightTexture.FULL_BRIGHT, pt);
			ps.popPose();
		}
		ps.popPose();
	}
}
