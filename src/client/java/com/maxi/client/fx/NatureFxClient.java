package com.maxi.client.fx;

import com.maxi.paths.nature.NatureFx;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Client side of the druid's effect events: Quasar leaves/petals/pollen/dust (painted life_* sprites) plus a spring-green flash of light. */
public final class NatureFxClient {
	private NatureFxClient() {}

	public static void init() {
		NatureFx.BURST.setHandler((w, pos, d) -> burst(w, pos, d.size()));
		NatureFx.HEAL.setHandler((w, pos, d) -> heal(pos, d.size()));
	}

	static void burst(Level w, Vec3 at, float size) {
		RandomSource r = w.random;
		HolyFxClient.emit("nature_leaves", at.add(0, 0.3, 0));
		int n = (int) (1 + size * 2);
		for (int i = 0; i < n; i++) {
			double a = r.nextDouble() * Math.PI * 2, rr = size * (0.3 + r.nextDouble() * 0.6);
			HolyFxClient.emit("nature_dust", at.add(Math.cos(a) * rr, 0.1, Math.sin(a) * rr));
		}
		if (size > 1) HolyFxClient.emit("nature_leaves", at.add(0, 1, 0));
		HolyFxClient.flash(at.add(0, 0.5, 0), 3 + size * 2, 1.2f, 8, 0.55f, 1f, 0.4f);
	}

	static void heal(Vec3 at, float size) {
		HolyFxClient.emit("nature_petals", at);
		HolyFxClient.emit("nature_motes", at);
		HolyFxClient.flash(at, 3 + size * 2, 1f, 10, 0.6f, 1f, 0.5f);
	}

	/** Pose keyframe effects for the druid (particle keyframes in animations/player_rig.animation.json). */
	public static void keyframe(Level w, String effect, Vec3 at) {
		switch (effect) {
			case "leaves" -> HolyFxClient.emit("nature_leaves", at);
			case "bloom" -> { HolyFxClient.emit("nature_petals", at); HolyFxClient.flash(at, 4, 1f, 8, 0.6f, 1f, 0.5f); }
			case "growth" -> { HolyFxClient.emit("nature_motes", at); HolyFxClient.flash(at, 3, 0.8f, 10, 0.55f, 1f, 0.4f); }
			default -> BloodFxClient.keyframe(w, effect, at);
		}
	}
}
