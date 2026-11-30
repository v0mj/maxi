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

	private ModParticles() {}

	private static ParticleType<GlowOptions> make(String id) {
		ParticleType<GlowOptions> t = FabricParticleTypes.complex(true, GlowOptions::codec, type -> GlowOptions.stream(type));
		return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Maxi.id(id), t);
	}

	public static void init() {}
}
