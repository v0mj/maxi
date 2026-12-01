package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.DecayClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.Color;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

/**
 * A Decay walker's rotted head: the Blockbench geometry of geo/decay_head.geo.json (blockbench/decay_body.bbmodel) set on
 * the head as it is drawn, whether by the vanilla model (DecayLayer) or by the rig (PlayerRigRenderer). Its bone "head"
 * carries the rig's name and pivot; under it the parts show by tier: t3_* (bare cheekbone and jaw, bone at the temple),
 * t4_* (the cranium broken open, the brain showing through it). eye_* glow green when transformed or in the Final Decay;
 * the brain glows faintly in the Final Decay.
 */
public final class DecayHead {
	private DecayHead() {}

	static final ResourceLocation GEO = Maxi.id("geo/decay_head.geo.json"), TEX = Maxi.id("textures/entity/decay_head.png");

	static final class Anim implements GeoAnimatable {
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		@Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
		@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
		@Override public double getTick(Object o) { return RenderUtil.getCurrentTick(); }
	}

	private static final Anim ANIM = new Anim();
	private static final Matrix4f HEAD = new Matrix4f();
	private static final Matrix3f HEAD_N = new Matrix3f();
	private static int tier, mode;
	private static boolean glowPass;
	private static float glow;

	private static final GeoObjectRenderer<Anim> PASS = new GeoObjectRenderer<>(new GeoModel<Anim>() {
		@Override public ResourceLocation getModelResource(Anim a) { return GEO; }
		@Override public ResourceLocation getTextureResource(Anim a) { return TEX; }
		@Override public ResourceLocation getAnimationResource(Anim a) { return Maxi.id("animations/decay_head.animation.json"); }
	}) {
		@Override
		public void renderRecursively(PoseStack ps, Anim a, GeoBone bone, RenderType rt, MultiBufferSource buf, VertexConsumer vc,
		                              boolean isReRender, float pt, int light, int overlay, int colour) {
			String n = bone.getName();
			if (n.equals("head")) {
				ps.pushPose();
				ps.last().pose().set(HEAD);
				ps.last().normal().set(HEAD_N);
				for (GeoBone child : bone.getChildBones()) renderRecursively(ps, a, child, rt, buf, vc, isReRender, pt, light, overlay, colour);
				ps.popPose();
				return;
			}
			if (n.startsWith("t3") || n.startsWith("t4")) return; // the carved body (DecayBody) has the bare jaw, skull and brain now
			boolean eyes = n.startsWith("eye"), brain = n.contains("brain");
			if (eyes && (mode & (DecayClient.TRANSFORMED | DecayClient.FINAL)) == 0) return;
			// the glow pass: only the eyes, and the brain in the Final Decay
			if (glowPass && !eyes && !(brain && (mode & DecayClient.FINAL) != 0)) {
				for (GeoBone child : bone.getChildBones()) {
					ps.pushPose();
					RenderUtil.prepMatrixForBone(ps, bone);
					renderRecursively(ps, a, child, rt, buf, vc, isReRender, pt, light, overlay, colour);
					ps.popPose();
				}
				return;
			}
			super.renderRecursively(ps, a, bone, rt, buf, vc, isReRender, pt, light, overlay, colour);
		}

		@Override
		public Color getRenderColor(Anim a, float pt, int light) {
			if (!glowPass) return Color.WHITE;
			int c = (int) (glow * 255);
			return Color.ofARGB(255, (int) (c * 0.55f), c, (int) (c * 0.25f));
		}

		@Override
		public RenderType getRenderType(Anim a, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
			return glowPass ? RenderType.eyes(tex) : RenderType.entityCutoutNoCull(tex);
		}
	};

	/** Draws the head parts for tier on a head drawn with the matrix head (the rig head bone's own matrix). */
	static void render(Matrix4f head, Matrix3f normal, int t, int m, float age, MultiBufferSource buf, int light, float pt) {
		if ((m & (DecayClient.TRANSFORMED | DecayClient.FINAL)) == 0) return;
		HEAD.set(head);
		HEAD_N.set(normal);
		tier = t;
		mode = m;
		PoseStack ps = new PoseStack();
		glowPass = false;
		PASS.render(ps, ANIM, buf, null, null, light, pt);
		if ((m & (DecayClient.TRANSFORMED | DecayClient.FINAL)) != 0) {
			glow = 0.75f + 0.25f * Mth.sin(age * 0.2f);
			glowPass = true;
			PASS.render(ps, ANIM, buf, null, null, LightTexture.FULL_BRIGHT, pt);
			glowPass = false;
		}
	}
}
