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
	/** Time path: an angular glass sliver that drifts, tumbles and fades (docs/time-style.md). */
	public static final ParticleType<GlowOptions> TIME_SHARD = make("time_shard");
	/** Time path: a tiny forked crack spark (additive, colour = tint). */
	public static final ParticleType<GlowOptions> TIME_CRACKLE = make("time_crackle");
	/** Mirror path: a bead of liquid chrome that falls and splashes where it lands (size 1 = 6 cm across, colour = tint, 0xFFFFFF = pure chrome). */
	public static final ParticleType<GlowOptions> MERCURY_DROP = make("mercury_drop");
	/** Mirror path: a crown of chrome spikes with beads on their tips (size 1 = a crown about 25 cm across; it springs up, then sinks back). */
	public static final ParticleType<GlowOptions> MERCURY_SPLASH = make("mercury_splash");

	private ModParticles() {}

	private static ParticleType<GlowOptions> make(String id) {
		ParticleType<GlowOptions> t = FabricParticleTypes.complex(true, GlowOptions::codec, type -> GlowOptions.stream(type));
		return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Maxi.id(id), t);
	}

	public static void init() {}
}
