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

	/** Zuendung (bomb path): a primed mark (a high bell tick and a click). */
	public static final SoundEvent BOMB_MARK = make("bomb.mark");
	/** Zuendung: a short fuse hiss (TNT primed, fire), the Grossbombe charge is ready. */
	public static final SoundEvent BOMB_FUSE = make("bomb.fuse");
	/** Zuendung: a small or normal bomb (a high explosion and a firework crack). */
	public static final SoundEvent BOMB_SMALL = make("bomb.small");
	/** Zuendung: the Grossbombe (a low explosion, lightning impact, a far large firework, a second rumble). */
	public static final SoundEvent BOMB_BIG = make("bomb.big");
	/** Zuendung: the seeking bomb's skitter (silverfish steps, a hi-hat). */
	public static final SoundEvent BOMB_SEEKER = make("bomb.seeker");
	/** Zuendung: a bubble bomb (bubble pop, a high splash). */
	public static final SoundEvent BOMB_BUBBLE = make("bomb.bubble");
	/** Zuendung: the brass coin (chain hit high, item pickup). */
	public static final SoundEvent BOMB_COIN = make("bomb.coin");
	/** Zuendung: the time loop (beacon off, low; respawn anchor charge). */
	public static final SoundEvent BOMB_LOOP = make("bomb.loop");
	/** Zuendung: a hidden secret awakens (bell resonance, TNT primed low). */
	public static final SoundEvent BOMB_SECRET = make("bomb.secret");

	private ModSounds() {}

	private static SoundEvent make(String id) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, Maxi.id(id), SoundEvent.createVariableRangeEvent(Maxi.id(id)));
	}

	public static void init() {}
}
