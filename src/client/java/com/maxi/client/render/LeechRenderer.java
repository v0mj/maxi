package com.maxi.client.render;

import com.maxi.paths.blood.LeechEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Blood leech: wriggles in flight, latches mouth-first onto its host and swells as it drinks. */
public class LeechRenderer extends EntityRenderer<LeechEntity> {
	public LeechRenderer(EntityRendererProvider.Context ctx) { super(ctx); FxModels.bake(ctx); }

	@Override
	public void render(LeechEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		ModelPart top = FxModels.part(FxModels.Kind.LEECH);
		if (top == null) return;
		float t = e.tickCount + pt;
		boolean latched = e.state() == LeechEntity.LATCHED;
		Vec3 dir;
		if (latched) {
			Entity host = e.level().getEntity(e.host());
			dir = host == null ? new Vec3(0, 0, 1) : host.getPosition(pt).add(0, e.getY() - host.getY(), 0).subtract(e.getPosition(pt));
			if (dir.lengthSqr() < 1e-4) dir = new Vec3(0, 0, 1);
		} else {
			dir = e.getDeltaMovement();
			if (dir.lengthSqr() < 1e-4) dir = new Vec3(0, -1, 0.01);
		}
		// wriggle: a wave travelling down the body; slower, gulping pulses once latched
		ModelPart s = top.getChild("root").getChild("seg_1");
		float amp = latched ? 0.18f : 0.45f, speed = latched ? 0.35f : 0.9f;
		for (int i = 1; i <= 5; i++) {
			s.yRot = Mth.sin(t * speed - i * 0.9f) * amp * (i == 1 ? 0.4f : 1f);
			s.xRot = latched ? Mth.sin(t * 0.25f - i * 0.7f) * 0.12f : 0;
			if (i < 5) s = s.getChild("seg_" + (i + 1));
		}
		float fat = 1 + e.fat() * 0.8f + (latched ? Mth.sin(t * 0.3f) * 0.06f : 0);
		ps.pushPose();
		ps.translate(0, 0.1, 0);
		SpellRenderers.face(ps, dir);
		ps.scale(1.6f * fat, 1.6f * fat, 1.6f);
		ps.scale(-1, -1, 1);
		ps.translate(0, -1.5, 0);
		top.render(ps, buf.getBuffer(RenderType.entityCutoutNoCull(FxModels.Kind.LEECH.tex)), light, OverlayTexture.NO_OVERLAY);
		int glow = (int) (150 + 100 * Mth.sin(t * 0.35f));
		top.render(ps, buf.getBuffer(RenderType.eyes(FxModels.Kind.LEECH.glow)), 0xF000F0, OverlayTexture.NO_OVERLAY, (glow << 24) | 0xFFFFFF);
		ps.popPose();
	}

	@Override
	public ResourceLocation getTextureLocation(LeechEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
