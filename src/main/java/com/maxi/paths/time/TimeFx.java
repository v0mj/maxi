package com.maxi.paths.time;

import io.wispforest.owo.particles.systems.ParticleSystem;
import io.wispforest.owo.particles.systems.ParticleSystemController;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Time effect events as oωo particle systems (like LightFx): one small packet per event, every nearby client builds
 * the Quasar particles and the Veil light itself (client TimeFxClient).
 */
public final class TimeFx {
	private TimeFx() {}

	/** CHIME: a small cast sparkle. BLAST: a shockwave of time (stop, echo). SHATTER: stasis breaking. SAND: grains of
	 *  ageing sand. BLINK: a skip through time (blink, rewind, dodge). RESUME: time running again after a stop. */
	public static final int CHIME = 0, BLAST = 1, SHATTER = 2, SAND = 3, BLINK = 4, RESUME = 5;

	public static final ParticleSystemController CONTROLLER = new ParticleSystemController(ResourceLocation.fromNamespaceAndPath("maxi", "time_fx"));

	/** One time effect: type above, size ~ radius in blocks. */
	public record Burst(int type, float size) {}

	public static final ParticleSystem<Burst> BURST = CONTROLLER.registerDeferred(Burst.class);

	/** Loads the class so the system is registered on both sides at mod init. */
	public static void init() {}

	public static void send(ServerLevel l, int type, Vec3 at, float size) { BURST.spawn(l, at, new Burst(type, size)); }
}
