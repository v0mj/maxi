package com.maxi.client.fx;

import com.maxi.fx.GlowOptions;
import com.maxi.paths.light.LightFx;
import com.maxi.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Client side of the Light particle systems, plus the small effects the casting poses fire from the hands. */
public final class LightFxClient {
	private LightFxClient() {}

	static final int GOLD = 0xFFE14A, WHITE = 0xFFF6D8, AMBER = 0xFFB52E;

	public static void init() {
		LightFx.BURST.setHandler((w, pos, d) -> burst(w, pos, d.radius()));
		LightFx.HIT.setHandler((w, pos, d) -> hit(w, pos, new Vec3(d.dx(), d.dy(), d.dz())));
		LightFx.RISE.setHandler((w, pos, d) -> rise(w, pos, d.radius()));
	}

	static void glow(Level w, int color, float size, int life, float gravity, Vec3 p, Vec3 v) {
		w.addParticle(new GlowOptions(ModParticles.GLOW, color, size, life, gravity), p.x, p.y, p.z, v.x, v.y, v.z);
	}

	static Vec3 sphere(RandomSource r) {
		double u = r.nextDouble() * 2 - 1, a = r.nextDouble() * Math.PI * 2, s = Math.sqrt(1 - u * u);
		return new Vec3(Math.cos(a) * s, u, Math.sin(a) * s);
	}

	public static void burst(Level w, Vec3 at, float radius) {
		RandomSource r = w.random;
		glow(w, WHITE, 0.9f + radius * 0.45f, 5, 0, at, Vec3.ZERO);
		glow(w, GOLD, 0.6f + radius * 0.6f, 9, 0, at, Vec3.ZERO);
		int n = (int) (14 + radius * 12);
		for (int i = 0; i < n; i++) {
			Vec3 d = sphere(r);
			double sp = (0.12 + r.nextDouble() * 0.18) * (0.7 + radius * 0.35);
			glow(w, i % 3 == 0 ? WHITE : GOLD, 0.09f + r.nextFloat() * 0.1f, 10 + r.nextInt(10), 0.4f, at, d.scale(sp));
		}
		// a flat shock ring rolling out along the ground plane
		int ring = (int) (14 + radius * 6);
		for (int i = 0; i < ring; i++) {
			double a = i * Math.PI * 2 / ring;
			Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
			glow(w, AMBER, 0.16f, 10, 0, at.add(d.scale(0.2)), d.scale(0.1 + radius * 0.08));
		}
		for (int i = 0; i < 3 + radius * 2; i++) {
			Vec3 d = sphere(r).scale(0.08);
			w.addParticle(ParticleTypes.END_ROD, at.x, at.y, at.z, d.x, d.y, d.z);
		}
	}

	public static void hit(Level w, Vec3 at, Vec3 away) {
		RandomSource r = w.random;
		glow(w, WHITE, 0.55f, 4, 0, at, Vec3.ZERO);
		for (int i = 0; i < 10; i++) {
			Vec3 d = away.add(sphere(r).scale(0.6)).normalize();
			glow(w, i % 2 == 0 ? GOLD : WHITE, 0.08f + r.nextFloat() * 0.06f, 7 + r.nextInt(6), 0.5f, at, d.scale(0.25 + r.nextDouble() * 0.2));
		}
	}

	public static void rise(Level w, Vec3 at, float radius) {
		RandomSource r = w.random;
		int n = (int) (20 + radius * 4);
		for (int i = 0; i < n; i++) {
			double a = r.nextDouble() * Math.PI * 2, rr = radius * (0.3 + r.nextDouble() * 0.5);
			Vec3 p = at.add(Math.cos(a) * rr, r.nextDouble() * 0.4, Math.sin(a) * rr);
			glow(w, i % 3 == 0 ? WHITE : GOLD, 0.1f + r.nextFloat() * 0.08f, 26 + r.nextInt(16), -0.1f, p, new Vec3(0, 0.03 + r.nextDouble() * 0.05, 0));
		}
		for (int i = 0; i < 8; i++)
			glow(w, WHITE, 0.3f, 18, -0.15f, at.add(0, i * 0.3, 0), new Vec3(0, 0.05, 0));
	}

	/** Pose keyframe effects, spawned at a hand / foot. */
	public static void keyframe(Level w, String effect, Vec3 at, Vec3 look) {
		RandomSource r = w.random;
		switch (effect) {
			case "flare" -> {
				glow(w, WHITE, 0.45f, 5, 0, at, Vec3.ZERO);
				glow(w, GOLD, 0.3f, 8, 0, at, Vec3.ZERO);
				for (int i = 0; i < 6; i++) glow(w, GOLD, 0.07f, 8 + r.nextInt(5), 0, at, sphere(r).scale(0.07));
			}
			case "sparks" -> {
				for (int i = 0; i < 10; i++) {
					Vec3 d = look.add(sphere(r).scale(0.5)).normalize();
					glow(w, i % 2 == 0 ? GOLD : WHITE, 0.07f + r.nextFloat() * 0.05f, 6 + r.nextInt(5), 0.5f, at, d.scale(0.2 + r.nextDouble() * 0.2));
				}
			}
			case "motes" -> {
				for (int i = 0; i < 8; i++) {
					Vec3 d = sphere(r).scale(0.03);
					glow(w, i % 2 == 0 ? GOLD : WHITE, 0.08f + r.nextFloat() * 0.05f, 22 + r.nextInt(10), -0.1f, at, new Vec3(d.x, 0.02 + Mth.abs((float) d.y), d.z));
				}
			}
			default -> {}
		}
	}
}
