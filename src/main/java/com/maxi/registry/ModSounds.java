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

	private ModSounds() {}

	private static SoundEvent make(String id) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, Maxi.id(id), SoundEvent.createVariableRangeEvent(Maxi.id(id)));
	}

	public static void init() {}
}
