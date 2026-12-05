package com.maxi;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.maxi.magic.*;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Server balance settings in config/maxi.json. Read when the server starts and on /maxi reload;
 * missing entries are filled with defaults and written back so every value is visible to edit.
 * The server sends the active values to every client so tooltips, costs and cooldowns match.
 */
public final class Config {
	public static class Progression {
		public String _info = "XP needed for the next level = xpBase + xpPerLevel*level + xpPerLevelSquared*level^2";
		public int xpBase = 80, xpPerLevel = 40, xpPerLevelSquared = 6;
		public double castXpMultiplier = 1.0, killXpMultiplier = 1.0;
		public int bossKillXp = 300;
	}

	public static class Paths {
		public String _info = "damage multiplier per path (1.0 = normal)";
		public double earth = 1, blood = 1, necro = 1, alchemy = 1, nature = 1, time = 1, light = 1, bone = 1, fate = 1, mirror = 1, wind = 1;
	}

	public static class Resources {
		public String _info = "multiplier on the passive refill of every path resource (stamina, blood, reagents, sap, chronos, light, essence, powder, mercury, breath)";
		public double regenMultiplier = 1.0;
	}

	public static class General {
		public boolean magicHitsPlayers = true;
		public boolean naturalBossSpawns = true;
		public double naturalBossSpawnChanceMultiplier = 1.0;
	}

	public static class SkillValues { public float cost; public int cooldownTicks; SkillValues() {} SkillValues(float c, int cd) { cost = c; cooldownTicks = cd; } }

	public static class NodeValues { public int points; public int minLevel; NodeValues() {} NodeValues(int p, int l) { points = p; minLevel = l; } }

	public static class Data {
		public Progression progression = new Progression();
		public Paths damage = new Paths();
		public Resources resources = new Resources();
		public General general = new General();
		public String _abilitiesInfo = "every ability number: plain/_tick = damage in half-hearts (_tick = per hit while it lasts), _ticks = duration (20 = 1 s), _cooldown_ticks = wait before it can be used again (weapon blows; skill cooldowns are under skills), _range/_radius = blocks, _max/_upgrade = resource caps. Path damage multipliers apply on top of damage";
		public Map<String, Double> abilities = new LinkedHashMap<>();
		public String _skillsInfo = "cost in the path's resource; cooldown in ticks (20 ticks = 1 second)";
		public Map<String, SkillValues> skills = new LinkedHashMap<>();
		public String _treeInfo = "skill tree: points to unlock and minimum path level";
		public Map<String, NodeValues> tree = new LinkedHashMap<>();
		/** Changes of the built-in values already applied to this file (see fill); not for editing. */
		public int _revision;
	}

	/** Revision 1 (Life rework): Life damage and heals -20 %. Old defaults a file may still hold. */
	private static final Map<String, Double> LIFE_OLD = Map.ofEntries(
		Map.entry("nature_seed", 5.0), Map.entry("nature_roots", 1.5), Map.entry("nature_wall", 2.0), Map.entry("nature_giant", 16.0),
		Map.entry("nature_grove_slam", 8.0), Map.entry("nature_seed_heal", 2.0), Map.entry("nature_tree_heal", 2.0), Map.entry("nature_fruit_heal", 6.0),
		Map.entry("nature_blossom_heal", 8.0), Map.entry("nature_grove_heal", 1.0), Map.entry("nature_rebirth_heal", 8.0));

	/** Built-in damage values of every ability. */
	@SuppressWarnings("unchecked")
	/** Built-in values of every ability. */
	static final Map<String, Double> ABILITY_DEFAULTS = new LinkedHashMap<>(Map.ofEntries(
		Map.entry("earth_shot", 7.0),
		Map.entry("earth_barrage_per_block", 6.0),
		Map.entry("earth_spike", 7.0),
		Map.entry("earth_leap_landing", 6.0),
		Map.entry("earth_tremor", 8.0),
		Map.entry("earth_meteor", 32.0),
		Map.entry("earth_gravity_tick", 2.5),
		Map.entry("earth_magma_bonus", 3.0),
		Map.entry("blood_bleed_tick_base", 0.5),
		Map.entry("blood_bleed_tick_per_stack", 0.6),
		Map.entry("necro_reap", 5.5),
		Map.entry("necro_bolt", 7.5),
		Map.entry("necro_soulstorm_tick", 2.5),
		Map.entry("necro_curse", 2.0),
		Map.entry("necro_cage", 4.0),
		Map.entry("necro_corpse_burst", 9.0),
		Map.entry("earth_gravity_range", 32.0),
		Map.entry("earth_gravity_radius", 8.0),
		Map.entry("earth_skin_duration_ticks", 400.0),
		Map.entry("earth_leap_duration_ticks", 140.0),
		Map.entry("earth_meteor_range", 64.0),
		Map.entry("earth_magma_duration_ticks", 400.0),
		Map.entry("necro_reap_radius", 4.5),
		Map.entry("necro_soulstorm_radius", 6.5),
		Map.entry("necro_sacrifice_absorption_ticks", 600.0),
		Map.entry("necro_call_damage_boost_ticks", 300.0),
		Map.entry("necro_call_movement_speed_ticks", 300.0),
		Map.entry("necro_call_glowing_ticks", 300.0),
		Map.entry("necro_curse_range", 28.0),
		Map.entry("necro_cage_range", 28.0),
		Map.entry("necro_corpse_burst_radius", 4.5),
		Map.entry("necro_try_lich_veil_absorption_ticks", 400.0),
		Map.entry("necro_try_lich_veil_damage_resistance_ticks", 60.0),
		Map.entry("necro_lichveil_cooldown_ticks", 12000.0),
		Map.entry("earth_stamina_max", 100.0),
		Map.entry("earth_stamina_upgrade_1", 40.0),
		Map.entry("earth_stamina_upgrade_2", 60.0),
		Map.entry("earth_stamina_regen_per_tick_upgraded", 0.55),
		Map.entry("earth_stamina_regen_per_tick", 0.3),
		Map.entry("earth_orbit_blocks", 5.0),
		Map.entry("earth_orbit_upgrade_1", 3.0),
		Map.entry("earth_orbit_upgrade_2", 4.0),
		Map.entry("blood_max", 100.0),
		Map.entry("blood_upgrade_1", 50.0),
		Map.entry("blood_upgrade_2", 50.0),
		Map.entry("blood_second_heart_multiplier", 3.0),
		Map.entry("necro_souls_max_upgraded", 80.0),
		Map.entry("necro_souls_max", 40.0),
		Map.entry("necro_minions_base", 2.0),
		Map.entry("necro_minions_upgrade_1", 2.0),
		Map.entry("necro_minions_upgrade_2", 2.0),
		Map.entry("nature_sap_max", 100.0),
		Map.entry("nature_sap_upgrade_1", 50.0),
		Map.entry("nature_sap_upgrade_2", 50.0),
		Map.entry("earth_power_passive_multiplier", 1.25),
		Map.entry("blood_power_passive_multiplier", 1.25),
		Map.entry("blood_m1", 6.0),
		Map.entry("blood_m1_cooldown_ticks", 12.0),
		Map.entry("blood_m1_wave_cooldown_ticks", 17.0),
		Map.entry("blood_m1_wave", 8.0),
		Map.entry("blood_m1_drain", 0.15),
		Map.entry("blood_wave_speed", 1.1),
		Map.entry("blood_gain_per_hit", 3.0),
		Map.entry("blood_regen", 1.0),
		Map.entry("blood_bats", 5.0),
		Map.entry("blood_bats_ticks", 13.0),
		Map.entry("blood_bats_speed", 1.15),
		Map.entry("blood_drain_tick", 1.5),
		Map.entry("blood_drain_heal", 1.2),
		Map.entry("blood_drain_range", 14.0),
		Map.entry("blood_moon_ticks", 200.0),
		Map.entry("blood_moon_heal", 0.25),
		Map.entry("blood_chains", 4.0),
		Map.entry("blood_chains_radius", 8.0),
		Map.entry("blood_chains_range", 20.0),
		Map.entry("blood_cloak_ticks", 80.0),
		Map.entry("blood_crit_multiplier", 2.0),
		Map.entry("blood_crit_upgraded", 2.6),
		Map.entry("blood_lord_ticks", 400.0),
		Map.entry("blood_lord_multiplier", 1.6),
		Map.entry("blood_servants_ticks", 600.0),
		Map.entry("blood_servant_hit", 4.0),
		Map.entry("blood_rain_ticks", 200.0),
		Map.entry("blood_rain_radius", 6.0),
		Map.entry("blood_rain_heal", 1.0),
		Map.entry("blood_rain_range", 20.0),
		Map.entry("necro_power_passive_multiplier", 1.25),
		Map.entry("nature_power_passive_multiplier", 1.25),
		Map.entry("xp_booster_ticks", 72000.0),
		Map.entry("nature_sap_regen", 2.0),
		Map.entry("nature_sap_regen_per_plant", 0.15),
		Map.entry("nature_heal_multiplier", 1.5),
		Map.entry("nature_seed", 4.0),
		Map.entry("nature_m1_cooldown_ticks", 8.0),
		Map.entry("nature_seed_heal", 1.6),
		Map.entry("nature_seed_speed", 1.6),
		Map.entry("nature_roots", 1.2),
		Map.entry("nature_roots_radius", 3.5),
		Map.entry("nature_roots_range", 24.0),
		Map.entry("nature_roots_ticks", 60.0),
		Map.entry("nature_roots_ticks_upgraded", 100.0),
		Map.entry("nature_tree_heal", 1.6),
		Map.entry("nature_tree_radius", 6.0),
		Map.entry("nature_tree_ticks", 300.0),
		Map.entry("nature_tree_range", 12.0),
		Map.entry("nature_fruit_heal", 4.8),
		Map.entry("nature_wall", 1.6),
		Map.entry("nature_wall_ticks", 200.0),
		Map.entry("nature_blossom_heal", 6.4),
		Map.entry("nature_blossom_radius", 8.0),
		Map.entry("nature_giant", 12.8),
		Map.entry("nature_giant_radius", 4.0),
		Map.entry("nature_giant_range", 24.0),
		Map.entry("nature_grove_ticks", 400.0),
		Map.entry("nature_grove_radius", 10.0),
		Map.entry("nature_grove_heal", 0.8),
		Map.entry("nature_grove_slam", 6.4),
		Map.entry("nature_rebirth_ticks", 400.0),
		Map.entry("nature_rebirth_range", 16.0),
		Map.entry("nature_rebirth_heal", 6.4),
		Map.entry("nature_spring_ticks", 400.0),
		Map.entry("nature_spring_radius", 7.0),
		Map.entry("charge_move_speed_multiplier", 0.35),
		Map.entry("charge_earth_stamina_per_second", 14.0),
		Map.entry("charge_blood_per_second", 5.0),
		Map.entry("charge_necro_souls_per_second", 0.6),
		Map.entry("charge_nature_sap_per_second", 9.0),
		Map.entry("time_chronos_max", 100.0),
		Map.entry("time_chronos_upgrade_1", 50.0),
		Map.entry("time_chronos_upgrade_2", 50.0),
		Map.entry("time_chronos_regen", 2.0),
		Map.entry("time_chronos_regen_upgraded", 4.0),
		Map.entry("time_power_passive_multiplier", 1.25),
		Map.entry("charge_time_chronos_per_second", 10.0),
		Map.entry("light_max", 100.0),
		Map.entry("light_upgrade_1", 50.0),
		Map.entry("light_upgrade_2", 50.0),
		Map.entry("light_regen", 3.0),
		Map.entry("light_regen_upgraded", 6.0),
		Map.entry("light_power_passive_multiplier", 1.25),
		Map.entry("charge_light_per_second", 12.0),
		Map.entry("light_holy_multiplier", 1.5),
		Map.entry("light_m1", 6.0),
		Map.entry("light_blade_cooldown_ticks", 6.0),
		Map.entry("light_blade_spin_cooldown_ticks", 11.0),
		Map.entry("light_step_distance", 10.0),
		Map.entry("light_step_width", 1.6),
		Map.entry("light_combo_heal", 2.0),
		Map.entry("light_leap", 8.0),
		Map.entry("light_leap_radius", 5.0),
		Map.entry("light_consecrate_slam", 4.0),
		Map.entry("light_consecrate_tick", 2.0),
		Map.entry("light_consecrate_heal", 1.5),
		Map.entry("light_consecrate_radius", 6.0),
		Map.entry("light_consecrate_ticks", 160.0),
		Map.entry("light_throw", 7.0),
		Map.entry("light_throw_range", 18.0),
		Map.entry("light_judgement", 16.0),
		Map.entry("light_judgement_radius", 3.5),
		Map.entry("light_judgement_range", 32.0),
		Map.entry("light_judgement_stun_ticks", 40.0),
		Map.entry("light_double_multiplier", 0.6),
		Map.entry("light_bastion_radius", 5.0),
		Map.entry("light_bastion_ticks", 160.0),
		Map.entry("light_bastion_burst", 10.0),
		Map.entry("light_bastion_tick", 1.5),
		Map.entry("light_avatar_ticks", 300.0),
		Map.entry("light_avatar_echo", 0.5),
		Map.entry("light_angelfall", 18.0),
		Map.entry("light_angelfall_radius", 7.0),
		Map.entry("light_angelfall_range", 40.0),
		Map.entry("light_aegis_ticks", 120.0),
		Map.entry("time_slow_range", 28.0),
		Map.entry("time_slow_radius", 4.5),
		Map.entry("time_slow_duration_ticks", 120.0),
		Map.entry("time_slow_speed_factor", 0.35),
		Map.entry("time_rewind_seconds", 4.0),
		Map.entry("time_rewind_seconds_upgraded", 7.0),
		Map.entry("time_haste_duration_ticks", 200.0),
		Map.entry("time_haste_duration_ticks_upgraded", 360.0),
		Map.entry("time_haste_speed_level", 2.0),
		Map.entry("time_blink_distance", 9.0),
		Map.entry("time_echo_range", 26.0),
		Map.entry("time_echo_delay_ticks", 60.0),
		Map.entry("time_echo_repeat_multiplier", 1.0),
		Map.entry("time_foresight_duration_ticks", 200.0),
		Map.entry("time_age_range", 24.0),
		Map.entry("time_age_duration_ticks", 120.0),
		Map.entry("time_age_tick", 2.0),
		Map.entry("time_stasis_range", 24.0),
		Map.entry("time_stasis_duration_ticks", 70.0),
		Map.entry("time_stasis_release_multiplier", 1.5),
		Map.entry("time_stop_radius", 18.0),
		Map.entry("time_stop_duration_ticks", 100.0),
		Map.entry("time_accelerate_duration_ticks", 200.0),
		Map.entry("time_accelerate_radius", 6.0),
		Map.entry("time_accelerate_furnace_speed", 4.0),
		Map.entry("time_dilation_duration_ticks", 120.0),
		Map.entry("time_dilation_radius", 10.0),
		Map.entry("time_dilation_speed_factor", 0.45)
	));
	private static final java.util.List<String> ORDER = java.util.List.of("earth_shot", "earth_barrage_per_block", "earth_spike", "earth_leap_landing", "earth_tremor", "earth_meteor", "earth_gravity_tick", "earth_magma_bonus", "blood_bleed_tick_base", "blood_bleed_tick_per_stack", "necro_reap", "necro_bolt", "necro_soulstorm_tick", "necro_curse", "necro_cage", "necro_corpse_burst", "earth_gravity_range", "earth_gravity_radius", "earth_skin_duration_ticks", "earth_leap_duration_ticks", "earth_meteor_range", "earth_magma_duration_ticks", "necro_reap_radius", "necro_soulstorm_radius", "necro_sacrifice_absorption_ticks", "necro_call_damage_boost_ticks", "necro_call_movement_speed_ticks", "necro_call_glowing_ticks", "necro_curse_range", "necro_cage_range", "necro_corpse_burst_radius", "necro_try_lich_veil_absorption_ticks", "necro_try_lich_veil_damage_resistance_ticks", "necro_lichveil_cooldown_ticks", "earth_stamina_max", "earth_stamina_upgrade_1", "earth_stamina_upgrade_2", "earth_stamina_regen_per_tick_upgraded", "earth_stamina_regen_per_tick", "earth_orbit_blocks", "earth_orbit_upgrade_1", "earth_orbit_upgrade_2", "blood_max", "blood_upgrade_1", "blood_upgrade_2", "blood_second_heart_multiplier", "necro_souls_max_upgraded", "necro_souls_max", "necro_minions_base", "necro_minions_upgrade_1", "necro_minions_upgrade_2", "nature_sap_max", "nature_sap_upgrade_1", "nature_sap_upgrade_2", "earth_power_passive_multiplier", "blood_power_passive_multiplier", "blood_m1", "blood_m1_cooldown_ticks", "blood_m1_wave_cooldown_ticks", "blood_m1_wave", "blood_m1_drain", "blood_wave_speed", "blood_gain_per_hit", "blood_regen", "blood_bats", "blood_bats_ticks", "blood_bats_speed", "blood_drain_tick", "blood_drain_heal", "blood_drain_range", "blood_moon_ticks", "blood_moon_heal", "blood_chains", "blood_chains_radius", "blood_chains_range", "blood_cloak_ticks", "blood_crit_multiplier", "blood_crit_upgraded", "blood_lord_ticks", "blood_lord_multiplier", "blood_servants_ticks", "blood_servant_hit", "blood_rain_ticks", "blood_rain_radius", "blood_rain_heal", "blood_rain_range", "necro_power_passive_multiplier", "nature_power_passive_multiplier", "charge_move_speed_multiplier", "charge_earth_stamina_per_second", "charge_blood_per_second", "charge_necro_souls_per_second", "charge_nature_sap_per_second", "time_chronos_max", "time_chronos_upgrade_1", "time_chronos_upgrade_2", "time_chronos_regen", "time_chronos_regen_upgraded", "time_power_passive_multiplier", "charge_time_chronos_per_second", "time_slow_range", "time_slow_radius", "time_slow_duration_ticks", "time_slow_speed_factor", "time_rewind_seconds", "time_rewind_seconds_upgraded", "time_haste_duration_ticks", "time_haste_duration_ticks_upgraded", "time_haste_speed_level", "time_blink_distance", "time_echo_range", "time_echo_delay_ticks", "time_echo_repeat_multiplier", "time_foresight_duration_ticks", "time_age_range", "time_age_duration_ticks", "time_age_tick", "time_stasis_range", "time_stasis_duration_ticks", "time_stasis_release_multiplier", "time_stop_radius", "time_stop_duration_ticks", "time_accelerate_duration_ticks", "time_accelerate_radius", "time_accelerate_furnace_speed", "time_dilation_duration_ticks", "time_dilation_radius", "time_dilation_speed_factor", "light_max", "light_upgrade_1", "light_upgrade_2", "light_regen", "light_regen_upgraded", "light_power_passive_multiplier", "charge_light_per_second", "light_holy_multiplier", "light_m1", "light_blade_cooldown_ticks", "light_blade_spin_cooldown_ticks", "light_step_distance", "light_step_width", "light_combo_heal", "light_leap", "light_leap_radius", "light_consecrate_slam", "light_consecrate_tick", "light_consecrate_heal", "light_consecrate_radius", "light_consecrate_ticks", "light_throw", "light_throw_range", "light_judgement", "light_judgement_radius", "light_judgement_range", "light_judgement_stun_ticks", "light_double_multiplier", "light_bastion_radius", "light_bastion_ticks", "light_bastion_burst", "light_bastion_tick", "light_avatar_ticks", "light_avatar_echo", "light_angelfall", "light_angelfall_radius", "light_angelfall_range", "light_aegis_ticks", "xp_booster_ticks", "nature_sap_regen", "nature_sap_regen_per_plant", "nature_heal_multiplier", "nature_seed", "nature_m1_cooldown_ticks", "nature_seed_heal", "nature_seed_speed", "nature_roots", "nature_roots_radius", "nature_roots_range", "nature_roots_ticks", "nature_roots_ticks_upgraded", "nature_tree_heal", "nature_tree_radius", "nature_tree_ticks", "nature_tree_range", "nature_fruit_heal", "nature_wall", "nature_wall_ticks", "nature_blossom_heal", "nature_blossom_radius", "nature_giant", "nature_giant_radius", "nature_giant_range", "nature_grove_ticks", "nature_grove_radius", "nature_grove_heal", "nature_grove_slam", "nature_rebirth_ticks", "nature_rebirth_range", "nature_rebirth_heal", "nature_spring_ticks", "nature_spring_radius");

	/** Bone path values (appended after the older paths, in this order). */
	static final Map<String, Double> BONE = new LinkedHashMap<>();
	static {
		Object[] kv = {
			"bone_essence_max", 100.0, "bone_essence_upgrade_1", 50.0, "bone_essence_upgrade_2", 50.0,
			"bone_essence_regen", 1.5, "bone_essence_per_weapon_hit", 4.0, "bone_essence_per_spell_hit", 2.0,
			"bone_essence_per_kill", 8.0, "bone_essence_per_shard", 5.0, "charge_bone_essence_per_second", 12.0,
			"bone_power_passive_multiplier", 1.25, "bone_brittle_multiplier", 1.3, "bone_brittle_ticks", 80.0,
			"bone_m1", 6.0, "bone_javelin_speed", 2.0, "bone_m1_cooldown_ticks", 8.0, "bone_m1_fan_cooldown_ticks", 12.0,
			"bone_pillar_ticks", 40.0, "bone_spear", 12.0, "bone_spear_range", 24.0, "bone_spear_warn_ticks", 6.0,
			"bone_prison", 4.0, "bone_prison_range", 20.0, "bone_prison_ticks", 70.0, "bone_prison_burst", 5.0, "bone_prison_spear_multiplier", 1.5,
			"bone_overgrowth_range", 16.0, "bone_overgrowth_ticks", 300.0, "bone_overgrowth_reduction", 0.55, "bone_overgrowth_slow", 0.3,
			"bone_rip", 8.0, "bone_rip_range", 12.0, "bone_rip_ticks", 100.0, "bone_m1_charge_max_ticks", 30.0, "bone_shard", 4.0, "bone_splinter_multiplier", 0.6,
			"bone_impale", 9.0, "bone_impale_length", 14.0,
			"bone_sovereign_ticks", 300.0, "bone_sovereign_formation", 6.0, "bone_sovereign_formation_ticks", 30.0, "bone_sovereign_weapon_multiplier", 1.3,
			"bone_vault_ticks", 100.0, "bone_vault_up", 1.3, "bone_wings_dive", 12.0, "bone_wings_dive_radius", 4.0,
			"bone_sentinel_ticks", 400.0, "bone_sentinel_range", 12.0, "bone_sentinel_radius", 14.0, "bone_sentinel_fire_ticks", 20.0, "bone_sentinel_shot_multiplier", 1.0,
		};
		for (int i = 0; i < kv.length; i += 2) BONE.put((String) kv[i], (Double) kv[i + 1]);
		ABILITY_DEFAULTS.putAll(BONE);
	}

	/**
	 * Alchemist values (0.30.0, took Water's place). Vials leave one element mark (acid, flame, frost, volatile) on a creature for
	 * alchemy_mark_ticks; a second, different element sets off a reaction.
	 */
	static final Map<String, Double> ALCHEMY = new LinkedHashMap<>();
	static {
		Object[] kv = {
			"alchemy_reagents_max", 100.0, "alchemy_reagents_upgrade_1", 50.0, "alchemy_reagents_upgrade_2", 50.0, "alchemy_reagents_regen", 1.2,
			"alchemy_reagents_regen_upgraded", 2.4, "charge_alchemy_reagents_per_second", 12.0, "alchemy_power_passive_multiplier", 1.25,
			"alchemy_gain_reaction", 4.0, "alchemy_gain_cast_cap", 10.0, "alchemy_mark_ticks", 120.0,
			"alchemy_vial", 4.0, "alchemy_vial_speed", 1.1, "alchemy_vial_splash", 2.0, "alchemy_vial_splash_upgraded", 3.0,
			"alchemy_reaction_multiplier_potent", 1.4,
			"alchemy_slime_ticks", 80.0, "alchemy_slime_tick", 1.5, "alchemy_slime_radius", 2.5,
			"alchemy_brittle_ticks", 100.0, "alchemy_brittle_multiplier", 1.35,
			"alchemy_steam", 5.0, "alchemy_steam_radius", 3.0, "alchemy_steam_blind_ticks", 30.0,
			"alchemy_detonation", 8.0, "alchemy_detonation_radius", 3.0,
			"alchemy_acid_tick", 0.5, "alchemy_flame_fire_ticks", 60.0, "alchemy_frost_slow", 0.35,
			"alchemy_transmute_range", 18.0, "alchemy_transmute_ticks", 120.0, "alchemy_transmute_return_damage", 12.0, "alchemy_stone_area_radius", 4.0,
			"alchemy_cauldron_range", 16.0, "alchemy_cauldron_ticks", 200.0, "alchemy_cauldron_interval_ticks", 20.0, "alchemy_cauldron_reach", 10.0,
			"alchemy_elixir_ticks", 200.0, "alchemy_elixir_ticks_upgraded", 300.0, "alchemy_elixir_frost_reduction", 0.3, "alchemy_elixir_flame_radius", 3.0,
			"alchemy_catalyst", 6.0, "alchemy_catalyst_radius", 6.0, "alchemy_catalyst_speed", 0.9,
			"alchemy_stone_ticks", 300.0, "alchemy_stone_multiplier", 1.5, "alchemy_stone_fan", 3.0,
			"alchemy_homunculus_ticks", 600.0, "alchemy_homunculus_interval_ticks", 30.0,
			"alchemy_acidrain_range", 20.0, "alchemy_acidrain_radius", 5.0, "alchemy_acidrain_ticks", 160.0, "alchemy_acidrain_tick", 1.0,
		};
		for (int i = 0; i < kv.length; i += 2) ALCHEMY.put((String) kv[i], (Double) kv[i + 1]);
		ABILITY_DEFAULTS.putAll(ALCHEMY);
	}

	/**
	 * Zuendung, the bomb path (plan 2026-12-04-bomb-path; the path keeps the id "fate"). Pulver (powder) pays the skills; Hitze (heat,
	 * 0..100) is built by every explosion, and at 100 the next skill explosion is a Grossbombe. Damage in half-hearts, radii in blocks,
	 * times in ticks. PvP: players take half damage and 70 % knockback. Nothing breaks blocks, nothing hurts the owner.
	 */
	static final Map<String, Double> FATE = new LinkedHashMap<>();
	static {
		Object[] kv = {
			// powder: max, Schwarzpulver, regen per second, the pause after a payment; the charge stance
			"fate_powder_max", 100.0, "fate_powder_upgrade", 50.0, "fate_powder_regen", 5.0, "fate_powder_pause_ticks", 20.0, "charge_fate_powder_per_second", 15.0,
			// heat: gains per explosion (it hit something / nothing), decay per second after delay ticks without one, Glut, Glutnacht's floor
			"fate_heat_max", 100.0, "fate_heat_hit", 8.0, "fate_heat_miss", 4.0, "fate_heat_decay_per_second", 0.5, "fate_heat_decay_delay_ticks", 120.0,
			"fate_heat_glow_multiplier", 2.0, "fate_heat_ember_floor", 30.0,
			// BombBlast: falloff 1 - d/r (at least min_falloff for the marked target), knockback away from the centre at the edge of the blast
			"fate_blast_min_falloff", 0.3, "fate_blast_knockback", 0.9, "fate_blast_knockback_up", 0.35,
			// the sizes: small (bubbles, the jump, chain followers), a detonated mark (normal), the Grossbombe on top of either
			"fate_small_radius", 2.5, "fate_small_damage", 5.0, "fate_mark_radius", 3.5, "fate_mark_damage", 10.0,
			"fate_big_radius_multiplier", 1.8, "fate_big_damage_multiplier", 2.0,
			// Geistschlaege (left-click combo): jab, hook, heavy palm (it marks)
			"fate_combo_1", 6.0, "fate_combo_2", 7.0, "fate_combo_3", 8.0, "fate_combo_reach", 4.0, "fate_combo_reset_ticks", 20.0,
			// Erste Bombe; marks on blocks last at most block_ticks
			"fate_bomb_range", 6.0, "fate_blast_range", 24.0, "fate_mark_block_ticks", 6000.0,
			// Suchbombe: hunt range, blasts, whole life, the wait between hunts
			"fate_seeker_range", 24.0, "fate_seeker_blasts", 3.0, "fate_seeker_ticks", 400.0, "fate_seeker_wait_ticks", 40.0,
			// Luftblasen: count (Unsichtbare Blasen), life, homing cone
			"fate_bubbles_count", 5.0, "fate_bubbles_count_upgraded", 7.0, "fate_bubbles_ticks", 160.0, "fate_bubbles_cone_degrees", 30.0,
			// Sprengsprung: throw up / forward, no fall damage after it
			"fate_jump_up", 1.1, "fate_jump_forward", 0.9, "fate_jump_nofall_ticks", 80.0,
			// Kettenzuendung: range, gap between blasts (Kurze Lunte), when a caught mob pops
			"fate_chain_range", 24.0, "fate_chain_gap_ticks", 3.0, "fate_chain_gap_ticks_short", 1.0, "fate_chain_follow_ticks", 10.0,
			// Splittermuenze: range, the shrapnel cloud (radius, life, damage every interval ticks)
			"fate_coin_range", 30.0, "fate_coin_cloud_radius", 3.0, "fate_coin_cloud_ticks", 40.0, "fate_coin_cloud_damage", 2.0, "fate_coin_cloud_interval_ticks", 5.0,
			// mastery Zeitschleife: how long it records, the ring buffer (Totenuhr), the radius, how far the anchor may be
			"fate_loop_ticks", 1200.0, "fate_loop_buffer_ticks", 200.0, "fate_loop_buffer_ticks_clock", 400.0, "fate_loop_radius", 48.0, "fate_loop_range", 24.0,
			// scrolls: Bombenregen, Zwillingslunte (how far from you its echo finds a foe)
			"fate_rain_delay_ticks", 60.0, "fate_rain_bombs", 12.0, "fate_rain_radius", 6.0, "fate_rain_range", 32.0,
			"fate_twin_ticks", 600.0, "fate_twin_range", 16.0,
			// hidden secrets: the deeds and their effects (creeper_range: how far a marked creeper looks for your foe)
			"fate_silent_kills", 3.0, "fate_silent_multiplier", 1.2, "fate_heart_heal", 12.0, "fate_heart_chance", 0.08,
			"fate_ember_deed_ticks", 200.0, "fate_ember_fire_ticks", 80.0, "fate_fuse_deed_ticks", 1200.0, "fate_fuse_cooldown_ticks", 40.0, "fate_creeper_range", 24.0,
			// passives: Kurze Lunte, Explosionsfest, Splittermantel, Sprengmeister
			"fate_short_multiplier", 0.75, "fate_proof_multiplier", 0.4, "fate_shrapnel_radius", 2.0, "fate_shrapnel_ticks", 20.0, "fate_master_multiplier", 1.25,
			// PvP
			"fate_pvp_damage_multiplier", 0.5, "fate_pvp_knockback_multiplier", 0.7,
		};
		for (int i = 0; i < kv.length; i += 2) FATE.put((String) kv[i], (Double) kv[i + 1]);
		ABILITY_DEFAULTS.putAll(FATE);
	}

	/**
	 * Mirror path values (0.33.0). Mercury (Hg) is the caster's resource. Reflection: a short window in which projectiles and blows are
	 * turned back; every success stores a copy (Abbild) that mirror_copy fires once. PvP: reflected damage is halved, copied player spells
	 * run at 60 %.
	 */
	static final Map<String, Double> MIRROR = new LinkedHashMap<>();
	static {
		Object[] kv = {
			"mirror_mercury_max", 100.0, "mirror_mercury_upgrade_1", 25.0, "mirror_mercury_upgrade_2", 25.0, "mirror_mercury_regen", 2.0, "mirror_mercury_regen_upgraded", 3.5,
			"charge_mirror_mercury_per_second", 12.0, "mirror_mercury_per_reflection", 12.0, "mirror_mercury_per_hit_mastery", 4.0,
			// parry: window and perfect window in ticks, cone in degrees
			"mirror_parry_window_ticks", 7.0, "mirror_parry_window_ticks_upgraded", 10.0, "mirror_parry_perfect_ticks", 2.0, "mirror_parry_perfect_ticks_upgraded", 4.0,
			"mirror_parry_cone_degrees", 70.0, "mirror_parry_range", 3.0, "mirror_parry_slowmo_ticks", 6.0,
			"mirror_parry_projectile_multiplier", 1.5, "mirror_parry_perfect_multiplier", 2.0, "mirror_parry_melee_multiplier", 1.0, "mirror_parry_melee_knockback", 1.6,
			"mirror_parry_homing", 0.25,
			"mirror_pvp_reflect_multiplier", 0.5, "mirror_pvp_copy_multiplier", 0.6, "mirror_pvp_double_multiplier", 0.5,
			// copy (Abbild)
			"mirror_copy_slots", 1.0, "mirror_copy_slots_upgraded", 2.0, "mirror_copy_expire_ticks", 1200.0, "mirror_copy_spell_multiplier", 0.6,
			"mirror_copy_blow_damage", 4.0, "mirror_copy_blow_hits", 4.0, "mirror_copy_volley_arrows", 5.0, "mirror_copy_arrow_damage", 4.0,
			"mirror_copy_blast_damage", 10.0, "mirror_copy_blast_radius", 4.0, "mirror_copy_fireball_damage", 5.0, "mirror_copy_fang_damage", 5.0,
			"mirror_copy_sonic_damage", 14.0, "mirror_copy_beam_damage", 6.0, "mirror_copy_beam_ticks", 30.0, "mirror_copy_bullet_damage", 4.0,
			"mirror_copy_wither_damage", 8.0, "mirror_copy_web_slow_ticks", 60.0, "mirror_copy_range", 24.0,
			// doubles (Spiegelbilder)
			"mirror_doubles_ticks", 400.0, "mirror_doubles_base", 2.0, "mirror_doubles_third", 3.0, "mirror_doubles_fourth", 4.0, "mirror_doubles_ring", 2.2,
			"mirror_doubles_leash", 6.0, "mirror_doubles_form_ticks", 8.0, "mirror_double_melee_multiplier", 0.4, "mirror_double_melee_range", 2.5, "mirror_double_skill_multiplier", 0.35,
			// skills
			"mirror_shards", 4.0, "mirror_shards_count", 5.0, "mirror_shards_speed", 1.0, "mirror_shards_range", 28.0, "mirror_shards_ricochets", 1.0,
			"mirror_wall_ticks", 160.0, "mirror_wall_width", 5.0, "mirror_wall_height", 3.0, "mirror_wall_range", 8.0, "mirror_wall_push", 0.9,
			"mirror_lance", 9.0, "mirror_lance_range", 12.0, "mirror_lance_grow_ticks", 4.0, "mirror_lance_reel_ticks", 24.0, "mirror_lance_reel_speed", 0.9,
			"mirror_prison_range", 20.0, "mirror_prison_ticks", 80.0, "mirror_prison_punch_damage", 3.0, "mirror_prison_punch_interval_ticks", 16.0, "mirror_prison_reflect", 1.0,
			"mirror_flow_range", 20.0, "mirror_flow_speed", 1.1, "mirror_flow_melt_ticks", 6.0, "mirror_flow_max_ticks", 40.0,
			// bloom (Quecksilberblüte): radius of the forest, damage of the blow the front deals, ticks a struck foe hangs as a chrome statue
			"mirror_bloom_radius", 13.0, "mirror_bloom_damage", 14.0, "mirror_bloom_statue_ticks", 30.0,
			// passives
			"mirror_skin_reflect", 0.15,
			// mastery: Fluessiges Metall
			"mirror_liquid_ticks", 400.0, "mirror_liquid_reach", 1.5, "mirror_liquid_damage_multiplier", 1.5, "mirror_liquid_hole_ticks", 24.0,
			"mirror_liquid_holes_max", 16.0, "mirror_liquid_hole_radius", 0.35,
		};
		for (int i = 0; i < kv.length; i += 2) MIRROR.put((String) kv[i], (Double) kv[i + 1]);
		ABILITY_DEFAULTS.putAll(MIRROR);
	}

	/**
	 * Wind path values (0.34.0, plan 2026-12-03-wind-path). Breath (Atem) pays the skills; momentum (Schwung, 0..100) is built by
	 * speed and drained by standing still, and at 100 the next wind skill is cast as its storm version. Damage in half-hearts.
	 * PvP: Atemraub halved, knockback against players 70 %. Nothing breaks blocks.
	 */
	static final Map<String, Double> WIND = new LinkedHashMap<>();
	static {
		Object[] kv = {
			// breath: max, Tiefer Atem, regen per second and its factors (they stack), none while the eyes are under water
			"wind_breath_max", 100.0, "wind_breath_upgrade", 50.0, "wind_breath_regen", 6.0,
			"wind_breath_regen_moving", 1.5, "wind_breath_regen_airborne", 1.5, "wind_breath_regen_high", 1.25, "wind_breath_high_y", 100.0,
			"wind_breath_moving_speed", 0.1, "charge_wind_breath_per_second", 15.0,
			// momentum: gains per tick / per event, decay per tick after still_ticks standing still, Rueckenwind multiplier
			"wind_momentum_max", 100.0, "wind_momentum_sprint_per_tick", 1.2, "wind_momentum_sprint_speed", 0.28,
			"wind_momentum_fall_per_tick", 2.0, "wind_momentum_fall_speed", 0.6,
			"wind_momentum_per_dash", 25.0, "wind_momentum_per_combo_hit", 6.0, "wind_momentum_per_skill_hit", 4.0,
			"wind_momentum_decay_per_tick", 1.5, "wind_momentum_still_speed", 0.05, "wind_momentum_still_ticks", 20.0, "wind_momentum_tailwind_multiplier", 2.0,
			// hidden secrets: the deeds that awaken them
			"wind_sonic_deed_ticks", 200.0, "wind_crown_deed_y", 200.0,
			// Luftstoss (left-click combo): palm blast, kick sickle, two-hand push; storm = cone hurricane push
			"wind_palm_1", 6.0, "wind_palm_1_knockback", 0.8, "wind_palm_2", 7.0, "wind_palm_2_hits", 2.0, "wind_palm_3", 8.0, "wind_palm_3_knockback", 2.0,
			"wind_palm_3_range", 4.0, "wind_palm_combo_reset_ticks", 20.0, "wind_palm_storm_range", 8.0,
			// Luftsprung (jump key in the air): breath per jump; 1 jump + 1 per momentum_per_extra of momentum, at most max;
			// upward speed and forward push grow from base to full with momentum 0 -> 100
			"wind_air_jump_breath", 10.0, "wind_air_jump_momentum_per_extra", 40.0, "wind_air_jump_max", 3.0,
			"wind_air_jump_up", 0.6, "wind_air_jump_up_full", 0.9, "wind_air_jump_push", 0.15, "wind_air_jump_push_full", 0.55,
			// Windsprung
			"wind_dash_distance", 8.0, "wind_dash_ticks", 5.0, "wind_dash_nofall_ticks", 60.0, "wind_dash_storm_count", 3.0,
			// Wirbelwand
			"wind_ward_ticks", 80.0, "wind_ward_push", 1.5, "wind_ward_radius", 2.5,
			// Atemraub (channel): damage per second rises from start to end; bosses half duration
			"wind_breath_range", 16.0, "wind_breath_ticks", 80.0, "wind_breath_ticks_upgraded", 120.0, "wind_breath_damage_start", 1.0, "wind_breath_damage_end", 4.0,
			"wind_breath_lift", 0.5, "wind_breath_boss_multiplier", 0.5, "wind_breath_ramp_upgraded", 1.5, "wind_breath_storm_cone_degrees", 30.0,
			// Windsichel
			"wind_sickle", 10.0, "wind_sickle_range", 30.0, "wind_sickle_size", 2.5, "wind_sickle_storm_count", 3.0,
			// Wirbelsturm: damage per second inside
			"wind_tornado_ticks", 160.0, "wind_tornado_speed", 0.15, "wind_tornado_height", 6.0, "wind_tornado_pull_radius", 5.0, "wind_tornado_damage", 3.0, "wind_tornado_storm_scale", 2.0,
			// Druckwelle
			"wind_burst", 6.0, "wind_burst_radius", 8.0, "wind_burst_knockback", 2.5,
			// mastery Sturmgestalt; the small tornado of a combo hit: damage per second, model scale
			"wind_form_ticks", 400.0, "wind_form_tornado_ticks", 40.0, "wind_form_tornado_damage", 2.0, "wind_form_tornado_scale", 0.35,
			// secrets (Windgeist: damage per sickle, how far it looks for foes; Vakuum: how far it is aimed)
			"wind_spirit_ticks", 600.0, "wind_spirit_throw_ticks", 30.0, "wind_spirit_damage", 5.0, "wind_spirit_range", 18.0,
			"wind_vacuum_ticks", 100.0, "wind_vacuum_margin", 0.35, "wind_vacuum_range", 24.0,
			"wind_sonic", 16.0, "wind_sonic_range", 14.0, "wind_sonic_cone_degrees", 40.0, "wind_sonic_knockback", 3.0,
			"wind_crown_ticks", 400.0, "wind_crown_lightning", 6.0,
			// passives
			"wind_power_passive_multiplier", 1.25,
			// PvP
			"wind_pvp_breath_multiplier", 0.5, "wind_pvp_knockback_multiplier", 0.7,
		};
		for (int i = 0; i < kv.length; i += 2) WIND.put((String) kv[i], (Double) kv[i + 1]);
		ABILITY_DEFAULTS.putAll(WIND);
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	public static Data D = new Data();

	private Config() {}

	static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("maxi.json"); }

	/** Adds every skill and tree node that is missing, using the built-in defaults. */
	static void fill(Data d) {
		if (d.progression == null) d.progression = new Progression();
		if (d.damage == null) d.damage = new Paths();
		if (d.resources == null) d.resources = new Resources();
		if (d.general == null) d.general = new General();
		if (d.skills == null) d.skills = new LinkedHashMap<>();
		if (d.tree == null) d.tree = new LinkedHashMap<>();
		if (d.abilities == null) d.abilities = new LinkedHashMap<>();
		for (String k : ORDER) d.abilities.putIfAbsent(k, ABILITY_DEFAULTS.get(k));
		for (var e : BONE.entrySet()) d.abilities.putIfAbsent(e.getKey(), e.getValue());
		for (var e : ALCHEMY.entrySet()) d.abilities.putIfAbsent(e.getKey(), e.getValue());
		for (var e : FATE.entrySet()) d.abilities.putIfAbsent(e.getKey(), e.getValue());
		for (var e : MIRROR.entrySet()) d.abilities.putIfAbsent(e.getKey(), e.getValue());
		for (var e : WIND.entrySet()) d.abilities.putIfAbsent(e.getKey(), e.getValue());
		// every value is written back to the file, so a changed default would never arrive: a value still at its old
		// default takes the new one, once; values the admin tuned stay
		if (d._revision < 1) {
			for (var e : LIFE_OLD.entrySet()) if (e.getValue().equals(d.abilities.get(e.getKey()))) d.abilities.put(e.getKey(), ABILITY_DEFAULTS.get(e.getKey()));
			d._revision = 1;
		}
		if (d._revision < 2) d._revision = 2; // revision 2 tuned the misfortune Fate's meteor, gone with the bomb path
		// the removed Decay path: its values leave the file
		d.abilities.keySet().removeIf(k -> k.startsWith("decay_") || k.startsWith("charge_decay_"));
		d.skills.keySet().removeIf(k -> k.startsWith("decay_"));
		d.tree.keySet().removeIf(k -> k.startsWith("decay_"));
		// the misfortune Fate (before the bomb path): its values and skills leave the file
		d.abilities.keySet().removeIf(k -> (k.startsWith("fate_") || k.startsWith("charge_fate_")) && !FATE.containsKey(k));
		d.skills.keySet().removeIf(k -> k.startsWith("fate_") && Skills.node(k) == null);
		d.tree.keySet().removeIf(k -> k.startsWith("fate_") && Skills.node(k) == null);
		for (SkillNode n : Skills.all()) {
			Skill s = Skills.get(n.id());
			if (s != null) d.skills.putIfAbsent(n.id(), new SkillValues(s.cost(), s.cooldown()));
			if (n.kind() != SkillNode.Kind.SECRET) d.tree.putIfAbsent(n.id(), new NodeValues(n.cost(), n.minLevel()));
		}
	}

	/** Server: read (or create) config/maxi.json and write it back complete. */
	public static String load() {
		Data d;
		try {
			d = Files.exists(file()) ? GSON.fromJson(Files.readString(file()), Data.class) : new Data();
			if (d == null) d = new Data();
		} catch (Exception e) {
			Maxi.LOG.error("config/maxi.json is broken, using defaults: {}", e.getMessage());
			d = new Data();
		}
		fill(d);
		D = d;
		try { Files.writeString(file(), GSON.toJson(d)); } catch (Exception e) { Maxi.LOG.error("Could not write config/maxi.json", e); }
		return GSON.toJson(d);
	}

	public static String json() { return GSON.toJson(D); }

	/** Client: take over the values the server sent. */
	public static void apply(String json) {
		try {
			Data d = GSON.fromJson(json, Data.class);
			fill(d);
			D = d;
		} catch (Exception e) {
			Maxi.LOG.error("Bad config from server", e);
		}
	}

	public static void reset() { Data d = new Data(); fill(d); D = d; }

	// ---- lookups
	public static float cost(Skill s) { SkillValues v = D.skills.get(s.id()); return v == null ? s.cost() : v.cost; }
	public static int cooldown(Skill s) { SkillValues v = D.skills.get(s.id()); return v == null ? s.cooldown() : v.cooldownTicks; }
	public static int points(SkillNode n) { NodeValues v = D.tree.get(n.id()); return v == null ? n.cost() : v.points; }
	public static int minLevel(SkillNode n) { NodeValues v = D.tree.get(n.id()); return v == null ? n.minLevel() : v.minLevel; }

	public static double dmg(String key) {
		Double v = D.abilities.get(key);
		return v != null ? v : ABILITY_DEFAULTS.getOrDefault(key, 1.0);
	}

	public static int xpNeeded(int level) {
		Progression p = D.progression;
		return Math.max(1, p.xpBase + p.xpPerLevel * level + p.xpPerLevelSquared * level * level);
	}

	public static double damage(PathType p) {
		if (p == null) return 1;
		return switch (p) {
			case EARTH -> D.damage.earth;
			case BLOOD -> D.damage.blood;
			case NECRO -> D.damage.necro;
			case ALCHEMY -> D.damage.alchemy;
			case NATURE -> D.damage.nature;
			case TIME -> D.damage.time;
			case LIGHT -> D.damage.light;
			case BONE -> D.damage.bone;
			case FATE -> D.damage.fate;
			case MIRROR -> D.damage.mirror;
			case WIND -> D.damage.wind;
		};
	}
}
