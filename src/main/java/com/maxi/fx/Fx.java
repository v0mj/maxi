package com.maxi.fx;

import com.maxi.magic.PathType;
import com.maxi.registry.ModParticles;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Server-side particle helpers. Everything here is sent to nearby clients. */
public final class Fx {
	private Fx() {}

	public static GlowOptions opt(ParticleType<GlowOptions> t, int color, float size, int life, float gravity) {
		return new GlowOptions(t, color, size, life, gravity);
	}

	/** Share of every server-sent effect that is actually sent: the effects were tuned far too dense. */
	private static final float DENSITY = 0.55f;
	/** Particles per server tick: past SOFT effects thin out, past HARD nothing more is sent this tick. */
	private static final int SOFT = 100, HARD = 260;
	private static long budgetTick = Long.MIN_VALUE;
	private static int used;

	private static boolean allow(ServerLevel l, int n) {
		long t = l.getGameTime();
		if (t != budgetTick) { budgetTick = t; used = 0; }
		if (used >= HARD) return false;
		if (used > SOFT && l.random.nextFloat() < (used - SOFT) / (float) (HARD - SOFT)) return false;
		used += n;
		return true;
	}

	/** Not forced: clients within 32 blocks get them, and their particle setting (All/Decreased/Minimal) applies. */
	private static void out(ServerLevel l, ParticleOptions o, Vec3 p, int count, double dx, double dy, double dz, double speed) {
		for (ServerPlayer pl : l.players()) l.sendParticles(pl, o, false, p.x, p.y, p.z, count, dx, dy, dz, speed);
	}

	public static void send(ServerLevel l, ParticleOptions o, Vec3 p, int count, double spread, double speed) {
		int n = count <= 1 ? count : Math.max(1, Math.round(count * DENSITY));
		if (!allow(l, Math.max(1, n))) return;
		out(l, o, p, n, spread, spread, spread, speed);
	}

	/** One particle with an exact velocity. */
	public static void moving(ServerLevel l, ParticleOptions o, Vec3 p, Vec3 v) {
		if (l.random.nextFloat() > DENSITY || !allow(l, 1)) return;
		double s = v.length();
		if (s < 1e-4) out(l, o, p, 1, 0, 0, 0, 0);
		else out(l, o, p, 0, v.x / s, v.y / s, v.z / s, s);
	}

	public static void burst(ServerLevel l, Vec3 p, int color, int n, double speed, float size) {
		RandomSource r = l.random;
		n = Math.max(3, n / 2);
		for (int i = 0; i < n; i++) {
			Vec3 d = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().scale(speed * (0.4 + r.nextDouble() * 0.8));
			moving(l, opt(i % 3 == 0 ? ModParticles.SPARK : ModParticles.GLOW, color, size * (0.6f + r.nextFloat() * 0.6f), 12 + r.nextInt(12), 0), p, d);
		}
		send(l, opt(ModParticles.FLASH, color, size * 3, 8, 0), p, 1, 0, 0);
	}

	public static void flash(ServerLevel l, Vec3 p, int color, float size) {
		send(l, opt(ModParticles.FLASH, color, size, 10, 0), p, 1, 0, 0);
	}

	public static void ring(ServerLevel l, Vec3 c, double radius, int color, int n, float size, double outSpeed) {
		for (int i = 0; i < n; i++) {
			double a = i * Mth.TWO_PI / n;
			Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
			moving(l, opt(ModParticles.GLOW, color, size, 14, 0), c.add(dir.scale(radius)), dir.scale(outSpeed).add(0, 0.02, 0));
		}
	}

	/** Earth's version of a ring: dust and grit thrown outward, no light. */
	public static void dustRing(ServerLevel l, Vec3 c, double radius, int n, double outSpeed) {
		BlockState dirt = net.minecraft.world.level.block.Blocks.COARSE_DIRT.defaultBlockState();
		BlockState stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
		for (int i = 0; i < n; i++) {
			double a = i * Mth.TWO_PI / n;
			Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
			moving(l, new BlockParticleOption(ParticleTypes.DUST_PILLAR, i % 3 == 0 ? stone : dirt), c.add(dir.scale(radius)), dir.scale(Math.max(0.1, outSpeed)).add(0, 0.08, 0));
		}
	}

	public static void line(ServerLevel l, Vec3 a, Vec3 b, int color, double step, float size) {
		Vec3 d = b.subtract(a);
		double len = d.length();
		int n = Math.max(1, (int) (len / step));
		for (int i = 0; i <= n; i++) send(l, opt(ModParticles.GLOW, color, size, 10, 0), a.add(d.scale(i / (double) n)), 1, 0.02, 0);
	}

	public static void debris(ServerLevel l, Vec3 p, BlockState s, int n, double spread) {
		send(l, new BlockParticleOption(ParticleTypes.BLOCK, s), p, n, spread, 0.15);
	}

	public static void dust(ServerLevel l, Vec3 p, BlockState s, int n) {
		send(l, new BlockParticleOption(ParticleTypes.DUST_PILLAR, s), p, n, 0.4, 0.2);
	}

	public static void bloodSplash(ServerLevel l, Vec3 p, int n, double speed) {
		RandomSource r = l.random;
		n = Math.max(2, n * 2 / 3);
		for (int i = 0; i < n; i++) {
			Vec3 d = new Vec3(r.nextGaussian(), r.nextDouble() * 1.2, r.nextGaussian()).normalize().scale(speed * (0.3 + r.nextDouble()));
			moving(l, opt(ModParticles.BLOOD, 0x9A0010, 0.12f + r.nextFloat() * 0.1f, 20 + r.nextInt(20), 0.9f), p, d);
		}
	}

	/** Souls: vanilla soul wisps and sculk souls drifting up, with a few small soul-fire flecks. */
	public static void souls(ServerLevel l, Vec3 p, int n, double spread) {
		RandomSource r = l.random;
		n = Math.max(1, n * 2 / 3);
		for (int i = 0; i < n; i++) {
			Vec3 at = p.add(r.nextGaussian() * spread, r.nextDouble() * spread, r.nextGaussian() * spread);
			moving(l, i % 3 == 0 ? ParticleTypes.SCULK_SOUL : ParticleTypes.SOUL, at, new Vec3(0, 0.03 + r.nextDouble() * 0.04, 0));
			if (i % 2 == 0) moving(l, ParticleTypes.SOUL_FIRE_FLAME, at, new Vec3(r.nextGaussian() * 0.01, 0.02, r.nextGaussian() * 0.01));
		}
	}

	/** Light rises around a player when they take up a path or master it. */
	public static void pathAwaken(ServerLevel l, Entity e, PathType path) {
		Vec3 c = e.position();
		for (int ring = 0; ring < 3; ring++) ring(l, c.add(0, 0.1 + ring * 0.6, 0), 1.2 - ring * 0.2, path.color, 28, 0.4f, 0.05);
		for (int i = 0; i < 40; i++) {
			double a = i * 0.6;
			moving(l, opt(ModParticles.GLOW, path.color, 0.3f, 30, -0.02f), c.add(Math.cos(a) * 0.9, i * 0.06, Math.sin(a) * 0.9), new Vec3(0, 0.08, 0));
		}
		flash(l, c.add(0, 1, 0), path.color, 4f);
		if (path == PathType.BLOOD) bloodSplash(l, c.add(0, 1, 0), 20, 0.35);
		if (path == PathType.NECRO) souls(l, c, 20, 1.2);
		if (path == PathType.EARTH) debris(l, c, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 40, 0.8);
	}

	public static void selfBleed(ServerLevel l, Entity e) {
		bloodSplash(l, e.position().add(0, 1.1, 0), 10, 0.15);
	}
}
