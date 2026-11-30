package com.maxi.paths.blood;

import io.wispforest.owo.particles.systems.ParticleSystem;
import io.wispforest.owo.particles.systems.ParticleSystemController;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Vampire effect events as oωo particle systems; clients build them (Quasar + Veil light: BloodFxClient). */
public final class BloodFx {
	private BloodFx() {}

	public static final ParticleSystemController CONTROLLER = new ParticleSystemController(ResourceLocation.fromNamespaceAndPath("maxi", "blood_fx"));

	/** A hit: a spray of blood drops and red sparks. */
	public record Splash(float size) {}
	/** Life drunk: red motes rising round the vampire. */
	public record Drain(float size) {}
	/** A puff of dark mist and bats (dash, cloak, servants appearing). */
	public record Mist(float size) {}

	public static final ParticleSystem<Splash> SPLASH = CONTROLLER.registerDeferred(Splash.class);
	public static final ParticleSystem<Drain> DRAIN = CONTROLLER.registerDeferred(Drain.class);
	public static final ParticleSystem<Mist> MIST = CONTROLLER.registerDeferred(Mist.class);

	public static void init() {}

	public static void splash(ServerLevel l, Vec3 at, float size) { SPLASH.spawn(l, at, new Splash(size)); }
	public static void drain(ServerLevel l, Vec3 at, float size) { DRAIN.spawn(l, at, new Drain(size)); }
	public static void mist(ServerLevel l, Vec3 at, float size) { MIST.spawn(l, at, new Mist(size)); }
}
