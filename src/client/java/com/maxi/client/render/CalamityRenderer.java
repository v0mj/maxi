package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.fate.CalamityEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws every CalamityEntity (Fate calamities) from its Blockbench model geo/calamity_<model>.geo.json (clip `idle`, the heart
 * also `burst`), or, for kind SHADOW, only the dark disc on the ground that grows until the drop lands. GeckoLib does not turn
 * non-living entities, so the facing, the tilt, the toppling trunk and the size are applied here. A model that is not there
 * (yet) is skipped instead of crashing the frame.
 */
public class CalamityRenderer extends GeoEntityRenderer<CalamityEntity> {
	/** Vanilla's own soft round shadow texture. */
	private static final ResourceLocation SHADOW = ResourceLocation.withDefaultNamespace("textures/misc/shadow.png");

	public CalamityRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<CalamityEntity>() {
			@Override public ResourceLocation getModelResource(CalamityEntity e) { return Maxi.id("geo/" + file(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(CalamityEntity e) { return Maxi.id("textures/entity/" + file(e) + ".png"); }
			@Override public ResourceLocation getAnimationResource(CalamityEntity e) { return Maxi.id("animations/" + file(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	private static String file(CalamityEntity e) {
		return "calamity_" + CalamityEntity.MODELS[Mth.clamp(e.model(), 0, CalamityEntity.MODELS.length - 1)];
	}

	@Override
	public void render(CalamityEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		if (e.kind() == CalamityEntity.SHADOW) { shadow(e, pt, ps, buf, light); return; }
		if (e.model() < 0 || !GeckoLibCache.getBakedModels().containsKey(Maxi.id("geo/" + file(e) + ".geo.json"))) return;
		// a burning rock gives its own light
		super.render(e, yaw, pt, ps, buf, e.model() == CalamityEntity.METEOR ? LightTexture.FULL_BRIGHT : light);
	}

	/** The disc on the ground: it fills in as the drop comes closer, so the last of it reads as "now". */
	private void shadow(CalamityEntity e, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		float p = e.progress(pt);
		float r = e.scale() * (0.35f + 0.65f * p);
		float a = Mth.clamp(0.3f + 0.5f * p + 0.1f * Mth.sin((e.tickCount + pt) * 0.8f) * p, 0f, 0.9f);
		int alpha = (int) (a * 255);
		VertexConsumer vc = buf.getBuffer(RenderType.entityShadow(SHADOW));
		PoseStack.Pose pose = ps.last();
		Matrix4f m = pose.pose();
		float y = 0.02f;
		quad(vc, pose, m, -r, y, -r, -r, y, r, r, y, r, r, y, -r, alpha, light);
		quad(vc, pose, m, -r, y, -r, r, y, -r, r, y, r, -r, y, r, alpha, light);
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose pose, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1,
	                         float x2, float y2, float z2, float x3, float y3, float z3, int alpha, int light) {
		vertex(vc, pose, m, x0, y0, z0, 0, 0, alpha, light);
		vertex(vc, pose, m, x1, y1, z1, 0, 1, alpha, light);
		vertex(vc, pose, m, x2, y2, z2, 1, 1, alpha, light);
		vertex(vc, pose, m, x3, y3, z3, 1, 0, alpha, light);
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Matrix4f m, float x, float y, float z, float u, float v, int alpha, int light) {
		vc.addVertex(m, x, y, z).setColor(255, 255, 255, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0f, 1f, 0f);
	}

	/**
	 * GeckoLib turns only living entities by their yaw and passes 0 for the rest: no super here. The model faces -z, so
	 * 180 - yaw points its front the way the entity looks. The trunk stands on its origin and topples about it.
	 */
	@Override
	protected void applyRotations(CalamityEntity e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		float deg = Mth.rotLerp(pt, e.yRotO, e.getYRot()) + e.spin() * age;
		float s = e.scale() * e.growth(pt);
		ps.mulPose(Axis.YP.rotationDegrees(180f - deg));
		if (e.kind() == CalamityEntity.TOPPLE) {
			float raw = e.raw(pt), p = Mth.clamp(raw, 0f, 1f);
			// before it falls it shudders a little more with every creak; then the fall speeds up, upright (0) to flat (1)
			float shake = raw < 0 ? Mth.sin(age * 2.3f) * 2.5f * Mth.clamp(age / 10f, 0f, 1f) : 0f;
			ps.mulPose(Axis.XP.rotationDegrees(-90f * p * p + shake));
		} else {
			ps.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(pt, e.xRotO, e.getXRot())));
			// the nail's point is its -y end: it comes up out of the ground point first
			if (e.model() == CalamityEntity.NAIL) ps.mulPose(Axis.XP.rotationDegrees(180f));
		}
		ps.scale(s, s, s);
	}
}
