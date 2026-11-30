package com.maxi.client.fx;

import com.maxi.paths.time.TimeFx;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Client side of the time effects: TimeFx events from the server become Quasar particles
 * (assets/maxi/quasar/emitters/time_*.json) and short Veil light flashes in pale cyan or gold.
 */
public final class TimeFxClient {
	private TimeFxClient() {}

	/** Pale cyan of slowed time and warm gold of clockwork. */
	static final float CR = 0.55f, CG = 0.9f, CB = 1f, GR = 1f, GG = 0.85f, GB = 0.45f;

	public static void init() {
		TimeFx.BURST.setHandler((w, pos, d) -> burst(w, d.type(), pos, d.size()));
	}

	static void burst(Level w, int type, Vec3 at, float size) {
		RandomSource r = w.random;
		switch (type) {
			case TimeFx.CHIME -> {
				HolyFxClient.emit("time_flare", at);
				HolyFxClient.emit("time_motes", at);
				HolyFxClient.flash(at, 3 + size, 1f, 10, GR, GG, GB);
			}
			case TimeFx.BLAST -> {
				HolyFxClient.emit("time_flare", at.add(0, 0.6, 0));
				HolyFxClient.emit("time_wave", at.add(0, 0.2, 0));
				HolyFxClient.emit("time_sparks", at.add(0, 0.8, 0));
				if (size > 3) HolyFxClient.emit("time_wave", at.add(0, 0.8, 0));
				int n = (int) Math.min(12, 3 + size);
				for (int i = 0; i < n; i++) {
					double a = i * Math.PI * 2 / n + r.nextDouble() * 0.3, rr = size * (0.5 + r.nextDouble() * 0.4);
					HolyFxClient.emit("time_motes", at.add(Math.cos(a) * rr, 0.1, Math.sin(a) * rr));
				}
				HolyFxClient.flash(at.add(0, 1, 0), 5 + size * 1.5f, 2.6f, 14, CR, CG, CB);
			}
			case TimeFx.SHATTER -> {
				HolyFxClient.emit("time_flare", at);
				HolyFxClient.emit("time_shards", at);
				HolyFxClient.emit("time_shards", at.add(0, 0.6, 0));
				HolyFxClient.emit("time_sparks", at);
				HolyFxClient.flash(at, 5, 2.2f, 10, GR, 0.7f, 0.3f);
			}
			case TimeFx.SAND -> HolyFxClient.emit("time_sand", at);
			case TimeFx.BLINK -> {
				HolyFxClient.emit("time_flare", at);
				HolyFxClient.emit("time_sparks", at);
				HolyFxClient.flash(at, 4, 1.6f, 8, CR, CG, CB);
			}
			case TimeFx.RESUME -> {
				HolyFxClient.emit("time_wave", at.add(0, 0.3, 0));
				HolyFxClient.emit("time_motes", at);
				HolyFxClient.flash(at.add(0, 1, 0), 6 + size, 1.2f, 16, GR, GG, GB);
			}
			default -> {}
		}
	}
}
