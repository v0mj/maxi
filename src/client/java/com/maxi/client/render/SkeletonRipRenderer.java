package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.client.fx.RipClient;
import com.maxi.paths.bone.Ragdoll;
import com.maxi.paths.bone.SkeletonRipEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

import java.util.Map;

/**
 * Draws the skeleton torn out by skeleton rip (geo/rip_skeleton, blockbench/rip_skeleton.bbmodel) on its ragdoll: every
 * part is a bone of the Blockbench model, set on the joints the server simulates (RipClient.joint), turned so it runs from
 * its joint to the next and faces the way the chest faces. Lit by its own pale glow while it is torn out and flies (a
 * Veil light and a faint additive pass), then by the world once it lies still.
 */
public class SkeletonRipRenderer extends EntityRenderer<SkeletonRipEntity> {
	static final ResourceLocation GEO = Maxi.id("geo/rip_skeleton.geo.json"), TEX = Maxi.id("textures/entity/rip_skeleton.png"), GLOW = Maxi.id("textures/entity/rip_skeleton_glow.png"),
			ANIM = Maxi.id("animations/bone_skeleton.animation.json");

	/** Part -> {pivot joint, far joint}: the part runs from the first to the second (skull and torso: up from / down from the neck). */
	private static final Map<String, int[]> PARTS = Map.ofEntries(
			Map.entry("skull", new int[]{Ragdoll.NECK, Ragdoll.SKULL}), Map.entry("torso", new int[]{Ragdoll.NECK, Ragdoll.PELVIS}),
			Map.entry("upper_arm_r", new int[]{Ragdoll.SH_R, Ragdoll.EL_R}), Map.entry("forearm_r", new int[]{Ragdoll.EL_R, Ragdoll.HA_R}),
			Map.entry("upper_arm_l", new int[]{Ragdoll.SH_L, Ragdoll.EL_L}), Map.entry("forearm_l", new int[]{Ragdoll.EL_L, Ragdoll.HA_L}),
			Map.entry("thigh_r", new int[]{Ragdoll.HIP_R, Ragdoll.KN_R}), Map.entry("shin_r", new int[]{Ragdoll.KN_R, Ragdoll.FT_R}),
			Map.entry("thigh_l", new int[]{Ragdoll.HIP_L, Ragdoll.KN_L}), Map.entry("shin_l", new int[]{Ragdoll.KN_L, Ragdoll.FT_L}));

	static final class Fx implements GeoAnimatable {
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		@Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
		@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
		@Override public double getTick(Object o) { return RenderUtil.getCurrentTick(); }
	}

	private static final Fx FX = new Fx();
	/** The frame being drawn: the entity's own pose, where it stands, its joints, size, and whether this is the glow pass. */
	private static final Matrix4f BASE = new Matrix4f();
	private static final Matrix3f BASE_N = new Matrix3f();
	private static Vec3 origin = Vec3.ZERO;
	private static final Vec3[] J = new Vec3[Ragdoll.N];
	private static float size = 1, glow;
	private static boolean glowPass;

	private static final GeoObjectRenderer<Fx> PASS = new GeoObjectRenderer<>(new GeoModel<Fx>() {
		@Override public ResourceLocation getModelResource(Fx a) { return GEO; }
		@Override public ResourceLocation getTextureResource(Fx a) { return TEX; }
		@Override public ResourceLocation getAnimationResource(Fx a) { return ANIM; }
	}) {
		@Override
		public void renderRecursively(PoseStack ps, Fx a, GeoBone bone, RenderType rt, MultiBufferSource buf, VertexConsumer vc,
		                              boolean isReRender, float pt, int light, int overlay, int colour) {
			int[] joints = PARTS.get(bone.getName());
			if (joints == null) { // the root: only its parts
				for (GeoBone child : bone.getChildBones()) renderRecursively(ps, a, child, rt, buf, vc, isReRender, pt, light, overlay, colour);
				return;
			}
			Vec3 from = J[joints[0]], to = J[joints[1]];
			Vec3 up = bone.getName().equals("skull") ? to.subtract(from) : from.subtract(to);
			Quaternionf q = frame(up, chest());
			ps.pushPose();
			ps.last().pose().set(BASE);
			ps.last().normal().set(BASE_N);
			ps.translate(from.x - origin.x, from.y - origin.y, from.z - origin.z);
			ps.mulPose(q);
			ps.scale(size, size, size);
			ps.translate(-bone.getPivotX() / 16f, -bone.getPivotY() / 16f, -bone.getPivotZ() / 16f);
			renderCubesOfBone(ps, bone, vc, light, overlay, colour);
			ps.popPose();
		}

		@Override
		public software.bernie.geckolib.util.Color getRenderColor(Fx a, float pt, int light) {
			if (!glowPass) return software.bernie.geckolib.util.Color.WHITE;
			int c = (int) ((0.3f + 0.7f * glow) * 255);
			return software.bernie.geckolib.util.Color.ofARGB(255, c, c, c);
		}

		@Override
		public RenderType getRenderType(Fx a, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
			return glowPass ? BoneMaterials.spectral(GLOW) : RenderType.entityCutoutNoCull(tex); // runes only (tools/bone_glow_masks.js)
		}
	};

	/** The way the chest faces (from the spine to the sternum). */
	private static Vec3 chest() {
		Vec3 spine = J[Ragdoll.NECK].add(J[Ragdoll.PELVIS]).scale(0.5), f = J[Ragdoll.STERNUM].subtract(spine);
		return f.lengthSqr() < 1e-9 ? new Vec3(0, 0, 1) : f.normalize();
	}

	/** Turns the model's +Y onto up and its front (-Z) as near as it can onto fwd. */
	static Quaternionf frame(Vec3 up, Vec3 fwd) {
		Vec3 y = up.lengthSqr() < 1e-9 ? new Vec3(0, 1, 0) : up.normalize();
		Vec3 front = fwd.subtract(y.scale(fwd.dot(y)));
		if (front.lengthSqr() < 1e-6) front = Math.abs(y.y) < 0.9 ? new Vec3(0, 1, 0).subtract(y.scale(y.y)) : new Vec3(0, 0, 1).subtract(y.scale(y.z));
		Vec3 z = front.normalize().scale(-1), x = y.cross(z);
		Matrix3f m = new Matrix3f((float) x.x, (float) x.y, (float) x.z, (float) y.x, (float) y.y, (float) y.z, (float) z.x, (float) z.y, (float) z.z);
		return new Quaternionf().setFromNormalized(m);
	}

	public SkeletonRipRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		shadowRadius = 0;
	}

	@Override
	public void render(SkeletonRipEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		// the dragged body reaches its place a few ticks late on the client (entity interpolation): until it is there and the
		// skeleton is still inside it, nothing to draw (it would stand beside the body)
		if (e.tickCount < SkeletonRipEntity.GRAB + 5 && e.tornAt() < 0 || !RipClient.hasJoints(e.getId())) return;
		for (int i = 0; i < Ragdoll.N; i++) J[i] = RipClient.joint(e.getId(), i, pt);
		origin = e.getPosition(pt);
		size = e.size();
		BASE.set(ps.last().pose());
		BASE_N.set(ps.last().normal());
		// glows while it is torn out and in flight, fading as it settles
		float t = e.tickCount + pt, torn = e.tornAt() < 0 ? Float.MAX_VALUE : e.tornAt();
		glow = t < torn ? Math.min(1, (t - SkeletonRipEntity.GRAB) / 8f) : Math.max(0, 1 - (t - torn) / 40f);
		int lit = t < torn + 10 ? LightTexture.FULL_BRIGHT : light;
		glowPass = false;
		PASS.render(ps, FX, buf, null, null, lit, pt);
		if (glow > 0.02f) {
			glowPass = true;
			PASS.render(ps, FX, buf, null, null, LightTexture.FULL_BRIGHT, pt);
			glowPass = false;
			HolyFxClient.lasting(e.getId(), J[Ragdoll.STERNUM], 4.5f * size, 0.9f * glow, 0.86f, 0.9f, 1.0f);
		}
		super.render(e, yaw, pt, ps, buf, light);
	}

	@Override public ResourceLocation getTextureLocation(SkeletonRipEntity e) { return TEX; }
	@Override public boolean shouldRender(SkeletonRipEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) { return true; }
}
