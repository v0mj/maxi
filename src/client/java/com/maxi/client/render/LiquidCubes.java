package com.maxi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Liquid made of tiny translucent cubes: a dense swarm of little water voxels that flows and,
 * where it settles, closes into a smooth see-through body. Flat colour, lighter on top.
 */
public final class LiquidCubes {
	static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
	public static final int WATER = 0x3F76E4, WATER_LIGHT = 0x7FB2FF, WATER_DEEP = 0x2A55B8;

	private LiquidCubes() {}

	public static VertexConsumer buffer(MultiBufferSource buf) {
		return buf.getBuffer(RenderType.entityTranslucent(WHITE));
	}

	static int shade(int rgb, float f) {
		int r = Math.min(255, (int) (((rgb >> 16) & 255) * f)), g = Math.min(255, (int) (((rgb >> 8) & 255) * f)), b = Math.min(255, (int) ((rgb & 255) * f));
		return (r << 16) | (g << 8) | b;
	}

	private static void face(VertexConsumer vc, PoseStack.Pose p, float[][] v, int rgb, int a, int light, float nx, float ny, float nz) {
		int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
		for (float[] q : v)
			vc.addVertex(p, q[0], q[1], q[2]).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
	}

	/** An axis-aligned box from (x0,y0,z0) to (x1,y1,z1) in the current pose. */
	public static void box(PoseStack ps, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int alpha, int light) {
		PoseStack.Pose p = ps.last();
		int top = shade(rgb, 1.25f), side = rgb, side2 = shade(rgb, 0.85f), bottom = shade(rgb, 0.65f);
		face(vc, p, new float[][]{{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}}, top, alpha, light, 0, 1, 0);
		face(vc, p, new float[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}}, bottom, alpha, light, 0, -1, 0);
		face(vc, p, new float[][]{{x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}}, side, alpha, light, 0, 0, -1);
		face(vc, p, new float[][]{{x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}, {x0, y0, z1}}, side, alpha, light, 0, 0, 1);
		face(vc, p, new float[][]{{x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}, {x0, y0, z0}}, side2, alpha, light, -1, 0, 0);
		face(vc, p, new float[][]{{x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}}, side2, alpha, light, 1, 0, 0);
	}

	/** One tiny cube centred at (x,y,z). */
	public static void cube(PoseStack ps, VertexConsumer vc, double x, double y, double z, float s, int rgb, int alpha, int light) {
		float h = s / 2;
		box(ps, vc, (float) x - h, (float) y - h, (float) z - h, (float) x + h, (float) y + h, (float) z + h, rgb, alpha, light);
	}

	/** Cheap smooth noise in [-1,1]. */
	static float noise(float t, int seed) {
		return Mth.sin(t * 0.37f + seed * 1.7f) * 0.6f + Mth.sin(t * 0.83f + seed * 3.1f) * 0.4f;
	}

	/**
	 * A clump of water made only of a swarm of tiny translucent cubes.
	 * size = edge length of the clump; stretch extends it along -Z (pose it facing the motion first).
	 */
	public static void clump(PoseStack ps, MultiBufferSource buf, float size, float stretch, float t, int seed, int light, int rgb) {
		VertexConsumer vc = buffer(buf);
		float h = size * 0.42f, len = h * (1 + stretch * 2.5f);
		int n = (int) Math.max(26, 150 * size * (1 + stretch));
		float cs = Math.max(0.04f, size * 0.1f);
		for (int i = 0; i < n; i++) {
			// spread on and just around the core surface, drifting
			float u = ((i * 0.618034f) % 1f), v = ((i * 0.7548777f) % 1f), w = ((i * 0.5698403f) % 1f);
			double x = (u * 2 - 1) * h + noise(t * 0.6f, i + seed) * cs;
			double y = (v * 2 - 1) * h + noise(t * 0.5f, i * 3 + seed) * cs;
			double z = -len + w * (len + h) * 1.1 + noise(t * 0.7f, i * 7 + seed) * cs + (stretch > 0 ? w * w * stretch * size : 0);
			int c = i % 5 == 0 ? WATER_LIGHT : (i % 3 == 0 ? WATER_DEEP : rgb);
			cube(ps, vc, x, y, z, cs * (0.7f + 0.6f * ((i * 37) % 10) / 10f), c, 205, light);
		}
	}
}
