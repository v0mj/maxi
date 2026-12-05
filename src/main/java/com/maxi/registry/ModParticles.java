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
	/** Life path: a leaf that tumbles and falls slowly, swaying (world-lit, colour = tint, white keeps the paint). */
	public static final ParticleType<GlowOptions> LIFE_LEAF = make("life_leaf");
	/** Life path: a pale petal that drifts off sideways as it sinks (world-lit, colour = tint). */
	public static final ParticleType<GlowOptions> LIFE_PETAL = make("life_petal");
	/** Life path: a pollen mote that rises slowly and glows (additive, full bright, colour = tint, gravity < 0 rises). */
	public static final ParticleType<GlowOptions> LIFE_POLLEN = make("life_pollen");
	/** Life path: a bark splinter that flies off briefly and falls fast (world-lit, colour = tint). */
	public static final ParticleType<GlowOptions> LIFE_SPLINTER = make("life_splinter");

	/** Wind path: a thin curved air thread that curls and fades (translucent, full bright, colour = tint, gravity < 0 rises). */
	public static final ParticleType<GlowOptions> WIND_WISP = make("wind_wisp");
	/** Wind path: a jade leaf caught in the wind, tumbling along its velocity (world-lit, colour = tint, white keeps the paint). */
	public static final ParticleType<GlowOptions> WIND_LEAF = make("wind_leaf");
	/** Wind path: a soft air ball that expands and fades (translucent, colour = tint). */
	public static final ParticleType<GlowOptions> WIND_PUFF = make("wind_puff");
	/** Wind path: a flat ring that expands to size blocks radius; the velocity is its facing normal, it does not move (additive). */
	public static final ParticleType<GlowOptions> WIND_RING = make("wind_ring");
	/** Bomb path: the tiny pixel bomb over a marked target, seen only by the one who marked it (client/fx/BombMarksClient). */
	public static final ParticleType<GlowOptions> BOMB_MARK = make("bomb_mark");

	private ModParticles() {}

	private static ParticleType<GlowOptions> make(String id) {
		ParticleType<GlowOptions> t = FabricParticleTypes.complex(true, GlowOptions::codec, type -> GlowOptions.stream(type));
		return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Maxi.id(id), t);
	}

	public static void init() {}
}
