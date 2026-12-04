package com.maxi.registry;

import com.maxi.Maxi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** Maxi's own sound events (assets/maxi/sounds.json): tuned picks of vanilla sounds with their own subtitles. */
public final class ModSounds {
	/** Bone path: ground tearing open under a pillar, prison or sentinel (deepslate, basalt, low). */
	public static final SoundEvent BONE_ERUPT = make("bone.erupt");
	/** Bone path: a bone structure cracking apart. */
	public static final SoundEvent BONE_CRACK = make("bone.crack");
	/** Bone path: the runes waking (low amethyst resonance). */
	public static final SoundEvent BONE_RUNE = make("bone.rune");
	/** Bone path: something summoned out of the bone (low trial spawner call). */
	public static final SoundEvent BONE_SUMMON = make("bone.summon");
	/** Life path: something big pushing out of the ground (rooted dirt, wood, hanging roots, low). */
	public static final SoundEvent LIFE_GROW = make("life.grow");
	/** Life path: leaves and blossoms unfurling (cherry and azalea leaves, high). */
	public static final SoundEvent LIFE_BLOOM = make("life.bloom");
	/** Life path: a heal landing (berry pick, soft leaves). */
	public static final SoundEvent LIFE_HEAL = make("life.heal");
	/** Life path: thorns and wood cracking (wood, bamboo, sweet berry bush, mid-low). */
	public static final SoundEvent LIFE_SNAP = make("life.snap");

	/** Wind path: a short burst of air (breeze wind burst, wind charge, breeze slide). */
	public static final SoundEvent WIND_GUST = make("wind.gust");
	/** Wind path: a fast swish (riptide high, attack sweep). */
	public static final SoundEvent WIND_WHOOSH = make("wind.whoosh");
	/** Wind path: the tornado's howl (breeze idle air and whirl, low). */
	public static final SoundEvent WIND_HOWL = make("wind.howl");
	/** Wind path: the air pulled out of a throat (drown hurt, bubble pop low). */
	public static final SoundEvent WIND_CHOKE = make("wind.choke");
	/** Wind path: a pressure blast (far explosion, breeze wind burst low), burst and Schallbruch. */
	public static final SoundEvent WIND_BOOM = make("wind.boom");
	/** Wind path: a secret awakens (bell resonance, breeze charge high). */
	public static final SoundEvent WIND_SECRET = make("wind.secret");
	/** Wind path: far thunder, pitched up (Sturmkrone). */
	public static final SoundEvent WIND_THUNDER = make("wind.thunder");

	private ModSounds() {}

	private static SoundEvent make(String id) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, Maxi.id(id), SoundEvent.createVariableRangeEvent(Maxi.id(id)));
	}

	public static void init() {}
}
