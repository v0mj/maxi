package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.fate.CalamityEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import com.maxi.client.fx.HolyFxClient;
import software.bernie.geckolib.util.Color;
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
		if (!hasGlow(e)) { super.render(e, yaw, pt, ps, buf, light); return; }
		// a model with a glow mask (the meteor's molten seams, the plane's lights, the heart's arteries): painted texture lit by the
		// world, the mask through the spectral shader and into the bloom buffer, like the bosses; the glow cools after it landed
		for (pass = SOLID; pass <= BLOOM; pass++) super.render(e, yaw, pt, ps, buf, light);
		pass = SOLID;
		// the burning rock also lights the ground round it
		float heat = heat(e, pt);
		if (e.model() == CalamityEntity.METEOR && heat > 0.05f) HolyFxClient.lasting(e.getId(), e.getPosition(pt), 9, 1.4f * heat, 1f, 0.55f, 0.18f);
	}

	private static final int SOLID = 0, GLOW = 1, BLOOM = 2;
	private int pass = SOLID;

	private static ResourceLocation tex(CalamityEntity e) { return Maxi.id("textures/entity/" + file(e) + ".png"); }
	private static ResourceLocation glow(CalamityEntity e) { return Maxi.id("textures/entity/" + file(e) + "_glow.png"); }

	/** Whether this model has a glow mask (checked once per model). */
	private static final java.util.Map<Integer, Boolean> GLOWS = new java.util.HashMap<>();
	private static boolean hasGlow(CalamityEntity e) {
		return GLOWS.computeIfAbsent(e.model(), m -> net.minecraft.client.Minecraft.getInstance().getResourceManager().getResource(glow(e)).isPresent());
	}

	/**
	 * The heart's arteries pulse with its clip: GeckoLib runs the clip at speed x elapsed time (the speed the entity sets, slowing
	 * toward the end), so the same product gives the clip's own time. Its 0.8 s loop beats at 0.1 s (strong) and 0.3 s (weak).
	 */
	private static float beat(CalamityEntity e, float pt) {
		float t = (float) (((1.7 - 1.1 * e.progress(pt)) * (e.tickCount + pt) / 20.0) % 0.8);
		float strong = Math.max(0, 1 - Math.abs(t - 0.1f) / 0.09f), weak = Math.max(0, 1 - Math.abs(t - 0.3f) / 0.08f);
		return 0.25f + 0.75f * Math.max(strong, 0.6f * weak);
	}

	/** 1 while it flies, cooling to a dull glow over two seconds after it landed. */
	private static float heat(CalamityEntity e, float pt) { return 0.25f + 0.75f * Mth.clamp(1 - e.sinceLanding(pt) / 40f, 0f, 1f); }

	@Override
	public RenderType getRenderType(CalamityEntity e, ResourceLocation texture, @Nullable MultiBufferSource buf, float pt) {
		if (!hasGlow(e)) return super.getRenderType(e, texture, buf, pt);
		return switch (pass) {
			case SOLID -> BoneMaterials.solid(tex(e));
			case GLOW -> BoneMaterials.spectral(glow(e));
			default -> BoneMaterials.spectralBloom(glow(e));
		};
	}

	@Override
	public Color getRenderColor(CalamityEntity e, float pt, int packedLight) {
		if (pass == SOLID || !hasGlow(e)) return Color.WHITE;
		float k = heat(e, pt);
		if (e.model() == CalamityEntity.HEART) k *= beat(e, pt);
		int a = (int) (k * 255);
		// the mask carries its own colours: white keeps them (the bloom a little softer)
		return pass == BLOOM ? Color.ofARGB(a, 180, 180, 180) : Color.ofARGB(a, 255, 255, 255);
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
		// the spin runs only while it flies: a piece that landed lies still
		float deg = Mth.rotLerp(pt, e.yRotO, e.getYRot()) + e.spin() * (age - e.sinceLanding(pt));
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
