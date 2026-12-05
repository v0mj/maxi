package com.maxi.client.fx;

import com.maxi.client.ClientMagic;
import com.maxi.net.Net;
import com.maxi.paths.fate.BombBlast;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The look of a Zuendung explosion (server paths/fate/BombBlast sends Net.BombFxS2C to everyone within 64 blocks). All vanilla
 * particles: a white FLASH, the orange fireball (EXPLOSION, the EXPLOSION_EMITTER only for the Grossbombe, a burst of FLAME and
 * SMALL_FLAME), LAVA pops, sparks (ELECTRIC_SPARK, FIREWORK), ember DUST, black smoke rolling up (LARGE_SMOKE and the long
 * CAMPFIRE_COSY_SMOKE) and a ring of ground dust (the block below, and POOF). A short bright orange Veil point light
 * (HolyFxClient.flash). The camera shakes for the local player within twice the radius, weaker with distance, scaled by the
 * vanilla "Screen Effect Scale" option (0 turns it off). SILENT: the flash and fire only, no smoke, a softer shake.
 */
public final class BombFxClient {
	private BombFxClient() {}

	private static final DustParticleOptions EMBER = new DustParticleOptions(new Vector3f(1f, 0.42f, 0.13f), 1.3f);
	private static final DustParticleOptions GLOW = new DustParticleOptions(new Vector3f(1f, 0.71f, 0.35f), 0.9f);

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(Net.BombFxS2C.TYPE, (m, c) -> play(m));
	}

	public static void play(Net.BombFxS2C m) {
		var mc = Minecraft.getInstance();
		ClientLevel l = mc.level;
		if (l == null) return;
		BombBlast.Kind kind = BombBlast.Kind.byIndex(m.kind());
		Vec3 at = new Vec3(m.x(), m.y(), m.z());
		float r = Math.max(0.5f, m.radius());
		boolean big = kind == BombBlast.Kind.BIG, small = kind == BombBlast.Kind.SMALL, silent = kind == BombBlast.Kind.SILENT;
		RandomSource rnd = l.random;
		// how much: a small pop is a handful, the Grossbombe a storm; never more than a few hundred particles
		float n = Mth.clamp(r / 3.5f, 0.4f, 2.4f) * (big ? 1.6f : small ? 0.7f : 1f);

		// ---- the flash and the fireball
		l.addParticle(ParticleTypes.FLASH, true, at.x, at.y, at.z, 0, 0, 0);
		if (big) {
			l.addParticle(ParticleTypes.EXPLOSION_EMITTER, true, at.x, at.y, at.z, 1, 0, 0);
			for (int i = 0; i < 8; i++) {
				Vec3 o = dir(rnd).scale(r * 0.55);
				l.addParticle(ParticleTypes.EXPLOSION, true, at.x + o.x, at.y + Math.abs(o.y) * 0.6, at.z + o.z, 1, 0, 0);
			}
		} else {
			int ex = small ? 1 : 3;
			for (int i = 0; i < ex; i++) {
				Vec3 o = i == 0 ? Vec3.ZERO : dir(rnd).scale(r * 0.35);
				l.addParticle(ParticleTypes.EXPLOSION, true, at.x + o.x, at.y + Math.abs(o.y) * 0.5, at.z + o.z, small ? 0.6 : 1, 0, 0);
			}
		}
		// fire bursting outward, fast at first (the vanilla flame slows down by itself)
		for (int i = 0, k = (int) (26 * n); i < k; i++) {
			Vec3 v = dir(rnd).scale((0.08 + rnd.nextDouble() * 0.18) * r / 3.5);
			add(l, rnd.nextInt(3) == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME, at, 0.3, v.x, Math.abs(v.y) * 0.8 + 0.02, v.z, rnd);
		}
		// lava pops arc up and fall
		for (int i = 0, k = (int) ((small ? 2 : 5) * n); i < k; i++) add(l, ParticleTypes.LAVA, at, r * 0.3, 0, 0, 0, rnd);
		// sparks fly far
		for (int i = 0, k = (int) (14 * n); i < k; i++) {
			Vec3 v = dir(rnd).scale(0.35 + rnd.nextDouble() * 0.45);
			add(l, rnd.nextBoolean() ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.FIREWORK, at, 0.2, v.x, Math.abs(v.y) * 0.7 + 0.1, v.z, rnd);
		}
		// embers drift down and glow
		for (int i = 0, k = (int) (18 * n); i < k; i++) {
			Vec3 v = dir(rnd).scale(0.05 + rnd.nextDouble() * 0.12);
			add(l, rnd.nextBoolean() ? EMBER : GLOW, at, r * 0.5, v.x, v.y * 0.5 + 0.04, v.z, rnd);
		}

		// ---- smoke rolling up (not for a silent blast)
		if (!silent) {
			for (int i = 0, k = (int) (16 * n); i < k; i++) {
				Vec3 v = dir(rnd).scale(0.04 + rnd.nextDouble() * 0.08);
				add(l, ParticleTypes.LARGE_SMOKE, at, r * 0.4, v.x, 0.04 + rnd.nextDouble() * 0.08, v.z, rnd);
			}
			for (int i = 0, k = small ? 1 : (int) (4 * n); i < k; i++) {
				Vec3 o = dir(rnd).scale(rnd.nextDouble() * r * 0.4);
				l.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, at.x + o.x, at.y + 0.3, at.z + o.z, 0, 0.05 + rnd.nextDouble() * 0.04, 0);
			}
		}

		// ---- the ground dust ring
		BlockPos ground = ground(l, at, 4);
		if (ground != null) {
			BlockState st = l.getBlockState(ground);
			double gy = ground.getY() + 1.05;
			int k = (int) (28 * n);
			for (int i = 0; i < k; i++) {
				double a = i * Mth.TWO_PI / k + rnd.nextDouble() * 0.2;
				double c = Math.cos(a), s = Math.sin(a), sp = (0.25 + rnd.nextDouble() * 0.15) * r / 3.5;
				double x = at.x + c * r * 0.3, z = at.z + s * r * 0.3;
				if (i % 2 == 0) l.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, st), x, gy, z, c * sp, 0.12, s * sp);
				else l.addParticle(ParticleTypes.POOF, x, gy, z, c * sp * 0.6, 0.02, s * sp * 0.6);
			}
		}

		// ---- light: a short bright orange flash, the Grossbombe wide and long
		HolyFxClient.flash(at.add(0, 0.5, 0), r * (big ? 3.2f : 2.6f), big ? 3.0f : small ? 1.4f : 2.0f, big ? 14 : small ? 6 : 9, 1f, 0.55f, 0.2f);

		// ---- the shake: the local player within twice the radius, weaker with distance, scaled by Screen Effect Scale
		var pl = mc.player;
		if (pl != null) {
			double dist = pl.getEyePosition().distanceTo(at), reach = r * 2;
			double fx = mc.options.screenEffectScale().get();
			if (dist < reach && fx > 0) {
				float base = big ? 1.1f : small ? 0.2f : silent ? 0.15f : 0.45f;
				int ticks = big ? 22 : small ? 8 : silent ? 6 : 10;
				float s = (float) (base * (1 - dist / reach) * fx);
				if (s > 0.02f) ClientMagic.onShake(new Net.ShakeS2C(s, ticks));
			}
		}
	}

	/** One particle near c (spread: half the box), with a velocity. */
	private static void add(ClientLevel l, ParticleOptions o, Vec3 c, double spread, double vx, double vy, double vz, RandomSource r) {
		l.addParticle(o, c.x + (r.nextDouble() - 0.5) * spread, c.y + (r.nextDouble() - 0.5) * spread, c.z + (r.nextDouble() - 0.5) * spread, vx, vy, vz);
	}

	/** A random unit vector. */
	private static Vec3 dir(RandomSource r) {
		double y = r.nextDouble() * 2 - 1, a = r.nextDouble() * Mth.TWO_PI, h = Math.sqrt(1 - y * y);
		return new Vec3(Math.cos(a) * h, y, Math.sin(a) * h);
	}

	/** The top of the first visible block at or below at (up to depth blocks down), or null over air. */
	private static BlockPos ground(ClientLevel l, Vec3 at, int depth) {
		BlockPos.MutableBlockPos m = BlockPos.containing(at.x, at.y, at.z).mutable();
		for (int i = 0; i <= depth; i++, m.move(0, -1, 0)) {
			BlockState s = l.getBlockState(m);
			if (!s.isAir() && s.getRenderShape() != RenderShape.INVISIBLE && s.getFluidState().isEmpty()) return m.immutable();
		}
		return null;
	}
}
