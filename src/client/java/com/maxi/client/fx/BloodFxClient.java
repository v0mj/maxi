package com.maxi.client.fx;

import com.maxi.paths.blood.BloodFx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Client side of the vampire's effect events: Quasar blood drops, red sparks and dark mist plus a red flash of light. */
public final class BloodFxClient {
	private BloodFxClient() {}

	/** Deep blood red light. */
	public static final float R = 1f, G = 0.12f, B = 0.16f;

	public static void init() {
		BloodFx.SPLASH.setHandler((w, pos, d) -> splash(w, pos, d.size()));
		BloodFx.DRAIN.setHandler((w, pos, d) -> drain(pos, d.size()));
		BloodFx.MIST.setHandler((w, pos, d) -> mist(w, pos, d.size()));
	}

	static void splash(Level w, Vec3 at, float size) {
		HolyFxClient.emit("blood_drops", at);
		HolyFxClient.emit("blood_sparks", at);
		if (size > 1) HolyFxClient.emit("blood_drops", at.add(0, 0.3, 0));
		HolyFxClient.flash(at, 3 + size * 2, 1.3f, 8, R, G, B);
	}

	static void drain(Vec3 at, float size) {
		HolyFxClient.emit("blood_motes", at);
		HolyFxClient.flash(at, 2 + size * 2, 0.9f, 10, R, G, B);
	}

	static void mist(Level w, Vec3 at, float size) {
		RandomSource r = w.random;
		HolyFxClient.emit("blood_mist", at);
		int bats = (int) (2 + size * 3);
		for (int i = 0; i < bats; i++) {
			double a = r.nextDouble() * Math.PI * 2;
			w.addParticle(ParticleTypes.SMOKE, at.x + Math.cos(a) * 0.4, at.y + r.nextDouble() * 0.8, at.z + Math.sin(a) * 0.4, Math.cos(a) * 0.08, 0.05, Math.sin(a) * 0.08);
		}
		HolyFxClient.flash(at, 3 + size * 2, 0.8f, 10, R, G, B);
	}

	/** Pose keyframe effects for the vampire ("particle_effects" in player_animations/blood.json). */
	public static void keyframe(Level w, String effect, Vec3 at) {
		switch (effect) {
			case "blood" -> { HolyFxClient.emit("blood_sparks", at); HolyFxClient.flash(at, 3, 1f, 6, R, G, B); }
			case "drops" -> HolyFxClient.emit("blood_drops", at);
			case "mist" -> { HolyFxClient.emit("blood_mist", at); HolyFxClient.flash(at, 4, 0.8f, 10, R, G, B); }
			default -> {}
		}
	}
}
