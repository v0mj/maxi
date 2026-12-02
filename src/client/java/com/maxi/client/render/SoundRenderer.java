package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.sound.SoundFxEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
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
 * Draws every SoundFxEntity from its Blockbench model (geo/sound_<model>.geo.json, tools/gen_sound_models.js), glowing and
 * twice like the time and holy models: additive into the world, then into Veil's bloom buffer. The Sound palette: electric
 * cyan waves over deep indigo, pale blue-white cores, violet accents. The bone prefix picks the colour (hot = pale core,
 * acc = violet, dim = indigo); the rest takes the kind's base colour. Most effects carry a Veil point light.
 */
public class SoundRenderer extends GeoEntityRenderer<SoundFxEntity> {
	static final int CYAN = 0x5CE8FF, INDIGO = 0x3A2C9C, PALE = 0xE8F6FF, VIOLET = 0x9A6CFF, TEAL = 0x3FB8D8;

	private boolean bloomPass;
	private int base, acc, hot, dim;

	public SoundRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<SoundFxEntity>() {
			private String file(SoundFxEntity e) { return "sound_" + SoundFxEntity.MODEL[Mth.clamp(e.kind(), 0, SoundFxEntity.MODEL.length - 1)]; }
			@Override public ResourceLocation getModelResource(SoundFxEntity e) { return Maxi.id("geo/" + file(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(SoundFxEntity e) { return HolyRenderTypes.WHITE; }
			@Override public ResourceLocation getAnimationResource(SoundFxEntity e) { return Maxi.id("animations/" + file(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	@Override
	public boolean shouldRender(SoundFxEntity e, Frustum f, double x, double y, double z) { return true; }

	/** Base, accent, core and dim colour of a kind, and how bright it glows (percent). */
	static int[] palette(int kind) {
		return switch (kind) {
			case SoundFxEntity.RINGS, SoundFxEntity.ARM -> new int[]{CYAN, VIOLET, PALE, INDIGO, 80};
			case SoundFxEntity.SHOCK -> new int[]{CYAN, VIOLET, PALE, INDIGO, 90};
			case SoundFxEntity.COMPRESS -> new int[]{PALE, CYAN, PALE, VIOLET, 85};
			case SoundFxEntity.GROUND -> new int[]{TEAL, VIOLET, PALE, INDIGO, 70};
			case SoundFxEntity.CAGE -> new int[]{CYAN, VIOLET, PALE, INDIGO, 48};
			case SoundFxEntity.SIGIL -> new int[]{VIOLET, CYAN, PALE, INDIGO, 70};
			case SoundFxEntity.OVERLORD -> new int[]{CYAN, VIOLET, PALE, INDIGO, 58};
			case SoundFxEntity.PULSE -> new int[]{CYAN, VIOLET, PALE, INDIGO, 50};
			default -> new int[]{CYAN, VIOLET, PALE, INDIGO, 80};
		};
	}

	static int scale(int rgb, float k) {
		k = Mth.clamp(k, 0, 1);
		return 0xFF000000 | ((int) (((rgb >> 16) & 255) * k) << 16) | ((int) (((rgb >> 8) & 255) * k) << 8) | (int) ((rgb & 255) * k);
	}

	@Override
	public void render(SoundFxEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		float a = alpha(e, pt);
		if (a <= 0.01f) return;
		int[] pal = palette(e.kind());
		for (int pass = 0; pass < 2; pass++) {
			bloomPass = pass == 1;
			// additive passes ignore alpha: fading and the bloom strength both go through the colour
			float k = a * pal[4] / 100f * (bloomPass ? 0.55f : 1f);
			base = scale(pal[0], k);
			acc = scale(pal[1], k);
			hot = scale(pal[2], k);
			dim = scale(pal[3], k * 0.9f);
			super.render(e, yaw, pt, ps, buf, light);
		}
		bloomPass = false;
		float lr = lightRadius(e);
		if (lr > 0) {
			Vec3 at = anchor(e, pt).add(0, lightHeight(e), 0);
			HolyFxClient.lasting(e.getId(), at, lr, a * lightBright(e), ((pal[0] >> 16) & 255) / 255f, ((pal[0] >> 8) & 255) / 255f, (pal[0] & 255) / 255f);
		}
	}

	@Override
	public RenderType getRenderType(SoundFxEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return bloomPass ? HolyRenderTypes.bloom(tex) : HolyRenderTypes.glow(tex);
	}

	@Override
	public Color getRenderColor(SoundFxEntity e, float pt, int light) { return Color.ofOpaque(base); }

	@Override
	public void renderRecursively(PoseStack ps, SoundFxEntity e, GeoBone bone, RenderType type, MultiBufferSource buf, VertexConsumer vc,
	                              boolean isReRender, float pt, int light, int overlay, int colour) {
		// the bone's prefix picks its colour; children without a prefix keep their parent's
		String n = bone.getName();
		if (n.startsWith("hot")) colour = hot;
		else if (n.startsWith("acc")) colour = acc;
		else if (n.startsWith("dim")) colour = dim;
		super.renderRecursively(ps, e, bone, type, buf, vc, isReRender, pt, light, overlay, colour);
	}

	/** Fade in and out; the cage shimmers, the pressure rings thin out as they spread. */
	static float alpha(SoundFxEntity e, float pt) {
		float t = e.tickCount + pt, life = Math.max(1, e.life());
		float in = Mth.clamp(t / 3f, 0, 1), out = Mth.clamp((life - t) / 7f, 0, 1);
		float a = Math.min(in, out);
		switch (e.kind()) {
			case SoundFxEntity.CAGE -> a *= 0.82f + 0.18f * Mth.sin(t * 1.3f);
			case SoundFxEntity.GROUND, SoundFxEntity.PULSE -> a *= 1 - 0.75f * Mth.clamp(t / life, 0, 1);
			default -> {}
		}
		return a;
	}

	static float smooth(float u) { u = Mth.clamp(u, 0, 1); return u * u * (3 - 2 * u); }
	static float easeOut(float u) { u = Mth.clamp(u, 0, 1); return 1 - (1 - u) * (1 - u) * (1 - u); }

	/** Pops in with a little overshoot and shrinks away at the end. */
	static float pop(SoundFxEntity e, float pt, float inTicks) {
		float t = e.tickCount + pt;
		float u = Mth.clamp(t / inTicks, 0, 1);
		float c1 = 1.7f, c3 = c1 + 1;
		float in = 1 + c3 * (float) Math.pow(u - 1, 3) + c1 * (float) Math.pow(u - 1, 2);
		return in * smooth((e.life() - t) / 6f);
	}

	/** Where the effect sits this frame: on its target if it has one (smoother than the synced position). */
	static Vec3 anchor(SoundFxEntity e, float pt) {
		Entity t = e.target() >= 0 ? e.level().getEntity(e.target()) : null;
		return (t != null ? t.getPosition(pt) : e.getPosition(pt)).add(0, e.yOff(), 0);
	}

	static float bodyYaw(Entity t, float pt) {
		return t instanceof LivingEntity le ? Mth.rotLerp(pt, le.yBodyRotO, le.yBodyRot) : Mth.rotLerp(pt, t.yRotO, t.getYRot());
	}

	static float lightHeight(SoundFxEntity e) {
		return switch (e.kind()) {
			case SoundFxEntity.CAGE, SoundFxEntity.OVERLORD -> 1.2f;
			case SoundFxEntity.GROUND, SoundFxEntity.SIGIL -> 0.4f;
			default -> 0f;
		};
	}

	static float lightRadius(SoundFxEntity e) {
		return switch (e.kind()) {
			case SoundFxEntity.RINGS -> 4;
			case SoundFxEntity.SHOCK -> 3 + e.size();
			case SoundFxEntity.CAGE -> 3 + e.size() * 0.8f;
			case SoundFxEntity.SIGIL -> 3 + e.size() * 0.5f;
			case SoundFxEntity.OVERLORD -> 5;
			case SoundFxEntity.GROUND, SoundFxEntity.ARM -> 0;
			default -> 3;
		};
	}

	static float lightBright(SoundFxEntity e) {
		return switch (e.kind()) {
			case SoundFxEntity.SHOCK -> 1.8f;
			case SoundFxEntity.OVERLORD -> 1.2f;
			case SoundFxEntity.CAGE -> 0.8f;
			default -> 1f;
		};
	}

	@Override
	public void preRender(PoseStack ps, SoundFxEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		Vec3 off = anchor(e, pt).subtract(e.getPosition(pt));
		ps.translate(off.x, off.y, off.z);
		float s = e.size(), t = e.tickCount + pt, life = Math.max(1, e.life());
		switch (e.kind()) {
			case SoundFxEntity.RINGS, SoundFxEntity.SHOCK -> {
				// along the facing: models point to -Z (north), yaw/pitch as Minecraft gives them
				ps.mulPose(Axis.YP.rotationDegrees(180 - Mth.lerp(pt, e.yRotO, e.getYRot())));
				ps.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(pt, e.xRotO, e.getXRot())));
				float k = s * (e.kind() == SoundFxEntity.SHOCK ? pop(e, pt, 3) : pop(e, pt, 4));
				ps.scale(k, k, k);
			}
			case SoundFxEntity.ARM -> {
				// round the right fist: from the shoulder, out along where the body faces
				Entity tg = e.level().getEntity(e.target());
				if (tg != null) {
					ps.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw(tg, pt)));
					ps.translate(-0.36, 0, -0.62);
					ps.mulPose(Axis.XP.rotationDegrees(-tg.getViewXRot(pt) * 0.6f));
				}
				float k = s * pop(e, pt, 3);
				ps.scale(k, k, k);
			}
			case SoundFxEntity.GROUND, SoundFxEntity.PULSE -> {
				// races out from nothing to its radius over its life
				float k = s * (0.08f + 0.92f * easeOut(t / life));
				if (e.kind() == SoundFxEntity.GROUND) ps.scale(k, 1, k);
				else ps.scale(k, k, k);
			}
			case SoundFxEntity.CAGE, SoundFxEntity.SIGIL -> {
				float p = e.endAt() >= 0 ? 1 : pop(e, pt, 8);
				ps.scale(s * p, e.kind() == SoundFxEntity.CAGE ? Math.max(1, s * 0.55f) * p : 1, s * p);
			}
			case SoundFxEntity.OVERLORD -> {
				Entity tg = e.level().getEntity(e.target());
				if (tg != null) ps.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw(tg, pt)));
				float k = s * pop(e, pt, 10);
				ps.scale(k, k, k);
			}
			default -> {
				float k = s * pop(e, pt, 4);
				ps.scale(k, k, k);
			}
		}
	}
}
