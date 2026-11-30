package com.maxi.paths.light;

import io.wispforest.owo.particles.systems.ParticleSystem;
import io.wispforest.owo.particles.systems.ParticleSystemController;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Light effect events as oωo particle systems: one small packet per event; every nearby client
 * builds the effect itself (Quasar emitters, Veil point light, camera shake: client HolyFxClient).
 */
public final class LightFx {
	private LightFx() {}

	public static final ParticleSystemController CONTROLLER = new ParticleSystemController(ResourceLocation.fromNamespaceAndPath("maxi", "holy_fx"));

	/** A hammer blow or shockwave: dust, gold sparks, a flash of light. size ~ radius. */
	public record Impact(float size) {}
	/** The judgement pillar striking the ground. */
	public record Judge(float size) {}
	/** Holy light healing someone. */
	public record Heal(float size) {}

	public static final ParticleSystem<Impact> IMPACT = CONTROLLER.registerDeferred(Impact.class);
	public static final ParticleSystem<Judge> JUDGE = CONTROLLER.registerDeferred(Judge.class);
	public static final ParticleSystem<Heal> HEAL = CONTROLLER.registerDeferred(Heal.class);

	/** Loads the class so the systems are registered on both sides at mod init. */
	public static void init() {}

	public static void impact(ServerLevel l, Vec3 at, float size) { IMPACT.spawn(l, at, new Impact(size)); }
	public static void judge(ServerLevel l, Vec3 at, float size) { JUDGE.spawn(l, at, new Judge(size)); }
	public static void heal(ServerLevel l, Vec3 at, float size) { HEAL.spawn(l, at, new Heal(size)); }
}
