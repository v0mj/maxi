package com.maxi.paths.light;

import io.wispforest.owo.particles.systems.ParticleSystem;
import io.wispforest.owo.particles.systems.ParticleSystemController;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Light particle effects as oωo particle systems: the server sends one small packet per effect,
 * every nearby client builds the whole burst itself (handlers in client LightFxClient).
 */
public final class LightFx {
	private LightFx() {}

	public static final ParticleSystemController CONTROLLER = new ParticleSystemController(ResourceLocation.fromNamespaceAndPath("maxi", "light_fx"));

	/** Where light explodes: white-hot core, gold sparks in all directions, a flat shock ring. */
	public record Burst(float radius) {}
	/** A blade or kick connecting: a quick flare and sparks thrown away from the caster. */
	public record Hit(float dx, float dy, float dz) {}
	/** Healing light: motes rising in a ring and a soft column. */
	public record Rise(float radius) {}

	public static final ParticleSystem<Burst> BURST = CONTROLLER.registerDeferred(Burst.class);
	public static final ParticleSystem<Hit> HIT = CONTROLLER.registerDeferred(Hit.class);
	public static final ParticleSystem<Rise> RISE = CONTROLLER.registerDeferred(Rise.class);

	/** Loads the class so the systems register on both sides at mod init. */
	public static void init() {}

	public static void burst(ServerLevel l, Vec3 at, float radius) { BURST.spawn(l, at, new Burst(radius)); }

	public static void hit(ServerLevel l, Vec3 at, Vec3 away) {
		Vec3 d = away.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : away.normalize();
		HIT.spawn(l, at, new Hit((float) d.x, (float) d.y, (float) d.z));
	}

	public static void rise(ServerLevel l, Vec3 at, float radius) { RISE.spawn(l, at, new Rise(radius)); }
}
