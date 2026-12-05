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

	/**
	 * Hidden secrets: SECRET nodes that show as "???" in the tree until they awaken. Never learned by points or a scroll, only by
	 * a deed the server watches for (Wind: WindSecrets). /maxi unlock still works for testing.
	 */
	public static final Set<String> HIDDEN = Set.of("wind_sonic", "wind_crown",
			"fate_silent", "fate_creeper", "fate_heart", "fate_clock", "fate_ember", "fate_fuse");

	public static boolean hidden(String id) { return HIDDEN.contains(id); }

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
		alchemyTree();
		natureTree();
		tree(PathType.TIME,
				new String[]{"time_slow", "time_rewind", "time_haste", "time_blink", "time_echo", "time_foresight", "time_age", "time_stasis"},
				new String[]{"time_p_cap1", "time_p_haste", "time_p_regen", "time_p_rewind", "time_p_cap2", "time_p_power"},
				"time_stop", true, new String[]{"time_accelerate", "time_dilation"}, new boolean[]{true, true});
		lightTree();
		boneTree();
		fateTree();
		mirrorTree();
		windTree();
		EarthSkills.register();
		com.maxi.paths.light.Paladin.register();
		com.maxi.paths.time.TimeSkills.register();
		com.maxi.paths.alchemy.AlchemySkills.register();
		com.maxi.paths.nature.Druid.register();
		com.maxi.paths.blood.Vampire.register();
		NecroSkills.register();
		com.maxi.paths.bone.Ossuary.register();
		com.maxi.paths.fate.FateSkills.register();
		com.maxi.paths.mirror.MirrorSkills.register();
		com.maxi.paths.wind.WindSkills.register();
	}

	/**
	 * The Alchemist: Vial Throw first. Transmutation and the reaction passives on the left, the Cauldron and the Elixir on the
	 * right; the Catalyst joins them, the Philosopher's Stone at the bottom; two secret scrolls (Homunculus, Acid Rain).
	 */
	private static void alchemyTree() {
		PathType p = PathType.ALCHEMY;
		node("alchemy_vial", p, SkillNode.Kind.ACTIVE, 3, 0, 1, 0, true);
		node("alchemy_transmute", p, SkillNode.Kind.ACTIVE, 1, 1, 1, 3, true, "alchemy_vial");
		node("alchemy_p_cap1", p, SkillNode.Kind.PASSIVE, 3, 1, 1, 3, false, "alchemy_vial");
		node("alchemy_cauldron", p, SkillNode.Kind.ACTIVE, 5, 1, 1, 3, true, "alchemy_vial");
		node("alchemy_p_potent", p, SkillNode.Kind.PASSIVE, 1, 2, 2, 7, false, "alchemy_transmute");
		node("alchemy_p_regen", p, SkillNode.Kind.PASSIVE, 3, 2, 2, 8, false, "alchemy_p_cap1");
		node("alchemy_elixir", p, SkillNode.Kind.ACTIVE, 5, 2, 2, 7, true, "alchemy_cauldron");
		node("alchemy_catalyst", p, SkillNode.Kind.ACTIVE, 2, 3, 3, 12, true, "alchemy_p_potent", "alchemy_p_regen");
		node("alchemy_p_splash", p, SkillNode.Kind.PASSIVE, 5, 3, 2, 12, false, "alchemy_elixir");
		node("alchemy_p_volatile", p, SkillNode.Kind.PASSIVE, 1, 4, 3, 17, false, "alchemy_catalyst");
		node("alchemy_p_cap2", p, SkillNode.Kind.PASSIVE, 3, 4, 3, 17, false, "alchemy_p_regen");
		node("alchemy_p_power", p, SkillNode.Kind.PASSIVE, 5, 4, 3, 19, false, "alchemy_p_splash");
		node("alchemy_stone", p, SkillNode.Kind.MASTERY, 3, 5, 5, MASTERY_LEVEL, true, "alchemy_catalyst");
		node("alchemy_homunculus", p, SkillNode.Kind.SECRET, 8, 1, 0, 0, true);
		node("alchemy_acidrain", p, SkillNode.Kind.SECRET, 8, 3, 0, 0, true);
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
	 * Zuendung (the bomb path, id "fate"): Knall (a plain blast where you look) is the free first skill. Under it Erste Bombe on the
	 * left, Zuendschlaege (the bare-hand combo) in the middle, Sprengsprung on the right; the seeker, Kurze Lunte, Schwarzpulver and
	 * the bubbles below; Splittermuenze, Glut and Kettenzuendung; the four passives of row 4; Zeitschleife at the bottom with Zweite
	 * Ladung beside it. Eight secrets in columns 7 and 8 (the main tree only uses 0..6): two scrolls (Bombenregen, Zwillingslunte)
	 * and six hidden deeds (see HIDDEN) that work by themselves once awake (not castable).
	 */
	private static void fateTree() {
		PathType p = PathType.FATE;
		node("fate_blast", p, SkillNode.Kind.ACTIVE, 3, 0, 1, 0, true);
		node("fate_bomb", p, SkillNode.Kind.ACTIVE, 1, 1, 1, 3, true, "fate_blast");
		node("fate_combo", p, SkillNode.Kind.ACTIVE, 3, 1, 1, 0, true, "fate_blast");
		node("fate_jump", p, SkillNode.Kind.ACTIVE, 5, 1, 1, 3, true, "fate_blast");
		node("fate_seeker", p, SkillNode.Kind.ACTIVE, 0, 2, 2, 7, true, "fate_bomb");
		node("fate_p_short", p, SkillNode.Kind.PASSIVE, 2, 2, 2, 7, false, "fate_bomb");
		node("fate_p_powder", p, SkillNode.Kind.PASSIVE, 4, 2, 1, 3, false, "fate_combo");
		node("fate_bubbles", p, SkillNode.Kind.ACTIVE, 6, 2, 2, 7, true, "fate_jump");
		node("fate_coin", p, SkillNode.Kind.ACTIVE, 1, 3, 3, 12, true, "fate_seeker", "fate_p_short");
		node("fate_p_glow", p, SkillNode.Kind.PASSIVE, 3, 3, 2, 7, false, "fate_p_short", "fate_p_powder");
		node("fate_chain", p, SkillNode.Kind.ACTIVE, 5, 3, 3, 12, true, "fate_p_powder", "fate_bubbles");
		node("fate_p_proof", p, SkillNode.Kind.PASSIVE, 0, 4, 3, 17, false, "fate_coin");
		node("fate_p_bubbles", p, SkillNode.Kind.PASSIVE, 2, 4, 3, 17, false, "fate_coin");
		node("fate_p_shrapnel", p, SkillNode.Kind.PASSIVE, 4, 4, 3, 17, false, "fate_chain");
		node("fate_p_master", p, SkillNode.Kind.PASSIVE, 6, 4, 3, 17, false, "fate_chain");
		node("fate_loop", p, SkillNode.Kind.MASTERY, 3, 5, 5, MASTERY_LEVEL, true, "fate_p_bubbles", "fate_p_shrapnel");
		node("fate_p_second", p, SkillNode.Kind.PASSIVE, 5, 5, 2, 12, false, "fate_p_shrapnel");
		node("fate_rain", p, SkillNode.Kind.SECRET, 8, 1, 0, 0, true);
		node("fate_twin", p, SkillNode.Kind.SECRET, 8, 2, 0, 0, true);
		node("fate_silent", p, SkillNode.Kind.SECRET, 8, 3, 0, 0, false);
		node("fate_creeper", p, SkillNode.Kind.SECRET, 8, 4, 0, 0, false);
		node("fate_heart", p, SkillNode.Kind.SECRET, 7, 1, 0, 0, false);
		node("fate_clock", p, SkillNode.Kind.SECRET, 7, 2, 0, 0, false);
		node("fate_ember", p, SkillNode.Kind.SECRET, 7, 3, 0, 0, false);
		node("fate_fuse", p, SkillNode.Kind.SECRET, 7, 4, 0, 0, false);
	}

	/**
	 * Mirror: Spiegeln first. The left branch is reflection (the wall, the cabinet, the mirror skin, the perfect parry), the right one
	 * is copying (the Abbild, the doubles, quicksilver blades, the lance, the flow, the third and fourth mirror, the second copy);
	 * Fluessiges Metall at the bottom, as in every path. No secrets.
	 */
	private static void mirrorTree() {
		PathType p = PathType.MIRROR;
		node("mirror_parry", p, SkillNode.Kind.ACTIVE, 3, 0, 1, 0, true);
		node("mirror_wall", p, SkillNode.Kind.ACTIVE, 1, 1, 1, 3, true, "mirror_parry");
		node("mirror_p_cap1", p, SkillNode.Kind.PASSIVE, 3, 1, 1, 3, false, "mirror_parry");
		node("mirror_copy", p, SkillNode.Kind.ACTIVE, 5, 1, 1, 3, true, "mirror_parry");
		node("mirror_p_skin", p, SkillNode.Kind.PASSIVE, 0, 2, 2, 7, false, "mirror_wall");
		node("mirror_prison", p, SkillNode.Kind.ACTIVE, 2, 2, 2, 7, true, "mirror_wall");
		node("mirror_p_regen", p, SkillNode.Kind.PASSIVE, 4, 2, 2, 8, false, "mirror_p_cap1");
		node("mirror_doubles", p, SkillNode.Kind.ACTIVE, 6, 2, 2, 7, true, "mirror_copy");
		node("mirror_p_window", p, SkillNode.Kind.PASSIVE, 1, 3, 2, 12, false, "mirror_p_skin", "mirror_prison");
		node("mirror_p_memory", p, SkillNode.Kind.PASSIVE, 3, 3, 2, 12, false, "mirror_p_regen", "mirror_copy");
		node("mirror_shards", p, SkillNode.Kind.ACTIVE, 5, 3, 3, 12, true, "mirror_doubles", "mirror_p_regen");
		node("mirror_lance", p, SkillNode.Kind.ACTIVE, 7, 3, 3, 12, true, "mirror_doubles");
		node("mirror_p_cap2", p, SkillNode.Kind.PASSIVE, 1, 4, 3, 17, false, "mirror_p_window");
		node("mirror_flow", p, SkillNode.Kind.ACTIVE, 3, 4, 3, 17, true, "mirror_p_memory", "mirror_shards");
		node("mirror_p_third", p, SkillNode.Kind.PASSIVE, 6, 4, 3, 17, false, "mirror_shards", "mirror_lance");
		node("mirror_liquid", p, SkillNode.Kind.MASTERY, 3, 5, 5, MASTERY_LEVEL, true, "mirror_p_cap2", "mirror_flow");
		node("mirror_p_fourth", p, SkillNode.Kind.PASSIVE, 6, 5, 3, 19, false, "mirror_p_third");
		// the showpiece (plan 2026-12-03-mirror-bloom): the GUI only has rows 0..5, so it sits in the last row beside the mastery
		node("mirror_bloom", p, SkillNode.Kind.ACTIVE, 7, 5, 4, 22, true, "mirror_lance");
	}

	/**
	 * Wind: Luftstoss (the bare-hand combo) first. Dash and the wall on the left, the sickle and Atemraub on the right, breath and
	 * momentum passives in the middle; Sturmgestalt at the bottom. Secrets in column 8: two scrolls (Windgeist, Vakuum) and two hidden
	 * deeds (Schallbruch, Sturmkrone, see HIDDEN).
	 */
	private static void windTree() {
		PathType p = PathType.WIND;
		node("wind_palm", p, SkillNode.Kind.ACTIVE, 3, 0, 1, 0, true);
		node("wind_dash", p, SkillNode.Kind.ACTIVE, 1, 1, 1, 3, true, "wind_palm");
		node("wind_p_cap", p, SkillNode.Kind.PASSIVE, 3, 1, 1, 3, false, "wind_palm");
		node("wind_sickle", p, SkillNode.Kind.ACTIVE, 5, 1, 1, 3, true, "wind_palm");
		node("wind_ward", p, SkillNode.Kind.ACTIVE, 0, 2, 2, 7, true, "wind_dash");
		node("wind_p_feather", p, SkillNode.Kind.PASSIVE, 2, 2, 2, 7, false, "wind_dash");
		node("wind_p_tailwind", p, SkillNode.Kind.PASSIVE, 4, 2, 2, 7, false, "wind_p_cap");
		node("wind_breath", p, SkillNode.Kind.ACTIVE, 6, 2, 2, 7, true, "wind_sickle");
		node("wind_burst", p, SkillNode.Kind.ACTIVE, 1, 3, 3, 12, true, "wind_ward", "wind_p_feather");
		node("wind_tornado", p, SkillNode.Kind.ACTIVE, 5, 3, 3, 12, true, "wind_p_tailwind", "wind_breath");
		node("wind_p_power", p, SkillNode.Kind.PASSIVE, 3, 4, 3, 17, false, "wind_burst", "wind_tornado");
		node("wind_p_stillness", p, SkillNode.Kind.PASSIVE, 6, 4, 3, 17, false, "wind_breath");
		node("wind_form", p, SkillNode.Kind.MASTERY, 3, 5, 5, MASTERY_LEVEL, true, "wind_p_power");
		node("wind_spirit", p, SkillNode.Kind.SECRET, 8, 1, 0, 0, true);
		node("wind_vacuum", p, SkillNode.Kind.SECRET, 8, 2, 0, 0, true);
		node("wind_sonic", p, SkillNode.Kind.SECRET, 8, 3, 0, 0, true);
		node("wind_crown", p, SkillNode.Kind.SECRET, 8, 4, 0, 0, true);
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
			case ALCHEMY -> "alchemy_stone";
			case NATURE -> "nature_grove";
			case TIME -> "time_stop";
			case LIGHT -> "light_avatar";
			case BONE -> "bone_sovereign";
			case FATE -> "fate_loop";
			case MIRROR -> "mirror_liquid";
			case WIND -> "wind_form";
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
