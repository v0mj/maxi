package com.maxi.paths.fluid;

import com.maxi.fx.GlowOptions;
import com.maxi.registry.ModParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side water visuals made of effects instead of textured blobs: swirling droplets,
 * spray, glints and mist. Called from the fluid entities' client ticks.
 */
public final class WaterFx {
	private WaterFx() {}

	static final int DEEP = 0x2E6FD8, MID = 0x4FA8FF, LIGHT = 0xA8DCFF, FOAM = 0xEAF7FF;

	static ParticleOptions drop(RandomSource r) {
		return new GlowOptions(ModParticles.BLOOD, r.nextBoolean() ? MID : DEEP, 0.14f + r.nextFloat() * 0.1f, 14 + r.nextInt(10), 0.7f);
	}

	static ParticleOptions glint() { return new GlowOptions(ModParticles.SPARK, FOAM, 0.16f, 8, 0); }

	static ParticleOptions mist(RandomSource r) { return new GlowOptions(ModParticles.GLOW, r.nextBoolean() ? LIGHT : MID, 0.3f, 10 + r.nextInt(6), 0); }

	static void add(Level l, ParticleOptions o, Vec3 p, Vec3 v) { l.addParticle(o, p.x, p.y, p.z, v.x, v.y, v.z); }

	/** A ball of water: droplets circling a centre, a glint now and then. */
	public static void orb(Level l, Vec3 c, float size, int age, boolean flying, Vec3 vel) {
		RandomSource r = l.random;
		if (!flying) { if (r.nextInt(12) == 0) add(l, drop(r), c.add(r.nextGaussian() * size * 0.3, -size * 0.4, r.nextGaussian() * size * 0.3), Vec3.ZERO); return; }
		if (r.nextInt(2) == 0) add(l, drop(r), c, vel.scale(-0.1));
		if (r.nextInt(3) == 0) add(l, ParticleTypes.SPLASH, c, Vec3.ZERO);
		if (true) return;
		int n = flying ? 4 : 2;
		for (int i = 0; i < n; i++) {
			float a = age * 0.45f + i * Mth.TWO_PI / n + r.nextFloat() * 0.6f;
			float b = r.nextFloat() * Mth.PI;
			Vec3 off = new Vec3(Mth.cos(a) * Mth.sin(b), Mth.cos(b), Mth.sin(a) * Mth.sin(b)).scale(size * 0.8);
			Vec3 tan = new Vec3(-Mth.sin(a), 0, Mth.cos(a)).scale(0.04);
			add(l, drop(r), c.add(off), flying ? vel.scale(-0.08).add(tan) : tan.add(0, 0.01, 0));
		}
		if (r.nextInt(flying ? 1 : 3) == 0) add(l, mist(r), c.add(r.nextGaussian() * size * 0.3, r.nextGaussian() * size * 0.3, r.nextGaussian() * size * 0.3), Vec3.ZERO);
		if (r.nextInt(5) == 0) add(l, glint(), c.add(r.nextGaussian() * size * 0.4, r.nextGaussian() * size * 0.4, r.nextGaussian() * size * 0.4), Vec3.ZERO);
		if (flying && r.nextInt(2) == 0) add(l, ParticleTypes.SPLASH, c, Vec3.ZERO);
	}

	/** A jet from a to b: spray flowing along the line, sagging a little. */
	public static void stream(Level l, Vec3 a, Vec3 b, int age) {
		RandomSource r = l.random;
		add(l, ParticleTypes.SPLASH, b, Vec3.ZERO);
		if (r.nextInt(2) == 0) add(l, drop(r), b, new Vec3(r.nextGaussian() * 0.1, 0.15, r.nextGaussian() * 0.1));
		if (true) return;
		Vec3 d = b.subtract(a);
		double len = d.length();
		Vec3 dir = d.normalize();
		int n = (int) Math.max(4, len * 2.2);
		for (int i = 0; i < n; i++) {
			double f = (i + r.nextDouble()) / n;
			double sag = Math.sin(f * Math.PI) * 0.3 * len / 7;
			Vec3 at = a.add(d.scale(f)).add(r.nextGaussian() * 0.08, -sag + r.nextGaussian() * 0.08, r.nextGaussian() * 0.08);
			add(l, i % 3 == 0 ? mist(r) : drop(r), at, dir.scale(0.25 + r.nextDouble() * 0.15));
		}
		add(l, ParticleTypes.SPLASH, b, Vec3.ZERO);
		add(l, ParticleTypes.SPLASH, b, Vec3.ZERO);
		if (r.nextInt(2) == 0) add(l, glint(), b.add(r.nextGaussian() * 0.2, r.nextGaussian() * 0.2, r.nextGaussian() * 0.2), Vec3.ZERO);
	}

	/** The front of a travelling wave: a curtain of spray rising and curling over, foam on top. */
	public static void wave(Level l, Vec3 front, Vec3 dir, float width, float height) {
		RandomSource r = l.random;
		Vec3 sd = new Vec3(-dir.z, 0, dir.x);
		for (int i = 0; i < width / 2; i++) add(l, ParticleTypes.SPLASH, front.add(sd.scale((r.nextDouble() - 0.5) * width)), Vec3.ZERO);
		if (true) return;
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		int n = (int) (width * 3);
		for (int i = 0; i < n; i++) {
			double s = (r.nextDouble() - 0.5) * width;
			double edge = 1 - Math.abs(s) / (width / 2) * 0.5;
			Vec3 base = front.add(side.scale(s));
			double up = (0.25 + r.nextDouble() * 0.25) * height * edge * 0.55;
			add(l, drop(r), base.add(0, r.nextDouble() * height * edge * 0.5, 0), dir.scale(0.2 + r.nextDouble() * 0.15).add(0, up, 0));
			if (i % 2 == 0) add(l, mist(r), base.add(0, height * edge * (0.5 + r.nextDouble() * 0.5), 0), dir.scale(0.15));
			if (i % 3 == 0) add(l, glint(), base.add(dir.scale(0.3)).add(0, height * edge, 0), dir.scale(0.2));
		}
		for (int i = 0; i < width; i++) add(l, ParticleTypes.SPLASH, front.add(side.scale((r.nextDouble() - 0.5) * width)), Vec3.ZERO);
	}

	/** A sphere of water around a creature: droplets running over its surface. */
	public static void bubble(Level l, Vec3 c, float radius, int age) {
		RandomSource r = l.random;
		if (r.nextInt(4) == 0) add(l, ParticleTypes.BUBBLE_POP, c.add(r.nextGaussian() * radius * 0.4, r.nextGaussian() * radius * 0.4, r.nextGaussian() * radius * 0.4), new Vec3(0, 0.04, 0));
		if (true) return;
		for (int i = 0; i < 6; i++) {
			float a = r.nextFloat() * Mth.TWO_PI, b = (float) Math.acos(1 - 2 * r.nextFloat());
			Vec3 n = new Vec3(Mth.cos(a) * Mth.sin(b), Mth.cos(b), Mth.sin(a) * Mth.sin(b));
			Vec3 tan = new Vec3(-Mth.sin(a), 0, Mth.cos(a)).scale(0.03);
			add(l, i % 3 == 0 ? mist(r) : drop(r), c.add(n.scale(radius)), tan.add(0, -0.01, 0));
		}
		if (r.nextInt(3) == 0) add(l, glint(), c.add(r.nextGaussian() * radius * 0.5, radius * 0.6, r.nextGaussian() * radius * 0.5), Vec3.ZERO);
		if (r.nextInt(2) == 0) add(l, ParticleTypes.BUBBLE_POP, c.add(r.nextGaussian() * radius * 0.4, r.nextGaussian() * radius * 0.4, r.nextGaussian() * radius * 0.4), new Vec3(0, 0.04, 0));
	}

	/** A geyser: water blasting straight up and raining back down. */
	public static void column(Level l, Vec3 base, float radius, float height, int age) {
		RandomSource r = l.random;
		add(l, ParticleTypes.SPLASH, base.add(r.nextGaussian() * radius * 0.5, 0.1, r.nextGaussian() * radius * 0.5), Vec3.ZERO);
		if (r.nextInt(2) == 0) add(l, drop(r), base.add(0, height, 0), new Vec3(r.nextGaussian() * 0.12, 0.2, r.nextGaussian() * 0.12));
		if (true) return;
		for (int i = 0; i < 10; i++) {
			double a = r.nextDouble() * Mth.TWO_PI, rr = r.nextDouble() * radius * 0.5;
			Vec3 at = base.add(Math.cos(a) * rr, r.nextDouble() * 0.3, Math.sin(a) * rr);
			double up = Math.sqrt(height) * (0.35 + r.nextDouble() * 0.25);
			add(l, drop(r), at, new Vec3(Math.cos(a) * 0.05, up, Math.sin(a) * 0.05));
			if (i % 3 == 0) add(l, mist(r), at.add(0, r.nextDouble() * height, 0), new Vec3(0, 0.15, 0));
		}
		add(l, glint(), base.add(r.nextGaussian() * 0.2, height * (0.6 + r.nextDouble() * 0.4), r.nextGaussian() * 0.2), new Vec3(0, 0.05, 0));
		for (int i = 0; i < 3; i++) add(l, ParticleTypes.SPLASH, base.add(r.nextGaussian() * radius * 0.6, 0.1, r.nextGaussian() * radius * 0.6), Vec3.ZERO);
	}

	/** A whirlpool: spiralling arms of droplets sinking to the centre. */
	public static void vortex(Level l, Vec3 c, float radius, int age) {
		RandomSource r = l.random;
		if (r.nextInt(3) == 0) add(l, ParticleTypes.SPLASH, c.add(r.nextGaussian() * radius * 0.5, 0.1, r.nextGaussian() * radius * 0.5), Vec3.ZERO);
		if (true) return;
		for (int arm = 0; arm < 3; arm++) {
			for (int k = 0; k < 3; k++) {
				float f = r.nextFloat();
				float a = age * 0.3f + arm * Mth.TWO_PI / 3 + f * 5;
				float rr = radius * (1 - f * 0.8f);
				Vec3 at = c.add(Mth.cos(a) * rr, 0.2 + f * 1.2, Mth.sin(a) * rr);
				Vec3 tan = new Vec3(-Mth.sin(a), 0, Mth.cos(a)).scale(0.18).add(c.subtract(at).scale(0.06));
				add(l, k == 0 ? mist(r) : drop(r), at, tan);
			}
		}
		if (r.nextInt(2) == 0) add(l, ParticleTypes.SPLASH, c.add(r.nextGaussian() * radius * 0.5, 0.1, r.nextGaussian() * radius * 0.5), Vec3.ZERO);
		if (r.nextInt(3) == 0) add(l, glint(), c.add(0, 0.4 + r.nextDouble(), 0), Vec3.ZERO);
	}

	public static Vec3 centre(Entity e, float size) { return e.position().add(0, size * 0.6, 0); }
}
