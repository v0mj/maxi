package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.DecayClient;
import com.maxi.paths.decay.Decay;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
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
 * The curse mark on a cursed creature (docs/decay-style.md, "The Verdict"), one GeckoLib model (tools/gen_decay_mark.js)
 * whose parts are placed from the creature's own size, so it sits on the body at any scale:
 * <ul>
 *   <li>Stage I Marked: the brand on chest and back, dim;</li>
 *   <li>Stage II Afflicted: brighter (the cracks come from {@link DecayLayer});</li>
 *   <li>Stage III Consumed: three restraints rise from the ground into the body and sway taut;</li>
 *   <li>Stage IV Doomed: the brand burns at full strength and is burned into the ground under it.</li>
 * </ul>
 * The restraints are drawn painted (lit by the world); the brand and the fissures once through the corruption shader (its
 * heartbeat is the pulse). Called from {@link DecayLayer} in the creature's model space.
 */
public final class DecayMarkRenderer {
	private DecayMarkRenderer() {}

	static final ResourceLocation GEO = Maxi.id("geo/decay_mark.geo.json"), TEX = Maxi.id("textures/entity/decay_mark.png"),
			GLOW = Maxi.id("textures/entity/decay_mark_glow.png"), ANIM = Maxi.id("animations/decay_mark.animation.json");

	static final class Fx implements GeoAnimatable {
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		@Override public void registerControllers(AnimatableManager.ControllerRegistrar c) {}
		@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
		@Override public double getTick(Object o) { return RenderUtil.getCurrentTick(); }
	}

	private static final Fx FX = new Fx();
	private static final Matrix4f BASE = new Matrix4f();
	private static final Matrix3f BASE_N = new Matrix3f();
	private static float w, h, sway, intensity;
	private static int stage;
	private static boolean humanoid, glowPass;

	private static final GeoObjectRenderer<Fx> PASS = new GeoObjectRenderer<>(new GeoModel<Fx>() {
		@Override public ResourceLocation getModelResource(Fx a) { return GEO; }
		@Override public ResourceLocation getTextureResource(Fx a) { return TEX; }
		@Override public ResourceLocation getAnimationResource(Fx a) { return ANIM; }
	}) {
		@Override
		public void renderRecursively(PoseStack ps, Fx a, GeoBone bone, RenderType rt, MultiBufferSource buf, VertexConsumer vc,
		                              boolean isReRender, float pt, int light, int overlay, int colour) {
			String n = bone.getName();
			boolean brand = n.equals("brand_front") || n.equals("brand_back");
			boolean show = brand || (n.startsWith("bind") && !n.equals("binds") && stage >= 3) || (n.equals("ground") && stage >= 4);
			if (show) {
				// restraints draw painted and glowing; the brands and the ground brand only glow
				if (glowPass || n.startsWith("bind")) {
					ps.pushPose();
					ps.last().pose().set(BASE);
					ps.last().normal().set(BASE_N);
					float k = Mth.clamp(h / 1.8f, 0.5f, 3f);
					if (brand) {
						float depth = w * (humanoid ? 0.24f : 0.46f) + 0.01f;
						// model space: the body's front (face side) is -Z
						ps.translate(0, h * 0.6f, n.equals("brand_front") ? -depth : depth);
						if (n.equals("brand_back")) ps.mulPose(Axis.YP.rotationDegrees(180));
						float s = 0.9f * k * (stage >= 4 ? 1.12f : 1f);
						ps.scale(s, s, s);
					} else if (n.equals("ground")) {
						ps.translate(0, 0.02f, 0);
						float s = Mth.clamp(w / 0.6f, 0.8f, 4f) * 1.3f;
						ps.scale(s, 1, s);
					} else {
						// the restraints: scaled to the body, each swaying taut on its own beat
						float xz = Mth.clamp(w / 0.6f, 0.7f, 4f);
						ps.scale(xz, k, xz);
						int i = n.charAt(n.length() - 1) - '0';
						ps.mulPose(Axis.YP.rotationDegrees(Mth.sin(sway * 1.7f + i * 2.1f) * 4f));
					}
					ps.translate(-bone.getPivotX() / 16f, -bone.getPivotY() / 16f, -bone.getPivotZ() / 16f);
					renderCubesOfBone(ps, bone, vc, light, overlay, colour);
					ps.popPose();
				}
			}
			for (GeoBone child : bone.getChildBones()) renderRecursively(ps, a, child, rt, buf, vc, isReRender, pt, light, overlay, colour);
		}

		@Override
		public Color getRenderColor(Fx a, float pt, int light) {
			if (!glowPass) return Color.WHITE;
			int c = (int) (intensity * 255);
			return Color.ofARGB(255, c, c, c);
		}

		@Override
		public RenderType getRenderType(Fx a, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
			return glowPass ? DecayMaterials.brand(GLOW) : RenderType.entityCutoutNoCull(TEX);
		}
	};

	/**
	 * Draws the mark of e by its decay stage. ps is the creature's model space as a render layer gets it (flipped, the model
	 * origin 1.501 above the feet): it is turned back into a frame with y up from the feet, turned with the body.
	 */
	static void render(LivingEntity e, PoseStack ps, MultiBufferSource buf, int light, float pt, boolean isHumanoid) {
		float v = DecayClient.intensity(e.getId());
		stage = Decay.stage(v);
		if (stage <= 0) return;
		w = e.getBbWidth(); h = e.getBbHeight(); humanoid = isHumanoid;
		sway = (e.tickCount + pt) * 0.1f;
		intensity = switch (stage) { case 1 -> 0.45f; case 2 -> 0.65f; case 3 -> 0.85f; default -> 1f; };
		ps.pushPose();
		ps.translate(0, 1.501f, 0);
		ps.scale(-1, -1, 1);
		BASE.set(ps.last().pose());
		BASE_N.set(ps.last().normal());
		glowPass = false;
		if (stage >= 3) PASS.render(ps, FX, buf, null, null, light, pt);
		glowPass = true;
		PASS.render(ps, FX, buf, null, null, LightTexture.FULL_BRIGHT, pt);
		glowPass = false;
		ps.popPose();
	}
}
