package com.maxi.client.fx;

import com.maxi.fx.GlowOptions;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * The Wind path's particles (plan 2026-12-03-wind-path, "Feel"). Smooth, no dither; four painted frames each from
 * tools/wind_particles_art.js (leaf: four shapes, picked at random; the rest play by age). Tint white keeps the paint.
 * <ul>
 *   <li>Wisp: a thin air thread that curls (its path bends round, it rolls) and fades. Translucent, full bright.</li>
 *   <li>Leaf: a leaf caught in the wind: carried along its velocity in a slow spiral, tumbling, hardly falling. World-lit.</li>
 *   <li>Puff: a soft ball of air that swells and fades as it slows. Translucent, full bright.</li>
 *   <li>Ring: a flat ring that expands to size blocks radius and fades; the velocity is its facing normal (it does not move).
 *       Additive, seen from both sides.</li>
 * </ul>
 * All but the ring go through the shared Maxi particle budget.
 */
public final class WindParticle {
	private WindParticle() {}

	private static void tint(TextureSheetParticle p, int c) {
		p.setColor(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f);
	}

	static final class WispParticle extends TextureSheetParticle {
		private final SpriteSet sprites;
		private final float base, curl, spin;

		WispParticle(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, GlowOptions o, SpriteSet sprites) {
			super(l, x, y, z, 0, 0, 0);
			xd = vx; yd = vy; zd = vz;
			this.sprites = sprites;
			lifetime = Math.max(4, o.life() + random.nextInt(Math.max(1, o.life() / 4)));
			gravity = o.gravity();
			friction = 0.93f;
			hasPhysics = false;
			base = o.size() * (0.13f + random.nextFloat() * 0.04f);
			quadSize = base;
			curl = (random.nextBoolean() ? 1 : -1) * (0.12f + random.nextFloat() * 0.1f);
			spin = curl * 0.6f;
			roll = random.nextFloat() * Mth.TWO_PI;
			tint(this, o.color());
			alpha = 0;
			setSpriteFromAge(sprites);
		}

		@Override
		public void tick() {
			super.tick();
			if (removed) return;
			setSpriteFromAge(sprites);
			// the thread curls: its path bends round the vertical, and it rolls as it goes
			double c = Math.cos(curl), s = Math.sin(curl);
			double nx = xd * c - zd * s, nz = xd * s + zd * c;
			xd = nx; zd = nz;
			oRoll = roll;
			roll += spin;
			float t = (float) age / lifetime;
			quadSize = base * (1f + 0.4f * t);
			alpha = 0.85f * Math.min(Mth.clamp(t / 0.15f, 0, 1), t > 0.55f ? 1 - (t - 0.55f) / 0.45f : 1);
		}

		@Override protected int getLightColor(float pt) { return 0xF000F0; }
		@Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
	}

	static final class LeafParticle extends TextureSheetParticle {
		private final float spin, phase, turn;

		LeafParticle(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, GlowOptions o, SpriteSet sprites) {
			super(l, x, y, z, 0, 0, 0);
			xd = vx; yd = vy; zd = vz;
			lifetime = Math.max(10, o.life() + random.nextInt(Math.max(1, o.life() / 3)));
			gravity = o.gravity() != 0 ? o.gravity() : 0.02f;
			friction = 0.95f;
			hasPhysics = true;
			quadSize = o.size() * (0.055f + random.nextFloat() * 0.025f);
			tint(this, o.color());
			spin = (random.nextFloat() - 0.5f) * 0.6f;
			phase = random.nextFloat() * Mth.TWO_PI;
			turn = (random.nextBoolean() ? 1 : -1) * (0.05f + random.nextFloat() * 0.05f);
			roll = random.nextFloat() * Mth.TWO_PI;
			pickSprite(sprites);
		}

		@Override
		public void tick() {
			super.tick();
			if (removed) return;
			oRoll = roll;
			if (!onGround) {
				// carried round in a slow spiral, tumbling and fluttering
				double c = Math.cos(turn), s = Math.sin(turn);
				double nx = xd * c - zd * s, nz = xd * s + zd * c;
				xd = nx; zd = nz;
				yd += Mth.sin(age * 0.3f + phase) * 0.004;
				roll += spin + Mth.cos(age * 0.35f + phase) * 0.15f;
			} else { xd *= 0.5; zd *= 0.5; }
			float t = (float) age / lifetime;
			alpha = t > 0.75f ? 1 - (t - 0.75f) / 0.25f : 1;
		}

		@Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
	}

	static final class PuffParticle extends TextureSheetParticle {
		private final SpriteSet sprites;
		private final float base;

		PuffParticle(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, GlowOptions o, SpriteSet sprites) {
			super(l, x, y, z, 0, 0, 0);
			xd = vx; yd = vy; zd = vz;
			this.sprites = sprites;
			lifetime = Math.max(4, o.life() + random.nextInt(Math.max(1, o.life() / 4)));
			gravity = o.gravity();
			friction = 0.86f;
			hasPhysics = false;
			base = o.size() * (0.14f + random.nextFloat() * 0.04f);
			quadSize = base;
			roll = random.nextFloat() * Mth.TWO_PI;
			oRoll = roll;
			tint(this, o.color());
			setSpriteFromAge(sprites);
		}

		@Override
		public void tick() {
			super.tick();
			if (removed) return;
			setSpriteFromAge(sprites);
			float t = (float) age / lifetime;
			float ease = 1 - (1 - t) * (1 - t);
			quadSize = base * (1f + 0.5f * ease); // the painted frames swell too
			alpha = 0.6f * (1 - t) * (1 - t);
		}

		@Override protected int getLightColor(float pt) { return 0xF000F0; }
		@Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
	}

	static final class RingParticle extends TextureSheetParticle {
		private final SpriteSet sprites;
		private final float reach;
		private final Quaternionf face;

		RingParticle(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, GlowOptions o, SpriteSet sprites) {
			super(l, x, y, z, 0, 0, 0);
			xd = yd = zd = 0;
			this.sprites = sprites;
			lifetime = Math.max(4, o.life());
			gravity = 0;
			hasPhysics = false;
			reach = Mth.clamp(o.size(), 0.1f, 3f); // a 32 px sprite: bigger rings turn into blocky plates (the wide rings are the RING model)
			Vec3 n = new Vec3(vx, vy, vz);
			n = n.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : n.normalize();
			face = new Quaternionf().rotationTo(0, 0, 1, (float) n.x, (float) n.y, (float) n.z);
			quadSize = reach * 0.5f;
			tint(this, o.color());
			setSpriteFromAge(sprites);
		}

		private float radius(float pt) {
			float t = Mth.clamp((age + pt) / lifetime, 0, 1);
			return reach * (0.5f + 0.5f * (1 - (1 - t) * (1 - t) * (1 - t))); // the painted frames widen the ring inside the quad too
		}

		@Override
		public void tick() {
			super.tick();
			if (removed) return;
			setSpriteFromAge(sprites);
			float t = (float) age / lifetime;
			alpha = t < 0.3f ? 0.9f : 0.9f * (1 - (t - 0.3f) / 0.7f);
		}

		@Override public float getQuadSize(float pt) { return radius(pt); }

		@Override
		public void render(VertexConsumer vc, Camera cam, float pt) {
			// flat in the plane its normal gives, drawn from both sides
			Quaternionf q = new Quaternionf(face);
			renderRotatedQuad(vc, cam, q, pt);
			q.rotateY(Mth.PI);
			renderRotatedQuad(vc, cam, q, pt);
		}

		@Override protected int getLightColor(float pt) { return 0xF000F0; }
		@Override public ParticleRenderType getRenderType() { return MaxiParticle.ADDITIVE; }
	}

	public static final class Wisp implements ParticleProvider<GlowOptions> {
		private final SpriteSet sprites;
		public Wisp(SpriteSet sprites) { this.sprites = sprites; }
		@Override
		public Particle createParticle(GlowOptions o, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
			return MaxiParticle.budget(l) ? new WispParticle(l, x, y, z, vx, vy, vz, o, sprites) : null;
		}
	}

	public static final class Leaf implements ParticleProvider<GlowOptions> {
		private final SpriteSet sprites;
		public Leaf(SpriteSet sprites) { this.sprites = sprites; }
		@Override
		public Particle createParticle(GlowOptions o, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
			return MaxiParticle.budget(l) ? new LeafParticle(l, x, y, z, vx, vy, vz, o, sprites) : null;
		}
	}

	public static final class Puff implements ParticleProvider<GlowOptions> {
		private final SpriteSet sprites;
		public Puff(SpriteSet sprites) { this.sprites = sprites; }
		@Override
		public Particle createParticle(GlowOptions o, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
			return MaxiParticle.budget(l) ? new PuffParticle(l, x, y, z, vx, vy, vz, o, sprites) : null;
		}
	}

	public static final class Ring implements ParticleProvider<GlowOptions> {
		private final SpriteSet sprites;
		public Ring(SpriteSet sprites) { this.sprites = sprites; }
		@Override
		public Particle createParticle(GlowOptions o, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
			return new RingParticle(l, x, y, z, vx, vy, vz, o, sprites);
		}
	}
}
