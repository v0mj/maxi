package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.BoneFxClient;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.bone.BoneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Draws every BoneEntity from its Blockbench model (geo/bone_<model>.geo.json) in six material passes (BonePasses).
 * Pillars burst up out of the ground with an overshoot and sink back at the end; the shard points along its flight;
 * armour, wings and the sovereign sit on their owner's interpolated body (no lag a tick behind) and are not drawn for
 * yourself in first person. Lasting effects carry a Veil light.
 */
public class BoneRenderer extends GeoEntityRenderer<BoneEntity> {
	private BonePasses.Pass pass = BonePasses.Pass.BONE;

	public BoneRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<BoneEntity>() {
			private String file(BoneEntity e) { return "bone_" + BoneEntity.MODEL[Mth.clamp(e.kind(), 0, BoneEntity.MODEL.length - 1)]; }
			@Override public ResourceLocation getModelResource(BoneEntity e) { return Maxi.id("geo/" + file(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(BoneEntity e) { return BonePasses.TEX; }
			@Override public ResourceLocation getAnimationResource(BoneEntity e) { return Maxi.id("animations/" + file(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	static boolean onBody(BoneEntity e) {
		return e.kind() == BoneEntity.ARMOR || e.kind() == BoneEntity.WINGS || e.kind() == BoneEntity.SOVEREIGN;
	}

	@Override
	public void render(BoneEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		var mc = Minecraft.getInstance();
		Entity owner = e.owner();
		if (onBody(e) && owner == mc.player && mc.options.getCameraType().isFirstPerson()) return;
		if (onBody(e) && owner != null && owner.isInvisible()) return;
		for (BonePasses.Pass p : BonePasses.Pass.values()) {
			pass = p;
			super.render(e, yaw, pt, ps, buf, p == BonePasses.Pass.BONE || p == BonePasses.Pass.DARK ? BonePasses.lit(light) : light);
		}
		pass = BonePasses.Pass.BONE;
		float k = fade(e, pt);
		float r = switch (e.kind()) {
			case BoneEntity.PILLAR -> 3 + e.size() * 2; case BoneEntity.CRACKS -> 2 + e.size(); case BoneEntity.PRISON -> 4;
			case BoneEntity.SENTINEL -> 5; case BoneEntity.SOVEREIGN -> 8; default -> 0;
		};
		if (r > 0) {
			Vec3 at = e.getPosition(pt).add(0, e.kind() == BoneEntity.SOVEREIGN ? 2 : 1, 0);
			if (e.kind() == BoneEntity.SOVEREIGN) HolyFxClient.lasting(e.getId(), at, r, 1.3f * k, BoneFxClient.IR, BoneFxClient.IG, BoneFxClient.IB);
			else HolyFxClient.lasting(e.getId(), at, r, 0.9f * k, BoneFxClient.CR, BoneFxClient.CG, BoneFxClient.CB);
		}
	}

	@Override
	public RenderType getRenderType(BoneEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return BonePasses.type(pass);
	}

	@Override
	public Color getRenderColor(BoneEntity e, float pt, int light) {
		float t = e.tickCount + pt, glow = 0.75f + 0.25f * Mth.sin(t * 0.25f);
		if (e.kind() == BoneEntity.CRACKS) glow = Mth.clamp(t / 5f, 0, 1) * (0.8f + 0.2f * Mth.sin(t * 0.6f));
		return BonePasses.color(pass, fade(e, pt), glow);
	}

	/** 1 while alive; glows fade in quickly and out over the last 8 ticks. */
	static float fade(BoneEntity e, float pt) {
		float t = e.tickCount + pt;
		return Mth.clamp(Math.min(t / 3f, (e.life() - t) / 8f), 0, 1);
	}

	/** Ease out with an overshoot (back). */
	static float back(float u) {
		float c1 = 2.2f, c3 = c1 + 1, v = u - 1;
		return 1 + c3 * v * v * v + c1 * v * v;
	}

	@Override
	public void preRender(PoseStack ps, BoneEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		BonePasses.showOnly(model, pass);
		float t = e.tickCount + pt, s = e.size(), life = e.life();
		switch (e.kind()) {
			case BoneEntity.PILLAR -> {
				// bursts up out of the ground in 4 ticks, overshooting a little, and sinks back over its last 8
				float up = back(Mth.clamp(t / 4f, 0, 1)), down = Mth.clamp((life - t) / 8f, 0, 1);
				ps.translate(0, -(1 - up) * 3.2f * s - (1 - down) * 2.4f * s, 0);
				ps.scale(s, s, s);
			}
			case BoneEntity.CRACKS -> { ps.translate(0, 0.02, 0); ps.scale(s, 1, s); }
			case BoneEntity.PRISON -> ps.scale(s, Math.max(1, s * 0.9f), s);
			case BoneEntity.SHARD -> {
				// point along the flight (the entity's own yaw stays 0: GeckoLib turns it by 180)
				Vec3 d = new Vec3(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo);
				if (d.lengthSqr() > 1e-5) {
					float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG), pitch = (float) (-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
					ps.mulPose(Axis.YP.rotationDegrees(180 - yaw));
					ps.mulPose(Axis.XP.rotationDegrees(-pitch));
					ps.mulPose(Axis.YP.rotationDegrees(-180));
				}
				float grow = Mth.clamp(t / 4f, 0, 1);
				ps.scale(grow, grow, grow);
			}
			case BoneEntity.ARMOR, BoneEntity.WINGS, BoneEntity.SOVEREIGN -> {
				// sit exactly on the owner's body as drawn this frame
				if (e.owner() instanceof LivingEntity o) {
					Vec3 off = o.getPosition(pt).subtract(e.getPosition(pt));
					ps.translate(off.x, off.y + (o.isCrouching() ? -0.2 : 0), off.z);
					float own = Mth.rotLerp(pt, e.yRotO, e.getYRot()), body = Mth.rotLerp(pt, o.yBodyRotO, o.yBodyRot);
					ps.mulPose(Axis.YP.rotationDegrees(own - body));
				}
			}
			case BoneEntity.SENTINEL -> {
				float down = Mth.clamp((life - t) / 10f, 0, 1);
				ps.translate(0, -(1 - down) * 3.2f, 0);
			}
			default -> {}
		}
	}
}
