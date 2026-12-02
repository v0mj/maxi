package com.maxi.client.fx;

import com.maxi.paths.sound.SoundFx;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Client side of the sound effects: SoundFx events from the server become Quasar particles
 * (assets/maxi/quasar/emitters/sound_*.json), a few vanilla particles for rings facing a direction, and short Veil
 * light flashes in cyan or pale blue-white. Palette: indigo, electric cyan, pale blue-white, violet accents.
 */
public final class SoundFxClient {
	private SoundFxClient() {}

	static final float CR = 0.36f, CG = 0.91f, CB = 1f, WR = 0.91f, WG = 0.96f, WB = 1f;
	private static final ParticleOptions INDIGO = new DustParticleOptions(new Vector3f(0.23f, 0.17f, 0.61f), 0.9f);
	private static final ParticleOptions CYAN = new DustParticleOptions(new Vector3f(0.36f, 0.91f, 1f), 0.7f);
	/** Small soft pale motes (instead of end rods: no bright crosses). */
	private static final ParticleOptions PALE = com.maxi.fx.Fx.opt(com.maxi.registry.ModParticles.GLOW, 0xE8F6FF, 0.11f, 12, 0f);
	private static final ParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.6f, 0.42f, 1f), 0.8f);

	public static void init() {
		SoundFx.BURST.setHandler((w, pos, d) -> burst(w, d.type(), pos, d.size(), new Vec3(d.dx(), d.dy(), d.dz())));
	}

	static void burst(Level w, int type, Vec3 at, float size, Vec3 dir) {
		RandomSource r = w.random;
		boolean hasDir = dir.lengthSqr() > 1.0E-4;
		Vec3 d = hasDir ? dir.normalize() : new Vec3(0, 1, 0);
		switch (type) {
			case SoundFx.CHARGE -> {
				HolyFxClient.emit("sound_motes", at);
				for (int i = 0; i < 6; i++) {
					Vec3 off = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().scale(0.9 + r.nextDouble() * 0.5);
					w.addParticle(i % 3 == 0 ? CYAN : PALE, at.x + off.x, at.y + off.y, at.z + off.z, -off.x * 0.09, -off.y * 0.09, -off.z * 0.09);
				}
				HolyFxClient.flash(at, 2f, 0.7f, 5, CR, CG, CB);
			}
			case SoundFx.RELEASE -> {
				HolyFxClient.emit("sound_flash", at);
				ring(w, at, d, 0.6 + size * 0.3, 18, 0.35, PALE);
				ring(w, at.add(d.scale(0.4)), d, 0.4 + size * 0.2, 12, 0.25, CYAN);
				HolyFxClient.flash(at, 3.5f, 1.4f, 7, WR, WG, WB);
			}
			case SoundFx.IMPACT -> {
				HolyFxClient.emit("sound_flash", at);
				HolyFxClient.emit("sound_sparks", at.add(d.scale(0.4)));
				ring(w, at, d, 1, 28, 0.3 + size * 0.1, PALE);
				ring(w, at, d, 1, 20, 0.18 + size * 0.07, INDIGO);
				HolyFxClient.flash(at, 4f + size * 0.5f, 1.8f, 8, CR, CG, CB);
			}
			case SoundFx.PUNCH -> {
				HolyFxClient.emit("sound_ring", at);
				ring(w, at, d, 0.5, 14, 0.22, PALE);
				ring(w, at, d, 0.3, 10, 0.12, CYAN);
				w.addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, d.x * 0.05, d.y * 0.05, d.z * 0.05);
				HolyFxClient.flash(at, 3f, 1.2f, 6, WR, WG, WB);
			}
			case SoundFx.CAGE_FORM -> {
				HolyFxClient.emit("sound_ring", at.add(0, 0.1, 0));
				groundRing(w, at, size, 20, PALE, 0.02);
				groundRing(w, at, size, 14, INDIGO, 0.05);
				HolyFxClient.flash(at.add(0, 0.5, 0), 3f + size * 0.5f, 0.9f, 8, CR, CG, CB);
			}
			case SoundFx.CAGE_COLLAPSE -> {
				HolyFxClient.emit("sound_shell", at.add(0, size * 0.5, 0));
				HolyFxClient.emit("sound_ring_big", at.add(0, 0.1, 0));
				HolyFxClient.emit("sound_sparks", at.add(0, 1, 0));
				groundRing(w, at, size, 28, PALE, 0.08);
				HolyFxClient.flash(at.add(0, 1, 0), 5f + size, 2f, 10, WR, WG, WB);
			}
			case SoundFx.BREAK -> {
				HolyFxClient.emit("sound_shell", at);
				HolyFxClient.emit("sound_flash", at);
				HolyFxClient.emit("sound_ring", at);
				HolyFxClient.flash(at, 5f + size, 2.2f, 8, WR, WG, WB);
			}
			case SoundFx.QUAKE -> {
				int n = (int) Math.min(14, 6 + size * 2);
				for (int i = 0; i < n; i++) {
					double a = i * Math.PI * 2 / n + r.nextDouble() * 0.3;
					HolyFxClient.emit("sound_dust", at.add(Math.cos(a) * size, 0.1, Math.sin(a) * size));
				}
				groundRing(w, at, size, (int) (16 + size * 6), PALE, 0.03);
				groundRing(w, at, size, (int) (10 + size * 4), INDIGO, 0.06);
			}
			case SoundFx.OVERLORD -> {
				for (int i = 0; i < 4; i++) HolyFxClient.emit("sound_ring", at.add(0, 0.2 + i * 0.9, 0));
				HolyFxClient.emit("sound_ring_big", at.add(0, 0.2, 0));
				HolyFxClient.emit("sound_shell", at.add(0, 1, 0));
				HolyFxClient.emit("sound_sparks", at.add(0, 1.2, 0));
				HolyFxClient.emit("sound_sparks", at.add(0, 2.2, 0));
				for (int i = 0; i < 12; i++) {
					double a = r.nextDouble() * Math.PI * 2;
					w.addParticle(VIOLET, at.x, at.y + 0.2 + r.nextDouble() * 3, at.z, Math.cos(a) * 0.25, 0.02, Math.sin(a) * 0.25);
				}
				HolyFxClient.flash(at.add(0, 1.5, 0), 12f, 3.2f, 16, CR, CG, CB);
			}
			case SoundFx.PARRY -> {
				HolyFxClient.emit("sound_flash", at);
				HolyFxClient.emit("sound_sparks", at);
				HolyFxClient.emit("sound_ring", at);
				HolyFxClient.flash(at, 5f, 2.6f, 6, WR, WG, WB);
			}
			case SoundFx.TRAIL -> {
				for (int i = 0; i < 2; i++)
					w.addParticle(i == 0 ? PALE : CYAN, at.x + r.nextGaussian() * 0.15, at.y + r.nextGaussian() * 0.15, at.z + r.nextGaussian() * 0.15, 0, 0, 0);
			}
			default -> {}
		}
	}

	/** A flat ring of particles in the plane perpendicular to dir, drifting outward. */
	private static void ring(Level w, Vec3 at, Vec3 dir, double radius, int n, double speed, ParticleOptions p) {
		Vec3 u = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0).cross(dir).normalize();
		Vec3 v = dir.cross(u).normalize();
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			Vec3 o = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
			w.addParticle(p, at.x + o.x * radius * 0.3, at.y + o.y * radius * 0.3, at.z + o.z * radius * 0.3, o.x * speed, o.y * speed, o.z * speed);
		}
	}

	/** Particles spread around the ground circle of the given radius, nearly still. */
	private static void groundRing(Level w, Vec3 at, double radius, int n, ParticleOptions p, double up) {
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n + w.random.nextDouble() * 0.2;
			w.addParticle(p, at.x + Math.cos(a) * radius, at.y + 0.1, at.z + Math.sin(a) * radius, Math.cos(a) * 0.02, up, Math.sin(a) * 0.02);
		}
	}
}
