package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.illusion.IllusionFxEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Draws every IllusionFxEntity from its Blockbench model (geo/illusion_<model>.geo.json): mirrors of glass and silver. A mirror
 * needs two kinds of surface, so the model is drawn in three passes per frame; the bone name prefix says what a bone is:
 * <ul>
 *   <li>Pass 0, translucent and lit (entityTranslucent, near full light): "glass" pale lavender at about a third opacity (the
 *       mirror surface), "frame" silver, "dark" deep indigo; "hot" / "glint" are invisible here. No prefix inherits the parent,
 *       silver by default.</li>
 *   <li>Pass 1, additive glow (HolyRenderTypes.glow): only "hot" (lavender white) and "glint" (the cyan sheen streaks); every
 *       other bone is black, which adds nothing.</li>
 *   <li>Pass 2, the same hot / glint bones into Veil's bloom buffer at half strength.</li>
 * </ul>
 * Fading goes through the alpha in pass 0 and through the colour in the additive passes. PRISON, CROWN and SIGIL carry a faint
 * Veil point light in lavender.
 */
public class IllusionRenderer extends GeoEntityRenderer<IllusionFxEntity> {
	static final int SILVER = 0xD8DCE8, LAVENDER = 0xCDBEF5, INDIGO = 0x2E2470, HOT = 0xF2EEFF, GLINT = 0x7FE8FF;

	/** 0 translucent body, 1 additive glow, 2 bloom. */
	private int pass;
	private float fade;
	private int base, glass, frame, dark, hot, glint;

	public IllusionRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<IllusionFxEntity>() {
			private String file(IllusionFxEntity e) { return "illusion_" + IllusionFxEntity.MODEL[Mth.clamp(e.kind(), 0, IllusionFxEntity.MODEL.length - 1)]; }
			@Override public ResourceLocation getModelResource(IllusionFxEntity e) { return Maxi.id("geo/" + file(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(IllusionFxEntity e) { return HolyRenderTypes.WHITE; }
			@Override public ResourceLocation getAnimationResource(IllusionFxEntity e) { return Maxi.id("animations/" + file(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	@Override
	public boolean shouldRender(IllusionFxEntity e, Frustum f, double x, double y, double z) { return true; }

	/** Colour of the frame, glass and dark parts per kind: {frame, glass, dark, hot, glint}. */
	static int[] palette(int kind) {
		return switch (kind) {
			case IllusionFxEntity.CROWN -> new int[]{SILVER, 0xB9A4F5, 0x9B7BF0, HOT, GLINT};
			case IllusionFxEntity.SIGIL -> new int[]{0xC4B8F0, 0x9B8CF5, 0x3A2A90, 0xE6DCFF, GLINT};
			default -> new int[]{SILVER, LAVENDER, INDIGO, HOT, GLINT};
		};
	}

	/** ARGB with the alpha as a 0..1 fraction. */
	static int argb(int rgb, float alpha) {
		return ((int) (Mth.clamp(alpha, 0, 1) * 255) << 24) | (rgb & 0xFFFFFF);
	}

	/** An additive colour: dimmed by k, no alpha (additive passes ignore it). */
	static int dim(int rgb, float k) { return TimeRenderer.scale(rgb, k); }

	@Override
	public void render(IllusionFxEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		fade = alpha(e, pt);
		if (fade <= 0.01f) return;
		int[] pal = palette(e.kind());
		// near full light, but keep the sun/torch difference so the frames still shade
		int lit = LightTexture.pack(Math.max(LightTexture.block(light), 12), Math.max(LightTexture.sky(light), 12));
		for (pass = 0; pass < 3; pass++) {
			if (pass == 0) {
				frame = argb(pal[0], 0.95f * fade);
				glass = argb(pal[1], 0.32f * fade);
				dark = argb(pal[2], 0.85f * fade);
				hot = glint = argb(0xFFFFFF, 0);
				base = frame;
			} else {
				float k = fade * (pass == 2 ? 0.5f : 1f);
				base = glass = frame = dark = 0xFF000000;
				hot = dim(pal[3], k);
				glint = dim(pal[4], k);
			}
			super.render(e, yaw, pt, ps, buf, pass == 0 ? lit : light);
		}
		pass = 0;
		float r = lightRadius(e);
		if (r > 0) {
			int c = e.kind() == IllusionFxEntity.SIGIL ? 0x9B8CF5 : 0xB8A8F0;
			HolyFxClient.lasting(e.getId(), anchor(e, pt).add(0, lightHeight(e), 0), r, fade * lightBright(e),
					((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f);
		}
	}

	@Override
	public RenderType getRenderType(IllusionFxEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return switch (pass) {
			case 0 -> RenderType.entityTranslucent(tex);
			case 1 -> HolyRenderTypes.glow(tex);
			default -> HolyRenderTypes.bloom(tex);
		};
	}

	@Override
	public Color getRenderColor(IllusionFxEntity e, float pt, int light) { return Color.ofARGB((base >>> 24) & 255, (base >> 16) & 255, (base >> 8) & 255, base & 255); }

	@Override
	public void renderRecursively(PoseStack ps, IllusionFxEntity e, GeoBone bone, RenderType type, MultiBufferSource buf, VertexConsumer vc,
	                              boolean isReRender, float pt, int light, int overlay, int colour) {
		// the bone's prefix picks its colour; children without a prefix keep their parent's
		String n = bone.getName();
		if (n.startsWith("glass")) colour = glass;
		else if (n.startsWith("frame")) colour = frame;
		else if (n.startsWith("dark")) colour = dark;
		else if (n.startsWith("hot")) colour = hot;
		else if (n.startsWith("glint")) colour = glint;
		super.renderRecursively(ps, e, bone, type, buf, vc, isReRender, pt, light, overlay, colour);
	}

	/** Fade in over 3 ticks, out over the last 7. */
	static float alpha(IllusionFxEntity e, float pt) {
		float t = e.tickCount + pt, life = Math.max(1, e.life());
		return Math.min(Mth.clamp(t / 3f, 0, 1), Mth.clamp((life - t) / 7f, 0, 1));
	}

	/** Where the effect sits this frame: on its target if it has one (smoother than the synced position). */
	static Vec3 anchor(IllusionFxEntity e, float pt) {
		Entity t = e.target() >= 0 ? e.level().getEntity(e.target()) : null;
		return (t != null ? t.getPosition(pt) : e.getPosition(pt)).add(0, e.yOff(), 0);
	}

	static float lightHeight(IllusionFxEntity e) {
		return switch (e.kind()) {
			case IllusionFxEntity.PRISON -> 1.2f;
			case IllusionFxEntity.CROWN -> 0.3f;
			default -> 0.5f;
		};
	}

	static float lightRadius(IllusionFxEntity e) {
		return switch (e.kind()) {
			case IllusionFxEntity.PRISON -> 3 + e.size() * 0.6f;
			case IllusionFxEntity.CROWN -> 2.5f;
			case IllusionFxEntity.SIGIL -> 2.5f;
			default -> 0;
		};
	}

	static float lightBright(IllusionFxEntity e) {
		return switch (e.kind()) {
			case IllusionFxEntity.PRISON -> 0.6f;
			case IllusionFxEntity.CROWN -> 0.7f;
			default -> 0.5f;
		};
	}

	@Override
	public void preRender(PoseStack ps, IllusionFxEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		// follow the target smoothly, and lift to the effect's height
		Vec3 off = anchor(e, pt).subtract(e.getPosition(pt));
		ps.translate(off.x, off.y, off.z);
		float s = e.size();
		float yaw = Mth.lerp(pt, e.yRotO, e.getYRot());
		switch (e.kind()) {
			// model radius 16 px = 1 block; tall rooms stay at least one block high
			case IllusionFxEntity.PRISON -> ps.scale(s, Math.max(1f, s * 0.5f), s);
			case IllusionFxEntity.FOLD -> {
				ps.mulPose(Axis.YP.rotationDegrees(-yaw));
				ps.scale(s, s, s);
			}
			case IllusionFxEntity.CROWN -> {
				// turns with the body of whoever wears it
				Entity t = e.target() >= 0 ? e.level().getEntity(e.target()) : null;
				float body = t instanceof LivingEntity le ? Mth.rotLerp(pt, le.yBodyRotO, le.yBodyRot) : yaw;
				ps.mulPose(Axis.YP.rotationDegrees(-body));
				ps.scale(s, s, s);
			}
			case IllusionFxEntity.SIGIL -> {
				ps.mulPose(Axis.YP.rotationDegrees(-yaw));
				ps.scale(s, s, s);
			}
			default -> ps.scale(s, s, s);
		}
	}
}
