package com.maxi.magic;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.*;

/** Everything magical about one player. Server-authoritative; the client holds a synced copy. */
public class MagicData {
	public static final Codec<MagicData> CODEC = CompoundTag.CODEC.xmap(MagicData::load, MagicData::save);

	public final List<PathType> paths = new ArrayList<>();
	public final EnumMap<PathType, Integer> xp = new EnumMap<>(PathType.class);
	public final EnumMap<PathType, Integer> level = new EnumMap<>(PathType.class);
	public final EnumMap<PathType, Integer> points = new EnumMap<>(PathType.class);
	public final Set<String> unlocked = new HashSet<>();
	public final String[] bar = new String[5];
	public final Map<String, Long> cooldowns = new HashMap<>();
	public float stamina = 100;
	public float blood = 0;
	public int souls = 0;
	/** Alchemist: the element the next vial (and elixir) carries, 0 acid, 1 flame, 2 frost, 3 volatile; synced for the HUD. */
	public int element;
	public float reagents = 0;
	public float sap = 0;
	public float chronos = 0;
	public float light = 0;
	public float essence = 0;
	/** Zuendung (Fate path): Pulver (powder), the cost of every bomb skill. */
	public float powder = 0;
	/** Zuendung: Hitze (heat, 0..100), not a cost: explosions build it, it sinks after 6 s without one. */
	public float heat = 0;
	/** Zuendung: heat reached 100, the next skill explosion is a Grossbombe (synced for the HUD). */
	public boolean bigReady;
	/** Mirror: Quecksilber (mercury, Hg). */
	public float mercury = 0;
	/** Wind: Atem (breath), the cost of every wind skill. */
	public float breath = 0;
	/** Wind: Schwung (momentum, 0..100), not a cost: speed builds it, standing still drains it. */
	public float momentum = 0;
	/** Wind: momentum reached 100, the next wind skill is cast as its storm version (synced for the HUD). */
	public boolean stormReady;
	/** Wind: ticks in a row momentum has been held at 100 (the deed that awakens Schallbruch). */
	public int momentumFullTicks;
	public long foresightUntil;
	public boolean secondHeart;
	/** A path this player walked was taken out of the mod (Sound, Illusion): a blank grimoire is owed (MagicServer gives it). */
	public boolean lostPath;
	/** The Handbook of the Paths was handed out (once per player, kept on death). */
	public boolean handbookGiven;
	public int minionMode; // 0 follow, 1 attack, 2 stay
	public int minionCount; // synced for the HUD
	public int orbitCount;  // synced for the HUD
	public long lichVeilReady;
	// short-lived skill states (game time until which they are active)
	public long stoneSkinUntil, magmaUntil, frenzyUntil, mistUntil, leapUntil, armorUntil;

	public transient boolean dirty = true;

	public boolean has(PathType p) { return paths.contains(p); }
	public boolean hybrid() { return paths.size() >= 2; }
	public boolean mastered() {
		for (PathType p : PathType.values()) if (unlocked.contains(Skills.masteryOf(p))) return true;
		return false;
	}
	public int level(PathType p) { return level.getOrDefault(p, 0); }
	public int xp(PathType p) { return xp.getOrDefault(p, 0); }
	public int points(PathType p) { return points.getOrDefault(p, 0); }

	/** Skill points the Light skills removed in 0.8.0 had cost (the first skill and the secrets were free). */
	private static final Map<String, Integer> OLD_LIGHT = Map.ofEntries(
			Map.entry("light_ray", 0), Map.entry("light_flash", 1), Map.entry("light_dash", 1), Map.entry("light_prism", 2),
			Map.entry("light_mirror", 2), Map.entry("light_lance", 2), Map.entry("light_dawn", 3), Map.entry("light_beam", 3),
			Map.entry("light_p_bounce", 2), Map.entry("light_sun", 5), Map.entry("light_flight", 2),
			Map.entry("light_halo", 0), Map.entry("light_veil", 0));

	/** Skill points the Nature skills removed in 0.9.0 had cost. */
	private static final Map<String, Integer> OLD_NATURE = Map.ofEntries(
			Map.entry("nature_vines", 0), Map.entry("nature_hand", 1), Map.entry("nature_thorns", 1), Map.entry("nature_roots", 2),
			Map.entry("nature_bloom", 2), Map.entry("nature_spores", 2), Map.entry("nature_bark", 3), Map.entry("nature_overgrowth", 3),
			Map.entry("nature_p_grip", 2), Map.entry("nature_p_thorns", 2), Map.entry("nature_titan", 5),
			Map.entry("nature_bees", 0), Map.entry("nature_pollen", 0), Map.entry("nature_grasshand", 0));

	/** Skill points the Blood skills removed in 0.12.0 had cost (by their tree slots; the first skill and the secrets were free). */
	private static final Map<String, Integer> OLD_BLOOD = Map.ofEntries(
			Map.entry("blood_slash", 0), Map.entry("blood_siphon", 1), Map.entry("blood_lance", 1), Map.entry("blood_shield", 2),
			Map.entry("blood_bind", 2), Map.entry("blood_mist", 2), Map.entry("blood_frenzy", 3), Map.entry("blood_hemorrhage", 3),
			Map.entry("blood_p_range", 2), Map.entry("blood_exsanguinate", 5), Map.entry("blood_geyser", 0), Map.entry("blood_heartsight", 0));

	/** The misfortune Fate's skills, gone with the bomb path (Zuendung): the points they had cost come back (fate_send was free). */
	private static final Map<String, Integer> OLD_FATE = Map.ofEntries(Map.entry("fate_send", 0), Map.entry("fate_swap", 1), Map.entry("fate_p_cap1", 1),
			Map.entry("fate_trip", 1), Map.entry("fate_possess", 2), Map.entry("fate_p_gaze", 2), Map.entry("fate_p_regen", 2), Map.entry("fate_burden", 2),
			Map.entry("fate_dread", 2), Map.entry("fate_reckoning", 3), Map.entry("fate_p_luck", 2), Map.entry("fate_stray", 3), Map.entry("fate_p_ward", 3),
			Map.entry("fate_p_cap2", 3), Map.entry("fate_inevitable", 5));

	/** Water's skills, gone with the path in 0.30.0 (the Alchemist took its place): the points they had cost come back. */
	private static final Map<String, Integer> OLD_WATER = Map.ofEntries(Map.entry("water_draw", 0), Map.entry("water_bolt", 1), Map.entry("water_whip", 1),
			Map.entry("water_p_cap1", 1), Map.entry("water_wave", 2), Map.entry("water_bubble", 2), Map.entry("water_p_range", 2), Map.entry("water_heal", 2),
			Map.entry("water_p_orbs", 2), Map.entry("water_whirlpool", 3), Map.entry("water_p_regen", 2), Map.entry("water_tide", 3), Map.entry("water_p_cap2", 3),
			Map.entry("water_p_power", 3), Map.entry("water_tsunami", 5), Map.entry("water_ice", 0), Map.entry("water_steam", 0));

	/** Ids of paths that were in the mod and taken out again (their saved progress, skills and points are dropped; the player gets a blank grimoire to choose again). */
	private static final List<String> REMOVED_PATHS = List.of("sound", "illusion", "shadow", "decay");

	/** A remade path (Light 0.8.0, Nature 0.9.0): drop its old skills, give their points back, unlock the new first skill. */
	private void migrateRemoved(PathType path, Map<String, Integer> old) {
		int refund = 0;
		boolean found = false;
		for (Iterator<String> it = unlocked.iterator(); it.hasNext(); ) {
			String s = it.next();
			Integer cost = old.get(s);
			if (cost != null && Skills.node(s) == null) { refund += cost; found = true; it.remove(); }
		}
		if (found) {
			points.merge(path, refund, Integer::sum);
			if (has(path)) unlocked.add(Skills.firstOf(path));
			dirty = true;
		}
		for (int i = 0; i < 5; i++) if (bar[i] != null && Skills.node(bar[i]) == null) { bar[i] = null; dirty = true; }
	}

	/** Steep curve: level 10 is roughly an hour of fighting, mastery (25) many hours. */
	public static int xpNeeded(int level) { return com.maxi.Config.xpNeeded(level); }

	public float maxStamina() {
		float m = (float) com.maxi.Config.dmg("earth_stamina_max");
		if (unlocked.contains("earth_p_stamina1")) m += (float) com.maxi.Config.dmg("earth_stamina_upgrade_1");
		if (unlocked.contains("earth_p_stamina2")) m += (float) com.maxi.Config.dmg("earth_stamina_upgrade_2");
		return m;
	}
	public float staminaRegen() { return unlocked.contains("earth_p_regen") ? (float) com.maxi.Config.dmg("earth_stamina_regen_per_tick_upgraded") : (float) com.maxi.Config.dmg("earth_stamina_regen_per_tick"); }
	public int orbitCap() {
		int c = (int) com.maxi.Config.dmg("earth_orbit_blocks");
		if (unlocked.contains("earth_p_orbit1")) c += (int) com.maxi.Config.dmg("earth_orbit_upgrade_1");
		if (unlocked.contains("earth_p_orbit2")) c += (int) com.maxi.Config.dmg("earth_orbit_upgrade_2");
		return c;
	}
	public float maxBlood() {
		float m = (float) com.maxi.Config.dmg("blood_max");
		if (unlocked.contains("blood_p_pool1")) m += (float) com.maxi.Config.dmg("blood_upgrade_1");
		if (unlocked.contains("blood_p_pool2")) m += (float) com.maxi.Config.dmg("blood_upgrade_2");
		return secondHeart ? m * (float) com.maxi.Config.dmg("blood_second_heart_multiplier") : m;
	}
	public float maxReagents() {
		float m = (float) com.maxi.Config.dmg("alchemy_reagents_max");
		if (unlocked.contains("alchemy_p_cap1")) m += (float) com.maxi.Config.dmg("alchemy_reagents_upgrade_1");
		if (unlocked.contains("alchemy_p_cap2")) m += (float) com.maxi.Config.dmg("alchemy_reagents_upgrade_2");
		return m;
	}
	public float maxChronos() {
		float m = (float) com.maxi.Config.dmg("time_chronos_max");
		if (unlocked.contains("time_p_cap1")) m += (float) com.maxi.Config.dmg("time_chronos_upgrade_1");
		if (unlocked.contains("time_p_cap2")) m += (float) com.maxi.Config.dmg("time_chronos_upgrade_2");
		return m;
	}

	public float maxLight() {
		float m = (float) com.maxi.Config.dmg("light_max");
		if (unlocked.contains("light_p_cap1")) m += (float) com.maxi.Config.dmg("light_upgrade_1");
		if (unlocked.contains("light_p_cap2")) m += (float) com.maxi.Config.dmg("light_upgrade_2");
		return m;
	}

	public float maxEssence() {
		float m = (float) com.maxi.Config.dmg("bone_essence_max");
		if (unlocked.contains("bone_p_cap1")) m += (float) com.maxi.Config.dmg("bone_essence_upgrade_1");
		if (unlocked.contains("bone_p_cap2")) m += (float) com.maxi.Config.dmg("bone_essence_upgrade_2");
		return m;
	}

	public float maxPowder() {
		float m = (float) com.maxi.Config.dmg("fate_powder_max");
		if (unlocked.contains("fate_p_powder")) m += (float) com.maxi.Config.dmg("fate_powder_upgrade");
		return m;
	}

	public float maxHeat() { return (float) com.maxi.Config.dmg("fate_heat_max"); }

	public float maxMercury() {
		float m = (float) com.maxi.Config.dmg("mirror_mercury_max");
		if (unlocked.contains("mirror_p_cap1")) m += (float) com.maxi.Config.dmg("mirror_mercury_upgrade_1");
		if (unlocked.contains("mirror_p_cap2")) m += (float) com.maxi.Config.dmg("mirror_mercury_upgrade_2");
		return m;
	}

	public float maxBreath() {
		float m = (float) com.maxi.Config.dmg("wind_breath_max");
		if (unlocked.contains("wind_p_cap")) m += (float) com.maxi.Config.dmg("wind_breath_upgrade");
		return m;
	}

	public float maxMomentum() { return (float) com.maxi.Config.dmg("wind_momentum_max"); }

	public float maxSap() {
		float m = (float) com.maxi.Config.dmg("nature_sap_max");
		if (unlocked.contains("nature_p_cap1")) m += (float) com.maxi.Config.dmg("nature_sap_upgrade_1");
		if (unlocked.contains("nature_p_cap2")) m += (float) com.maxi.Config.dmg("nature_sap_upgrade_2");
		return m;
	}
	public int maxSouls() { return unlocked.contains("necro_p_souls") ? (int) com.maxi.Config.dmg("necro_souls_max_upgraded") : (int) com.maxi.Config.dmg("necro_souls_max"); }
	public int minionCap() {
		int c = (int) com.maxi.Config.dmg("necro_minions_base");
		if (unlocked.contains("necro_p_minion1")) c += (int) com.maxi.Config.dmg("necro_minions_upgrade_1");
		if (unlocked.contains("necro_p_minion2")) c += (int) com.maxi.Config.dmg("necro_minions_upgrade_2");
		return c;
	}
	public float power(PathType p) {
		return switch (p) {
			case EARTH -> unlocked.contains("earth_p_power") ? (float) com.maxi.Config.dmg("earth_power_passive_multiplier") : 1f;
			case BLOOD -> unlocked.contains("blood_p_power") ? (float) com.maxi.Config.dmg("blood_power_passive_multiplier") : 1f;
			case NECRO -> unlocked.contains("necro_p_power") ? (float) com.maxi.Config.dmg("necro_power_passive_multiplier") : 1f;
			case ALCHEMY -> unlocked.contains("alchemy_p_power") ? (float) com.maxi.Config.dmg("alchemy_power_passive_multiplier") : 1f;
			case NATURE -> unlocked.contains("nature_p_power") ? (float) com.maxi.Config.dmg("nature_power_passive_multiplier") : 1f;
			case TIME -> unlocked.contains("time_p_power") ? (float) com.maxi.Config.dmg("time_power_passive_multiplier") : 1f;
			case LIGHT -> unlocked.contains("light_p_power") ? (float) com.maxi.Config.dmg("light_power_passive_multiplier") : 1f;
			case BONE -> unlocked.contains("bone_p_power") ? (float) com.maxi.Config.dmg("bone_power_passive_multiplier") : 1f;
			case FATE -> unlocked.contains("fate_p_master") ? (float) com.maxi.Config.dmg("fate_master_multiplier") : 1f; // Sprengmeister
			case MIRROR -> 1f; // Mirror has no power passive: its strength is what you throw back
			case WIND -> unlocked.contains("wind_p_power") ? (float) com.maxi.Config.dmg("wind_power_passive_multiplier") : 1f;
		};
	}

	public void resetPaths() {
		paths.clear(); xp.clear(); level.clear(); points.clear();
		Set<String> keep = new HashSet<>();
		for (String s : unlocked) { SkillNode n = Skills.node(s); if (n != null && n.kind() == SkillNode.Kind.SECRET) keep.add(s); }
		unlocked.clear(); unlocked.addAll(keep);
		Arrays.fill(bar, null);
		cooldowns.clear();
		stamina = 100; blood = 0; souls = 0; reagents = 0; sap = 0; chronos = 0; light = 0; essence = 0; powder = 0; heat = 0; bigReady = false; mercury = 0;
		breath = 0; momentum = 0; stormReady = false; momentumFullTicks = 0;
		dirty = true;
	}

	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		ListTag ps = new ListTag();
		for (PathType p : paths) ps.add(StringTag.valueOf(p.id));
		t.put("paths", ps);
		CompoundTag prog = new CompoundTag();
		for (PathType p : PathType.values()) {
			CompoundTag c = new CompoundTag();
			c.putInt("xp", xp(p)); c.putInt("lvl", level(p)); c.putInt("pts", points(p));
			prog.put(p.id, c);
		}
		t.put("prog", prog);
		ListTag un = new ListTag();
		for (String s : unlocked) un.add(StringTag.valueOf(s));
		t.put("unlocked", un);
		CompoundTag b = new CompoundTag();
		for (int i = 0; i < 5; i++) if (bar[i] != null) b.putString("s" + i, bar[i]);
		t.put("bar", b);
		CompoundTag cd = new CompoundTag();
		cooldowns.forEach(cd::putLong);
		t.put("cd", cd);
		t.putFloat("stamina", stamina);
		t.putFloat("blood", blood);
		t.putInt("souls", souls);
		t.putFloat("reagents", reagents);
		t.putInt("element", element);
		t.putFloat("sap", sap);
		t.putFloat("chronos", chronos);
		t.putFloat("light", light);
		t.putFloat("essence", essence);
		t.putFloat("powder", powder);
		t.putFloat("heat", heat);
		t.putBoolean("bigReady", bigReady);
		t.putFloat("mercury", mercury);
		t.putFloat("breath", breath);
		t.putFloat("momentum", momentum);
		t.putBoolean("storm", stormReady);
		t.putInt("momFull", momentumFullTicks);
		t.putLong("foresight", foresightUntil);
		t.putBoolean("heart2", secondHeart);
		t.putBoolean("lostPath", lostPath);
		t.putBoolean("handbook", handbookGiven);
		t.putInt("mmode", minionMode);
		t.putInt("mcount", minionCount);
		t.putInt("ocount", orbitCount);
		t.putLong("lich", lichVeilReady);
		t.putLong("skin", stoneSkinUntil);
		t.putLong("magma", magmaUntil);
		t.putLong("frenzy", frenzyUntil);
		t.putLong("mist", mistUntil);
		t.putLong("leap", leapUntil);
		t.putLong("armor", armorUntil);
		return t;
	}

	public static MagicData load(CompoundTag t) {
		MagicData d = new MagicData();
		d.loadInto(t);
		return d;
	}

	public void loadInto(CompoundTag t) {
		paths.clear(); xp.clear(); level.clear(); points.clear(); unlocked.clear(); cooldowns.clear();
		Arrays.fill(bar, null);
		for (Tag e : t.getList("paths", Tag.TAG_STRING)) {
			PathType p = PathType.byId(e.getAsString());
			if (p != null) paths.add(p);
			// paths taken out of the mod again (Sound 0.28, Illusion 0.29, Shadow, Decay): the path is gone, a blank grimoire makes up for it
			else if (REMOVED_PATHS.contains(e.getAsString())) lostPath = true;
		}
		CompoundTag prog = t.getCompound("prog");
		for (PathType p : PathType.values()) {
			CompoundTag c = p == PathType.ALCHEMY && !prog.contains(p.id) ? prog.getCompound("water") : prog.getCompound(p.id);
			xp.put(p, c.getInt("xp")); level.put(p, c.getInt("lvl")); points.put(p, c.getInt("pts"));
		}
		for (Tag e : t.getList("unlocked", Tag.TAG_STRING)) {
			String id = e.getAsString();
			if (REMOVED_PATHS.stream().noneMatch(r -> id.startsWith(r + "_"))) unlocked.add(id);
		}
		CompoundTag b = t.getCompound("bar");
		for (int i = 0; i < 5; i++) bar[i] = b.contains("s" + i) ? b.getString("s" + i) : null;
		migrateRemoved(PathType.LIGHT, OLD_LIGHT);
		migrateRemoved(PathType.NATURE, OLD_NATURE);
		migrateRemoved(PathType.BLOOD, OLD_BLOOD);
		migrateRemoved(PathType.ALCHEMY, OLD_WATER);
		migrateRemoved(PathType.FATE, OLD_FATE); // the bomb path: once, the old ids are gone after it
		// Knall (fate_blast) became the bomb path's free first skill: walkers from before get it, on the bar if there is room
		if (has(PathType.FATE) && !unlocked.contains("fate_blast")) {
			unlocked.add("fate_blast");
			if (!Arrays.asList(bar).contains("fate_blast")) for (int i = 0; i < 5; i++) if (bar[i] == null) { bar[i] = "fate_blast"; break; }
			dirty = true;
		}
		CompoundTag cd = t.getCompound("cd");
		for (String k : cd.getAllKeys()) cooldowns.put(k, cd.getLong(k));
		stamina = t.contains("stamina") ? t.getFloat("stamina") : 100;
		blood = t.getFloat("blood");
		souls = t.getInt("souls");
		reagents = t.getFloat("reagents");
		element = t.getInt("element");
		sap = t.getFloat("sap");
		chronos = t.getFloat("chronos");
		light = t.getFloat("light");
		essence = t.getFloat("essence");
		powder = t.getFloat("powder");
		heat = t.getFloat("heat");
		bigReady = t.getBoolean("bigReady");
		mercury = t.getFloat("mercury");
		breath = t.getFloat("breath");
		momentum = t.getFloat("momentum");
		stormReady = t.getBoolean("storm");
		momentumFullTicks = t.getInt("momFull");
		foresightUntil = t.getLong("foresight");
		secondHeart = t.getBoolean("heart2");
		lostPath = lostPath || t.getBoolean("lostPath");
		handbookGiven = t.getBoolean("handbook");
		minionMode = t.getInt("mmode");
		minionCount = t.getInt("mcount");
		orbitCount = t.getInt("ocount");
		lichVeilReady = t.getLong("lich");
		stoneSkinUntil = t.getLong("skin");
		magmaUntil = t.getLong("magma");
		frenzyUntil = t.getLong("frenzy");
		mistUntil = t.getLong("mist");
		leapUntil = t.getLong("leap");
		armorUntil = t.getLong("armor");
	}
}
