package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.wind.WindFxEntity;
import com.maxi.paths.wind.WindVacuum;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Vakuum (Avatar style), drawn in code: the breath sucked out of the target's mouth into the caster's hand as soft ribbons, then the
 * bubble that closes round the target. The maths mirrors tools/vacuum_ribbons.js line for line (the Blockbench preview the user
 * approved); everything is a function of the effect's age, so nothing is kept between frames.
 * <p>
 * Ribbons: band 0 of textures/entity/wind/wind_vacuum.png (rows 0..8 of 64: a soft profile across, white head at U 0.5 fading to a
 * faint jade tail at U 0), camera-facing strips. Bubble: a trembling sphere lit only at its rim (soap-bubble Fresnel on the CPU),
 * sampling the white head of that band.
 */
public final class VacuumFx {
	private VacuumFx() {}

	private static final ResourceLocation TEX = Maxi.id("textures/entity/wind/wind_vacuum.png");
	private static final float V0 = 0f, V1 = 8f / 64f, VMID = 4.5f / 64f;
	private static final int SLOTS = 20, M = 20, LAT = 18, LON = 32;
	/** Seconds of sucking before the bubble closes. */
	private static final float BUBBLE_AT = WindVacuum.FORM / 20f;
	private static final int FULL = 0xF000F0;

	static double hash(int i, int c, int k) {
		double x = Math.sin(i * 12.9898 + c * 78.233 + k * 37.719) * 43758.5453;
		return x - Math.floor(x);
	}

	public static void render(WindFxEntity e, float pt, PoseStack ps, MultiBufferSource buf, float life) {
		Vec3 base = e.getPosition(pt);
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		float t = (e.tickCount + pt) / 20f;
		VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucentEmissive(TEX));
		PoseStack.Pose pose = ps.last();
		Entity tgt = e.target(), own = e.owner();
		Vec3 centre = tgt != null ? tgt.getEyePosition(pt) : base; // round the head
		if (tgt instanceof LivingEntity le && own != null) {
			// the pull comes on, then keeps drawing, thinner, while the bubble holds
			float k = (t < BUBBLE_AT ? Math.min(1f, t / 0.3f) : 0.55f) * life;
			if (k > 0.01f) stream(vc, pose, base, cam, t, mouth(le, pt), hand(own, pt), k);
		}
		float age = t - BUBBLE_AT;
		if (age > 0) {
			// letting go bursts it: it swells a little as it fades
			float r = e.scale() * (float) grow(age) * (1 + (1 - life) * 0.35f);
			bubble(vc, pose, base, cam, centre, r, t, Math.min(1f, age / 0.15f) * life);
		}
	}

	/** Where the air leaves the target: just in front of its mouth (WindBreath.mouth). */
	static Vec3 mouth(LivingEntity e, float pt) {
		return e.getEyePosition(pt).add(e.getViewVector(pt).scale(0.25)).add(0, -0.12, 0);
	}

	/** The caster's raised hand (WindBreath.hand): ahead of the eyes on the main arm's side. */
	static Vec3 hand(Entity o, float pt) {
		Vec3 eye = o.getEyePosition(pt), look = o.getViewVector(pt);
		Vec3 right = new Vec3(-look.z, 0, look.x);
		right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
		int side = o instanceof Player p && p.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
		return eye.add(look.scale(0.8)).add(right.scale(0.3 * side));
	}

	// ---------------------------------------------------------------- the breath stream (vacuum_ribbons.js stream())

	private static void stream(VertexConsumer vc, PoseStack.Pose pose, Vec3 base, Vec3 cam, float t, Vec3 mouth, Vec3 hand, float k) {
		Vec3 ax = hand.subtract(mouth);
		double dist = ax.length();
		if (dist < 0.3) return;
		Vec3 fwd = ax.scale(1 / dist);
		Vec3 e1 = fwd.cross(Math.abs(fwd.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), e2 = fwd.cross(e1);
		Vec3 mid = mouth.add(ax.scale(0.5));
		Vec3[] p = new Vec3[M];
		float[] w = new float[M], s = new float[M];
		for (int i = 0; i < SLOTS; i++) {
			double T = 0.55 + 0.35 * hash(i, 0, 1), cyc = t / T + hash(i, 0, 2);
			int c = (int) Math.floor(cyc);
			double a = cyc - c;
			// this cycle's arc: bulges out sideways and a little up, never the same twice
			double ang = hash(i, c, 3) * Math.PI * 2, bulge = dist * (0.08 + 0.2 * hash(i, c, 4));
			Vec3 side = e1.scale(Math.cos(ang)).add(e2.scale(Math.sin(ang)));
			Vec3 ctrl = mid.add(side.scale(bulge)).add(0, dist * 0.08, 0);
			Vec3 nrm = fwd.cross(side).normalize();
			double L = 0.3 + 0.25 * hash(i, c, 5), W0 = (0.07 + 0.05 * hash(i, c, 6)) * (0.4 + 0.6 * k);
			double f1 = hash(i, c, 7) * 6.283, f2 = hash(i, c, 8) * 6.283;
			double uh = (1 + L) * Math.pow(a, 1.4), ut = Math.max(uh - L, 0), len = (uh - ut) * dist;
			if (uh - ut < 0.004) continue;
			for (int j = 0; j < M; j++) {
				double sj = j / (double) (M - 1), u = Math.min(uh + (ut - uh) * sj, 1), v = 1 - u;
				Vec3 q = mouth.scale(v * v).add(ctrl.scale(2 * u * v)).add(hand.scale(u * u));
				// the tail whips: a wave swims down the stroke, growing toward the tail; calm at the mouth and in the hand
				double A = 0.14 * Math.pow(sj, 1.3) * Math.sin(Math.PI * u) * Math.min(1, (uh - ut) / L);
				double o1 = A * Math.sin(8 * sj - 12 * t + f1), o2 = 0.6 * A * Math.sin(5 * sj - 9 * t + f2);
				p[j] = q.add(nrm.scale(o1)).add(side.scale(o2));
				double d0 = sj * len;
				w[j] = (float) (W0 * Math.sqrt(Math.min(1, d0 / (W0 * 1.5))) * Math.pow(1 - sj, 0.9) * (0.6 + 0.4 * Math.sin(Math.PI * u)));
				s[j] = (float) sj;
			}
			float alpha = (float) (k * Math.min(1, a / 0.05) * Math.min(1, (1 + L - uh) / 0.08 + 0.2));
			float tex = (float) Math.min(1, (uh - ut) / L);
			ribbon(vc, pose, base, cam, p, w, s, Math.min(1f, alpha), tex);
		}
	}

	/** A camera-facing strip through the points; U from the head (0.49) back along the painted stroke. */
	private static void ribbon(VertexConsumer vc, PoseStack.Pose pose, Vec3 base, Vec3 cam, Vec3[] p, float[] w, float[] s, float alpha, float tex) {
		int a = Math.round(alpha * 255);
		if (a <= 2) return;
		int col = (a << 24) | 0xFFFFFF;
		Vec3 last = new Vec3(0, 1, 0);
		Vec3 pl = null, pr = null;
		float pu = 0;
		for (int j = 0; j < p.length; j++) {
			Vec3 tg = p[Math.max(j - 1, 0)].subtract(p[Math.min(j + 1, p.length - 1)]);
			Vec3 side = tg.lengthSqr() > 1e-10 ? tg.normalize().cross(cam.subtract(p[j]).normalize()) : Vec3.ZERO;
			side = side.lengthSqr() < 1e-8 ? last : side.normalize();
			last = side;
			Vec3 l = p[j].add(side.scale(w[j])).subtract(base), r = p[j].subtract(side.scale(w[j])).subtract(base);
			float u = 0.49f * (1 - s[j] * tex);
			if (pl != null) {
				vert(vc, pose, pl, pu, V0, col); vert(vc, pose, pr, pu, V1, col);
				vert(vc, pose, r, u, V1, col); vert(vc, pose, l, u, V0, col);
			}
			pl = l; pr = r; pu = u;
		}
	}

	// ---------------------------------------------------------------- the bubble (vacuum_ribbons.js bubbleGrow / bubbleWobble)

	/** 0 -> overshoot -> 1 over 0.35 s (ease out back). */
	static double grow(double age) {
		if (age <= 0) return 0;
		double x = Math.min(age / 0.35, 1), c1 = 1.9, c3 = c1 + 1;
		return 1 + c3 * Math.pow(x - 1, 3) + c1 * Math.pow(x - 1, 2);
	}

	static double wobble(double nx, double ny, double nz, double t) {
		return 1 + 0.035 * Math.sin(3 * nx + 2.1 * t) * Math.sin(3 * ny - 1.7 * t) + 0.025 * Math.sin(4 * nz + 2.9 * t);
	}

	private static void bubble(VertexConsumer vc, PoseStack.Pose pose, Vec3 base, Vec3 cam, Vec3 c, float r, float t, float k) {
		if (r < 0.02f || k < 0.01f) return;
		Vec3[][] at = new Vec3[LAT + 1][LON + 1];
		int[][] col = new int[LAT + 1][LON + 1];
		for (int i = 0; i <= LAT; i++) {
			double th = Math.PI * i / LAT, st = Math.sin(th), ct = Math.cos(th);
			for (int j = 0; j <= LON; j++) {
				double ph = 2 * Math.PI * j / LON, nx = st * Math.cos(ph), ny = ct, nz = st * Math.sin(ph);
				double rw = r * wobble(nx, ny, nz, t);
				Vec3 pos = c.add(nx * rw, ny * rw, nz * rw);
				at[i][j] = pos.subtract(base);
				// a soap bubble: clear where it faces you, lit at the rim, white at the very edge
				Vec3 view = cam.subtract(pos).normalize();
				double f = 1 - Math.abs(nx * view.x + ny * view.y + nz * view.z);
				double rim = Math.pow(f, 3) * 0.9 + 0.035;
				double white = Math.pow(f, 6);
				int rr = (int) (0x55 + (0xFF - 0x55) * white), gg = (int) (0xD6 + (0xFF - 0xD6) * white), bb = (int) (0xAC + (0xFF - 0xAC) * white);
				int a = (int) Math.round(Math.min(1, rim) * k * 255);
				col[i][j] = (a << 24) | (rr << 16) | (gg << 8) | bb;
			}
		}
		for (int i = 0; i < LAT; i++) for (int j = 0; j < LON; j++) {
			vert(vc, pose, at[i][j], 0.47f, VMID, col[i][j]);
			vert(vc, pose, at[i + 1][j], 0.47f, VMID, col[i + 1][j]);
			vert(vc, pose, at[i + 1][j + 1], 0.47f, VMID, col[i + 1][j + 1]);
			vert(vc, pose, at[i][j + 1], 0.47f, VMID, col[i][j + 1]);
		}
	}

	private static void vert(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float u, float v, int argb) {
		vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(FULL).setNormal(pose, 0, 1, 0);
	}
}
