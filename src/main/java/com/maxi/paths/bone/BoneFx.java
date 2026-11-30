package com.maxi.paths.bone;

import io.wispforest.owo.particles.systems.ParticleSystem;
import io.wispforest.owo.particles.systems.ParticleSystemController;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Bone effect events as oωo particle systems (like LightFx): one small packet per event; every nearby client builds the
 * Quasar particles, the vanilla bone debris and the Veil light itself (client BoneFxClient).
 */
public final class BoneFx {
	private BoneFx() {}

	/** ERUPT: bone tearing out of the ground. SHATTER: bone breaking into splinters. CUT: a glaive cut landing.
	 *  SUMMON: bone gathering out of the air (armour, constructs). ESSENCE: marrow drawn into the caster.
	 *  CROWN: the sovereign's ascension. */
	public static final int ERUPT = 0, SHATTER = 1, CUT = 2, SUMMON = 3, ESSENCE = 4, CROWN = 5;

	public static final ParticleSystemController CONTROLLER = new ParticleSystemController(ResourceLocation.fromNamespaceAndPath("maxi", "bone_fx"));

	public record Burst(int type, float size) {}

	public static final ParticleSystem<Burst> BURST = CONTROLLER.registerDeferred(Burst.class);

	/** Loads the class so the system is registered on both sides at mod init. */
	public static void init() {}

	public static void send(ServerLevel l, int type, Vec3 at, float size) { BURST.spawn(l, at, new Burst(type, size)); }
}
