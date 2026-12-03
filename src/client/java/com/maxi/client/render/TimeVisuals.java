package com.maxi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;

/**
 * The Time path's charge aura (docs/time-style.md, "Broken Time"): angular glass shards hang slanted and uneven around the
 * caster and drift closer and brighter as the charge builds, over a jagged crack star in the ground that grows with the
 * charge. Shard edges white-blue, bodies ultramarine, insides ink. The skill effects are GeckoLib models (TimeRenderer).
 */
public final class TimeVisuals {
	static final int BODY = 0x4F6BFF, EDGE = 0xC2CEFF, HOT = 0xF2F5FF, INK = 0x161433;
	private static final int SHARDS = 14, RAYS = 9;

	private TimeVisuals() {}

	/** Deterministic 0..1 noise per index and channel, so shards keep their place frame to frame. */
	private static float hash(int i, int ch) {
		float s = Mth.sin(i * 12.9898f + ch * 78.233f) * 43758.547f;
		return s - Mth.floor(s);
	}

	/** A thin flat strip between two points, wide in the xy plane of the shard. */
	private static void edge(VertexConsumer vc, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, float w, int col, int a) {
		float dx = x2 - x1, dy = y2 - y1, len = Mth.sqrt(dx * dx + dy * dy);
		if (len < 1e-4f) return;
		float nx = -dy / len * w, ny = dx / len * w;
		ChargeAura.quad(vc, m, x1 - nx, y1 - ny, z1, x1 + nx, y1 + ny, z1, x2 + nx, y2 + ny, z2, x2 - nx, y2 - ny, z2, col, a, a);
	}

	/** One slanted glass shard at the origin of the pose: ultramarine kite, ink core, bright edges. */
	private static void shard(VertexConsumer vc, Matrix4f m, float s, float skew, float k) {
		float tx = s * skew * 0.3f, top = s, w = s * 0.38f, bot = -s * 0.55f;
		int body = (int) (150 * k), edge = (int) (255 * k);
		// kite: tip, left, bottom, right (the tip leans by skew)
		ChargeAura.quad(vc, m, tx, top, 0, -w, 0, 0, 0, bot, s * 0.1f, w * 1.1f, s * 0.05f, 0, BODY, body, body);
		// ink core: a smaller kite inside
		ChargeAura.quad(vc, m, tx * 0.6f, top * 0.55f, 0.002f, -w * 0.5f, 0.02f * s, 0.002f, 0, bot * 0.5f, s * 0.05f, w * 0.55f, 0.04f * s, 0.002f, INK, (int) (170 * k), (int) (170 * k));
		float ew = 0.006f + 0.004f * s;
		edge(vc, m, tx, top, 0, -w, 0, 0, ew, EDGE, edge);
		edge(vc, m, -w, 0, 0, 0, bot, s * 0.1f, ew, HOT, edge);
		edge(vc, m, 0, bot, s * 0.1f, w * 1.1f, s * 0.05f, 0, ew, EDGE, edge);
		edge(vc, m, w * 1.1f, s * 0.05f, 0, tx, top, 0, ew, HOT, edge);
	}

	/** A jagged crack star in the ground: ink patch, zigzag rays with forks, hot core lines. */
	private static void crackStar(VertexConsumer vc, Matrix4f m, float y, float k) {
		float len = 0.7f + 2.5f * k;
		// irregular ink patch under the cracks
		float px = 0, pz = 0;
		for (int i = 0; i <= RAYS; i++) {
			int j = i % RAYS;
			float a = j * Mth.TWO_PI / RAYS + (hash(j, 0) - 0.5f) * 0.5f, r = len * (0.28f + 0.2f * hash(j, 1));
			float x = Mth.cos(a) * r, z = Mth.sin(a) * r;
			if (i > 0) ChargeAura.quad(vc, m, 0, y - 0.004f, 0, 0, y - 0.004f, 0, x, y - 0.004f, z, px, y - 0.004f, pz, INK, (int) (150 * k), (int) (60 * k));
			px = x;
			pz = z;
		}
		for (int i = 0; i < RAYS; i++) {
			float a = i * Mth.TWO_PI / RAYS + (hash(i, 0) - 0.5f) * 0.5f;
			float rl = len * (0.65f + 0.35f * hash(i, 2));
			float x = 0, z = 0, dir = a;
			for (int s = 0; s < 4; s++) {
				float seg = rl / 4, f0 = 1 - s / 4f, f1 = 1 - (s + 1) / 4f;
				float nd = dir + (hash(i * 7 + s, 3) - 0.5f) * 0.7f;
				float nx = x + Mth.cos(nd) * seg, nz = z + Mth.sin(nd) * seg;
				ChargeAura.groundLine(vc, m, x, z, nx, nz, 0.045f * f0 + 0.006f, y, BODY, (int) (230 * k * f0 + 25), (int) (230 * k * f1));
				ChargeAura.groundLine(vc, m, x, z, nx, nz, 0.014f * f0 + 0.003f, y + 0.002f, HOT, (int) (255 * k * f0), (int) (255 * k * f1));
				// a fork off every other joint
				if (s % 2 == 1 && k > 0.25f) {
					float fa = nd + (hash(i, 4 + s) > 0.5f ? 0.8f : -0.8f), fl = seg * 0.9f * k;
					ChargeAura.groundLine(vc, m, nx, nz, nx + Mth.cos(fa) * fl, nz + Mth.sin(fa) * fl, 0.02f, y, EDGE, (int) (200 * k), 0);
				}
				x = nx;
				z = nz;
				dir = nd;
			}
		}
	}

	/** Charge stance aura for the Time path. */
	static void aura(PoseStack ps, MultiBufferSource buf, BlockRenderDispatcher br, Entity e, float age, float k, boolean self) {
		VertexConsumer vc = ChargeAura.glow(buf);
		crackStar(vc, ps.last().pose(), 0.03f, k);
		float h = e.getBbHeight();
		for (int i = 0; i < SHARDS; i++) {
			// hang almost still, drifting very slowly; closer with the charge, uneven in radius and height
			float a = i * 2.39996f + age * 0.006f * (i % 2 == 0 ? 1 : -1);
			float r = Mth.lerp(k, 3.0f, 1.15f) * (0.85f + 0.35f * hash(i, 5)) + (self ? 0.15f : 0);
			float y = h * (0.1f + 0.95f * hash(i, 6)) + 0.04f * Mth.sin(age * 0.05f + i * 1.7f);
			float s = (0.16f + 0.2f * hash(i, 7)) * (0.7f + 0.5f * k);
			ps.pushPose();
			ps.translate(Mth.cos(a) * r, y, Mth.sin(a) * r);
			ps.mulPose(Axis.YP.rotationDegrees(-a * Mth.RAD_TO_DEG + 90 + (hash(i, 8) - 0.5f) * 70));
			ps.mulPose(Axis.XP.rotationDegrees(20 + 50 * hash(i, 9)));
			ps.mulPose(Axis.ZP.rotationDegrees((hash(i, 10) - 0.5f) * 80));
			shard(vc, ps.last().pose(), s, hash(i, 11) - 0.5f, Mth.clamp(k * (0.55f + 0.45f * hash(i, 12)) + 0.1f * k, 0, 1));
			ps.popPose();
		}
	}
}
