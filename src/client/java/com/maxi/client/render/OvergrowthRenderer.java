package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.anim.PlayerRig;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.client.fx.OvergrowthClient;
import com.maxi.paths.bone.BoneOvergrowthEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.AbstractClientPlayer;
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
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.Color;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Draws skeletal overgrowth: the bone of geo/bone_overgrowth (blockbench/bone_overgrowth.bbmodel) on an overgrown player.
 * Its bones carry the player rig's names (body, torso, head, arms, forearms, legs, shins): each of those is set exactly
 * where the rig has just drawn that bone (PlayerRigRenderer.JOINTS), so the growth follows every pose; the growth bones
 * under them (g_*) play the same clip as the rig at the same time (grow in ovg_mutate, break away in ovg_shed, full in the
 * rest). A faint pale glow lies over the bone while it grows and breaks away, a Veil light with it.
 */
public final class OvergrowthRenderer {
	private OvergrowthRenderer() {}

	static final ResourceLocation GEO = Maxi.id("geo/bone_overgrowth.geo.json"), TEX = Maxi.id("textures/entity/bone_overgrowth.png"),
			GLOW = Maxi.id("textures/entity/bone_overgrowth_glow.png");
	static final Set<String> RIG_BONES = Set.of("body", "torso", "head", "right_arm", "right_forearm", "left_arm", "left_forearm",
			"right_leg", "right_shin", "left_leg", "left_shin");

	/** One per overgrown player: plays whatever clip that player's rig plays. */
	static final class Growth implements GeoAnimatable {
		final int entityId;
		private int seen = -1;
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		Growth(int entityId) { this.entityId = entityId; }

		@Override
		public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
			controllers.add(new AnimationController<>(this, "main", 0, state -> {
				PlayerRig r = PlayerRig.get(entityId);
				String clip = r == null ? null : r.clip();
				if (clip == null || !clip.startsWith("ovg_")) return PlayState.STOP; // rest: the full growth
				var ctl = state.getController();
				if (r.speed() > 0) ctl.transitionLength((int) Math.round(r.fade() * r.speed()));
				ctl.setAnimationSpeed(r.speed());
				if (r.plays() != seen) { if (seen >= 0) ctl.forceAnimationReset(); seen = r.plays(); }
				return state.setAndContinue(r.loops() ? RawAnimation.begin().thenLoop(clip) : RawAnimation.begin().thenPlayAndHold(clip));
			}));
		}

		@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
		@Override public double getTick(Object o) { return RenderUtil.getCurrentTick(); }
	}

	private static final Map<Integer, Growth> GROWTHS = new HashMap<>();
	private static Map<String, PlayerRigRenderer.Joint> joints;
	private static boolean glowPass;
	private static float glow;

	private static final GeoObjectRenderer<Growth> PASS = new GeoObjectRenderer<>(new GeoModel<Growth>() {
		@Override public ResourceLocation getModelResource(Growth a) { return GEO; }
		@Override public ResourceLocation getTextureResource(Growth a) { return TEX; }
		@Override public ResourceLocation getAnimationResource(Growth a) { return PlayerRig.OVERGROWTH_ANIMATIONS; }
	}) {
		@Override
		public void renderRecursively(PoseStack ps, Growth a, GeoBone bone, RenderType rt, MultiBufferSource buf, VertexConsumer vc,
		                              boolean isReRender, float pt, int light, int overlay, int colour) {
			if (!RIG_BONES.contains(bone.getName())) { super.renderRecursively(ps, a, bone, rt, buf, vc, isReRender, pt, light, overlay, colour); return; }
			// a rig bone: exactly where the rig drew it this frame
			PlayerRigRenderer.Joint j = joints.get(bone.getName());
			if (j == null) return;
			ps.pushPose();
			ps.last().pose().set(j.pose());
			ps.last().normal().set(j.normal());
			renderCubesOfBone(ps, bone, vc, light, overlay, colour);
			for (GeoBone child : bone.getChildBones()) renderRecursively(ps, a, child, rt, buf, vc, isReRender, pt, light, overlay, colour);
			ps.popPose();
		}

		@Override
		public Color getRenderColor(Growth a, float pt, int light) {
			if (!glowPass) return Color.WHITE;
			// rune brightness follows the growth (strongest as it tears out); alpha is the spectral shader's life
			int c = (int) ((0.35f + 0.65f * glow) * 255);
			return Color.ofARGB(255, c, c, c);
		}

		@Override
		public RenderType getRenderType(Growth a, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
			return glowPass ? BoneMaterials.spectral(GLOW) : RenderType.entityCutoutNoCull(tex); // runes only (tools/bone_glow_masks.js)
		}
	};

	/** Draws the overgrowth of p (if it has one) on the rig bones just drawn. */
	static void render(AbstractClientPlayer p, PlayerRig rig, float pt, MultiBufferSource buf, int light) {
		BoneOvergrowthEntity e = OvergrowthClient.of(p.getId());
		if (e == null) { GROWTHS.remove(p.getId()); return; }
		joints = PlayerRigRenderer.JOINTS.get(p.getId());
		if (joints == null || joints.get("body") == null) return;
		Growth g = GROWTHS.computeIfAbsent(p.getId(), Growth::new);
		float t = e.tickCount + pt;
		// pale while it grows (strongest as the spikes tear out), a breath of it while formed, a flicker as it breaks away
		glow = t < BoneOvergrowthEntity.FORMED ? Mth.clamp(Math.min(t / 14f, (BoneOvergrowthEntity.FORMED - t) / 20f + 0.25f), 0, 1)
				: e.shedding() ? Math.max(0, 0.6f - (t - e.shedAt()) / 25f) : 0.12f + 0.06f * Mth.sin(t * 0.15f);
		PoseStack ps = new PoseStack();
		glowPass = false;
		PASS.render(ps, g, buf, null, null, light, pt);
		if (glow > 0.02f) {
			glowPass = true;
			PASS.render(ps, g, buf, null, null, LightTexture.FULL_BRIGHT, pt);
			glowPass = false;
			if (glow > 0.2f) HolyFxClient.lasting(e.getId(), p.getPosition(pt).add(0, 1.3, 0), 4f, 0.7f * glow, 0.86f, 0.9f, 1f);
		}
	}

	/** The overgrowth entity itself draws nothing: the bone is drawn on the player (or particles only, on a mob). */
	public static class Marker extends EntityRenderer<BoneOvergrowthEntity> {
		public Marker(EntityRendererProvider.Context ctx) { super(ctx); shadowRadius = 0; }
		@Override public ResourceLocation getTextureLocation(BoneOvergrowthEntity e) { return TEX; }
	}
}
