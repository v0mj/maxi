package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.time.TimeFxEntity;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Draws every TimeFxEntity from its Blockbench model (geo/time_<model>.geo.json, tools/gen_time_models.js), glowing
 * and twice like the holy models: additive into the world, then into Veil's bloom buffer. Colours come from the kind
 * (gold clockwork, cyan slow time, amber stasis, sepia ageing) and the bone prefix (hot / acc / dim). Each effect also
 * carries a Veil point light in its colour.
 */
public class TimeRenderer extends GeoEntityRenderer<TimeFxEntity> {
	static final int GOLD = 0xE8C860, CYAN = 0x6FD8FF, PALE = 0xFFF6DA, ICE = 0xE8FBFF, AMBER = 0xFFAA38, SEPIA = 0xA08060;

	private boolean bloomPass;
	/** Colours of the entity being drawn, already scaled by its brightness this frame. */
	private int base, acc, hot, dim;

	public TimeRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<TimeFxEntity>() {
			private String file(TimeFxEntity e) { return "time_" + TimeFxEntity.MODEL[Mth.clamp(e.kind(), 0, TimeFxEntity.MODEL.length - 1)]; }
			@Override public ResourceLocation getModelResource(TimeFxEntity e) { return Maxi.id("geo/" + file(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(TimeFxEntity e) { return HolyRenderTypes.WHITE; }
			@Override public ResourceLocation getAnimationResource(TimeFxEntity e) { return Maxi.id("animations/" + file(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	@Override
	public boolean shouldRender(TimeFxEntity e, Frustum f, double x, double y, double z) { return true; }

	/** Base, accent and core colour of a kind, and how bright it glows. */
	static int[] palette(int kind) {
		return switch (kind) {
			case TimeFxEntity.SLOW, TimeFxEntity.DILATION -> new int[]{CYAN, GOLD, ICE, 45};
			case TimeFxEntity.DOME -> new int[]{GOLD, CYAN, PALE, 24};
			case TimeFxEntity.STOP -> new int[]{GOLD, CYAN, PALE, 65};
			case TimeFxEntity.STASIS -> new int[]{AMBER, CYAN, PALE, 85};
			case TimeFxEntity.REWIND, TimeFxEntity.ECHO -> new int[]{CYAN, GOLD, ICE, 90};
			case TimeFxEntity.FORESIGHT -> new int[]{0x9FE8FF, GOLD, ICE, 80};
			case TimeFxEntity.AGE -> new int[]{SEPIA, 0x6A5444, 0xE0C8A0, 75};
			case TimeFxEntity.HASTE, TimeFxEntity.GEARS -> new int[]{GOLD, CYAN, PALE, 75};
			default -> new int[]{GOLD, CYAN, PALE, 85};
		};
	}

	static int scale(int rgb, float k) {
		k = Mth.clamp(k, 0, 1);
		return 0xFF000000 | ((int) (((rgb >> 16) & 255) * k) << 16) | ((int) (((rgb >> 8) & 255) * k) << 8) | (int) ((rgb & 255) * k);
	}

	@Override
	public void render(TimeFxEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		float a = alpha(e, pt);
		if (a <= 0.01f) return;
		int[] pal = palette(e.kind());
		for (int pass = 0; pass < 2; pass++) {
			bloomPass = pass == 1;
			// additive passes ignore alpha: fading and the bloom strength both go through the colour
			float k = a * pal[3] / 100f * (bloomPass ? 0.6f : 1f);
			base = scale(pal[0], k);
			acc = scale(pal[1], k);
			hot = scale(pal[2], k);
			dim = scale(pal[0], k * (e.kind() == TimeFxEntity.STASIS ? 0.14f : 0.3f));
			super.render(e, yaw, pt, ps, buf, light);
		}
		bloomPass = false;
		Vec3 at = anchor(e, pt).add(0, lightHeight(e), 0);
		if (lightRadius(e) > 0) HolyFxClient.lasting(e.getId(), at, lightRadius(e), a * lightBright(e),
				((pal[0] >> 16) & 255) / 255f, ((pal[0] >> 8) & 255) / 255f, (pal[0] & 255) / 255f);
	}

	@Override
	public RenderType getRenderType(TimeFxEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return bloomPass ? HolyRenderTypes.bloom(tex) : HolyRenderTypes.glow(tex);
	}

	@Override
	public Color getRenderColor(TimeFxEntity e, float pt, int light) { return Color.ofOpaque(base); }

	@Override
	public void renderRecursively(PoseStack ps, TimeFxEntity e, GeoBone bone, RenderType type, MultiBufferSource buf, VertexConsumer vc,
	                              boolean isReRender, float pt, int light, int overlay, int colour) {
		// the bone's prefix picks its colour; children without a prefix keep their parent's
		String n = bone.getName();
		if (n.startsWith("hot")) colour = hot;
		else if (n.startsWith("acc")) colour = acc;
		else if (n.startsWith("dim")) colour = dim;
		super.renderRecursively(ps, e, bone, type, buf, vc, isReRender, pt, light, overlay, colour);
	}

	/** Fade in and out; the echo mark pulses faster and faster until it rings out. */
	static float alpha(TimeFxEntity e, float pt) {
		float t = e.tickCount + pt, life = Math.max(1, e.life());
		float in = Mth.clamp(t / 4f, 0, 1), out = Mth.clamp((life - t) / 8f, 0, 1);
		float a = Math.min(in, out);
		if (e.kind() == TimeFxEntity.ECHO) a *= 0.7f + 0.3f * Mth.sin(t * (0.25f + 0.9f * t / life));
		if (e.kind() == TimeFxEntity.STOP) a = Math.min(in, Mth.clamp((life - t) / 14f, 0, 1));
		return a;
	}

	/** Pops in with a little overshoot and shrinks away at the end. */
	static float pop(TimeFxEntity e, float pt, float inTicks) {
		float t = e.tickCount + pt;
		float u = Mth.clamp(t / inTicks, 0, 1);
		float c1 = 1.7f, c3 = c1 + 1;
		float in = 1 + c3 * (float) Math.pow(u - 1, 3) + c1 * (float) Math.pow(u - 1, 2);
		float out = Mth.clamp((e.life() - t) / 6f, 0, 1);
		return in * (out * out * (3 - 2 * out));
	}

	/** Where the effect sits this frame: on its target if it has one (smoother than the synced position). */
	static Vec3 anchor(TimeFxEntity e, float pt) {
		Entity t = e.target() >= 0 ? e.level().getEntity(e.target()) : null;
		return (t != null ? t.getPosition(pt) : e.getPosition(pt)).add(0, e.yOff(), 0);
	}

	static float lightHeight(TimeFxEntity e) {
		return switch (e.kind()) {
			case TimeFxEntity.SLOW, TimeFxEntity.DILATION, TimeFxEntity.STOP, TimeFxEntity.GEARS, TimeFxEntity.DOME -> 1.2f;
			case TimeFxEntity.REWIND, TimeFxEntity.STASIS -> 0.8f;
			default -> 0.2f;
		};
	}

	static float lightRadius(TimeFxEntity e) {
		return switch (e.kind()) {
			case TimeFxEntity.STOP -> 6 + e.size() * 0.5f;
			case TimeFxEntity.SLOW, TimeFxEntity.DILATION, TimeFxEntity.GEARS -> 3 + e.size() * 0.8f;
			case TimeFxEntity.DOME -> 0;
			case TimeFxEntity.RIFT -> 5;
			default -> 4;
		};
	}

	static float lightBright(TimeFxEntity e) {
		return switch (e.kind()) {
			case TimeFxEntity.STOP -> 1.8f;
			case TimeFxEntity.RIFT, TimeFxEntity.REWIND -> 1.5f;
			case TimeFxEntity.DOME -> 0;
			default -> 1f;
		};
	}

	@Override
	public void preRender(PoseStack ps, TimeFxEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		// follow the target smoothly, and lift to the effect's height
		Vec3 off = anchor(e, pt).subtract(e.getPosition(pt));
		ps.translate(off.x, off.y, off.z);
		float s = e.size();
		switch (e.kind()) {
			case TimeFxEntity.SLOW, TimeFxEntity.DILATION, TimeFxEntity.DOME -> {
				float k = s * pop(e, pt, 9);
				ps.scale(k, k, k);
			}
			case TimeFxEntity.STOP -> ps.scale(s, 1, s);
			case TimeFxEntity.GEARS -> {
				float k = s * pop(e, pt, 8);
				ps.scale(k, 1, k);
			}
			case TimeFxEntity.STASIS -> {
				Entity t = e.level().getEntity(e.target());
				float h = t == null ? 2f : t.getBbHeight() + 0.3f;
				float p = pop(e, pt, 5);
				// model: radius 10 px, 32 px high
				ps.translate(0, -0.1f, 0);
				ps.scale(s / 0.625f * p, h / 2f * p, s / 0.625f * p);
			}
			case TimeFxEntity.RIFT -> {
				float yaw = Mth.lerp(pt, e.yRotO, e.getYRot());
				ps.mulPose(Axis.YP.rotationDegrees(-yaw));
				float k = s * pop(e, pt, 4);
				ps.scale(k, k, k);
			}
			default -> {
				float k = s * pop(e, pt, 6);
				ps.scale(k, k, k);
			}
		}
	}
}
