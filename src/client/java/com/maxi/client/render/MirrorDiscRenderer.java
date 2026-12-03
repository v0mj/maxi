package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.mirror.MirrorDiscEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws the parry disc (model geo/mirror_disc.geo.json, clips form / idle). The server entity trails its owner by a tick or two, so
 * the disc is put where it belongs from the owner's own interpolated eye and view every frame (the same formula as the server,
 * MirrorDiscEntity.center): it never lags behind a turn of the head, and what is reflected snaps onto the right spot. In the owner's
 * own first-person view it is drawn smaller, so it does not hide the picture. A strike makes it flare (a short swell and wobble).
 * Drawn in the chrome material (ChromeBuffers), a little liquid.
 */
public class MirrorDiscRenderer extends GeoEntityRenderer<MirrorDiscEntity> {
	public MirrorDiscRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<MirrorDiscEntity>() {
			@Override public ResourceLocation getModelResource(MirrorDiscEntity e) { return Maxi.id("geo/mirror_disc.geo.json"); }
			@Override public ResourceLocation getTextureResource(MirrorDiscEntity e) { return Maxi.id("textures/entity/mirror_disc.png"); }
			@Override public ResourceLocation getAnimationResource(MirrorDiscEntity e) { return Maxi.id("animations/mirror_disc.animation.json"); }
		});
		this.shadowRadius = 0;
	}

	/** Its server position lags and sits in a different chunk of the frustum than the disc is drawn at: always draw it. */
	@Override
	public boolean shouldRender(MirrorDiscEntity e, Frustum frustum, double camX, double camY, double camZ) {
		return e.owner() != null;
	}

	@Override
	public void render(MirrorDiscEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		Entity o = e.owner();
		if (o == null) return;
		Vec3 c = MirrorDiscEntity.center(o.getEyePosition(pt), o.getViewVector(pt));
		Vec3 here = e.getPosition(pt);
		ps.pushPose();
		ps.translate(c.x - here.x, c.y - here.y, c.z - here.z);
		try (ChromeBuffers cb = ChromeBuffers.open(new ChromeState().liquid(0.35f))) {
			super.render(e, yaw, pt, ps, cb, LightTexture.FULL_BRIGHT);
		}
		ps.popPose();
	}

	@Override
	protected void applyRotations(MirrorDiscEntity e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		Entity o = e.owner();
		float yRot = o != null ? Mth.rotLerp(pt, o.yRotO, o.getYRot()) : e.getYRot();
		float xRot = o != null ? Mth.lerp(pt, o.xRotO, o.getXRot()) : e.getXRot();
		float s = 1f;
		Minecraft mc = Minecraft.getInstance();
		if (o != null && o == mc.player && mc.options.getCameraType().isFirstPerson()) s = 0.5f;
		// a strike: swell and wobble that settle in about a third of a second
		float since = e.level().getGameTime() - e.hitTime() + pt;
		if (since >= 0 && since < 7) {
			float k = 1f - since / 7f;
			s *= 1f + (e.perfect() ? 0.3f : 0.14f) * k * k;
			ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(since * 2.4f) * 6f * k));
		}
		// the model faces -z: 180 - yaw points its front along the line of sight
		ps.mulPose(Axis.YP.rotationDegrees(180f - yRot));
		ps.mulPose(Axis.XP.rotationDegrees(-xRot));
		ps.scale(s, s, s);
	}
}
