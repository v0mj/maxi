package com.maxi.client.render;

import com.maxi.magic.PathType;
import com.maxi.paths.light.LightEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

import java.util.List;

/**
 * Light: layered additive beams, lens flares, shafts and shock rings with soft alpha edges,
 * all eased over time; prism, lance and mirror are animated GeckoLib models on top.
 */
public final class LightVisuals {
	static final int GOLD = PathType.LIGHT.color, WHITE = 0xFFFDF2, WARM = 0xFFAE3A, PALE = 0xD8F6FF;
	static final int FULL = 0xF000F0;

	private LightVisuals() {}

	static float clamp01(float x) { return Mth.clamp(x, 0, 1); }
	static float easeOut(float x) { x = clamp01(x); float a = 1 - x; return 1 - a * a * a; }
	static float easeIn(float x) { x = clamp01(x); return x * x * x; }
	static float smooth(float x) { x = clamp01(x); return x * x * (3 - 2 * x); }
	static float hash(int i, int s) { int h = i * 374761393 + s * 668265263; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) & 0xFFFF) / 65535f; }
	static Vec3 dir(int i, int s) {
		float u = hash(i, s) * 2 - 1, a = hash(i, s + 1) * Mth.TWO_PI, r = Mth.sqrt(1 - u * u);
		return new Vec3(Mth.cos(a) * r, u, Mth.sin(a) * r);
	}
	/** Evenly spread points on a unit sphere. */
	static Vec3 fib(int i, int n) {
		float y = 1 - (i + 0.5f) / n * 2, r = Mth.sqrt(1 - y * y), a = i * 2.39996f;
		return new Vec3(Mth.cos(a) * r, y, Mth.sin(a) * r);
	}

	/**
	 * Light drawing kit: everything is additive, camera-facing glow geometry, collected for one
	 * frame and drawn in a single pass. Soft edges come from alpha gradients, not textures.
	 */
	static final class Brush {
		final MultiBufferSource buf;
		final Matrix4f m;
		final Vector3f left, up;
		final Vec3 cam;
		private final java.util.ArrayList<float[]> quads = new java.util.ArrayList<>();
		Brush(PoseStack ps, MultiBufferSource buf, Vec3 cam) {
			this.buf = buf;
			this.cam = cam;
			m = new Matrix4f(ps.last().pose());
			Camera c = Minecraft.getInstance().gameRenderer.getMainCamera();
			left = c.getLeftVector();
			up = c.getUpVector();
		}

		void quad(Vec3 p1, Vec3 p2, Vec3 p3, Vec3 p4, int col, float a1, float a2) {
			quads.add(new float[]{(float) p1.x, (float) p1.y, (float) p1.z, (float) p2.x, (float) p2.y, (float) p2.z,
					(float) p3.x, (float) p3.y, (float) p3.z, (float) p4.x, (float) p4.y, (float) p4.z, col, 255 * clamp01(a1), 255 * clamp01(a2)});
		}

		/** A round glow facing the camera: bright in the middle, nothing at the rim. */
		void halo(Vec3 p, float s, int col, float a) {
			if (a <= 0.01f || s <= 0.001f) return;
			Vec3 l = new Vec3(left), u = new Vec3(up);
			int seg = 14;
			for (int i = 0; i < seg; i++) {
				float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
				Vec3 e0 = p.add(l.scale(Mth.cos(a0) * s)).add(u.scale(Mth.sin(a0) * s));
				Vec3 e1 = p.add(l.scale(Mth.cos(a1) * s)).add(u.scale(Mth.sin(a1) * s));
				quad(p, p, e1, e0, col, a * 0.45f, 0);
			}
		}

		/** A line of light from a to b, its brightness running from aA to aB. */
		void line(Vec3 a, Vec3 b, float w, int col, float aA, float aB) {
			if ((aA <= 0.01f && aB <= 0.01f) || w <= 0.0005f) return;
			Vec3 d = b.subtract(a), view = cam.subtract(a.add(b).scale(0.5));
			Vec3 s = d.cross(view);
			double l = s.length();
			if (l < 1e-6) return;
			s = s.scale(w / l);
			// two halves: soft at the outer edge, full along the middle
			quad(a.add(s), b.add(s), b, a, col, 0, 0);
			quads.set(quads.size() - 1, edge(a.add(s), b.add(s), b, a, col, aA, aB));
			quads.add(edge(a.subtract(s), b.subtract(s), b, a, col, aA, aB));
		}

		/** One side strip of a line: outer edge transparent, centre line at aA..aB. */
		private float[] edge(Vec3 oa, Vec3 ob, Vec3 b, Vec3 a, int col, float aA, float aB) {
			// vertices: outer a, outer b (alpha 0) then centre b, centre a
			return new float[]{(float) oa.x, (float) oa.y, (float) oa.z, (float) ob.x, (float) ob.y, (float) ob.z,
					(float) b.x, (float) b.y, (float) b.z, (float) a.x, (float) a.y, (float) a.z, col, 0, 255 * clamp01((aA + aB) * 0.5f), aA, aB};
		}

		/** A layered beam: wide soft warm glow, golden body, white-hot core. */
		void beam(Vec3 a, Vec3 b, float w, float k) {
			line(a, b, w * 3.2f, WARM, 0.18f * k, 0.18f * k);
			line(a, b, w * 1.4f, GOLD, 0.45f * k, 0.45f * k);
			line(a, b, w * 0.45f, WHITE, k, k);
		}

		/** A lens flare: round glow, white centre and long thin streaks across it. */
		void flare(Vec3 p, float s, float a, float rot) {
			if (a <= 0.01f || s <= 0.001f) return;
			halo(p, s * 1.6f, WARM, a * 0.6f);
			halo(p, s * 0.7f, GOLD, a);
			halo(p, s * 0.3f, WHITE, a);
			Vec3 l = new Vec3(left), u = new Vec3(up);
			for (int i = 0; i < 4; i++) {
				float ang = rot + i * Mth.HALF_PI + (i % 2) * 0.0f;
				Vec3 d = l.scale(Mth.cos(ang)).add(u.scale(Mth.sin(ang)));
				float len = s * (i % 2 == 0 ? 3.2f : 1.8f);
				line(p, p.add(d.scale(len)), s * 0.06f, WHITE, a, 0);
			}
			for (int i = 0; i < 4; i++) {
				float ang = rot + Mth.PI / 4 + i * Mth.HALF_PI;
				Vec3 d = l.scale(Mth.cos(ang)).add(u.scale(Mth.sin(ang)));
				line(p, p.add(d.scale(s * 1.1f)), s * 0.04f, GOLD, a * 0.7f, 0);
			}
		}

		/** A flat ring lying on the ground plane at height y: soft on both sides of its middle line. */
		void ring(Vec3 c, float r, float w, int col, float a) {
			if (a <= 0.01f || r <= 0.01f) return;
			int seg = Math.max(24, (int) (r * 12));
			for (int i = 0; i < seg; i++) {
				float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
				Vec3 d0 = new Vec3(Mth.cos(a0), 0, Mth.sin(a0)), d1 = new Vec3(Mth.cos(a1), 0, Mth.sin(a1));
				float ri = Math.max(0, r - w), ro = r + w;
				quad(c.add(d0.scale(ri)), c.add(d1.scale(ri)), c.add(d1.scale(r)), c.add(d0.scale(r)), col, 0, a);
				quad(c.add(d0.scale(ro)), c.add(d1.scale(ro)), c.add(d1.scale(r)), c.add(d0.scale(r)), col, 0, a);
			}
		}

		/** A flat line lying on the ground (y of a and b), its brightness running from aA to aB. */
		void groundLine(Vec3 a, Vec3 b, float w, int col, float aA, float aB) {
			Vec3 d = b.subtract(a);
			double l = Math.sqrt(d.x * d.x + d.z * d.z);
			if (l < 1e-4) return;
			Vec3 s = new Vec3(-d.z / l * w, 0, d.x / l * w);
			quad(a.subtract(s), a.add(s), b.add(s), b.subtract(s), col, aA, aB);
		}

		/**
		 * A long soft curved trail of light sweeping round c: from angle a0 over sweep radians at
		 * radius r, rising and falling by wave. Its head is bright, its tail dissolves.
		 */
		void wisp(Vec3 c, float r, float y, float a0, float sweep, float wave, float phase, float w, int col, float k) {
			if (k <= 0.01f) return;
			int n = 28;
			Vec3 prev = null;
			float prevA = 0;
			for (int i = 0; i <= n; i++) {
				float u = i / (float) n;
				float a = a0 + sweep * u;
				float rr = r * (1 + 0.08f * Mth.sin(u * 5 + phase));
				Vec3 p = c.add(Mth.cos(a) * rr, y + Mth.sin(a * 2 + phase) * wave, Mth.sin(a) * rr);
				float al = k * u * u;
				if (prev != null) {
					line(prev, p, w * 4 * u, col, prevA * 0.22f, al * 0.22f);
					line(prev, p, w * u, WHITE, prevA * 0.8f, al * 0.8f);
				}
				prev = p;
				prevA = al;
			}
		}

		/** A shaft of light standing up from base: bright at the foot, gone at the top. */
		void shaft(Vec3 base, float h, float w, int col, float a) {
			line(base, base.add(0, h, 0), w, col, a, 0);
		}

		void flush() {
			if (quads.isEmpty()) return;
			VertexConsumer g = ChargeAura.glow(buf);
			for (float[] q : quads) {
				if (q.length > 15) {
					// line strip: outer pair transparent, centre pair carries its own alpha at each end
					int col = (int) q[12], r = (col >> 16) & 255, gg = (col >> 8) & 255, bb = col & 255;
					int aA = (int) (255 * clamp01(q[15])), aB = (int) (255 * clamp01(q[16]));
					g.addVertex(m, q[0], q[1], q[2]).setColor(r, gg, bb, 0);
					g.addVertex(m, q[3], q[4], q[5]).setColor(r, gg, bb, 0);
					g.addVertex(m, q[6], q[7], q[8]).setColor(r, gg, bb, aB);
					g.addVertex(m, q[9], q[10], q[11]).setColor(r, gg, bb, aA);
					g.addVertex(m, q[9], q[10], q[11]).setColor(r, gg, bb, aA);
					g.addVertex(m, q[6], q[7], q[8]).setColor(r, gg, bb, aB);
					g.addVertex(m, q[3], q[4], q[5]).setColor(r, gg, bb, 0);
					g.addVertex(m, q[0], q[1], q[2]).setColor(r, gg, bb, 0);
				} else {
					ChargeAura.quad(g, m, q[0], q[1], q[2], q[3], q[4], q[5], q[6], q[7], q[8], q[9], q[10], q[11], (int) q[12], (int) q[13], (int) q[14]);
				}
			}
		}
	}

	static Vec3 hand(Entity e, float pt) {
		Minecraft mc = Minecraft.getInstance();
		if (e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
			Camera cam = mc.gameRenderer.getMainCamera();
			Vec3 look = new Vec3(cam.getLookVector()), up = new Vec3(cam.getUpVector()), left = new Vec3(cam.getLeftVector());
			return cam.getPosition().add(look.scale(0.6)).subtract(left.scale(0.3)).subtract(up.scale(0.25));
		}
		float yaw = e instanceof LivingEntity le ? Mth.lerp(pt, le.yBodyRotO, le.yBodyRot) * Mth.DEG_TO_RAD : e.getYRot() * Mth.DEG_TO_RAD;
		Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
		return e.getEyePosition(pt).add(e.getViewVector(pt).scale(0.5)).add(right.scale(0.3)).subtract(0, 0.35, 0);
	}

	/** Charge stance: soft shafts of light rising round you and a slow ring on the ground. */
	static void aura(PoseStack ps, MultiBufferSource buf, Entity e, float age, float k, boolean self) {
		float pt = age - e.tickCount;
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(e.getPosition(pt));
		Brush b = new Brush(ps, buf, cam);
		for (int i = 0; i < 6; i++) {
			float a = i * Mth.TWO_PI / 6 + age * 0.01f, r = 1.3f;
			float pulse = 0.6f + 0.4f * Mth.sin(age * 0.08f + i * 1.7f);
			b.shaft(new Vec3(Mth.cos(a) * r, 0, Mth.sin(a) * r), 2.6f, 0.35f, GOLD, 0.35f * k * pulse);
		}
		b.ring(new Vec3(0, 0.05, 0), 1.3f, 0.18f, GOLD, 0.7f * k);
		if (!self) b.halo(new Vec3(0, e.getBbHeight() * 0.6, 0), 1.0f, WARM, 0.3f * k);
		b.flush();
	}

	/** Blockbench models (assets/maxi/geo, assets/maxi/animations) for the solid light objects. */
	static class Model extends GeoModel<LightEntity> {
		// shortcut: vanilla white, tinted per object; proper textures are on the checklist (CLAUDE.md rule 1)
		static final ResourceLocation TEX = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
		@Override public ResourceLocation getModelResource(LightEntity e) { return com.maxi.Maxi.id("geo/" + name(e) + ".geo.json"); }
		@Override public ResourceLocation getTextureResource(LightEntity e) { return TEX; }
		@Override public ResourceLocation getAnimationResource(LightEntity e) { return com.maxi.Maxi.id("animations/" + name(e) + ".animation.json"); }
		static String name(LightEntity e) { String n = e.modelName(); return n == null ? "light_sword" : n; }
	}

	/**
	 * Draws every light effect as glow geometry; prism, lance and mirror also get their animated GeckoLib
	 * model, full-bright and see-through, placed by hand (falling lance, mirror held before the eyes).
	 */
	public static class Renderer extends GeoEntityRenderer<LightEntity> {
		private float alpha = 1;
		private int tint = WHITE;

		public Renderer(EntityRendererProvider.Context ctx) { super(ctx, new Model()); }

		@Override
		public boolean shouldRender(LightEntity e, Frustum f, double x, double y, double z) { return true; }

		@Override
		public net.minecraft.client.renderer.RenderType getRenderType(LightEntity e, ResourceLocation tex, MultiBufferSource buf, float pt) {
			// additive: overlapping light adds up and burns out to white, so only the glowing shape is seen
			return net.minecraft.client.renderer.RenderType.eyes(tex);
		}

		@Override
		public Color getRenderColor(LightEntity e, float pt, int light) {
			float k = clamp01(alpha);
			return Color.ofARGB(255, (int) (((tint >> 16) & 255) * k), (int) (((tint >> 8) & 255) * k), (int) ((tint & 255) * k));
		}

		@Override
		protected void applyRotations(LightEntity e, PoseStack ps, float age, float yaw, float pt, float scale) {}

		@Override
		public void render(LightEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			float t = e.tickCount + pt;
			float out = smooth((e.life() - t) / 6f);
			if (out <= 0) return;
			Vec3 o = e.getPosition(pt);
			Vec3 cam = entityRenderDispatcher.camera.getPosition().subtract(o);
			Brush b = new Brush(ps, buf, cam);
			Entity owner = e.level().getEntity(e.ownerId());
			switch (e.kind()) {
				case LightEntity.BEAM -> beam(b, e.points(), o, cam, t, e.life());
				case LightEntity.FLASH -> flash(b, e.size(), t, e.life());
				case LightEntity.BOLT -> bolt(b, e.points(), o, e.size(), t);
				case LightEntity.DASH -> dash(b, e.points(), o, t, e.life());
				case LightEntity.MIRROR -> mirror(b, t, e.life());
				case LightEntity.SWORD -> { if (owner != null) swordArc(b, owner, pt, e.size(), t, out, 0); }
				case LightEntity.SLASH -> { if (owner != null) swordArc(b, owner, pt, Math.abs(e.size()), t, out, e.size() < 0 ? -1 : 1); }
				case LightEntity.FORM -> { if (owner != null) form(b, owner, o, pt, t, out); }
				case LightEntity.BLAST -> blast(b, e.size(), t, e.life());
				case LightEntity.SCORCH -> scorch(b, e.size(), t, e.life());
				case LightEntity.DOMAIN -> domain(b, e.size(), e.getYRot(), t, e.life());
				case LightEntity.DAWN -> dawn(b, e.size(), t, out);
				case LightEntity.CHANNEL -> { if (owner != null) channel(b, owner, o, cam, pt, t, out); }
				case LightEntity.SUN -> sun(b, t, e.life());
				case LightEntity.HALO -> halo(b, e.size(), t, out);
			}
			b.flush();
			if (e.modelName() == null) return;
			ps.pushPose();
			float centre = 1.0f;
			switch (e.kind()) {
				case LightEntity.SWORD, LightEntity.SLASH -> {
					if (owner == null) { ps.popPose(); return; }
					// the blade swings round in front of you, pointing outward from the hand
					int side = e.kind() == LightEntity.SWORD ? 0 : e.size() < 0 ? -1 : 1;
					Vec3 d = swordDir(owner, pt, t, side);
					float grow = easeOut(t / (side == 0 ? 3f : 1.5f));
					alpha = out * grow;
					ps.translate(0, side == 0 ? 1.15 : 1.35, 0);
					if (side != 0) { Vec3 sh = firstPersonShift(owner, pt); ps.translate(sh.x, sh.y, sh.z); }
					ps.translate(d.x * 0.35, d.y * 0.35, d.z * 0.35);
					ps.mulPose(new org.joml.Quaternionf().rotationTo(0, 1, 0, (float) d.x, (float) d.y, (float) d.z));
					ps.scale(1.3f * grow, 1.3f, 1.3f * grow);
					centre = 1.4f;
				}
				case LightEntity.MIRROR -> {
					// flashes up where you vanish and where you appear, facing the way you went
					float grow = easeOut(t / 4f), k = 1 - smooth((t - 6) / 10f);
					alpha = 0.8f * k;
					ps.translate(0, 1.0, 0);
					ps.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
					ps.mulPose(Axis.XP.rotationDegrees(e.getXRot()));
					float sc = 1.3f * grow * (1 + 0.4f * (1 - k));
					ps.scale(sc, sc, sc);
					ps.translate(0, -1.0, 0);
				}
			}
			// three passes: a wide faint warm shell, a golden rim, then the white-hot body
			float base = alpha;
			float[][] passes = {{1.32f, WARM, 0.16f}, {1.14f, GOLD, 0.38f}, {1f, WHITE, 1f}};
			for (float[] pass : passes) {
				ps.pushPose();
				ps.translate(0, centre, 0);
				ps.scale(pass[0], pass[0], pass[0]);
				ps.translate(0, -centre, 0);
				tint = (int) pass[1];
				alpha = base * pass[2] * (e.kind() == LightEntity.MIRROR && pass[0] == 1f ? 0.55f : 1f);
				super.render(e, yaw, pt, ps, buf, FULL);
				ps.popPose();
			}
			ps.popPose();
		}

		/** A beam that shoots out along its corners with a flare at the hand, at every bounce and at the tip. */
		private static void beam(Brush b, List<Vec3> pts, Vec3 o, Vec3 cam, float t, int life) {
			if (pts.size() < 2) return;
			double total = 0;
			for (int i = 0; i + 1 < pts.size(); i++) total += pts.get(i).distanceTo(pts.get(i + 1));
			double head = easeOut(t / 3f) * total;
			float fade = 1 - smooth((t - 2) / (life - 2f));
			double run = 0;
			Vec3 tip = null;
			for (int s = 0; s + 1 < pts.size(); s++) {
				Vec3 a = pts.get(s).subtract(o), c = pts.get(s + 1).subtract(o);
				double len = a.distanceTo(c);
				if (run >= head) break;
				double show = Math.min(len, head - run);
				Vec3 end = a.lerp(c, show / len);
				b.beam(a, end, 0.07f * (0.3f + 0.7f * fade), fade);
				if (s > 0) {
					float age = Math.max(0, t - (float) (run / Math.max(total, 1e-3)) * 3f);
					b.flare(a, 0.55f * (1 - smooth(age / 10f)), fade, age * 0.1f);
				}
				tip = end;
				run += len;
			}
			b.flare(pts.get(0).subtract(o), 0.35f, fade, t * 0.2f);
			if (tip != null && t < 4) b.flare(tip, 0.5f, 1, t * 0.3f);
		}

		/** A burst of light: blinding flare, rays shooting out, a shock ring rolling over the ground. */
		private static void flash(Brush b, float r, float t, int life) {
			float p = easeOut(t / (life * 0.6f));
			float k = 1 - smooth(t / life);
			b.flare(Vec3.ZERO, 1.4f * (1 - p * 0.6f), k, t * 0.05f);
			for (int i = 0; i < 14; i++) {
				float a = i * Mth.TWO_PI / 14 + 0.2f * Mth.sin(i * 3.1f);
				Vec3 d = new Vec3(Mth.cos(a), 0.25 * Mth.sin(i * 1.7f), Mth.sin(a));
				b.line(d.scale(0.4), d.scale(0.4 + r * p * 0.9), 0.07f, WHITE, 0.8f * k, 0);
			}
			b.ring(new Vec3(0, -0.9, 0), r * p, 0.45f * (1 - p * 0.5f), GOLD, k);
			for (int i = 0; i < 6; i++) b.wisp(new Vec3(0, -0.6, 0), r * (0.3f + 0.7f * p), 0.2f + i * 0.25f, i * 1.05f + t * 0.08f, 1.6f, 0.3f, i, 0.05f, GOLD, k);
			b.ring(new Vec3(0, -0.9, 0), r * easeOut((t - 2) / (life * 0.6f)), 0.12f, WHITE, k * 0.8f);
		}

		/** One light bullet: a bright head with a short fading tail, flying straight and fast. */
		private static void bolt(Brush b, List<Vec3> pts, Vec3 o, float travel, float t) {
			if (pts.size() < 2) return;
			float u = clamp01(t / travel);
			if (t > travel + 0.5f) return;
			Vec3 a = pts.get(0).subtract(o), c = pts.get(1).subtract(o);
			Vec3 head = a.lerp(c, u), tail = a.lerp(c, Math.max(0, u - 0.45f));
			b.line(tail, head, 0.35f, WARM, 0, 0.35f);
			b.line(tail, head, 0.12f, GOLD, 0, 0.95f);
			b.line(tail, head, 0.04f, WHITE, 0, 1);
			b.halo(head, 0.9f, WARM, 0.5f);
			b.halo(head, 0.5f, GOLD, 1);
			b.halo(head, 0.22f, WHITE, 1);
		}

		/**
		 * Where light lands: a blinding flare, a dome of light swelling out (stacked rings), a column
		 * flashing up, sparks flying in every direction and a shock ring over the ground.
		 */
		private static void blast(Brush b, float r, float t, int life) {
			float p = easeOut(t / 7f), k = 1 - smooth(t / life), early = 1 - smooth(t / 4f);
			b.flare(Vec3.ZERO, r * 1.1f * (1.3f - p * 0.6f), k, t * 0.06f);
			b.halo(Vec3.ZERO, r * 2.2f * p, WARM, 0.5f * k);
			b.halo(Vec3.ZERO, r * 1.1f * p, WHITE, 0.6f * k);
			for (int j = 0; j < 4; j++) {
				float hgt = (j + 0.5f) / 4f;
				float rr = r * 1.4f * p * Mth.sqrt(1 - hgt * hgt);
				b.ring(new Vec3(0, -0.3 + hgt * r * 1.2 * p, 0), rr, 0.12f * r, j == 0 ? WHITE : GOLD, k * (1 - hgt * 0.6f));
			}
			b.ring(new Vec3(0, -0.35, 0), r * 2.0f * easeOut(t / 9f), 0.3f * r * (1 - p * 0.5f), GOLD, k);
			b.shaft(new Vec3(0, -0.4, 0), r * 6 * early, r * 0.5f * early, WHITE, early);
			for (int i = 0; i < 20; i++) {
				Vec3 d = dir(i, 71);
				b.line(d.scale(r * 0.2 * p), d.scale(r * (0.5 + 1.5 * p)), 0.05f, i % 3 == 0 ? GOLD : WHITE, 0.9f * k, 0);
			}
		}

		/**
		 * A zone of light on the ground: a crisp lens outline drawn round, branching veins of light
		 * creeping out from the middle, small rune circles; all pulsing, then cooling off.
		 */
		private static void domain(Brush b, float r, float yawDeg, float t, int life) {
			float in = easeOut(t / 14f), k = (1 - smooth((t - (life - 12)) / 12f)) * Mth.clamp(t / 3f, 0, 1);
			if (k <= 0.01f) return;
			float yaw = yawDeg * Mth.DEG_TO_RAD;
			Vec3 fw = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), sd = new Vec3(-fw.z, 0, fw.x);
			// lens outline, traced round as it appears
			int seg = 64;
			Vec3 prev = null;
			for (int i = 0; i <= seg; i++) {
				float u = i / (float) seg;
				if (u > in) break;
				float a = u * Mth.TWO_PI;
				// a lens: wide along your facing, narrow across, pointed at both ends
				float along = Mth.cos(a) * r * 1.25f, across = Mth.sin(a) * r * 0.62f * (0.55f + 0.45f * Mth.abs(Mth.sin(a)));
				Vec3 p = fw.scale(along).add(sd.scale(across));
				if (prev != null) {
					b.groundLine(prev, p, 0.16f, GOLD, 0.25f * k, 0.25f * k);
					b.groundLine(prev, p, 0.035f, WHITE, k, k);
				}
				prev = p;
			}
			// veins: branching glowing cracks from the middle outward
			int roots = 12;
			for (int i = 0; i < roots; i++) {
				float a = i * Mth.TWO_PI / roots + (hash(i, 91) - 0.5f) * 0.4f;
				vein(b, Vec3.ZERO, a, r * (0.55f + 0.35f * hash(i, 92)), 6, i * 13, t, k * in, fw, sd, 0);
			}
			// rune circles
			for (int i = 0; i < 5; i++) {
				float a = hash(i, 95) * Mth.TWO_PI, d = r * (0.3f + 0.45f * hash(i, 96));
				Vec3 c = fw.scale(Mth.cos(a) * d * 1.2).add(sd.scale(Mth.sin(a) * d * 0.55));
				float pulse = 0.6f + 0.4f * Mth.sin(t * 0.2f + i * 1.7f);
				b.ring(c, 0.45f + 0.1f * hash(i, 97), 0.05f, WHITE, k * pulse * in);
				b.ring(c, 0.25f, 0.03f, GOLD, k * pulse * in);
			}
			b.halo(new Vec3(0, 0.05, 0), r * 0.5f, WARM, 0.12f * k);
		}

		/** One branch of a vein: wanders outward in short steps, now and then forking. */
		private static void vein(Brush b, Vec3 from, float angle, float len, int steps, int seed, float t, float k, Vec3 fw, Vec3 sd, int depth) {
			Vec3 p = from;
			float step = len / steps;
			for (int i = 0; i < steps; i++) {
				angle += (hash(seed + i, 93) - 0.5f) * 0.9f;
				Vec3 d = fw.scale(Mth.cos(angle) * 1.25).add(sd.scale(Mth.sin(angle) * 0.62));
				Vec3 q = p.add(d.scale(step));
				float flick = 0.7f + 0.3f * Mth.sin(t * 0.6f + seed + i * 0.8f);
				float fade = k * flick * (1 - i / (float) steps * 0.6f) * (depth == 0 ? 1 : 0.7f);
				b.groundLine(p, q, depth == 0 ? 0.13f : 0.09f, GOLD, fade * 0.3f, fade * 0.25f);
				b.groundLine(p, q, depth == 0 ? 0.035f : 0.025f, WHITE, fade, fade * 0.85f);
				if (depth < 1 && (i == 2 || i == 4) && hash(seed + i, 94) > 0.35f)
					vein(b, q, angle + (hash(seed + i, 98) > 0.5f ? 0.7f : -0.7f), len * 0.45f, 3, seed * 3 + i, t, k, fw, sd, depth + 1);
				p = q;
			}
		}

		/** Glowing cracks burnt into the ground, flickering and slowly cooling. */
		private static void scorch(Brush b, float r, float t, int life) {
			float k = (1 - smooth(t / life)) * (0.85f + 0.15f * Mth.sin(t * 0.9f)), in = easeOut(t / 4f);
			int cracks = 9;
			for (int i = 0; i < cracks; i++) {
				float a = i * Mth.TWO_PI / cracks + (hash(i, 81) - 0.5f) * 0.5f;
				float len = r * (0.7f + 0.7f * hash(i, 82)) * in;
				Vec3 prev = Vec3.ZERO;
				for (int sgm = 1; sgm <= 4; sgm++) {
					float u = sgm / 4f;
					float jit = (hash(i * 7 + sgm, 83) - 0.5f) * 0.5f;
					Vec3 pt = new Vec3(Mth.cos(a + jit * 0.6f) * len * u, 0, Mth.sin(a + jit * 0.6f) * len * u);
					float aa = k * (1 - (u - 0.25f));
					b.groundLine(prev, pt, 0.12f, WARM, aa * 0.5f, aa * 0.3f);
					b.groundLine(prev, pt, 0.04f, GOLD, aa, aa * 0.7f);
					prev = pt;
				}
			}
			b.ring(Vec3.ZERO, r * 0.35f, r * 0.35f, WARM, 0.35f * k);
		}

		/** Where you vanish and appear: a bright burst behind the mirror. */
		private static void mirror(Brush b, float t, int life) {
			float k = 1 - smooth((t - 4) / (life - 4f));
			b.flare(new Vec3(0, 1, 0), 1.2f * (0.6f + 0.4f * easeOut(t / 3f)), k, t * 0.08f);
			b.halo(new Vec3(0, 1, 0), 2.4f * easeOut(t / 6f), PALE, 0.35f * k);
		}

		/**
		 * The blade's direction at time t. side 0: the big sweep from your right round to your left.
		 * side +-1: a quick diagonal cut from high on one side down to low on the other.
		 */
		static Vec3 swordDir(Entity owner, float pt, float t, int side) {
			float s, yawOff, y;
			if (side == 0) { s = smooth((t - 2) / 8f); yawOff = Mth.lerp(s, 100f, -100f); y = -0.12f; }
			else { s = smooth(t / 4f); yawOff = Mth.lerp(s, 70f * side, -70f * side); y = Mth.lerp(s, 0.3f, -0.3f); }
			float yaw = (owner.getViewYRot(pt) + yawOff) * Mth.DEG_TO_RAD;
			return new Vec3(-Mth.sin(yaw), y, Mth.cos(yaw)).normalize();
		}

		/** In first person a slash is pushed forward and down so the blade cuts in front of you, not across the lens. */
		static Vec3 firstPersonShift(Entity owner, float pt) {
			Minecraft mc = Minecraft.getInstance();
			if (owner != mc.getCameraEntity() || !mc.options.getCameraType().isFirstPerson()) return Vec3.ZERO;
			Vec3 look = owner.getViewVector(pt);
			return new Vec3(look.x, 0, look.z).normalize().scale(1.1).add(0, -0.3, 0);
		}

		/** You as pure light: a blazing core and flare, and a comet tail along the way you fly. */
		private static void form(Brush b, Entity owner, Vec3 o, float pt, float t, float out) {
			Minecraft mc = Minecraft.getInstance();
			if (owner == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) return;
			float in = easeOut(t / 5f), k = in * out;
			Vec3 c = owner.getPosition(pt).subtract(o).add(0, 0.9, 0);
			Vec3 vel = new Vec3(owner.getX() - owner.xo, owner.getY() - owner.yo, owner.getZ() - owner.zo);
			double speed = vel.length();
			float pulse = 0.9f + 0.1f * Mth.sin(t * 0.7f);
			b.halo(c, 2.4f * pulse * k, WARM, 0.35f * k);
			b.halo(c, 1.2f * pulse * k, GOLD, 0.85f * k);
			b.flare(c, 0.8f * pulse * k, k, t * 0.12f);
			b.halo(c, 0.45f * k, WHITE, k);
			if (speed > 0.04) {
				Vec3 back = vel.scale(-1 / speed);
				Vec3 tail = c.add(back.scale(Math.min(9, 1.5 + speed * 8)));
				b.line(tail, c, 0.7f * k, WARM, 0, 0.35f * k);
				b.line(tail, c, 0.28f * k, GOLD, 0, 0.85f * k);
				b.line(tail, c, 0.08f * k, WHITE, 0, k);
			}
		}

		/** The trail the sword leaves: a fan of light over the angle it swept, brightest at the blade. */
		private static void swordArc(Brush b, Entity owner, float pt, float reach, float t, float out, int side) {
			float start = side == 0 ? 2 : 0;
			if (t < start) return;
			float now = t;
			int steps = 18;
			Vec3 c = new Vec3(0, side == 0 ? 1.15 : 1.35, 0).add(side == 0 ? Vec3.ZERO : firstPersonShift(owner, pt));
			for (int i = 0; i < steps; i++) {
				float t0 = start + (now - start) * i / steps, t1 = start + (now - start) * (i + 1) / steps;
				Vec3 d0 = swordDir(owner, pt, t0, side), d1 = swordDir(owner, pt, t1, side);
				float age = now - t1;
				float k = out * (1 - smooth(age / (side == 0 ? 7f : 4f))) * (0.3f + 0.7f * (i + 1f) / steps);
				if (k <= 0.01f) continue;
				// only a band near the blade's outer part: a crisp crescent, not a filled disc
				// the hand-swing cut stays close to the blade: a thin crescent, not a fan across the sky
				if (side != 0) reach = 2.3f;
				float inner = side == 0 ? 0.8f : 1.55f;
				Vec3 in0 = c.add(d0.scale(inner)), in1 = c.add(d1.scale(inner)), o0 = c.add(d0.scale(reach)), o1 = c.add(d1.scale(reach));
				b.quad(in0, in1, o1, o0, GOLD, 0, (side == 0 ? 0.6f : 0.5f) * k);
			}
			Vec3 tip = c.add(swordDir(owner, pt, now, side).scale(reach));
			b.flare(tip, side == 0 ? 0.5f : 0.35f, out, t * 0.2f);
		}

		/** The path you travelled as light: a streak bright at the arrival, fading back to the start. */
		private static void dash(Brush b, List<Vec3> pts, Vec3 o, float t, int life) {
			if (pts.size() < 2) return;
			Vec3 a = pts.get(0).subtract(o), c = pts.get(1).subtract(o);
			float k = 1 - smooth(t / life);
			float w = 0.35f * (1 - smooth(t / life) * 0.7f);
			b.line(a, c, w * 3, WARM, 0.05f * k, 0.3f * k);
			b.line(a, c, w, GOLD, 0.15f * k, 0.8f * k);
			b.line(a, c, w * 0.3f, WHITE, 0.3f * k, k);
			b.flare(c, 0.9f * k, k, t * 0.1f);
			b.flare(a, 0.6f * (1 - smooth(t / 6f)), 1, t * 0.1f);
		}

		/** Dawn: shafts of warm light rising slowly round you, a glowing circle at your feet. */
		private static void dawn(Brush b, float r, float t, float out) {
			float in = smooth(t / 10f), k = in * out;
			for (int i = 0; i < 9; i++) {
				float a = i * Mth.TWO_PI / 9 + t * 0.006f, rr = r * (0.25f + 0.3f * ((i * 0.37f) % 1f));
				float pulse = 0.55f + 0.45f * Mth.sin(t * 0.09f + i * 2.1f);
				b.shaft(new Vec3(Mth.cos(a) * rr, 0, Mth.sin(a) * rr), 3.2f + 1.2f * pulse, 0.45f, WARM, 0.4f * k * pulse);
			}
			b.shaft(Vec3.ZERO, 5, 0.9f, GOLD, 0.25f * k);
			for (int i = 0; i < 3; i++) b.wisp(Vec3.ZERO, 2.2f + i * 0.9f, 0.4f + t * 0.03f + i * 0.6f, t * 0.05f + i * 2.1f, 2.2f, 0.4f, i, 0.05f, WARM, k);
			b.ring(new Vec3(0, 0.05, 0), r * 0.55f * in, 0.25f, GOLD, 0.8f * k);
			b.ring(new Vec3(0, 0.05, 0), r * 0.28f * in, r * 0.28f * in, WARM, 0.2f * k);
		}

		/** The held sunbeam: a thick layered beam, strands of light spiralling round it, flares at both ends. */
		private static void channel(Brush b, Entity owner, Vec3 o, Vec3 cam, float pt, float t, float out) {
			Vec3 handW = hand(owner, pt);
			Vec3 look = owner.getViewVector(pt);
			Vec3 endW = handW.add(look.scale(24));
			var hit = owner.level().clip(new ClipContext(handW, endW, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
			if (hit.getType() != HitResult.Type.MISS) endW = hit.getLocation();
			Vec3 a = handW.subtract(o), c = endW.subtract(o);
			float in = easeOut(t / 4f), k = in * out;
			Vec3 end = a.lerp(c, in);
			float throb = 0.85f + 0.15f * Mth.sin(t * 0.9f);
			b.beam(a, end, 0.08f * throb * k, k);
			Vec3 d = end.subtract(a);
			double len = d.length();
			if (len < 0.1) return;
			d = d.scale(1 / len);
			Vec3 side = d.cross(new Vec3(0, 1, 0));
			side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
			Vec3 up = side.cross(d);
			for (int sp = 0; sp < 3; sp++) {
				Vec3 prev = null;
				int n = (int) (len * 4) + 4;
				for (int i = 0; i <= n; i++) {
					float u = i / (float) n;
					float ang = u * (float) len * 1.6f - t * 0.35f + sp * Mth.TWO_PI / 3;
					float rad = 0.32f * Mth.sin(Mth.PI * Math.min(1, u * 6));
					Vec3 p = a.add(d.scale(u * len)).add(side.scale(Mth.cos(ang) * rad)).add(up.scale(Mth.sin(ang) * rad));
					if (prev != null) b.line(prev, p, 0.03f, PALE, 0.6f * k, 0.6f * k);
					prev = p;
				}
			}
			b.flare(a, 0.45f * throb, k, t * 0.15f);
			b.flare(end, 1.1f * throb, k, -t * 0.1f);
		}

		/** A small sun: layered glow, a corona of turning rays, light drawn in while it forms, a blast at the end. */
		private static void sun(Brush b, float t, int life) {
			Vec3 c = new Vec3(0, 4.5, 0);
			float form = easeOut(t / 22f), burst = easeOut((t - (life - 8)) / 8f), k = 1 - smooth((t - (life - 4)) / 4f);
			float pulse = 1 + 0.08f * Mth.sin(t * 0.4f);
			b.halo(c, 4.5f * form * pulse + burst * 6, WARM, 0.35f * k);
			b.halo(c, 2.6f * form * pulse, GOLD, 0.6f * k);
			b.halo(c, 1.4f * form * pulse, GOLD, 0.9f * k);
			b.halo(c, 0.7f * form, WHITE, k);
			for (int i = 0; i < 18; i++) {
				float a = t * 0.015f + i * Mth.TWO_PI / 18;
				Vec3 dir = new Vec3(Mth.cos(a), 0.35f * Mth.sin(i * 2.3f + t * 0.03f), Mth.sin(a)).normalize();
				float len = (2.2f + 1.4f * Mth.sin(t * 0.17f + i * 1.3f)) * form + burst * 10;
				b.line(c.add(dir.scale(1.0)), c.add(dir.scale(1.0 + len)), 0.07f, i % 2 == 0 ? WHITE : GOLD, 0.65f * k, 0);
			}
			if (t < 24) for (int i = 0; i < 12; i++) {
				Vec3 dir = new Vec3(Mth.cos(i * 0.52f), 0.6 * Mth.sin(i * 1.9f), Mth.sin(i * 0.52f)).normalize();
				float f = easeIn(t / 24f);
				b.line(c.add(dir.scale(9 - 8 * f)), c.add(dir.scale(11 - 9 * f)), 0.06f, WHITE, 0.2f, 0.8f * (1 - f));
			}
			if (burst > 0) b.ring(c, burst * 14, 0.8f, GOLD, k);
			for (int i = 0; i < 5; i++) b.wisp(new Vec3(0, 0, 0), 6 + i * 1.6f, 1.2f + i * 1.1f, t * (0.03f + i * 0.006f) + i * 1.3f, 2.4f, 0.8f, i, 0.06f, i % 2 == 0 ? GOLD : WARM, form * k);
		}

		/** A band of light circling the waist with three bright flares running round it. */
		private static void halo(Brush b, float r, float t, float out) {
			float in = easeOut(t / 10f), k = in * out;
			Vec3 c = new Vec3(0, 1.0 + 0.06 * Mth.sin(t * 0.1f), 0);
			b.ring(c, r * in, 0.5f, WARM, 0.25f * k);
			for (int i = 0; i < 2; i++) b.wisp(Vec3.ZERO, r * 1.6f, 0.6f + i * 0.9f, t * 0.07f + i * Mth.PI, 2.0f, 0.3f, i, 0.04f, GOLD, k * 0.8f);
			b.ring(c, r * in, 0.12f, WHITE, 0.95f * k);
			for (int i = 0; i < 3; i++) {
				float a = t * 0.09f + i * Mth.TWO_PI / 3;
				b.flare(c.add(Mth.cos(a) * r * in, 0, Mth.sin(a) * r * in), 0.35f, k, t * 0.2f);
			}
		}
	}
}
