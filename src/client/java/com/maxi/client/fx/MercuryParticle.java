package com.maxi.client.fx;

import com.maxi.client.render.MirrorMaterials;
import com.maxi.fx.GlowOptions;
import com.maxi.registry.ModParticles;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The Mirror path's own particles, drawn with the chrome shader ({@code maxi:mirror/chrome}) so they look like the rest of the
 * metal and not like sprites:
 * <ul>
 *   <li>{@code mercury_drop}: a bead of chrome. It is a flat quad with a zero normal, which the shader turns into a lit sphere
 *       (sky, horizon, a hot glint). It falls, stretches a little with speed and, when it lands, splashes into a tiny crown.</li>
 *   <li>{@code mercury_splash}: a crown of tapering chrome spikes with a bead on each tip. It springs up out of a point,
 *       leans in, and the tips let go of their beads (they fly up and fall as drops) while the spikes sink back.</li>
 * </ul>
 * Both go through the shared Maxi particle budget. Size: drop 1.0 = 6 cm across; splash 1.0 = a crown about 25 cm wide. If Veil
 * cannot build the shader the render type's setup draws them silver-tinted (see {@link MirrorMaterials}).
 */
public final class MercuryParticle {
	private MercuryParticle() {}

	private static boolean used;

	/** Opaque chrome in the entity vertex format. Drawn with the opaque particle sheets (before any translucent one). */
	public static final ParticleRenderType CHROME = new ParticleRenderType() {
		@Override
		public BufferBuilder begin(Tesselator t, TextureManager tm) {
			MirrorMaterials.chromeSolid().setupRenderState();
			used = true;
			return t.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
		}

		@Override
		public String toString() { return "MAXI_CHROME"; }
	};

	/** Called at the end of the particle pass: gives the render state back (cull, colour, overlay) if a chrome particle drew. */
	public static void after() {
		if (!used) return;
		used = false;
		MirrorMaterials.chromeSolid().clearRenderState();
	}

	private static float[] tint(int c) {
		return new float[] {((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f};
	}

	private static void vertex(VertexConsumer vc, float x, float y, float z, float[] col, float alpha, float u, float v, int light, float nx, float ny, float nz) {
		vc.addVertex(x, y, z).setColor(col[0], col[1], col[2], alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
	}

	/** A camera-facing disc of chrome (the shader makes the sphere of it): centre in camera-relative space, half sizes along the camera's right and up. */
	private static void bead(VertexConsumer vc, Camera cam, float cx, float cy, float cz, float rw, float rh, float[] col, float alpha, int light) {
		Vector3f right = cam.rotation().transform(new Vector3f(1, 0, 0));
		Vector3f up = cam.rotation().transform(new Vector3f(0, 1, 0));
		float rx = right.x * rw, ry = right.y * rw, rz = right.z * rw, ux = up.x * rh, uy = up.y * rh, uz = up.z * rh;
		vertex(vc, cx - rx - ux, cy - ry - uy, cz - rz - uz, col, alpha, 0, 0, light, 0, 0, 0);
		vertex(vc, cx + rx - ux, cy + ry - uy, cz + rz - uz, col, alpha, 1, 0, light, 0, 0, 0);
		vertex(vc, cx + rx + ux, cy + ry + uy, cz + rz + uz, col, alpha, 1, 1, light, 0, 0, 0);
		vertex(vc, cx - rx + ux, cy - ry + uy, cz - rz + uz, col, alpha, 0, 1, light, 0, 0, 0);
	}

	// ---------------------------------------------------------------- the bead

	static final class Drop extends Particle {
		private final float radius;
		private final float[] col;
		private boolean landed;

		Drop(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, GlowOptions o) {
			super(l, x, y, z, 0, 0, 0);
			xd = vx; yd = vy; zd = vz;
			lifetime = Math.max(6, o.life() + random.nextInt(Math.max(1, o.life() / 4)));
			gravity = o.gravity() == 0 ? 1.0f : o.gravity();
			friction = 0.98f;
			hasPhysics = true;
			radius = o.size() * (0.03f + random.nextFloat() * 0.012f); // size 1 = 6 cm across (+- a fifth)
			col = tint(o.color());
		}

		@Override
		public void tick() {
			super.tick();
			if (removed) return;
			if (level.getFluidState(net.minecraft.core.BlockPos.containing(x, y, z)).is(FluidTags.WATER)) { remove(); return; }
			if (onGround && !landed) {
				landed = true;
				// it lands: a tiny crown where it fell, then the bead is gone into it
				Minecraft.getInstance().particleEngine.add(new Splash(level, x, y + 0.01, z, 0.05 + radius * 3.0, 1.1f, 0.6f, col, 7 + random.nextInt(3)));
				remove();
			}
		}

		@Override
		public void render(VertexConsumer vc, Camera cam, float pt) {
			Vec3 c = cam.getPosition();
			float px = (float) (Mth.lerp(pt, xo, x) - c.x), py = (float) (Mth.lerp(pt, yo, y) - c.y), pz = (float) (Mth.lerp(pt, zo, z) - c.z);
			// a falling bead stretches into a drop
			float stretch = Mth.clamp((float) Math.abs(yd) * 2.2f, 0f, 0.7f);
			float t = (float) age / lifetime;
			float shrink = t > 0.85f ? 1f - (t - 0.85f) / 0.15f : 1f;
			bead(vc, cam, px, py + radius * stretch * 0.5f, pz, radius * shrink, radius * (1f + stretch) * shrink, col, 1f, getLightColor(pt));
		}

		@Override
		public ParticleRenderType getRenderType() { return CHROME; }
	}

	// ---------------------------------------------------------------- the crown

	static final class Splash extends Particle {
		private static final int SPIKES = 9;
		private final float reach, power;
		private final float[] col;
		private final float[] spikeH = new float[SPIKES], spikeLean = new float[SPIKES], spikeA = new float[SPIKES];
		private final boolean[] let = new boolean[SPIKES];

		/**
		 * @param reach  radius of the crown in blocks
		 * @param height height of the tallest spike as a factor of the radius
		 * @param power  1 = a normal splash; below 1 a quiet one
		 */
		Splash(ClientLevel l, double x, double y, double z, double reach, float height, float power, float[] col, int life) {
			super(l, x, y, z, 0, 0, 0);
			xd = yd = zd = 0; // the base constructor jitters the velocity
			this.reach = (float) reach;
			this.power = power;
			this.col = col;
			lifetime = Math.max(6, life);
			hasPhysics = false;
			gravity = 0;
			float a0 = random.nextFloat() * Mth.TWO_PI;
			for (int i = 0; i < SPIKES; i++) {
				spikeA[i] = a0 + i * Mth.TWO_PI / SPIKES + (random.nextFloat() - 0.5f) * 0.25f;
				spikeH[i] = height * (0.55f + random.nextFloat() * 0.45f) * (i % 3 == 0 ? 1.0f : 0.75f);
				spikeLean[i] = 0.15f + random.nextFloat() * 0.25f;
			}
		}

		static Splash of(ClientLevel l, double x, double y, double z, GlowOptions o) {
			float r = Math.max(0.02f, o.size() * 0.125f); // size 1 = 25 cm across
			return new Splash(l, x, y, z, r, 1.2f, 1f, tint(o.color()), Math.max(6, o.life()));
		}

		@Override
		public void tick() {
			super.tick();
			if (removed) return;
			float t = (float) age / lifetime;
			// the tips let go of their beads at the top of the crown: they fly up and fall as drops
			// only a real splash lets go: the tiny crown of a landed drop does not, or drops and crowns would feed each other forever
			if (power >= 0.9f && t > 0.38f && t < 0.62f) {
				for (int i = 0; i < SPIKES; i++) {
					if (!let[i] && random.nextFloat() < 0.35f) {
						let[i] = true;
						float rr = reach * ease(Math.min(1f, t / 0.38f)) * (1f - spikeLean[i]);
						Vec3 p = new Vec3(x + Mth.cos(spikeA[i]) * rr, y + reach * spikeH[i] * 0.95, z + Mth.sin(spikeA[i]) * rr);
						if (MaxiParticle.budget(level)) {
							Minecraft.getInstance().particleEngine.add(new Drop(level, p.x, p.y, p.z,
									Mth.cos(spikeA[i]) * 0.04 * power, 0.06 + random.nextDouble() * 0.05, Mth.sin(spikeA[i]) * 0.04 * power,
									new GlowOptions(ModParticles.MERCURY_DROP, ((int) (col[0] * 255) << 16) | ((int) (col[1] * 255) << 8) | (int) (col[2] * 255), 0.5f + random.nextFloat() * 0.3f, 20, 1f)));
						}
					}
				}
			}
		}

		private static float ease(float t) { t = Mth.clamp(t, 0f, 1f); return 1f - (1f - t) * (1f - t); }

		@Override
		public void render(VertexConsumer vc, Camera cam, float pt) {
			Vec3 c = cam.getPosition();
			float cx = (float) (Mth.lerp(pt, xo, x) - c.x), cy = (float) (Mth.lerp(pt, yo, y) - c.y), cz = (float) (Mth.lerp(pt, zo, z) - c.z);
			float t = ((float) age + pt) / lifetime;
			// springs up fast (first 38 %), hangs, then sinks back into the ground
			float up = t < 0.38f ? ease(t / 0.38f) : t < 0.62f ? 1f : 1f - ease((t - 0.62f) / 0.38f);
			float spread = t < 0.38f ? ease(t / 0.38f) : 1f - 0.25f * ease((t - 0.38f) / 0.62f);
			float life = t > 0.8f ? 1f - (t - 0.8f) / 0.2f : 1f; // vertex alpha is the life: the shader eats the metal away
			int light = getLightColor(pt);
			for (int i = 0; i < SPIKES; i++) {
				float a = spikeA[i];
				float ca = Mth.cos(a), sa = Mth.sin(a);
				float rr = reach * spread;
				float h = reach * spikeH[i] * up;
				float lean = spikeLean[i];
				// base: a little wedge on the ring; mid: narrower, a bit inside; tip: a point further in
				float w0 = reach * 0.34f * (0.6f + 0.4f * power), w1 = w0 * 0.55f;
				float tx = -sa, tz = ca; // tangent
				float rm = rr * (1f - lean * 0.5f), rt = rr * (1f - lean);
				float bx = cx + ca * rr, bz = cz + sa * rr;
				float mx = cx + ca * rm, mz = cz + sa * rm;
				float px = cx + ca * rt, pz = cz + sa * rt;
				float my = cy + h * 0.55f, ty = cy + h;
				// normals: out and a little up in the middle, curving to each side so the spike reads round
				float ns = 0.45f, nu = 0.35f;
				float[] nl = {ca - tx * ns, nu, sa - tz * ns}, nr = {ca + tx * ns, nu, sa + tz * ns}, nm = {ca, nu + 0.2f, sa};
				// lower trapezoid: ring -> mid
				vertex(vc, bx - tx * w0, cy, bz - tz * w0, col, life, 0, 0, light, nl[0], nl[1], nl[2]);
				vertex(vc, bx + tx * w0, cy, bz + tz * w0, col, life, 1, 0, light, nr[0], nr[1], nr[2]);
				vertex(vc, mx + tx * w1, my, mz + tz * w1, col, life, 1, 0.5f, light, nr[0], nr[1], nr[2]);
				vertex(vc, mx - tx * w1, my, mz - tz * w1, col, life, 0, 0.5f, light, nl[0], nl[1], nl[2]);
				// upper: mid -> the point (a degenerate quad: a triangle)
				vertex(vc, mx - tx * w1, my, mz - tz * w1, col, life, 0, 0.5f, light, nl[0], nl[1], nl[2]);
				vertex(vc, mx + tx * w1, my, mz + tz * w1, col, life, 1, 0.5f, light, nr[0], nr[1], nr[2]);
				vertex(vc, px, ty, pz, col, life, 0.5f, 1, light, nm[0], nm[1], nm[2]);
				vertex(vc, px, ty, pz, col, life, 0.5f, 1, light, nm[0], nm[1], nm[2]);
				// the bead on the tip, until it lets go
				if (!let[i] && up > 0.25f) bead(vc, cam, px, ty + w1 * 0.4f, pz, w1 * 0.9f, w1 * 0.9f * (1f + 0.4f * (1f - up)), col, life, light);
			}
		}

		@Override
		public ParticleRenderType getRenderType() { return CHROME; }
	}

	// ---------------------------------------------------------------- providers

	public static final class DropProvider implements ParticleProvider<GlowOptions> {
		@Override
		public Particle createParticle(GlowOptions o, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
			return MaxiParticle.budget(l) ? new Drop(l, x, y, z, vx, vy, vz, o) : null;
		}
	}

	public static final class SplashProvider implements ParticleProvider<GlowOptions> {
		@Override
		public Particle createParticle(GlowOptions o, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
			return MaxiParticle.budget(l) ? Splash.of(l, x, y, z, o) : null;
		}
	}
}
