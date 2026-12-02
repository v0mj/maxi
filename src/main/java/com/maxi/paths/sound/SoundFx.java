package com.maxi.paths.sound;

import io.wispforest.owo.particles.systems.ParticleSystem;
import io.wispforest.owo.particles.systems.ParticleSystemController;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Sound effect events as oωo particle systems (like TimeFx): one small packet per event, every nearby client builds the
 * Quasar particles and the Veil light flash itself (client SoundFxClient). The direction (a unit vector, or zero) orients
 * the directional ones.
 */
public final class SoundFx {
	private SoundFx() {}

	/** CHARGE: sound gathering at the hand (motes drawn inward). RELEASE: the boom leaving the hand (a flash and a ring of
	 *  pressure along dir). IMPACT: a sonic impact (shockwave along dir, size ~ radius). PUNCH: the vibrating fist landing
	 *  (tight bright rings, a pressure puff, size ~ radius). CAGE_FORM / CAGE_COLLAPSE: the prison rising / breaking (size =
	 *  radius). BREAK: the frequency pulse (a sharp spherical shell, size = radius). QUAKE: one quake wave front passing
	 *  (size = its radius). OVERLORD: the transformation (a tall column of rings, then a wide shell). PARRY: a blow caught in
	 *  Frequency Break's window (a hard white-cyan flash). TRAIL: the boom's wake while it flies (sparse distortion motes). */
	public static final int CHARGE = 0, RELEASE = 1, IMPACT = 2, PUNCH = 3, CAGE_FORM = 4, CAGE_COLLAPSE = 5, BREAK = 6, QUAKE = 7,
			OVERLORD = 8, PARRY = 9, TRAIL = 10;

	public static final ParticleSystemController CONTROLLER = new ParticleSystemController(ResourceLocation.fromNamespaceAndPath("maxi", "sound_fx"));

	/** One sound effect: type above, size ~ radius in blocks, direction (may be zero). */
	public record Burst(int type, float size, float dx, float dy, float dz) {}

	public static final ParticleSystem<Burst> BURST = CONTROLLER.registerDeferred(Burst.class);

	/** Loads the class so the system is registered on both sides at mod init. */
	public static void init() {}

	public static void send(ServerLevel l, int type, Vec3 at, float size) { send(l, type, at, size, Vec3.ZERO); }

	public static void send(ServerLevel l, int type, Vec3 at, float size, Vec3 dir) {
		BURST.spawn(l, at, new Burst(type, size, (float) dir.x, (float) dir.y, (float) dir.z));
	}
}
