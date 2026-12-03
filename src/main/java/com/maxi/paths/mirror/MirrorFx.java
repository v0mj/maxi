package com.maxi.paths.mirror;

import com.maxi.fx.Fx;
import com.maxi.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The server-side juice of the parry and the copies (the plan's "Feel"): liquid chrome splashes, crown rings and the layered
 * sounds. The chrome is the real mercury_drop / mercury_splash particles; END_ROD and ELECTRIC_SPARK only as tiny glints.
 */
final class MirrorFx {
	private MirrorFx() {}

	/** Chrome that is struck or thrown off: mercury beads fly off along dir (a unit vector, or zero for all ways). */
	static void splash(ServerLevel l, Vec3 at, Vec3 dir, int n) {
		var r = l.random;
		Mirror.chromeBurst(l, at, n, 0.18);
		boolean aimed = dir.lengthSqr() > 1e-4;
		for (int i = 0; i < Math.max(3, n / 2); i++) {
			Vec3 v = aimed
					? dir.normalize().add(r.nextGaussian() * 0.35, r.nextGaussian() * 0.35 + 0.15, r.nextGaussian() * 0.35).scale(0.18 + r.nextDouble() * 0.22)
					: new Vec3(r.nextGaussian(), r.nextGaussian() * 0.6 + 0.3, r.nextGaussian()).scale(0.14);
			Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.8f + r.nextFloat() * 0.5f, 24, 1f), at, v);
		}
	}

	/** A crown of chrome: a splash crown springing out of a point and a ring of beads, the way a drop of mercury splashes. */
	static void crown(ServerLevel l, Vec3 c, double radius, int n) {
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, (float) Mth.clamp(radius * 4.0, 1.0, 7.0), 12, 0), c.add(0, 0.05, 0), 1, 0, 0);
		for (int i = 0; i < n; i++) {
			double a = i * Mth.TWO_PI / n + l.random.nextDouble() * 0.2;
			Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
			Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.8f, 18, 1f), c.add(out.scale(radius * 0.6)), out.scale(0.12 + l.random.nextDouble() * 0.08).add(0, 0.14 + l.random.nextDouble() * 0.1, 0));
		}
	}

	/** The splash crown model (geo/mirror_splash) springing up where metal runs together, a short life; size 1 = about 1.2 blocks across. */
	static void crownModel(ServerLevel l, Vec3 at, float size) {
		MirrorFormEntity.spawn(l, MirrorFormEntity.CROWN, at.add(0, 0.02, 0), l.random.nextFloat() * 360f, 0, -1, 12).size(size);
	}

	/**
	 * The crown on a surface: its axis along n (the face's normal), so it springs out of a wall as it does out of a floor. Yaw and pitch of
	 * the piece are the angles MirrorFormRenderer turns the model by (round the vertical, then tilted from the up axis).
	 */
	static void crownModel(ServerLevel l, Vec3 at, Vec3 n, float size) {
		if (n.lengthSqr() < 1e-4 || n.y > 0.97) { crownModel(l, at, size); return; }
		Vec3 u = n.normalize();
		float theta = (float) Math.toDegrees(Math.atan2(u.x, u.z));
		float phi = (float) Math.toDegrees(Math.acos(Mth.clamp(u.y, -1, 1)));
		MirrorFormEntity.spawn(l, MirrorFormEntity.CROWN, at.add(u.scale(0.02)), 180f - theta, -phi, -1, 12).size(size);
	}

	/**
	 * A short spike of chrome (MirrorFormEntity LANCE) shot out of from along dir for len blocks, thickness 1 = the lance's own: the sonic boom,
	 * the guardian's beam, the spider's thread. Lives life ticks (it grows in 4, runs back in the last 6).
	 */
	static MirrorFormEntity spike(ServerLevel l, Vec3 from, Vec3 dir, double len, float thickness, int life, int ownerId) {
		return MirrorFormEntity.spawn(l, MirrorFormEntity.LANCE, from, yawOf(dir), pitchOf(dir), ownerId, life).size((float) len).height(thickness);
	}

	static float yawOf(Vec3 d) { return (float) Math.toDegrees(Math.atan2(-d.x, d.z)); }

	static float pitchOf(Vec3 d) { return (float) -Math.toDegrees(Math.asin(Mth.clamp(d.y, -1, 1))); }

	/** Metal forming: the disc growing out of the arm, a chrome spike, a wall. */
	static void form(ServerLevel l, Vec3 at, float vol) {
		Mirror.sound(l, at, SoundEvents.BUCKET_EMPTY_LAVA, 0.55f * vol, 1.4f);
		Mirror.sound(l, at, SoundEvents.HONEY_BLOCK_SLIDE, 0.7f * vol, 1.2f);
	}

	/** Metal hardening: quiet, high. */
	static void harden(ServerLevel l, Vec3 at, float vol) {
		Mirror.sound(l, at, SoundEvents.ANVIL_PLACE, 0.18f * vol, 1.9f);
		Mirror.sound(l, at, SoundEvents.TRIDENT_RETURN, 0.4f * vol, 1.8f);
	}

	/** Something was thrown back: resonance, the shield, the trident's ring. */
	static void reflect(ServerLevel l, Vec3 at, float vol) {
		Mirror.sound(l, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f * vol, 1.5f);
		Mirror.sound(l, at, SoundEvents.SHIELD_BLOCK, 0.9f * vol, 1.35f);
		Mirror.sound(l, at, SoundEvents.TRIDENT_HIT, 0.55f * vol, 1.25f);
	}

	/** The perfect parry: a high bell over a very low pickup chime. */
	static void perfect(ServerLevel l, Vec3 at) {
		Mirror.sound(l, at, SoundEvents.BELL_RESONATE, 1.1f, 1.85f);
		Mirror.sound(l, at, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 0.5f);
		Mirror.sound(l, at, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.9f, 1.6f);
	}

	/** Chrome that splashes and runs: the heavy wet note under a hit. */
	static void splashSound(ServerLevel l, Vec3 at, float vol) {
		Mirror.sound(l, at, SoundEvents.HONEY_BLOCK_BREAK, 0.8f * vol, 1.1f);
		Mirror.sound(l, at, SoundEvents.SLIME_SQUISH, 0.6f * vol, 0.6f);
	}

	/** A trail point for something flying in chrome: a bead of mercury that falls off it and a thin glint. */
	static void glint(ServerLevel l, Vec3 at) {
		Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.6f + l.random.nextFloat() * 0.3f, 16, 1f), at, new Vec3(l.random.nextGaussian() * 0.01, 0.01, l.random.nextGaussian() * 0.01));
		Fx.send(l, ParticleTypes.END_ROD, at, 1, 0.03, 0.005);
		if (l.random.nextInt(3) == 0) Fx.send(l, ParticleTypes.ELECTRIC_SPARK, at, 1, 0.05, 0.02);
	}
}
