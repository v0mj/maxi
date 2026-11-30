package com.maxi.paths.nature;

import io.wispforest.owo.particles.systems.ParticleSystem;
import io.wispforest.owo.particles.systems.ParticleSystemController;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Druid effect events as oωo particle systems; clients build them (Quasar + Veil light: NatureFxClient). */
public final class NatureFx {
	private NatureFx() {}

	public static final ParticleSystemController CONTROLLER = new ParticleSystemController(ResourceLocation.fromNamespaceAndPath("maxi", "nature_fx"));

	/** Leaves, splinters and dust bursting from the ground or a hit. */
	public record Burst(float size) {}
	/** Healing: petals and green motes rising round someone. */
	public record Heal(float size) {}

	public static final ParticleSystem<Burst> BURST = CONTROLLER.registerDeferred(Burst.class);
	public static final ParticleSystem<Heal> HEAL = CONTROLLER.registerDeferred(Heal.class);

	public static void init() {}

	public static void burst(ServerLevel l, Vec3 at, float size) { BURST.spawn(l, at, new Burst(size)); }
	public static void heal(ServerLevel l, Vec3 at, float size) { HEAL.spawn(l, at, new Heal(size)); }
}
