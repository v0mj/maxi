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

	/** Players not drawn this frame: burst into bats, or vanished under the night cloak (their scythe would float). */
	public static final java.util.Set<Integer> HIDDEN = new java.util.HashSet<>();

	/** Every client tick: who is hidden; rain from blood clouds; drops shed by flying blood waves. */
	public static void tick() {
		var mc = net.minecraft.client.Minecraft.getInstance();
		HIDDEN.clear();
		if (mc.level == null || mc.isPaused()) return;
		RandomSource r = mc.level.random;
		for (var p : mc.level.players())
			if (p.isInvisible() && com.maxi.client.WeaponShow.showing(p, com.maxi.registry.ModItems.BLOOD_SCYTHE)) HIDDEN.add(p.getId());
		for (var en : mc.level.entitiesForRendering()) {
			if (!(en instanceof com.maxi.paths.blood.NightEntity e)) continue;
			switch (e.kind()) {
				case com.maxi.paths.blood.NightEntity.BATS -> { if (e.tickCount < e.life() - 4) HIDDEN.add(e.ownerId()); }
				case com.maxi.paths.blood.NightEntity.CLOUD -> {
					float s = e.size() * Math.min(1f, e.tickCount / 20f);
					for (int i = 0; i < 6; i++) {
						double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * s;
						mc.level.addParticle(new com.maxi.fx.GlowOptions(com.maxi.registry.ModParticles.BLOOD, r.nextBoolean() ? 0xC0101C : 0xE8283A, 0.2f, 12, 1.4f),
								e.getX() + Math.cos(a) * d, e.getY() - 0.4 - r.nextDouble() * 1.5, e.getZ() + Math.sin(a) * d, 0, -0.75, 0);
					}
					if (e.tickCount % 5 == 0) {
						double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * s;
						var g = com.maxi.magic.Targeting.ground(mc.level, e.getX() + Math.cos(a) * d, e.getY() - 2, e.getZ() + Math.sin(a) * d);
						if (g != null) HolyFxClient.emit("blood_drops", new Vec3(e.getX() + Math.cos(a) * d, g.getY() + 1.05, e.getZ() + Math.sin(a) * d));
					}
				}
				case com.maxi.paths.blood.NightEntity.WAVE -> {
					for (int i = 0; i < 2; i++) {
						double off = (r.nextDouble() - 0.5) * 2.2 * e.size();
						float yaw = e.getYRot() * ((float) Math.PI / 180f);
						mc.level.addParticle(new com.maxi.fx.GlowOptions(com.maxi.registry.ModParticles.BLOOD, 0x9A0012, 0.1f, 16, 1f),
								e.getX() - Math.cos(yaw) * off, e.getY(), e.getZ() - Math.sin(yaw) * off, 0, -0.05, 0);
					}
				}
				default -> {}
			}
		}
	}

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
		HolyFxClient.emit("blood_sparks", at);
		int n = (int) (2 + size * 2);
		for (int i = 0; i < n; i++) {
			double a = r.nextDouble() * Math.PI * 2;
			w.addParticle(ParticleTypes.SMOKE, at.x + Math.cos(a) * 0.3, at.y + r.nextDouble() * 0.6, at.z + Math.sin(a) * 0.3, Math.cos(a) * 0.04, 0.02, Math.sin(a) * 0.04);
		}
		HolyFxClient.flash(at, 3 + size * 2, 0.8f, 10, R, G, B);
	}

	/** Pose keyframe effects for the vampire (particle keyframes in animations/player_rig.animation.json). */
	public static void keyframe(Level w, String effect, Vec3 at) {
		switch (effect) {
			case "blood" -> { HolyFxClient.emit("blood_sparks", at); HolyFxClient.flash(at, 3, 1f, 6, R, G, B); }
			case "drops" -> HolyFxClient.emit("blood_drops", at);
			case "mist" -> { HolyFxClient.emit("blood_mist", at); HolyFxClient.flash(at, 4, 0.8f, 10, R, G, B); }
			default -> {}
		}
	}
}
