package com.maxi.client.fx;

import com.maxi.fx.GlowOptions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.util.Mth;

/**
 * The Life path's falling particles (docs/life-style.md). Pollen and splinters reuse BoneParticle's mote and shard.
 * <ul>
 *   <li>Leaf: tumbles (rocks to and fro while it turns) and falls slowly with a sway, settles and fades.</li>
 *   <li>Petal: lighter; a steady breeze carries it off sideways as it sinks.</li>
 * </ul>
 * Both are world-lit and go through the shared Maxi particle budget.
 */
public final class LifeParticle {
	private LifeParticle() {}

	static final class Drift extends TextureSheetParticle {
		private final float spin, phase, rock;
		private final double windX, windZ;

		Drift(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, GlowOptions o, SpriteSet sprites, boolean petal) {
			super(l, x, y, z, 0, 0, 0);
			xd = vx; yd = vy; zd = vz;
			lifetime = Math.max(10, o.life() + random.nextInt(Math.max(1, o.life() / 3)));
			gravity = o.gravity() != 0 ? o.gravity() : petal ? 0.08f : 0.15f;
			friction = petal ? 0.9f : 0.85f;
			hasPhysics = true;
			quadSize = o.size() * (0.06f + random.nextFloat() * 0.03f);
			int c = o.color();
			rCol = ((c >> 16) & 255) / 255f; gCol = ((c >> 8) & 255) / 255f; bCol = (c & 255) / 255f;
			spin = (random.nextFloat() - 0.5f) * (petal ? 0.12f : 0.2f);
			rock = petal ? 0.4f : 0.8f;
			phase = random.nextFloat() * Mth.TWO_PI;
			double a = random.nextDouble() * Math.PI * 2, w = petal ? 0.012 : 0;
			windX = Math.cos(a) * w; windZ = Math.sin(a) * w;
			roll = random.nextFloat() * Mth.TWO_PI;
			pickSprite(sprites);
		}

		@Override
		public void tick() {
			super.tick();
			if (removed) return;
			oRoll = roll;
			if (!onGround) {
				// a leaf swings like a pendulum while it turns; the sway pushes it side to side
				roll += spin + Mth.cos(age * 0.25f + phase) * rock * 0.25f;
				xd += Mth.sin(age * 0.15f + phase) * 0.004 + windX;
				zd += Mth.cos(age * 0.15f + phase) * 0.004 + windZ;
			} else { xd *= 0.5; zd *= 0.5; }
			float t = (float) age / lifetime;
			alpha = t > 0.75f ? 1 - (t - 0.75f) / 0.25f : 1;
		}

		@Override
		public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
	}

	public static final class Leaf implements ParticleProvider<GlowOptions> {
		private final SpriteSet sprites;
		public Leaf(SpriteSet sprites) { this.sprites = sprites; }
		@Override
		public Particle createParticle(GlowOptions o, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
			return MaxiParticle.budget(l) ? new Drift(l, x, y, z, vx, vy, vz, o, sprites, false) : null;
		}
	}

	public static final class Petal implements ParticleProvider<GlowOptions> {
		private final SpriteSet sprites;
		public Petal(SpriteSet sprites) { this.sprites = sprites; }
		@Override
		public Particle createParticle(GlowOptions o, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
			return MaxiParticle.budget(l) ? new Drift(l, x, y, z, vx, vy, vz, o, sprites, true) : null;
		}
	}
}
