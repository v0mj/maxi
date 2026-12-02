package com.maxi.client.fx;

import com.maxi.fx.GlowOptions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.util.Mth;

/**
 * The Bone path's own particles (docs/bone-style.md), sprites from tools/bone_particles_art.js.
 * <ul>
 *   <li>Shard: a painted ivory splinter. Tumbles as it flies, falls with gravity, bounces once and lies still before it
 *       fades: debris you can read, not a cloud of block crumbs.</li>
 *   <li>Mote: a small spectral star that drifts upward with a slow sway and shrinks through its four frames.</li>
 * </ul>
 * Both go through the shared Maxi particle budget.
 */
public final class BoneParticle {
	private BoneParticle() {}

	static final class ShardParticle extends TextureSheetParticle {
		private final float spin;
		private boolean settled;

		ShardParticle(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, GlowOptions o, SpriteSet sprites) {
			super(l, x, y, z, 0, 0, 0);
			xd = vx; yd = vy; zd = vz;
			lifetime = Math.max(6, o.life() + random.nextInt(Math.max(1, o.life() / 3)));
			gravity = o.gravity() == 0 ? 1.1f : o.gravity();
			friction = 0.97f;
			hasPhysics = true;
			quadSize = o.size() * (0.05f + random.nextFloat() * 0.03f); // 1.4 -> 0.14..0.22 blocks across
			int c = o.color();
			rCol = ((c >> 16) & 255) / 255f; gCol = ((c >> 8) & 255) / 255f; bCol = (c & 255) / 255f;
			spin = (random.nextFloat() - 0.5f) * 0.9f;
			roll = random.nextFloat() * Mth.TWO_PI;
			pickSprite(sprites);
		}

		@Override
		public void tick() {
			super.tick();
			oRoll = roll;
			if (onGround) {
				if (!settled) { settled = true; yd = 0.08 + random.nextFloat() * 0.04; xd *= 0.4; zd *= 0.4; }
				else { xd *= 0.5; zd *= 0.5; }
			} else roll += spin;
			float t = (float) age / lifetime;
			alpha = t > 0.8f ? 1 - (t - 0.8f) / 0.2f : 1;
		}

		@Override
		public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
	}

	static final class MoteParticle extends TextureSheetParticle {
		private final SpriteSet sprites;
		private final float base, phase;

		MoteParticle(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, GlowOptions o, SpriteSet sprites) {
			super(l, x, y, z, 0, 0, 0);
			xd = vx; yd = vy; zd = vz;
			this.sprites = sprites;
			lifetime = Math.max(4, o.life() + random.nextInt(Math.max(1, o.life() / 4)));
			gravity = o.gravity();
			friction = 0.92f;
			hasPhysics = false;
			base = o.size() * (0.08f + random.nextFloat() * 0.04f);
			quadSize = base;
			phase = random.nextFloat() * Mth.TWO_PI;
			int c = o.color();
			rCol = ((c >> 16) & 255) / 255f; gCol = ((c >> 8) & 255) / 255f; bCol = (c & 255) / 255f;
			setSpriteFromAge(sprites);
		}

		@Override
		public void tick() {
			super.tick();
			if (removed) return;
			setSpriteFromAge(sprites);
			xd += Mth.sin(age * 0.3f + phase) * 0.002;
			zd += Mth.cos(age * 0.3f + phase) * 0.002;
			float t = (float) age / lifetime;
			alpha = t > 0.6f ? 1 - (t - 0.6f) / 0.4f : 1;
		}

		@Override
		protected int getLightColor(float pt) { return 0xF000F0; }

		@Override
		public ParticleRenderType getRenderType() { return MaxiParticle.ADDITIVE; }
	}

	/** Decay spore: drifts slowly, sways, barely sinks or rises, world-lit; shrinks through its frames. */
	static final class SporeParticle extends TextureSheetParticle {
		private final SpriteSet sprites;
		private final float phase;

		SporeParticle(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, GlowOptions o, SpriteSet sprites) {
			super(l, x, y, z, 0, 0, 0);
			xd = vx; yd = vy; zd = vz;
			this.sprites = sprites;
			lifetime = Math.max(10, o.life() + random.nextInt(Math.max(1, o.life() / 2)));
			gravity = o.gravity();
			friction = 0.95f;
			hasPhysics = false;
			quadSize = o.size() * (0.05f + random.nextFloat() * 0.03f);
			phase = random.nextFloat() * Mth.TWO_PI;
			int c = o.color();
			rCol = ((c >> 16) & 255) / 255f; gCol = ((c >> 8) & 255) / 255f; bCol = (c & 255) / 255f;
			setSpriteFromAge(sprites);
		}

		@Override
		public void tick() {
			super.tick();
			if (removed) return;
			setSpriteFromAge(sprites);
			xd += Mth.sin(age * 0.12f + phase) * 0.0012;
			zd += Mth.cos(age * 0.1f + phase) * 0.0012;
			float t = (float) age / lifetime;
			alpha = t < 0.15f ? t / 0.15f : t > 0.7f ? 1 - (t - 0.7f) / 0.3f : 1;
		}

		@Override
		public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
	}

	public static final class Spore implements ParticleProvider<GlowOptions> {
		private final SpriteSet sprites;
		public Spore(SpriteSet sprites) { this.sprites = sprites; }
		@Override
		public Particle createParticle(GlowOptions o, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
			return MaxiParticle.budget(l) ? new SporeParticle(l, x, y, z, vx, vy, vz, o, sprites) : null;
		}
	}

	public static final class Shard implements ParticleProvider<GlowOptions> {
		private final SpriteSet sprites;
		public Shard(SpriteSet sprites) { this.sprites = sprites; }
		@Override
		public Particle createParticle(GlowOptions o, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
			return MaxiParticle.budget(l) ? new ShardParticle(l, x, y, z, vx, vy, vz, o, sprites) : null;
		}
	}

	public static final class Mote implements ParticleProvider<GlowOptions> {
		private final SpriteSet sprites;
		public Mote(SpriteSet sprites) { this.sprites = sprites; }
		@Override
		public Particle createParticle(GlowOptions o, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
			return MaxiParticle.budget(l) ? new MoteParticle(l, x, y, z, vx, vy, vz, o, sprites) : null;
		}
	}
}
