package com.maxi.client.fx;

import com.maxi.paths.bone.BoneFx;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Client side of the bone effects: BoneFx events become Quasar particles (assets/maxi/quasar/emitters/bone_*.json) and
 * short Veil light flashes, pale bone-white with a crimson undertone. The heavy debris (ground chunks, splinters) comes
 * from the server as vanilla particles. Budgeted through HolyFxClient.emit / flash.
 */
public final class BoneFxClient {
	private BoneFxClient() {}

	/** Pale ivory light, and the crimson that glows in the cracks. */
	public static final float IR = 1f, IG = 0.93f, IB = 0.82f, CR = 0.85f, CG = 0.12f, CB = 0.12f;

	public static void init() {
		BoneFx.BURST.setHandler((w, pos, d) -> burst(w, d.type(), pos, d.size()));
	}

	static void burst(Level w, int type, Vec3 at, float size) {
		RandomSource r = w.random;
		switch (type) {
			case BoneFx.ERUPT -> {
				HolyFxClient.emit("bone_dust", at.add(0, 0.1, 0));
				HolyFxClient.emit("bone_embers", at.add(0, 0.4, 0));
				if (size > 0.7f) HolyFxClient.emit("bone_wave", at.add(0, 0.15, 0));
				if (size > 1.2f) HolyFxClient.emit("bone_dust", at.add(r.nextGaussian() * 0.8, 0.1, r.nextGaussian() * 0.8));
				HolyFxClient.flash(at.add(0, 0.8, 0), 3 + size * 3, 1.2f + size * 0.6f, 8, CR, CG, CB);
			}
			case BoneFx.SHATTER -> {
				HolyFxClient.emit("bone_dust", at);
				HolyFxClient.emit("bone_motes", at);
				if (size > 0.8f) HolyFxClient.emit("bone_embers", at);
				HolyFxClient.flash(at, 2 + size * 2, 0.8f, 6, IR, IG, IB);
			}
			case BoneFx.CUT -> {
				HolyFxClient.emit("bone_embers", at);
				HolyFxClient.flash(at, 2.5f, 0.7f, 4, CR, CG, CB);
			}
			case BoneFx.SUMMON -> {
				HolyFxClient.emit("bone_motes", at);
				HolyFxClient.emit("bone_flare", at);
				HolyFxClient.emit("bone_dust", at.subtract(0, 1, 0));
				HolyFxClient.flash(at, 4 + size * 2, 1.4f, 12, IR, IG, IB);
			}
			case BoneFx.ESSENCE -> {
				HolyFxClient.emit("bone_motes", at);
				HolyFxClient.flash(at, 2.5f, 0.6f, 8, IR, IG, IB);
			}
			case BoneFx.CROWN -> {
				HolyFxClient.emit("bone_flare", at);
				HolyFxClient.emit("bone_wave", at.subtract(0, 2, 0));
				HolyFxClient.emit("bone_wave", at.subtract(0, 1.2, 0));
				HolyFxClient.emit("bone_embers", at);
				for (int i = 0; i < 6; i++) {
					double a = i * Math.PI / 3, rr = 1.5 + size;
					HolyFxClient.emit("bone_motes", at.add(Math.cos(a) * rr, -1.5, Math.sin(a) * rr));
				}
				HolyFxClient.flash(at, 10 + size * 3, 3f, 20, IR, IG, IB);
				HolyFxClient.flash(at.subtract(0, 1.5, 0), 7, 2f, 16, CR, CG, CB);
			}
			default -> {}
		}
	}

	/** Pose keyframe effects ("particle_effects" in player_animations/bone.json). */
	public static void keyframe(Level w, String effect, Vec3 at) {
		switch (effect) {
			case "bone_burst" -> { HolyFxClient.emit("bone_dust", at); HolyFxClient.emit("bone_embers", at); HolyFxClient.flash(at, 3, 0.9f, 6, CR, CG, CB); }
			case "bone_dust" -> HolyFxClient.emit("bone_dust", at);
			case "bone_red" -> { HolyFxClient.emit("bone_embers", at); HolyFxClient.flash(at, 2.5f, 0.7f, 5, CR, CG, CB); }
			case "bone_crown" -> { HolyFxClient.emit("bone_flare", at); HolyFxClient.emit("bone_motes", at); HolyFxClient.flash(at, 5, 1.6f, 10, IR, IG, IB); }
			default -> {}
		}
	}
}
