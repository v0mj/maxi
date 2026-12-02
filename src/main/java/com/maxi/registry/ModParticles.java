package com.maxi.registry;

import com.maxi.Maxi;
import com.maxi.fx.GlowOptions;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModParticles {
	/** Soft additive glow dot. */
	public static final ParticleType<GlowOptions> GLOW = make("glow");
	/** Small bright additive spark that stretches with speed. */
	public static final ParticleType<GlowOptions> SPARK = make("spark");
	/** Wispy additive soul flame. */
	public static final ParticleType<GlowOptions> SOUL = make("soul");
	/** Opaque-ish blood droplet (normal blending, so it reads as liquid, not light). */
	public static final ParticleType<GlowOptions> BLOOD = make("blood");
	/** Big soft additive ring/flash for impacts. */
	public static final ParticleType<GlowOptions> FLASH = make("flash");
	/** Bone path: a painted ivory splinter that tumbles, falls and settles (world-lit, colour = tint, white keeps the paint). */
	public static final ParticleType<GlowOptions> BONE_SHARD = make("bone_shard");
	/** Bone path: a small spectral mote that drifts up and fades (additive, colour = tint). */
	public static final ParticleType<GlowOptions> SPECTRAL = make("spectral");
	/** Decay path: a chunk of rot (flesh, fungus, bark, bone) that tumbles and settles (world-lit). */
	public static final ParticleType<GlowOptions> ROT_CHUNK = make("rot_chunk");
	/** Decay path: a toxic mote that rises and fades (additive, colour = tint). */
	public static final ParticleType<GlowOptions> TOXIC = make("toxic");
	/** Decay path: a pale spore that drifts slowly and sways (world-lit). */
	public static final ParticleType<GlowOptions> SPORE = make("spore");

	private ModParticles() {}

	private static ParticleType<GlowOptions> make(String id) {
		ParticleType<GlowOptions> t = FabricParticleTypes.complex(true, GlowOptions::codec, type -> GlowOptions.stream(type));
		return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Maxi.id(id), t);
	}

	public static void init() {}
}
