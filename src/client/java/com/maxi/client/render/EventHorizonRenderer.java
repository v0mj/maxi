package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.EventHorizonClient;
import com.maxi.paths.shadow.EventHorizonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws Event Horizon's black hole (geo/event_horizon_fx: the effect bones of blockbench/event_horizon.bbmodel; the caster's
 * body is played on the player rig) at the caster's feet, turned with them, at the player scale. The clip follows the
 * entity's phase. Raised, it climbs high above the caster and swells to a giant (EventHorizonEntity.lift); over the hold
 * it grows on, and not evenly: rings and mist reach out further than the dark core.
 */
public class EventHorizonRenderer extends EntityRenderer<EventHorizonEntity> {
	static final ResourceLocation GEO = Maxi.id("geo/event_horizon_fx.geo.json"), TEX = Maxi.id("textures/entity/event_horizon.png"),
			ANIM = Maxi.id("animations/event_horizon.animation.json");

	static final class Fx implements GeoAnimatable {
		String clip;
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

		@Override
		public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
			controllers.add(new AnimationController<>(this, "main", 3, state -> {
				if (clip == null) return PlayState.STOP;
				boolean loop = clip.equals("eh_charge") || clip.equals("eh_hold");
				return state.setAndContinue(loop ? RawAnimation.begin().thenLoop(clip) : RawAnimation.begin().thenPlayAndHold(clip));
			}));
		}

		@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
		@Override public double getTick(Object o) { return RenderUtil.getCurrentTick(); }
	}

	private static final Map<EventHorizonEntity, Fx> FX = new WeakHashMap<>();
	/** How far the hole being drawn has grown (0..1) and climbed (0..1). */
	private static float growth, lifted;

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
		}

		@Override
		public void renderRecursively(PoseStack ps, Fx a, GeoBone bone, RenderType rt, MultiBufferSource buf, VertexConsumer vc,
		                              boolean isReRender, float pt, int light, int overlay, int colour) {
			if (growth > 0 || lifted > 0) {
				String n = bone.getName();
				float k = switch (n) {
					case "sing" -> 1 + 0.9f * growth;
					case "acc_a", "acc_b", "acc_c" -> 1 + 0.45f * growth;
					case "mist" -> 1 + 0.25f * growth;
					case "lens" -> 1 + 0.5f * growth;
					case "void" -> (1 + 0.9f * lifted) * (1 + 0.3f * growth); // up high the dark core is the giant it should be
					default -> 1;
				};
				if (k != 1) { bone.setScaleX(bone.getScaleX() * k); bone.setScaleY(bone.getScaleY() * k); bone.setScaleZ(bone.getScaleZ() * k); }
				if (n.startsWith("tend_")) bone.setScaleX(bone.getScaleX() * (1 + 1.1f * growth)); // the tendrils reach further
			}
			super.renderRecursively(ps, a, bone, rt, buf, vc, isReRender, pt, light, overlay, colour);
		}

		@Override
		public RenderType getRenderType(Fx a, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
			return RenderType.entityTranslucentEmissive(tex);
		}
	};

	public EventHorizonRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		shadowRadius = 0;
	}

	@Override
	public void render(EventHorizonEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		if (e.fizzled()) return;
		float t = (e.tickCount + pt) / 20f;
		String clip = EventHorizonClient.phase(e, t);
		if (clip == null || clip.equals("eh_charge")) return;
		Fx fx = FX.computeIfAbsent(e, k -> new Fx());
		fx.clip = clip;
		growth = e.growth(t);
		ps.pushPose();
		ps.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		float k = lifted = e.lift(t);
		if (k > 0) { // climbs from where the hand left it (forward is -Z here) and swells round its own centre
			float s = 1 + (EventHorizonEntity.BIG - 1) * k;
			double cu = EventHorizonEntity.CORE_UP, ca = EventHorizonEntity.CORE_AHEAD;
			ps.translate(0, cu + EventHorizonEntity.LIFT_UP * k, -(ca + EventHorizonEntity.LIFT_AHEAD * k));
			ps.scale(s, s, s);
			ps.translate(0, -cu, ca);
		}
		ps.scale(0.9375f, 0.9375f, 0.9375f);
		PASS.render(ps, fx, buf, null, null, LightTexture.FULL_BRIGHT, pt);
		ps.popPose();
		growth = lifted = 0;
		super.render(e, yaw, pt, ps, buf, light);
	}

	@Override public ResourceLocation getTextureLocation(EventHorizonEntity e) { return TEX; }
	@Override public boolean shouldRender(EventHorizonEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) { return true; }
}
