package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.mirror.MirrorShard;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Draws a Quecksilberklinge (geo/mirror_blade, clip stretch) in chrome: hanging in the fan in front of the arm, then flying, pointing along its flight. */
public class MirrorShardRenderer extends GeoEntityRenderer<MirrorShard> {
	public MirrorShardRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<MirrorShard>() {
			@Override public ResourceLocation getModelResource(MirrorShard e) { return Maxi.id("geo/mirror_blade.geo.json"); }
			@Override public ResourceLocation getTextureResource(MirrorShard e) { return Maxi.id("textures/entity/mirror_blade.png"); }
			@Override public ResourceLocation getAnimationResource(MirrorShard e) { return Maxi.id("animations/mirror_blade.animation.json"); }
		});
		this.shadowRadius = 0;
	}

	@Override
	public void render(MirrorShard e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		// hanging in the fan the metal is still liquid and swims; in flight it is a hard blade
		try (ChromeBuffers cb = ChromeBuffers.open(new ChromeState().liquid(e.hanging() ? 0.6f : 0.12f))) { super.render(e, yaw, pt, ps, cb, light); }
	}

	@Override
	protected void applyRotations(MirrorShard e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		// the blade's point is -z: 180 - yaw puts it along the flight, the pitch tilts it up and down
		ps.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		ps.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(pt, e.xRotO, e.getXRot())));
		float s = SCALE;
		if (e.hanging()) {
			// in the fan: it grows out of the arm, wobbles on the spot and stretches and shrinks a little (a drop of mercury that cannot rest)
			float t = e.tickCount + pt;
			float grow = Mth.clamp(t / 4f, 0f, 1f);
			grow = grow * grow * (3f - 2f * grow);
			ps.mulPose(Axis.ZP.rotationDegrees(7f * Mth.sin(t * 1.7f + e.getId() * 0.9f)));
			ps.mulPose(Axis.XP.rotationDegrees(3.5f * Mth.sin(t * 2.3f + e.getId() * 0.4f)));
			s *= 0.35f + 0.65f * grow;
			float stretch = 1f + 0.14f * Mth.sin(t * 2.9f + e.getId());
			ps.scale(s, s, s * stretch);
			return;
		}
		ps.scale(s, s, s);
	}

	/** Big enough to read from over the shoulder and in first person. */
	private static final float SCALE = 2.8f;
}
