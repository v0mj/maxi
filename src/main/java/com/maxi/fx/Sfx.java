package com.maxi.fx;

import com.maxi.magic.Scheduler;
import com.maxi.registry.ModSounds;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Layered vanilla sound: a Maxi sound event (a weighted pool in sounds.json) plus a few extra vanilla sounds on top,
 * some of them a few ticks late as a tail. No audio files. The layers of each event are in {@link #LAYERS}; they only
 * join a loud call (minVol), and not more often than every few ticks, so quiet or rapid repeats stay one voice.
 */
public final class Sfx {
	/** One extra sound. vol and pitch are factors of the call's; delay in ticks (server only, a client plays it at once); minVol: call volume needed. */
	public record Layer(SoundEvent sound, float vol, float pitch, int delay, float minVol) {}

	private static Layer l(SoundEvent s, float vol, float pitch, int delay, float minVol) { return new Layer(s, vol, pitch, delay, minVol); }
	private static Layer l(Holder<SoundEvent> s, float vol, float pitch, int delay, float minVol) { return new Layer(s.value(), vol, pitch, delay, minVol); }

	private static final Map<SoundEvent, List<Layer>> LAYERS = new HashMap<>();
	private static final Map<SoundEvent, Long> LAST_SERVER = new HashMap<>(), LAST_LOCAL = new HashMap<>();
	/** The same event is layered at most this often (ticks): a sound played every tick is not a wall of voices. */
	private static final int GAP = 4;

	static {
		// Bone: rock and bone
		LAYERS.put(ModSounds.BONE_ERUPT, List.of(
				l(SoundEvents.DEEPSLATE_BRICKS_BREAK, 0.7f, 0.5f, 2, 0.8f),
				l(SoundEvents.GRAVEL_BREAK, 0.6f, 0.55f, 3, 0.8f),
				l(SoundEvents.MACE_SMASH_GROUND, 0.45f, 0.9f, 0, 1.0f)));
		LAYERS.put(ModSounds.BONE_CRACK, List.of(
				l(SoundEvents.GRAVEL_BREAK, 0.55f, 1.2f, 2, 0.8f),
				l(SoundEvents.SKELETON_STEP, 0.6f, 1.5f, 3, 0.8f)));
		LAYERS.put(ModSounds.BONE_RUNE, List.of(
				l(SoundEvents.SCULK_CLICKING, 0.5f, 0.7f, 0, 0.9f),
				l(SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 0.5f, 3, 0.9f)));
		LAYERS.put(ModSounds.BONE_SUMMON, List.of(
				l(SoundEvents.WITHER_SKELETON_AMBIENT, 0.5f, 0.6f, 3, 0.8f),
				l(SoundEvents.TRIAL_SPAWNER_OMINOUS_ACTIVATE, 0.35f, 1.2f, 4, 1.0f)));

		// Life: soil, leaves, wood
		LAYERS.put(ModSounds.LIFE_GROW, List.of(
				l(SoundEvents.WOOD_BREAK, 0.7f, 0.6f, 0, 0.9f),
				l(SoundEvents.MOSS_BREAK, 0.8f, 0.7f, 2, 0.9f),
				l(SoundEvents.AZALEA_LEAVES_BREAK, 0.5f, 1.1f, 4, 0.9f)));
		LAYERS.put(ModSounds.LIFE_BLOOM, List.of(
				l(SoundEvents.AMETHYST_BLOCK_CHIME, 0.22f, 2.0f, 2, 1.0f),
				l(SoundEvents.SPORE_BLOSSOM_BREAK, 0.6f, 1.3f, 0, 1.0f),
				l(SoundEvents.PINK_PETALS_BREAK, 0.55f, 1.2f, 3, 1.0f)));
		LAYERS.put(ModSounds.LIFE_HEAL, List.of(
				l(SoundEvents.AMETHYST_BLOCK_CHIME, 0.3f, 1.7f, 0, 1.0f),
				l(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.12f, 1.7f, 3, 1.0f)));
		LAYERS.put(ModSounds.LIFE_SNAP, List.of(
				l(SoundEvents.WOOD_BREAK, 0.6f, 0.9f, 1, 0.9f),
				l(SoundEvents.SWEET_BERRY_BUSH_BREAK, 0.5f, 0.8f, 2, 0.9f)));

		// Wind: air and a crack on the big ones
		LAYERS.put(ModSounds.WIND_GUST, List.of(
				l(SoundEvents.BREEZE_SLIDE, 0.5f, 1.4f, 2, 0.9f)));
		LAYERS.put(ModSounds.WIND_WHOOSH, List.of(
				l(SoundEvents.PHANTOM_SWOOP, 0.4f, 1.6f, 0, 0.9f)));
		LAYERS.put(ModSounds.WIND_HOWL, List.of(
				l(SoundEvents.BREEZE_INHALE, 0.6f, 0.65f, 0, 0.9f),
				l(SoundEvents.PHANTOM_AMBIENT, 0.35f, 0.5f, 4, 1.1f)));
		LAYERS.put(ModSounds.WIND_CHOKE, List.of(
				l(SoundEvents.BREEZE_INHALE, 0.4f, 1.4f, 0, 0.8f)));
		LAYERS.put(ModSounds.WIND_BOOM, List.of(
				l(SoundEvents.MACE_SMASH_GROUND, 0.5f, 0.8f, 0, 0.9f),
				l(SoundEvents.WARDEN_SONIC_BOOM, 0.3f, 1.4f, 0, 1.2f),
				l(SoundEvents.GENERIC_EXPLODE, 0.35f, 0.6f, 2, 0.9f),
				l(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.25f, 1.5f, 4, 1.2f)));
		LAYERS.put(ModSounds.WIND_SECRET, List.of(
				l(SoundEvents.BEACON_ACTIVATE, 0.4f, 1.6f, 0, 0.5f),
				l(SoundEvents.ENCHANTMENT_TABLE_USE, 0.6f, 1.3f, 2, 0.5f),
				l(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5f, 1.5f, 4, 0.5f)));
		LAYERS.put(ModSounds.WIND_THUNDER, List.of(
				l(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.35f, 0.85f, 3, 0.7f),
				l(SoundEvents.TRIDENT_THUNDER, 0.4f, 1.1f, 6, 1.0f)));

		// Zuendung: a boom with a crack on top; the Grossbombe a deep one, a lightning impact and a second rumble
		LAYERS.put(ModSounds.BOMB_MARK, List.of(
				l(SoundEvents.UI_BUTTON_CLICK, 0.35f, 1.6f, 0, 0.3f)));
		LAYERS.put(ModSounds.BOMB_FUSE, List.of(
				l(SoundEvents.FIRE_AMBIENT, 0.7f, 1.3f, 0, 0.3f)));
		LAYERS.put(ModSounds.BOMB_SMALL, List.of(
				l(SoundEvents.FIREWORK_ROCKET_BLAST, 0.6f, 1.0f, 0, 0.6f),
				l(SoundEvents.GENERIC_EXPLODE, 0.3f, 0.8f, 1, 1.5f)));
		LAYERS.put(ModSounds.BOMB_BIG, List.of(
				l(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6f, 0.9f, 0, 1.0f),
				l(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, 0.7f, 0.7f, 2, 1.0f),
				l(SoundEvents.GENERIC_EXPLODE, 0.5f, 0.5f, 7, 1.0f)));
		LAYERS.put(ModSounds.BOMB_BUBBLE, List.of(
				l(SoundEvents.PLAYER_SPLASH, 0.3f, 1.7f, 0, 0.5f)));
		LAYERS.put(ModSounds.BOMB_COIN, List.of(
				l(SoundEvents.ITEM_PICKUP, 0.5f, 1.4f, 0, 0.4f)));
		LAYERS.put(ModSounds.BOMB_LOOP, List.of(
				l(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.6f, 0.8f, 2, 0.5f)));
		LAYERS.put(ModSounds.BOMB_SECRET, List.of(
				l(SoundEvents.TNT_PRIMED, 0.6f, 0.6f, 0, 0.5f),
				l(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.4f, 1.2f, 4, 0.5f)));
	}

	private Sfx() {}

	/** A Maxi sound event with its layers, server side (everyone nearby hears it), source PLAYERS. */
	public static void play(ServerLevel l, Vec3 at, SoundEvent main, float vol, float pitch) {
		play(l, at.x, at.y, at.z, main, SoundSource.PLAYERS, vol, pitch);
	}

	public static void play(ServerLevel l, double x, double y, double z, SoundEvent main, SoundSource src, float vol, float pitch) {
		l.playSound(null, x, y, z, main, src, vol, pitch);
		List<Layer> layers = LAYERS.get(main);
		if (layers == null || !gate(LAST_SERVER, main, l.getGameTime(), layers, vol)) return;
		for (Layer ly : layers) {
			if (vol < ly.minVol) continue;
			float v = Math.min(4f, vol * ly.vol), p = clampPitch(pitch * ly.pitch * (0.94f + l.random.nextFloat() * 0.12f));
			if (ly.delay <= 0) l.playSound(null, x, y, z, ly.sound, src, v, p);
			else Scheduler.after(ly.delay, () -> l.playSound(null, x, y, z, ly.sound, src, v, p));
		}
	}

	/** Client side (entity ticks): the same sound and layers, only for the local player; layers play at once. */
	public static void playLocal(Level l, double x, double y, double z, SoundEvent main, SoundSource src, float vol, float pitch) {
		local(l, x, y, z, main, src, vol, pitch, false);
	}

	/** Client side, a deliberate animation keyframe: like playLocal, but the layers join at any volume. */
	public static void playKey(Level l, double x, double y, double z, SoundEvent main, SoundSource src, float vol, float pitch) {
		local(l, x, y, z, main, src, vol, pitch, true);
	}

	private static void local(Level l, double x, double y, double z, SoundEvent main, SoundSource src, float vol, float pitch, boolean any) {
		l.playLocalSound(x, y, z, main, src, vol, pitch, false);
		List<Layer> layers = LAYERS.get(main);
		if (layers == null || !gate(LAST_LOCAL, main, l.getGameTime(), layers, any ? 99f : vol)) return;
		for (Layer ly : layers) {
			if (!any && vol < ly.minVol) continue;
			l.playLocalSound(x, y, z, ly.sound, src, Math.min(4f, vol * ly.vol), clampPitch(pitch * ly.pitch * (0.94f + l.random.nextFloat() * 0.12f)), false);
		}
	}

	/** Any sound with explicit layers, server side, for one-off big moments that are not a Maxi event. */
	public static void layered(ServerLevel l, Vec3 at, SoundSource src, SoundEvent main, float vol, float pitch, Layer... extra) {
		l.playSound(null, at.x, at.y, at.z, main, src, vol, pitch);
		for (Layer ly : extra) {
			float v = Math.min(4f, vol * ly.vol), p = clampPitch(pitch * ly.pitch);
			if (ly.delay <= 0) l.playSound(null, at.x, at.y, at.z, ly.sound, src, v, p);
			else Scheduler.after(ly.delay, () -> l.playSound(null, at.x, at.y, at.z, ly.sound, src, v, p));
		}
	}

	public static Layer layer(SoundEvent s, float vol, float pitch, int delay) { return new Layer(s, vol, pitch, delay, 0f); }

	/** True when some layer fits this call's volume and the event was not layered a moment ago. */
	private static boolean gate(Map<SoundEvent, Long> last, SoundEvent e, long now, List<Layer> layers, float vol) {
		if (layers.stream().noneMatch(ly -> vol >= ly.minVol)) return false;
		Long prev = last.get(e);
		if (prev != null && now - prev < GAP && now >= prev) return false;
		last.put(e, now);
		return true;
	}

	private static float clampPitch(float p) { return Math.max(0.5f, Math.min(2.0f, p)); }
}
