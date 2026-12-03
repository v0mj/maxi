package com.maxi.paths.mirror;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.PathType;
import com.maxi.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/**
 * The Mirror path (plan 2026-12-03-mirror-path): reflect, copy, fight among chrome doubles. This class holds what every part of
 * the path shares: config lookups, the resource (mercury, Hg) and the small chrome effects.
 */
public final class Mirror {
	private Mirror() {}

	/** Palette (plan): silver, bright, deep steel, cold cyan rim (only as a thin accent). */
	public static final int SILVER = 0xC9CED6, BRIGHT = 0xF4F7FB, STEEL = 0x3A3F48, CYAN = 0x8FE3FF;

	public static float v(String k) { return (float) Config.dmg(k); }
	public static int ti(String k) { return (int) Config.dmg(k); }

	/** Every second: mercury seeps back (faster with Fließender Glanz). */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.MIRROR)) return;
		float rate = d.unlocked.contains("mirror_p_regen") ? v("mirror_mercury_regen_upgraded") : v("mirror_mercury_regen");
		d.mercury = Math.min(d.maxMercury(), d.mercury + rate * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
	}

	/** Adds mercury (a reflection, a hit taken during the mastery), clamped to the maximum. */
	public static void gain(ServerPlayer p, float amount) {
		MagicData d = com.maxi.magic.MagicState.get(p);
		if (!d.has(PathType.MIRROR) || amount <= 0) return;
		d.mercury = Math.min(d.maxMercury(), d.mercury + amount);
		d.dirty = true;
	}

	/** Where the main hand is: a little in front of the chest, on the side of the arm that casts, where chrome grows out of the arm. */
	public static Vec3 hand(ServerPlayer p) { return hand(p, p.getMainArm()); }

	/** Where the hand of this arm is (the arm MirrorArm turns to chrome). */
	public static Vec3 hand(ServerPlayer p, HumanoidArm arm) {
		Vec3 look = p.getLookAngle();
		Vec3 right = new Vec3(-look.z, 0, look.x).normalize();
		return p.getEyePosition().add(look.scale(0.7)).add(right.scale(arm == HumanoidArm.RIGHT ? 0.3 : -0.3)).add(0, -0.45, 0);
	}

	/** A small burst of liquid chrome: mercury beads that fly, fall and splash, bright glints. */
	public static void chromeBurst(ServerLevel l, Vec3 at, int beads, double spread) {
		var r = l.random;
		for (int i = 0; i < beads; i++) {
			Vec3 o = at.add(r.nextGaussian() * spread, r.nextGaussian() * spread * 0.6, r.nextGaussian() * spread);
			Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.7f + r.nextFloat() * 0.6f, 22 + r.nextInt(10), 1f), o, new Vec3(r.nextGaussian() * 0.05, 0.03 + r.nextDouble() * 0.07, r.nextGaussian() * 0.05));
		}
		Fx.send(l, ParticleTypes.END_ROD, at, Math.max(1, beads / 4), spread, 0.02);
		Fx.send(l, ParticleTypes.ELECTRIC_SPARK, at, Math.max(1, beads / 5), spread, 0.05);
	}

	public static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
		l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
	}
}
