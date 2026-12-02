package com.maxi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * The scythe's slash ribbon. While a blow cuts, BloodScytheRenderer records where the blade tip and the inner neck
 * of the blade are each frame (world space; in first person the blows show the body model too). The last WINDOW ticks
 * are resampled into CONTROL points evenly spaced in time (so the ribbon looks the same at any frame rate),
 * smoothed with a Catmull-Rom spline (SUB points per segment) and drawn as an additive crescent between the two
 * edges: bright at the tip, dim at the neck, the inner edge closing onto the tip and everything fading as it ages.
 */
public final class ScytheTrail {
	private ScytheTrail() {}

	/** Blade tip and inner neck in the scythe model's space (geo units / 16; see tools/gen_blood_models.py). */
	public static final Vector3f TIP = new Vector3f(0, 20.6f / 16f, -12.5f / 16f), NECK = new Vector3f(0, 39f / 16f, -2.4f / 16f);

	static final float WINDOW = 5f, BREAK = 1f;
	static final int CONTROL = 18, SUB = 8, MAX = 160;

	record Sample(float time, double tx, double ty, double tz, double nx, double ny, double nz) {}

	private static final Map<Integer, ArrayDeque<Sample>> WORLD = new HashMap<>();

	/** Client time in ticks for this frame. */
	public static float now(float pt) {
		var l = Minecraft.getInstance().level;
		return l == null ? 0 : (l.getGameTime() % 100000L) + pt;
	}

	/** The light blade's tip and the middle of its edge, in its model space (tools/gen_blade_anim.js, blockbench/light_blade.bbmodel). */
	public static final Vector3f BLADE_TIP = new Vector3f(0, 29f / 16f, 0), BLADE_NECK = new Vector3f(0, 14f / 16f, 0);
	/** Ribbon colour per entity: 0 blood red (scythe), 1 gold (light blade), 2 ivory and crimson (spine glaive). */
	private static final Map<Integer, Integer> STYLE = new HashMap<>();
	public static final int RED = 0, GOLD_STYLE = 1, BONE = 2;


	/** Third person: pose is the entity render pose (camera-relative, world axes) at the scythe model's origin. */
	public static void sampleWorld(int entityId, Matrix4f pose, float time) { sampleWorld(entityId, pose, time, TIP, NECK, false); }

	public static void sampleWorld(int entityId, Matrix4f pose, float time, Vector3f tip, Vector3f neck, boolean gold) {
		sampleWorld(entityId, pose, time, tip, neck, gold ? GOLD_STYLE : RED);
	}

	public static void sampleWorld(int entityId, Matrix4f pose, float time, Vector3f tip, Vector3f neck, int style) {
		STYLE.put(entityId, style);
		Vector3f t = pose.transformPosition(tip, new Vector3f()), n = pose.transformPosition(neck, new Vector3f());
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		add(WORLD.computeIfAbsent(entityId, k -> new ArrayDeque<>()),
				new Sample(time, cam.x + t.x, cam.y + t.y, cam.z + t.z, cam.x + n.x, cam.y + n.y, cam.z + n.z));
	}


	private static void add(ArrayDeque<Sample> q, Sample s) {
		Sample last = q.peekLast();
		if (last != null) {
			if (s.time() - last.time() > BREAK || s.time() < last.time()) q.clear(); // a new cut: never join it to the last one
			else if (s.time() - last.time() < 1e-3f) q.pollLast();                    // same frame: keep the newest
		}
		q.addLast(s);
		while (q.size() > MAX) q.pollFirst();
	}

	/** Where the blade tip of this entity's scythe was last seen (world space), or null. */
	public static Vec3 lastTip(int entityId) {
		ArrayDeque<Sample> q = WORLD.get(entityId);
		Sample s = q == null ? null : q.peekLast();
		return s == null ? null : new Vec3(s.tx(), s.ty(), s.tz());
	}

	/** After entities: every third-person ribbon, camera-relative. */
	public static void renderWorld(WorldRenderContext ctx) {
		var mc = Minecraft.getInstance();
		if (mc.level == null || WORLD.isEmpty()) return;
		long perfT0 = com.maxi.client.perf.ClientPerf.begin();
		try {
			renderWorld0(ctx, mc);
		} finally {
			com.maxi.client.perf.ClientPerf.end("ScytheTrail.renderWorld", perfT0);
		}
	}

	private static void renderWorld0(WorldRenderContext ctx, Minecraft mc) {
		PoseStack ps = ctx.matrixStack();
		MultiBufferSource buf = ctx.consumers();
		if (ps == null || buf == null) return;
		float now = now(ctx.tickCounter().getGameTimeDeltaPartialTick(false));
		WORLD.values().removeIf(q -> q.isEmpty() || now - q.peekLast().time() > WINDOW || now < q.peekLast().time() - BREAK);
		Vec3 cam = ctx.camera().getPosition();
		// your own ribbon in first person runs right past the eye: dimmer, so it reads as a streak and not a sheet
		int self = mc.player != null && mc.options.getCameraType().isFirstPerson() ? mc.player.getId() : Integer.MIN_VALUE;
		for (var en : WORLD.entrySet()) draw(en.getValue(), now, ps.last().pose(), buf, cam.x, cam.y, cam.z, en.getKey() == self ? 0.4f : 1f, STYLE.getOrDefault(en.getKey(), RED));
	}


	private static void draw(ArrayDeque<Sample> q, float now, Matrix4f m, MultiBufferSource buf, double ox, double oy, double oz, float strength, int style) {
		if (q.size() < 2) return;
		Sample[] arr = q.toArray(new Sample[0]);
		float lo = Math.max(now - WINDOW, arr[0].time()), hi = Math.min(now, arr[arr.length - 1].time());
		if (hi - lo < 0.05f) return;

		// control points evenly spaced in time
		float[][] ct = new float[CONTROL][3], cn = new float[CONTROL][3];
		float[] cage = new float[CONTROL];
		for (int k = 0; k < CONTROL; k++) {
			float t = lo + (hi - lo) * k / (CONTROL - 1);
			at(arr, t, ox, oy, oz, ct[k], cn[k]);
			cage[k] = now - t;
		}

		// Catmull-Rom through them (end points repeated)
		int n = (CONTROL - 1) * SUB + 1;
		float[][] pt = new float[n][3], pn = new float[n][3];
		float[] age = new float[n];
		for (int k = 0; k < CONTROL - 1; k++) {
			int k0 = Math.max(0, k - 1), k3 = Math.min(CONTROL - 1, k + 2);
			for (int j = 0; j < SUB; j++) {
				float u = j / (float) SUB;
				int i = k * SUB + j;
				catmullRom(ct[k0], ct[k], ct[k + 1], ct[k3], u, pt[i]);
				catmullRom(cn[k0], cn[k], cn[k + 1], cn[k3], u, pn[i]);
				age[i] = Mth.lerp(u, cage[k], cage[k + 1]);
			}
		}
		System.arraycopy(ct[CONTROL - 1], 0, pt[n - 1], 0, 3);
		System.arraycopy(cn[CONTROL - 1], 0, pn[n - 1], 0, 3);
		age[n - 1] = cage[CONTROL - 1];

		// the ribbon covers the outer half of the blade; its inner edge closes onto the tip as it ages, so the
		// crescent tapers to a point
		float[] bright = new float[n];
		for (int i = 0; i < n; i++) {
			float f = Mth.clamp(age[i] / WINDOW, 0f, 1f);
			bright[i] = (float) Math.pow(1f - f, 1.5f) * strength;
			float close = 0.45f + 0.45f * f;
			for (int a = 0; a < 3; a++) pn[i][a] = Mth.lerp(close, pn[i][a], pt[i][a]);
		}

		VertexConsumer glow = buf.getBuffer(HolyRenderTypes.glow(HolyRenderTypes.WHITE));
		for (int i = 0; i < n - 1; i++) quad(glow, m, pt, pn, bright, i, 1f, style);
		VertexConsumer bloom = buf.getBuffer(HolyRenderTypes.bloom(HolyRenderTypes.WHITE));
		for (int i = 0; i < n - 1; i++) quad(bloom, m, pt, pn, bright, i, 0.4f, style);
	}

	/** Sample positions at time t (linear between the two recorded frames around it), relative to (ox, oy, oz). */
	private static void at(Sample[] arr, float t, double ox, double oy, double oz, float[] tip, float[] neck) {
		int i = 0;
		while (i < arr.length - 2 && arr[i + 1].time() < t) i++;
		Sample a = arr[i], b = arr[Math.min(i + 1, arr.length - 1)];
		float span = b.time() - a.time();
		double f = span <= 1e-4f ? 1 : Mth.clamp((t - a.time()) / span, 0f, 1f);
		tip[0] = (float) (Mth.lerp(f, a.tx(), b.tx()) - ox);
		tip[1] = (float) (Mth.lerp(f, a.ty(), b.ty()) - oy);
		tip[2] = (float) (Mth.lerp(f, a.tz(), b.tz()) - oz);
		neck[0] = (float) (Mth.lerp(f, a.nx(), b.nx()) - ox);
		neck[1] = (float) (Mth.lerp(f, a.ny(), b.ny()) - oy);
		neck[2] = (float) (Mth.lerp(f, a.nz(), b.nz()) - oz);
	}

	/** Uniform Catmull-Rom: 0.5·(2P1 + (−P0+P2)u + (2P0−5P1+4P2−P3)u² + (−P0+3P1−3P2+P3)u³). */
	private static void catmullRom(float[] p0, float[] p1, float[] p2, float[] p3, float u, float[] out) {
		float u2 = u * u, u3 = u2 * u;
		for (int a = 0; a < 3; a++)
			out[a] = 0.5f * (2 * p1[a] + (-p0[a] + p2[a]) * u + (2 * p0[a] - 5 * p1[a] + 4 * p2[a] - p3[a]) * u2
					+ (-p0[a] + 3 * p1[a] - 3 * p2[a] + p3[a]) * u3);
	}

	/** One ribbon quad from point i to i+1: bright blood red along the tip, deep and dim toward the inside (additive: brightness is the fade). */
	private static void quad(VertexConsumer vc, Matrix4f m, float[][] pt, float[][] pn, float[] bright, int i, float k, int style) {
		float b0 = bright[i] * k, b1 = bright[i + 1] * k;
		// tip colour and inner colour: blood red for the scythe, white-gold for the light blade
		boolean gold = style == GOLD_STYLE, bone = style == BONE;
		float r = bone ? 0.92f : gold ? 1f : 0.90f, g = bone ? 0.86f : gold ? 0.85f : 0.10f, b = bone ? 0.74f : gold ? 0.45f : 0.14f;
		float ir = bone ? 0.34f : gold ? 0.30f : 0.09f, ig = bone ? 0.02f : gold ? 0.20f : 0f, ib = bone ? 0.03f : gold ? 0.04f : 0.006f;
		vertex(vc, m, pn[i], ir * b0, ig * b0, ib * b0);
		vertex(vc, m, pt[i], r * b0, g * b0, b * b0);
		vertex(vc, m, pt[i + 1], r * b1, g * b1, b * b1);
		vertex(vc, m, pn[i + 1], ir * b1, ig * b1, ib * b1);
	}

	private static void vertex(VertexConsumer vc, Matrix4f m, float[] p, float r, float g, float b) {
		vc.addVertex(m, p[0], p[1], p[2]).setColor(r, g, b, 1f).setUv(0.5f, 0.5f)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
	}
}
