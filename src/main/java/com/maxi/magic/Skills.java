package com.maxi.magic;

import com.maxi.paths.earth.EarthSkills;
import com.maxi.paths.necro.NecroSkills;

import java.util.*;

/** Registry of all skill-tree nodes and castable skills. */
public final class Skills {
	private static final Map<String, SkillNode> NODES = new LinkedHashMap<>();
	private static final Map<String, Skill> SKILLS = new HashMap<>();
	private static final EnumMap<PathType, List<SkillNode>> BY_PATH = new EnumMap<>(PathType.class);

	public static final int MASTERY_LEVEL = 25;

	private Skills() {}

	public static void init() {
		tree(PathType.EARTH,
				new String[]{"earth_grasp", "earth_shot", "earth_spike", "earth_barrage", "earth_skin", "earth_wall", "earth_leap", "earth_tremor"},
				new String[]{"earth_p_stamina1", "earth_p_orbit1", "earth_p_regen", "earth_p_stamina2", "earth_p_orbit2", "earth_p_power"},
				"earth_meteor", true, new String[]{"earth_magma", "earth_gravity"}, new boolean[]{true, true});
		bloodTree();
		tree(PathType.NECRO,
				new String[]{"necro_reap", "necro_raise", "necro_bolt", "necro_sacrifice", "necro_call", "necro_curse", "necro_cage", "necro_corpse_burst"},
				new String[]{"necro_p_minion1", "necro_p_souls", "necro_p_harvest", "necro_p_minionhp", "necro_p_minion2", "necro_p_power"},
				"necro_bossraise", false, new String[]{"necro_soulstorm", "necro_lichveil"}, new boolean[]{true, false});
		tree(PathType.WATER,
				new String[]{"water_draw", "water_bolt", "water_whip", "water_wave", "water_bubble", "water_heal", "water_whirlpool", "water_tide"},
				new String[]{"water_p_cap1", "water_p_range", "water_p_regen", "water_p_orbs", "water_p_cap2", "water_p_power"},
				"water_tsunami", true, new String[]{"water_ice", "water_steam"}, new boolean[]{true, true});
		natureTree();
		tree(PathType.TIME,
				new String[]{"time_slow", "time_rewind", "time_haste", "time_blink", "time_echo", "time_foresight", "time_age", "time_stasis"},
				new String[]{"time_p_cap1", "time_p_haste", "time_p_regen", "time_p_rewind", "time_p_cap2", "time_p_power"},
				"time_stop", true, new String[]{"time_accelerate", "time_dilation"}, new boolean[]{true, true});
		lightTree();
		boneTree();
		decayTree();
		illusionTree();
		EarthSkills.register();
		com.maxi.paths.light.Paladin.register();
		com.maxi.paths.time.TimeSkills.register();
		com.maxi.paths.water.WaterSkills.register();
		com.maxi.paths.nature.Druid.register();
		com.maxi.paths.blood.Vampire.register();
		NecroSkills.register();
		com.maxi.paths.bone.Ossuary.register();
		com.maxi.paths.decay.DecaySkills.register();
		com.maxi.paths.illusion.IllusionSkills.register();
	}

	/** Nature (druid): 5 spells, healing passives, mastery at the bottom, two secret scrolls. */
	private static void natureTree() {
		PathType p = PathType.NATURE;
		node("nature_root_grip", p, SkillNode.Kind.ACTIVE, 3, 0, 1, 0, true);
		node("nature_blossom", p, SkillNode.Kind.ACTIVE, 1, 1, 1, 3, true, "nature_root_grip");
		node("nature_p_cap1", p, SkillNode.Kind.PASSIVE, 3, 1, 1, 3, false, "nature_root_grip");
		node("nature_thornwall", p, SkillNode.Kind.ACTIVE, 5, 1, 1, 3, true, "nature_root_grip");
		node("nature_p_heal", p, SkillNode.Kind.PASSIVE, 1, 2, 2, 7, false, "nature_blossom");
		node("nature_p_regen", p, SkillNode.Kind.PASSIVE, 3, 2, 2, 8, false, "nature_p_cap1");
		node("nature_giant", p, SkillNode.Kind.ACTIVE, 5, 2, 2, 7, true, "nature_thornwall");
		node("nature_lifetree", p, SkillNode.Kind.ACTIVE, 2, 3, 3, 12, true, "nature_p_heal", "nature_p_regen");
		node("nature_p_roots", p, SkillNode.Kind.PASSIVE, 5, 3, 2, 12, false, "nature_giant");
		node("nature_p_seeds", p, SkillNode.Kind.PASSIVE, 1, 4, 3, 17, false, "nature_lifetree");
		node("nature_p_cap2", p, SkillNode.Kind.PASSIVE, 3, 4, 3, 17, false, "nature_p_regen");
		node("nature_p_power", p, SkillNode.Kind.PASSIVE, 5, 4, 3, 19, false, "nature_p_roots");
		node("nature_grove", p, SkillNode.Kind.MASTERY, 3, 5, 5, MASTERY_LEVEL, true, "nature_lifetree");
		node("nature_rebirth", p, SkillNode.Kind.SECRET, 8, 1, 0, 0, true);
		node("nature_spring", p, SkillNode.Kind.SECRET, 8, 3, 0, 0, true);
	}

	/** Blood (vampire lord): 5 spells, drain passives, mastery at the bottom, two secret scrolls. */
	private static void bloodTree() {
		PathType p = PathType.BLOOD;
		node("blood_bats", p, SkillNode.Kind.ACTIVE, 3, 0, 1, 0, true);
		node("blood_drain", p, SkillNode.Kind.ACTIVE, 1, 1, 1, 3, true, "blood_bats");
		node("blood_p_pool1", p, SkillNode.Kind.PASSIVE, 3, 1, 1, 3, false, "blood_bats");
		node("blood_chains", p, SkillNode.Kind.ACTIVE, 5, 1, 1, 3, true, "blood_bats");
		node("blood_p_leech", p, SkillNode.Kind.PASSIVE, 1, 2, 2, 7, false, "blood_drain");
		node("blood_p_bleed", p, SkillNode.Kind.PASSIVE, 3, 2, 2, 8, false, "blood_p_pool1");
		node("blood_cloak", p, SkillNode.Kind.ACTIVE, 5, 2, 2, 7, true, "blood_chains");
		node("blood_moon", p, SkillNode.Kind.ACTIVE, 2, 3, 3, 12, true, "blood_p_leech", "blood_p_bleed");
		node("blood_p_crit", p, SkillNode.Kind.PASSIVE, 5, 3, 2, 12, false, "blood_cloak");
		node("blood_p_wave", p, SkillNode.Kind.PASSIVE, 1, 4, 3, 17, false, "blood_moon");
		node("blood_p_pool2", p, SkillNode.Kind.PASSIVE, 3, 4, 3, 17, false, "blood_p_bleed");
		node("blood_p_power", p, SkillNode.Kind.PASSIVE, 5, 4, 3, 19, false, "blood_p_crit");
		node("blood_lord", p, SkillNode.Kind.MASTERY, 3, 5, 5, MASTERY_LEVEL, true, "blood_moon");
		node("blood_servants", p, SkillNode.Kind.SECRET, 8, 1, 0, 0, true);
		node("blood_rain", p, SkillNode.Kind.SECRET, 8, 3, 0, 0, true);
	}

	/** Light (paladin): 5 spells, passives in the middle column and on the sides, mastery at the bottom, two secret scrolls. */
	private static void lightTree() {
		PathType p = PathType.LIGHT;
		node("light_leap", p, SkillNode.Kind.ACTIVE, 3, 0, 1, 0, true);
		node("light_consecrate", p, SkillNode.Kind.ACTIVE, 1, 1, 1, 3, true, "light_leap");
		node("light_p_cap1", p, SkillNode.Kind.PASSIVE, 3, 1, 1, 3, false, "light_leap");
		node("light_throw", p, SkillNode.Kind.ACTIVE, 5, 1, 1, 3, true, "light_leap");
		node("light_p_combo_heal", p, SkillNode.Kind.PASSIVE, 1, 2, 2, 7, false, "light_consecrate");
		node("light_p_regen", p, SkillNode.Kind.PASSIVE, 3, 2, 2, 8, false, "light_p_cap1");
		node("light_judgement", p, SkillNode.Kind.ACTIVE, 5, 2, 2, 7, true, "light_throw");
		node("light_bastion", p, SkillNode.Kind.ACTIVE, 2, 3, 3, 12, true, "light_consecrate", "light_p_regen");
		node("light_p_double", p, SkillNode.Kind.PASSIVE, 5, 3, 2, 12, false, "light_judgement");
		node("light_p_holy", p, SkillNode.Kind.PASSIVE, 1, 4, 3, 17, false, "light_p_combo_heal");
		node("light_p_cap2", p, SkillNode.Kind.PASSIVE, 3, 4, 3, 17, false, "light_p_regen");
		node("light_p_power", p, SkillNode.Kind.PASSIVE, 5, 4, 3, 19, false, "light_p_double");
		node("light_avatar", p, SkillNode.Kind.MASTERY, 3, 5, 5, MASTERY_LEVEL, true, "light_bastion");
		node("light_angelfall", p, SkillNode.Kind.SECRET, 8, 1, 0, 0, true);
		node("light_aegis", p, SkillNode.Kind.SECRET, 8, 3, 0, 0, true);
	}

	/** Bone: the spear first; storm and the marrow on the left, prison and armour on the right; the impaling row leads to the sovereign. */
	private static void boneTree() {
		PathType p = PathType.BONE;
		node("bone_spear", p, SkillNode.Kind.ACTIVE, 3, 0, 1, 0, true);
		node("bone_storm", p, SkillNode.Kind.ACTIVE, 1, 1, 1, 3, true, "bone_spear");
		node("bone_p_cap1", p, SkillNode.Kind.PASSIVE, 3, 1, 1, 3, false, "bone_spear");
		node("bone_prison", p, SkillNode.Kind.ACTIVE, 5, 1, 1, 3, true, "bone_spear");
		node("bone_p_marrow", p, SkillNode.Kind.PASSIVE, 1, 2, 2, 7, false, "bone_storm");
		node("bone_p_regen", p, SkillNode.Kind.PASSIVE, 3, 2, 2, 8, false, "bone_p_cap1");
		node("bone_armor", p, SkillNode.Kind.ACTIVE, 5, 2, 2, 7, true, "bone_prison");
		node("bone_impale", p, SkillNode.Kind.ACTIVE, 2, 3, 3, 12, true, "bone_p_marrow", "bone_p_regen");
		node("bone_p_splinter", p, SkillNode.Kind.PASSIVE, 5, 3, 2, 12, false, "bone_armor");
		node("bone_p_brittle", p, SkillNode.Kind.PASSIVE, 1, 4, 3, 17, false, "bone_p_marrow");
		node("bone_p_cap2", p, SkillNode.Kind.PASSIVE, 3, 4, 3, 17, false, "bone_p_regen");
		node("bone_p_power", p, SkillNode.Kind.PASSIVE, 5, 4, 3, 19, false, "bone_p_splinter");
		node("bone_sovereign", p, SkillNode.Kind.MASTERY, 3, 5, 5, MASTERY_LEVEL, true, "bone_impale");
		node("bone_wings", p, SkillNode.Kind.SECRET, 8, 1, 0, 0, true);
		node("bone_sentinel", p, SkillNode.Kind.SECRET, 8, 3, 0, 0, true);
	}

	/**
	 * Decay: Flesh Deterioration first. The left branch spreads the rot (Rotting Ground, Corrupted Roots, the aura, spreading,
	 * Withering Grasp), the right one cashes it in (Decomposition, Plague Cloud, faster decay, Collapse, the transformation);
	 * Entropy Wave joins them in the middle. The Final Decay at the bottom. No secrets.
	 */
	private static void decayTree() {
		PathType p = PathType.DECAY;
		node("decay_flesh", p, SkillNode.Kind.ACTIVE, 3, 0, 1, 0, true);
		node("decay_ground", p, SkillNode.Kind.ACTIVE, 1, 1, 1, 3, true, "decay_flesh");
		node("decay_p_cap1", p, SkillNode.Kind.PASSIVE, 3, 1, 1, 3, false, "decay_flesh");
		node("decay_decompose", p, SkillNode.Kind.ACTIVE, 5, 1, 1, 3, true, "decay_flesh");
		node("decay_p_aura", p, SkillNode.Kind.PASSIVE, 0, 2, 2, 7, false, "decay_ground");
		node("decay_roots", p, SkillNode.Kind.ACTIVE, 2, 2, 2, 7, true, "decay_ground");
		node("decay_p_regen", p, SkillNode.Kind.PASSIVE, 4, 2, 2, 8, false, "decay_p_cap1");
		node("decay_plague", p, SkillNode.Kind.ACTIVE, 6, 2, 2, 7, true, "decay_decompose");
		node("decay_p_spread", p, SkillNode.Kind.PASSIVE, 1, 3, 2, 12, false, "decay_p_aura", "decay_roots");
		node("decay_wave", p, SkillNode.Kind.ACTIVE, 3, 3, 3, 12, true, "decay_roots", "decay_p_regen", "decay_plague");
		node("decay_p_accel", p, SkillNode.Kind.PASSIVE, 5, 3, 2, 12, false, "decay_plague", "decay_p_regen");
		node("decay_transform", p, SkillNode.Kind.ACTIVE, 7, 3, 3, 12, true, "decay_plague");
		node("decay_p_aura2", p, SkillNode.Kind.PASSIVE, 0, 4, 3, 17, false, "decay_p_spread");
		node("decay_grasp", p, SkillNode.Kind.ACTIVE, 2, 4, 3, 17, true, "decay_wave", "decay_p_spread");
		node("decay_p_lasting", p, SkillNode.Kind.PASSIVE, 4, 4, 3, 17, false, "decay_p_accel");
		node("decay_collapse", p, SkillNode.Kind.ACTIVE, 6, 4, 3, 17, true, "decay_p_accel", "decay_transform");
		node("decay_p_resist", p, SkillNode.Kind.PASSIVE, 1, 5, 3, 19, false, "decay_p_aura2", "decay_grasp");
		node("decay_final", p, SkillNode.Kind.MASTERY, 3, 5, 5, MASTERY_LEVEL, true, "decay_grasp", "decay_collapse");
		node("decay_p_power", p, SkillNode.Kind.PASSIVE, 5, 5, 3, 19, false, "decay_p_lasting", "decay_collapse");
		node("decay_p_transform", p, SkillNode.Kind.PASSIVE, 7, 5, 3, 19, false, "decay_collapse", "decay_transform");
	}

	/**
	 * Illusion (Infinite Reflections): Mirror Doubles first. The left branch deceives in close combat (Phantom Step, Phantom
	 * Momentum, False Assault), the right one controls (Mirror Prison, Shattered Perception, Reality Misdirection); Perfect
	 * Replication and Deceptive Presence run down the middle, Endless Reflections joins both. Infinite Reflections at the bottom.
	 */
	private static void illusionTree() {
		PathType p = PathType.ILLUSION;
		node("illusion_doubles", p, SkillNode.Kind.ACTIVE, 3, 0, 1, 0, true);
		node("illusion_step", p, SkillNode.Kind.ACTIVE, 1, 1, 1, 3, true, "illusion_doubles");
		node("illusion_p_replication", p, SkillNode.Kind.PASSIVE, 3, 1, 1, 3, false, "illusion_doubles");
		node("illusion_prison", p, SkillNode.Kind.ACTIVE, 5, 1, 1, 3, true, "illusion_doubles");
		node("illusion_p_momentum", p, SkillNode.Kind.PASSIVE, 0, 2, 2, 7, false, "illusion_step");
		node("illusion_assault", p, SkillNode.Kind.ACTIVE, 2, 2, 2, 7, true, "illusion_step");
		node("illusion_p_presence", p, SkillNode.Kind.PASSIVE, 3, 2, 2, 8, false, "illusion_p_replication");
		node("illusion_p_shatter", p, SkillNode.Kind.PASSIVE, 5, 2, 2, 7, false, "illusion_prison");
		node("illusion_misdirect", p, SkillNode.Kind.ACTIVE, 4, 3, 3, 12, true, "illusion_p_presence", "illusion_p_shatter");
		node("illusion_p_endless", p, SkillNode.Kind.PASSIVE, 2, 4, 3, 17, false, "illusion_assault", "illusion_misdirect");
		node("illusion_infinite", p, SkillNode.Kind.MASTERY, 3, 5, 5, MASTERY_LEVEL, true, "illusion_assault", "illusion_misdirect");
	}

	/** Lays out one path: s1 at the top, two branches, mastery at the bottom, secrets in a side column. */
	private static void tree(PathType p, String[] s, String[] pa, String mastery, boolean masteryCastable, String[] secrets, boolean[] secretCastable) {
		node(s[0], p, SkillNode.Kind.ACTIVE, 3, 0, 1, 0, true);
		node(s[1], p, SkillNode.Kind.ACTIVE, 1, 1, 1, 3, true, s[0]);
		node(pa[0], p, SkillNode.Kind.PASSIVE, 3, 1, 1, 3, false, s[0]);
		node(s[2], p, SkillNode.Kind.ACTIVE, 5, 1, 1, 3, true, s[0]);
		node(s[3], p, SkillNode.Kind.ACTIVE, 0, 2, 2, 7, true, s[1]);
		node(s[4], p, SkillNode.Kind.ACTIVE, 2, 2, 2, 7, true, s[1]);
		node(pa[1], p, SkillNode.Kind.PASSIVE, 4, 2, 2, 8, false, pa[0]);
		node(s[5], p, SkillNode.Kind.ACTIVE, 6, 2, 2, 7, true, s[2]);
		node(pa[3], p, SkillNode.Kind.PASSIVE, 1, 3, 2, 12, false, s[3], s[4]);
		node(s[6], p, SkillNode.Kind.ACTIVE, 3, 3, 3, 12, true, s[4], pa[1], s[5]);
		node(pa[2], p, SkillNode.Kind.PASSIVE, 5, 3, 2, 12, false, s[5]);
		node(s[7], p, SkillNode.Kind.ACTIVE, 2, 4, 3, 17, true, s[6]);
		node(pa[4], p, SkillNode.Kind.PASSIVE, 4, 4, 3, 17, false, pa[1]);
		node(pa[5], p, SkillNode.Kind.PASSIVE, 6, 4, 3, 19, false, pa[2]);
		node(mastery, p, SkillNode.Kind.MASTERY, 3, 5, 5, MASTERY_LEVEL, masteryCastable, s[7]);
		node(secrets[0], p, SkillNode.Kind.SECRET, 8, 1, 0, 0, secretCastable[0]);
		node(secrets[1], p, SkillNode.Kind.SECRET, 8, 3, 0, 0, secretCastable[1]);
	}

	private static void node(String id, PathType p, SkillNode.Kind k, int col, int row, int cost, int minLevel, boolean castable, String... prereqs) {
		SkillNode n = new SkillNode(id, p, k, col, row, cost, minLevel, List.of(prereqs), castable);
		NODES.put(id, n);
		BY_PATH.computeIfAbsent(p, x -> new ArrayList<>()).add(n);
	}

	public static void skill(String id, float cost, int cooldown, Pose pose, int poseTicks, Skill.CastFn fn) {
		SkillNode n = NODES.get(id);
		if (n == null) throw new IllegalStateException("No tree node for skill " + id);
		SKILLS.put(id, new Skill(id, n.path(), cost, cooldown, pose, poseTicks, fn, null, 0));
	}

	/** A hold-to-channel skill: startCost is paid once, the channel pays its own upkeep. */
	public static void channel(String id, float startCost, int cooldown, Pose pose, int maxHold, Skill.ChannelFn fn) {
		SkillNode n = NODES.get(id);
		if (n == null) throw new IllegalStateException("No tree node for skill " + id);
		SKILLS.put(id, new Skill(id, n.path(), startCost, cooldown, pose, 12, (p, d, pw) -> true, fn, maxHold));
	}

	public static SkillNode node(String id) { return id == null ? null : NODES.get(id); }
	public static Skill get(String id) { return id == null ? null : SKILLS.get(id); }
	public static List<SkillNode> of(PathType p) { return BY_PATH.getOrDefault(p, List.of()); }
	public static Collection<SkillNode> all() { return NODES.values(); }

	public static String firstOf(PathType p) { return of(p).get(0).id(); }

	public static String masteryOf(PathType p) {
		return switch (p) {
			case EARTH -> "earth_meteor";
			case BLOOD -> "blood_lord";
			case NECRO -> "necro_bossraise";
			case WATER -> "water_tsunami";
			case NATURE -> "nature_grove";
			case TIME -> "time_stop";
			case LIGHT -> "light_avatar";
			case BONE -> "bone_sovereign";
			case DECAY -> "decay_final";
			case ILLUSION -> "illusion_infinite";
		};
	}

	/** Why a node cannot be unlocked right now, or null when it can. */
	public static String blocker(MagicData d, SkillNode n) {
		if (d.unlocked.contains(n.id())) return "gui.maxi.tree.owned";
		if (!d.has(n.path())) return "gui.maxi.tree.no_path";
		if (n.kind() == SkillNode.Kind.SECRET) return "gui.maxi.tree.secret";
		if (n.kind() == SkillNode.Kind.MASTERY && d.hybrid()) return "gui.maxi.tree.hybrid";
		if (d.level(n.path()) < com.maxi.Config.minLevel(n)) return "gui.maxi.tree.level";
		if (!n.prereqs().isEmpty() && n.prereqs().stream().noneMatch(d.unlocked::contains)) return "gui.maxi.tree.prereq";
		if (d.points(n.path()) < com.maxi.Config.points(n)) return "gui.maxi.tree.need_points";
		return null;
	}
}
