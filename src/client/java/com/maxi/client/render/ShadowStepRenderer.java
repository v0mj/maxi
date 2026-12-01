package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.shadow.ShadowStepEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws a Shadow Step's effect (geo/shadow_step_fx: the effect bones of blockbench/shadow_step.bbmodel, without the body,
 * which the player rig plays). Two passes on the entity's clock (ShadowStepEntity has the timeline):
 * <ul>
 *   <li>travel pass, at the start, facing along the step: shadow_step_out, then shadow_step_travel tilted towards the
 *   destination about the galaxy, so the galaxy flies along the real line; its galaxy is hidden from the hand-over on</li>
 *   <li>arrival pass, at the destination: shadow_step_in from the hand-over on, its galaxy arriving where the other left off</li>
 * </ul>
 */
public class ShadowStepRenderer extends EntityRenderer<ShadowStepEntity> {
	static final ResourceLocation GEO = Maxi.id("geo/shadow_step_fx.geo.json"), TEX = Maxi.id("textures/entity/shadow_nebula.png"),
			ANIM = Maxi.id("animations/shadow_step.animation.json");
	/** Height of the galaxy's centre (px): the travel tilt turns about it, so tilting does not move it. */
	static final float GALAXY_Y = 20.5f / 16f;

	/** One pass's animation state. */
	static final class Fx implements GeoAnimatable {
		final boolean arrive;
		ShadowStepEntity e;
		float t;
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		Fx(boolean arrive) { this.arrive = arrive; }

		@Override
		public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
			controllers.add(new AnimationController<>(this, "main", 0, state -> {
				if (e == null) return PlayState.STOP;
				String clip;
				double speed;
				if (arrive) { clip = "shadow_step_in"; speed = e.inSpeed(); }
				else if (t < e.outEnd()) { clip = "shadow_step_out"; speed = e.outSpeed(); }
				else { clip = "shadow_step_travel"; speed = 1; }
				state.getController().setAnimationSpeed(speed);
				return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(clip));
			}));
		}

		@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
		@Override public double getTick(Object o) { return RenderUtil.getCurrentTick(); }
	}

	private static final Map<ShadowStepEntity, Fx[]> FX = new WeakHashMap<>();
	private static boolean hideGalaxy;
	/** Height (px) of the body cut, where fx_ring rides while the body dissolves or re-forms; -1 = its own animation. */
	private static float ringCut = -1;

	private static final GeoObjectRenderer<Fx> PASS = new GeoObjectRenderer<>(new GeoModel<Fx>() {
		@Override public ResourceLocation getModelResource(Fx a) { return GEO; }
		@Override public ResourceLocation getTextureResource(Fx a) { return TEX; }
		@Override public ResourceLocation getAnimationResource(Fx a) { return ANIM; }
	}) {
		@Override
		public void preRender(PoseStack ps, Fx a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
		                      boolean isReRender, float pt, int light, int overlay, int colour) {
			super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
			ps.translate(-0.5f, -0.51f, -0.5f); // the object renderer centres on a block; the effect stands on the origin
			model.getBone("fx_cloud").ifPresent(b -> b.setHidden(hideGalaxy));
		}

		@Override
		public void renderRecursively(PoseStack ps, Fx a, software.bernie.geckolib.cache.object.GeoBone bone, RenderType rt, MultiBufferSource buf,
		                              VertexConsumer vc, boolean isReRender, float pt, int light, int overlay, int colour) {
			if (ringCut >= 0 && bone.getName().equals("fx_ring")) {
				bone.setPosY(ringCut * 0.9375f); // the player rig is drawn at the vanilla player scale
				bone.setScaleX(0.65f); bone.setScaleY(0.65f); bone.setScaleZ(0.65f);
				bone.setRotX(0); bone.setRotZ(0);
			}
			super.renderRecursively(ps, a, bone, rt, buf, vc, isReRender, pt, light, overlay, colour);
		}

		@Override
		public RenderType getRenderType(Fx a, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
			return RenderType.entityTranslucentEmissive(tex);
		}
	};

	public ShadowStepRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		shadowRadius = 0;
	}

	@Override
	public void render(ShadowStepEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		float t = (e.tickCount + pt) / 20f;
		if (t > e.end() + 0.1f) return;
		Fx[] fx = FX.computeIfAbsent(e, k -> new Fx[]{new Fx(false), new Fx(true)});
		for (Fx f : fx) { f.e = e; f.t = t; }
		float facing = 180 - e.getYRot();
		if (t < e.travelEnd()) {
			hideGalaxy = t >= e.arrive();
			float c = t < e.outEnd() ? com.maxi.client.fx.ShadowFxClient.outCut(t * e.outSpeed()) : -1;
			ringCut = c > 0 && c < 33 ? c : -1;
			ps.pushPose();
			ps.mulPose(Axis.YP.rotationDegrees(facing));
			if (t >= e.outEnd()) {
				ps.translate(0, GALAXY_Y, 0);
				ps.mulPose(Axis.XP.rotationDegrees(-e.getXRot()));
				ps.translate(0, -GALAXY_Y, 0);
			}
			PASS.render(ps, fx[0], buf, null, null, LightTexture.FULL_BRIGHT, pt);
			ps.popPose();
		}
		if (t >= e.arrive()) {
			hideGalaxy = false;
			float c = com.maxi.client.fx.ShadowFxClient.inCut((t - e.arrive()) * e.inSpeed());
			ringCut = c > 0 && c < 33 ? c : -1;
			var o = e.offset();
			ps.pushPose();
			ps.translate(o.x, o.y, o.z);
			ps.mulPose(Axis.YP.rotationDegrees(facing));
			PASS.render(ps, fx[1], buf, null, null, LightTexture.FULL_BRIGHT, pt);
			ps.popPose();
		}
		hideGalaxy = false;
		ringCut = -1;
		super.render(e, yaw, pt, ps, buf, light);
	}

	@Override public ResourceLocation getTextureLocation(ShadowStepEntity e) { return TEX; }
	@Override public boolean shouldRender(ShadowStepEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) { return true; }
}
