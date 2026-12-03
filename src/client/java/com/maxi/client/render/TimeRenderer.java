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

import java.util.HashMap;
import java.util.Map;

/**
 * Draws every TimeFxEntity from its Blockbench model (geo/time_<model>.geo.json, tools/gen_time_shatter.js, style:
 * docs/time-style.md). One painted model, drawn in up to four passes, each showing only the bones of one prefix:
 * <ul>
 *   <li>{@code ink*}: opaque dark cores ({@link BoneMaterials#solid});</li>
 *   <li>{@code glass*}: translucent panes ({@link TimeMaterials#glass});</li>
 *   <li>{@code crack*}: the glow mask through the fracture shader ({@link TimeMaterials#fracture}), then once more into
 *       Veil's bloom buffer ({@link TimeMaterials#fractureBloom}).</li>
 * </ul>
 * Vertex alpha is the effect's life (the shader dissolves by it), vertex RGB the tint. Each effect also carries an
 * ultramarine Veil point light that flashes white-bright for its first 3 ticks.
 */
public class TimeRenderer extends GeoEntityRenderer<TimeFxEntity> {
	static final int ULTRAMARINE = 0x4F6BFF;
	private static final int INK = 0, GLASS = 1, CRACK = 2, BLOOM = 3;
	private static final String[] PREFIX = {"ink", "glass", "crack", "crack"};

	/** Which prefixes (bit per pass 0..2) each model has, so empty passes are skipped. */
	private static final Map<String, Integer> HAS = new HashMap<>();

	private int pass;
	/** Tint (0..1) and life alpha (0..1) of the entity being drawn this pass. */
	private float tint = 1, life = 1;

	public TimeRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<TimeFxEntity>() {
			@Override public ResourceLocation getModelResource(TimeFxEntity e) { return Maxi.id("geo/" + file(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(TimeFxEntity e) { return TimeMaterials.tex(file(e)); }
			@Override public ResourceLocation getAnimationResource(TimeFxEntity e) { return Maxi.id("animations/" + file(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	static String file(TimeFxEntity e) { return "time_" + TimeFxEntity.MODEL[Mth.clamp(e.kind(), 0, TimeFxEntity.MODEL.length - 1)]; }

	@Override
	public boolean shouldRender(TimeFxEntity e, Frustum f, double x, double y, double z) { return true; }

	static int scale(int rgb, float k) {
		k = Mth.clamp(k, 0, 1);
		return 0xFF000000 | ((int) (((rgb >> 16) & 255) * k) << 16) | ((int) (((rgb >> 8) & 255) * k) << 8) | (int) ((rgb & 255) * k);
	}

	/** Bit per pass (INK, GLASS, CRACK) that has at least one bone in the model. */
	private int prefixes(TimeFxEntity e) {
		String f = file(e);
		Integer m = HAS.get(f);
		if (m == null) {
			BakedGeoModel model = getGeoModel().getBakedModel(getGeoModel().getModelResource(e));
			int bits = 0;
			for (GeoBone b : model.topLevelBones()) bits |= bits(b);
			HAS.put(f, m = bits);
		}
		return m;
	}

	private static int bits(GeoBone b) {
		int r = 0;
		for (int i = 0; i < 3; i++) if (b.getName().startsWith(PREFIX[i])) r |= 1 << i;
		for (GeoBone c : b.getChildBones()) r |= bits(c);
		return r;
	}

	@Override
	public void render(TimeFxEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		float a = alpha(e, pt), t = e.tickCount + pt;
		float flash = Mth.clamp(1 - t / 3f, 0, 1);
		if (a > 0.01f) {
			int has = prefixes(e);
			// the echo mark pulses faster and faster until it rings out: through the crack light, not the dissolve
			float pulse = e.kind() == TimeFxEntity.ECHO ? 0.7f + 0.3f * Mth.sin(t * (0.25f + 0.9f * t / Math.max(1, e.life()))) : 1f;
			life = a;
			for (int p = INK; p <= BLOOM; p++) {
				if ((has & (1 << Math.min(p, CRACK))) == 0) continue;
				pass = p;
				// cracks scale with the model: on a big dome they would grow into white sheets, so they glow less the bigger it is
				float glowK = e.kind() == TimeFxEntity.STOP ? 1f : Mth.clamp(3f / Math.max(1f, e.size()), 0.2f, 1f);
				tint = p == BLOOM ? 0.6f * pulse * glowK : p == CRACK ? pulse * glowK : 1f;
				super.render(e, yaw, pt, ps, buf, light);
			}
			pass = INK;
		}
		Vec3 at = anchor(e, pt).add(0, lightHeight(e), 0);
		float bright = a * lightBright(e) + flash * 2.5f;
		if (lightRadius(e) > 0 && (a > 0.01f || flash > 0)) HolyFxClient.lasting(e.getId(), at, lightRadius(e), bright,
				((ULTRAMARINE >> 16) & 255) / 255f, ((ULTRAMARINE >> 8) & 255) / 255f, (ULTRAMARINE & 255) / 255f);
	}

	@Override
	public RenderType getRenderType(TimeFxEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		String f = file(e);
		return switch (pass) {
			case INK -> BoneMaterials.solid(TimeMaterials.tex(f));
			case GLASS -> TimeMaterials.glass(TimeMaterials.tex(f));
			case CRACK -> TimeMaterials.fracture(TimeMaterials.glow(f));
			default -> TimeMaterials.fractureBloom(TimeMaterials.glow(f));
		};
	}

	/** Ink: opaque. Glass and cracks: alpha is the life the shader dissolves by, RGB the tint. */
	@Override
	public Color getRenderColor(TimeFxEntity e, float pt, int light) {
		if (pass == INK) return Color.ofOpaque(0xFFFFFF);
		int v = (int) (Mth.clamp(tint, 0, 1) * 255);
		return Color.ofARGB((int) (Mth.clamp(life, 0, 1) * 255), v, v, v);
	}

	@Override
	public void preRender(PoseStack ps, TimeFxEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		// every pass shows only the bones of its prefix
		String keep = PREFIX[pass];
		for (GeoBone b : model.topLevelBones()) show(b, keep);
		// follow the target smoothly, and lift to the effect's height
		Vec3 off = anchor(e, pt).subtract(e.getPosition(pt));
		ps.translate(off.x, off.y, off.z);
		float s = e.size();
		switch (e.kind()) {
			case TimeFxEntity.SLOW, TimeFxEntity.DILATION, TimeFxEntity.DOME -> {
				// model: dome of about 1.15 blocks radius
				float k = s / 1.15f * pop(e, pt, 9);
				ps.scale(k, k, k);
			}
			case TimeFxEntity.STOP -> ps.scale(1.3f, 1.3f, 1.3f); // marks the centre only: the grey post pass (TimeStopClient) shows the sphere
			case TimeFxEntity.GEARS -> {
				float k = s * pop(e, pt, 8);
				ps.scale(k, 1, k);
			}
			case TimeFxEntity.STASIS -> {
				Entity t = e.level().getEntity(e.target());
				float h = t == null ? 2f : t.getBbHeight() + 0.3f;
				float p = pop(e, pt, 5);
				// model: radius 12 px, 31 px high
				ps.translate(0, -0.1f, 0);
				ps.scale(s / 0.75f * p, h / 1.95f * p, s / 0.75f * p);
			}
			case TimeFxEntity.RIFT -> {
				float yaw = Mth.lerp(pt, e.yRotO, e.getYRot());
				ps.mulPose(Axis.YP.rotationDegrees(-yaw));
				float k = s * pop(e, pt, 4);
				ps.scale(k, k, k);
			}
			case TimeFxEntity.HASTE -> {
				// the shard ring is centred on y = 0 but HASTE sits at the feet: lift it to the chest
				ps.translate(0, 1.1f, 0);
				float k = s * pop(e, pt, 6);
				ps.scale(k, k, k);
			}
			default -> {
				float k = s * pop(e, pt, 6);
				ps.scale(k, k, k);
			}
		}
	}

	private static void show(GeoBone b, String keep) {
		b.setHidden(!b.getName().startsWith(keep));
		for (GeoBone c : b.getChildBones()) show(c, keep);
	}

	/** Fade in and out: the life the fracture shader dissolves by. */
	static float alpha(TimeFxEntity e, float pt) {
		float t = e.tickCount + pt, life = Math.max(1, e.life());
		float in = Mth.clamp(t / 4f, 0, 1), out = Mth.clamp((life - t) / 8f, 0, 1);
		if (e.kind() == TimeFxEntity.STOP) out = Mth.clamp((life - t) / 14f, 0, 1);
		return Math.min(in, out);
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
}
