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
		public double earth = 1, blood = 1, necro = 1, water = 1, nature = 1, time = 1, light = 1, bone = 1, decay = 1, illusion = 1;
	}

	public static class Resources {
		public String _info = "multiplier on passive refill of stamina (earth), water and sap (nature)";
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
		/** Which balance pass of the Decay path this file has (older files get its values once, on load). */
		public int decayBalance = 0;
	}

	/** The Decay balance pass the built-in values belong to (0.26.1). */
	static final int DECAY_BALANCE = 2;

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
		Map.entry("water_bolt", 6.0),
		Map.entry("water_whip_tick", 3.0),
		Map.entry("water_wave", 5.0),
		Map.entry("water_tsunami", 14.0),
		Map.entry("water_bubble_tick", 1.5),
		Map.entry("water_whirlpool_tick", 2.0),
		Map.entry("water_tide", 8.0),
		Map.entry("water_ice", 4.0),
		Map.entry("water_steam", 5.0),
		Map.entry("earth_gravity_range", 32.0),
		Map.entry("earth_gravity_radius", 8.0),
		Map.entry("earth_barrage_range", 48.0),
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
		Map.entry("water_whip_range", 8.0),
		Map.entry("water_whip_radius", 0.0),
		Map.entry("water_bubble_range", 24.0),
		Map.entry("water_bubble_duration_ticks", 80.0),
		Map.entry("water_heal_regeneration_ticks", 160.0),
		Map.entry("water_whirlpool_range", 28.0),
		Map.entry("water_whirlpool_radius", 7.0),
		Map.entry("water_tide_range", 30.0),
		Map.entry("water_tide_radius", 0.0),
		Map.entry("water_ice_range", 24.0),
		Map.entry("water_ice_bound_ticks", 100.0),
		Map.entry("water_steam_radius", 7.0),
		Map.entry("water_steam_blindness_ticks", 50.0),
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
		Map.entry("water_max", 100.0),
		Map.entry("water_upgrade_1", 50.0),
		Map.entry("water_upgrade_2", 50.0),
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
		Map.entry("water_power_passive_multiplier", 1.25),
		Map.entry("nature_power_passive_multiplier", 1.25),
		Map.entry("xp_booster_ticks", 72000.0),
		Map.entry("nature_sap_regen", 2.0),
		Map.entry("nature_sap_regen_per_plant", 0.15),
		Map.entry("nature_heal_multiplier", 1.5),
		Map.entry("nature_seed", 5.0),
		Map.entry("nature_m1_cooldown_ticks", 8.0),
		Map.entry("nature_seed_heal", 2.0),
		Map.entry("nature_seed_speed", 1.6),
		Map.entry("nature_roots", 1.5),
		Map.entry("nature_roots_radius", 3.5),
		Map.entry("nature_roots_range", 24.0),
		Map.entry("nature_roots_ticks", 60.0),
		Map.entry("nature_roots_ticks_upgraded", 100.0),
		Map.entry("nature_tree_heal", 2.0),
		Map.entry("nature_tree_radius", 6.0),
		Map.entry("nature_tree_ticks", 300.0),
		Map.entry("nature_tree_range", 12.0),
		Map.entry("nature_fruit_heal", 6.0),
		Map.entry("nature_wall", 2.0),
		Map.entry("nature_wall_ticks", 200.0),
		Map.entry("nature_blossom_heal", 8.0),
		Map.entry("nature_blossom_radius", 8.0),
		Map.entry("nature_giant", 16.0),
		Map.entry("nature_giant_radius", 4.0),
		Map.entry("nature_giant_range", 24.0),
		Map.entry("nature_grove_ticks", 400.0),
		Map.entry("nature_grove_radius", 10.0),
		Map.entry("nature_grove_heal", 1.0),
		Map.entry("nature_grove_slam", 8.0),
		Map.entry("nature_rebirth_ticks", 400.0),
		Map.entry("nature_rebirth_range", 16.0),
		Map.entry("nature_rebirth_heal", 8.0),
		Map.entry("nature_spring_ticks", 400.0),
		Map.entry("nature_spring_radius", 7.0),
		Map.entry("charge_move_speed_multiplier", 0.35),
		Map.entry("charge_earth_stamina_per_second", 14.0),
		Map.entry("charge_blood_per_second", 5.0),
		Map.entry("charge_necro_souls_per_second", 0.6),
		Map.entry("charge_water_per_second", 6.0),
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
		Map.entry("light_m1_slam_radius", 2.5),
		Map.entry("light_blade_cooldown_ticks", 6.0),
		Map.entry("light_blade_spin_cooldown_ticks", 11.0),
		Map.entry("light_step_distance", 10.0),
		Map.entry("light_step_width", 1.6),
		Map.entry("light_combo_heal", 2.0),
		Map.entry("light_leap", 8.0),
		Map.entry("light_leap_radius", 5.0),
		Map.entry("light_leap_up", 1.15),
		Map.entry("light_leap_forward", 0.9),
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
	private static final java.util.List<String> ORDER = java.util.List.of("earth_shot", "earth_barrage_per_block", "earth_spike", "earth_leap_landing", "earth_tremor", "earth_meteor", "earth_gravity_tick", "earth_magma_bonus", "blood_bleed_tick_base", "blood_bleed_tick_per_stack", "necro_reap", "necro_bolt", "necro_soulstorm_tick", "necro_curse", "necro_cage", "necro_corpse_burst", "water_bolt", "water_whip_tick", "water_wave", "water_tsunami", "water_bubble_tick", "water_whirlpool_tick", "water_tide", "water_ice", "water_steam", "earth_gravity_range", "earth_gravity_radius", "earth_barrage_range", "earth_skin_duration_ticks", "earth_leap_duration_ticks", "earth_meteor_range", "earth_magma_duration_ticks", "necro_reap_radius", "necro_soulstorm_radius", "necro_sacrifice_absorption_ticks", "necro_call_damage_boost_ticks", "necro_call_movement_speed_ticks", "necro_call_glowing_ticks", "necro_curse_range", "necro_cage_range", "necro_corpse_burst_radius", "necro_try_lich_veil_absorption_ticks", "necro_try_lich_veil_damage_resistance_ticks", "necro_lichveil_cooldown_ticks", "water_whip_range", "water_whip_radius", "water_bubble_range", "water_bubble_duration_ticks", "water_heal_regeneration_ticks", "water_whirlpool_range", "water_whirlpool_radius", "water_tide_range", "water_tide_radius", "water_ice_range", "water_ice_bound_ticks", "water_steam_radius", "water_steam_blindness_ticks", "earth_stamina_max", "earth_stamina_upgrade_1", "earth_stamina_upgrade_2", "earth_stamina_regen_per_tick_upgraded", "earth_stamina_regen_per_tick", "earth_orbit_blocks", "earth_orbit_upgrade_1", "earth_orbit_upgrade_2", "blood_max", "blood_upgrade_1", "blood_upgrade_2", "blood_second_heart_multiplier", "necro_souls_max_upgraded", "necro_souls_max", "necro_minions_base", "necro_minions_upgrade_1", "necro_minions_upgrade_2", "water_max", "water_upgrade_1", "water_upgrade_2", "nature_sap_max", "nature_sap_upgrade_1", "nature_sap_upgrade_2", "earth_power_passive_multiplier", "blood_power_passive_multiplier", "blood_m1", "blood_m1_cooldown_ticks", "blood_m1_wave_cooldown_ticks", "blood_m1_wave", "blood_m1_drain", "blood_wave_speed", "blood_gain_per_hit", "blood_regen", "blood_bats", "blood_bats_ticks", "blood_bats_speed", "blood_drain_tick", "blood_drain_heal", "blood_drain_range", "blood_moon_ticks", "blood_moon_heal", "blood_chains", "blood_chains_radius", "blood_chains_range", "blood_cloak_ticks", "blood_crit_multiplier", "blood_crit_upgraded", "blood_lord_ticks", "blood_lord_multiplier", "blood_servants_ticks", "blood_servant_hit", "blood_rain_ticks", "blood_rain_radius", "blood_rain_heal", "blood_rain_range", "necro_power_passive_multiplier", "water_power_passive_multiplier", "nature_power_passive_multiplier", "charge_move_speed_multiplier", "charge_earth_stamina_per_second", "charge_blood_per_second", "charge_necro_souls_per_second", "charge_water_per_second", "charge_nature_sap_per_second", "time_chronos_max", "time_chronos_upgrade_1", "time_chronos_upgrade_2", "time_chronos_regen", "time_chronos_regen_upgraded", "time_power_passive_multiplier", "charge_time_chronos_per_second", "time_slow_range", "time_slow_radius", "time_slow_duration_ticks", "time_slow_speed_factor", "time_rewind_seconds", "time_rewind_seconds_upgraded", "time_haste_duration_ticks", "time_haste_duration_ticks_upgraded", "time_haste_speed_level", "time_blink_distance", "time_echo_range", "time_echo_delay_ticks", "time_echo_repeat_multiplier", "time_foresight_duration_ticks", "time_age_range", "time_age_duration_ticks", "time_age_tick", "time_stasis_range", "time_stasis_duration_ticks", "time_stasis_release_multiplier", "time_stop_radius", "time_stop_duration_ticks", "time_accelerate_duration_ticks", "time_accelerate_radius", "time_accelerate_furnace_speed", "time_dilation_duration_ticks", "time_dilation_radius", "time_dilation_speed_factor", "light_max", "light_upgrade_1", "light_upgrade_2", "light_regen", "light_regen_upgraded", "light_power_passive_multiplier", "charge_light_per_second", "light_holy_multiplier", "light_m1", "light_m1_slam_radius", "light_blade_cooldown_ticks", "light_blade_spin_cooldown_ticks", "light_step_distance", "light_step_width", "light_combo_heal", "light_leap", "light_leap_radius", "light_leap_up", "light_leap_forward", "light_consecrate_slam", "light_consecrate_tick", "light_consecrate_heal", "light_consecrate_radius", "light_consecrate_ticks", "light_throw", "light_throw_range", "light_judgement", "light_judgement_radius", "light_judgement_range", "light_judgement_stun_ticks", "light_double_multiplier", "light_bastion_radius", "light_bastion_ticks", "light_bastion_burst", "light_bastion_tick", "light_avatar_ticks", "light_avatar_echo", "light_angelfall", "light_angelfall_radius", "light_angelfall_range", "light_aegis_ticks", "xp_booster_ticks", "nature_sap_regen", "nature_sap_regen_per_plant", "nature_heal_multiplier", "nature_seed", "nature_m1_cooldown_ticks", "nature_seed_heal", "nature_seed_speed", "nature_roots", "nature_roots_radius", "nature_roots_range", "nature_roots_ticks", "nature_roots_ticks_upgraded", "nature_tree_heal", "nature_tree_radius", "nature_tree_ticks", "nature_tree_range", "nature_fruit_heal", "nature_wall", "nature_wall_ticks", "nature_blossom_heal", "nature_blossom_radius", "nature_giant", "nature_giant_radius", "nature_giant_range", "nature_grove_ticks", "nature_grove_radius", "nature_grove_heal", "nature_grove_slam", "nature_rebirth_ticks", "nature_rebirth_range", "nature_rebirth_heal", "nature_spring_ticks", "nature_spring_radius");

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

	/** Decay path values (took Shadow's place in 0.26.0). Decay intensity runs 0..100 per creature (paths/decay/Decay). */
	static final Map<String, Double> DECAY = new LinkedHashMap<>();
	static {
		Object[] kv = {
			"decay_entropy_max", 100.0, "decay_entropy_upgrade_1", 60.0, "decay_entropy_regen", 1.5, "charge_decay_entropy_per_second", 12.0,
			"decay_power_passive_multiplier", 1.25, "decay_entropy_per_decay", 0.08, "decay_entropy_per_kill", 8.0,
			"decay_fade_delay_ticks", 60.0, "decay_fade_per_second", 8.0, "decay_fade_delay_ticks_lasting", 140.0, "decay_fade_per_second_lasting", 4.0,
			"decay_tick_damage", 0.35, "decay_max_slow", 0.5, "decay_max_slow_player", 0.3, "decay_terminal_vulnerability", 0.15, "decay_terminal_max_ticks", 120.0, "decay_terminal_fall_back", 70.0,
			"decay_player_resistance", 0.5, "decay_player_damage_multiplier", 0.5, "decay_player_fade_multiplier", 2.0,
			"decay_flesh_range", 14.0, "decay_flesh_max_ticks", 140.0, "decay_flesh_rate", 0.7, "decay_flesh_upkeep_per_second", 6.0, "decay_flesh_tick_damage", 0.3,
			"decay_flesh_burst", 5.0, "decay_flesh_burst_per_decay", 0.06, "decay_flesh_burst_ticks", 50.0,
			"decay_ground_range", 18.0, "decay_ground_radius", 3.5, "decay_ground_ticks", 160.0, "decay_ground_rate", 4.0,
			"decay_decompose_range", 20.0, "decay_decompose", 4.0, "decay_decompose_per_decay", 0.16,
			"decay_roots_range", 18.0, "decay_roots_radius", 3.0, "decay_roots_hold_ticks", 60.0, "decay_roots", 3.0, "decay_roots_decay", 16.0,
			"decay_plague_ticks", 160.0, "decay_plague_speed", 0.12, "decay_plague_radius", 2.6, "decay_plague_rate", 3.5,
			"decay_wave_length", 13.0, "decay_wave", 5.0, "decay_wave_decay", 22.0,
			"decay_grasp_range", 16.0, "decay_grasp", 10.0, "decay_grasp_decay", 28.0, "decay_grasp_hold_ticks", 36.0,
			"decay_collapse_radius", 12.0, "decay_collapse", 4.0, "decay_collapse_per_decay", 0.18, "decay_collapse_spread", 15.0, "decay_collapse_min_decay", 35.0,
			"decay_transform_ticks", 240.0, "decay_transform_multiplier", 1.4, "decay_transform_cost_multiplier", 0.75,
			"decay_final_ticks", 300.0, "decay_final_ticks_enhanced", 400.0, "decay_final_radius", 8.0, "decay_final_rate", 3.0, "decay_final_multiplier", 1.8,
			"decay_aura_radius", 4.0, "decay_aura_radius_2", 6.0, "decay_aura_rate", 1.2, "decay_aura_rate_2", 2.4,
			"decay_spread_radius", 3.5, "decay_spread_share", 0.25, "decay_accel_multiplier", 1.3, "decay_resist", 0.2, "decay_regen_multiplier", 2.0,
			"decay_regen_heal", 0.15,
		};
		for (int i = 0; i < kv.length; i += 2) DECAY.put((String) kv[i], (Double) kv[i + 1]);
		ABILITY_DEFAULTS.putAll(DECAY);
	}

	/**
	 * Illusion path values (Infinite Reflections, 0.29.0). Mirage comes from deceiving: foes that strike or chase an illusion,
	 * real hits landed soon after repositioning, a dodged blow; every foe pays out only now and then (illusion_deceive_cooldown_ticks).
	 */
	static final Map<String, Double> ILLUSION = new LinkedHashMap<>();
	static {
		Object[] kv = {
			"illusion_mirage_max", 100.0, "illusion_mirage_regen", 0.8, "charge_illusion_mirage_per_second", 12.0,
			"illusion_gain_hit", 2.0, "illusion_gain_decoy_struck", 5.0, "illusion_gain_retarget", 1.5, "illusion_gain_reposition_hit", 3.0,
			"illusion_gain_misdirect", 12.0, "illusion_gain_endless", 2.0, "illusion_deceive_cooldown_ticks", 100.0, "illusion_gain_cast_cap", 12.0,
			"illusion_clone_health", 2.0, "illusion_retarget_radius", 12.0, "illusion_retarget_radius_presence", 18.0,
			"illusion_retarget_chance", 0.5, "illusion_retarget_chance_presence", 0.85, "illusion_deceived_ticks", 100.0,
			"illusion_mimic_delay_ticks", 6.0, "illusion_mimic_delay_ticks_replication", 3.0, "illusion_replication_life_multiplier", 1.5,
			"illusion_doubles_count", 3.0, "illusion_doubles_count_infinite", 5.0, "illusion_doubles_ticks", 200.0, "illusion_doubles_spread", 2.6,
			"illusion_step_distance", 6.0, "illusion_step_decoy_ticks", 30.0, "illusion_step_chain", 3.0, "illusion_step_chain_window_ticks", 40.0,
			"illusion_momentum_multiplier", 1.4, "illusion_momentum_ticks", 80.0, "illusion_reposition_window_ticks", 60.0,
			"illusion_assault_range", 16.0, "illusion_assault_clones", 4.0, "illusion_assault_clones_infinite", 8.0, "illusion_assault_radius", 5.0,
			"illusion_assault", 12.0, "illusion_assault_waves_infinite", 2.0,
			"illusion_prison_range", 18.0, "illusion_prison_radius", 5.0, "illusion_prison_radius_infinite", 7.0, "illusion_prison_ticks", 140.0,
			"illusion_prison_tick", 1.0, "illusion_prison_burst", 6.0, "illusion_prison_phantoms", 3.0, "illusion_prison_phantoms_infinite", 6.0,
			"illusion_prison_lunge_ticks", 30.0,
			"illusion_misdirect_range", 20.0, "illusion_misdirect_window_ticks", 60.0, "illusion_misdirect_radius_infinite", 10.0,
			"illusion_misdirect_clones_infinite", 2.0, "illusion_misdirect_reposition", 3.0,
			"illusion_shatter_ticks", 60.0,
			"illusion_infinite_ticks", 300.0, "illusion_infinite_multiplier", 1.3, "illusion_infinite_life_multiplier", 1.5, "illusion_infinite_orbiters", 2.0,
		};
		for (int i = 0; i < kv.length; i += 2) ILLUSION.put((String) kv[i], (Double) kv[i + 1]);
		ABILITY_DEFAULTS.putAll(ILLUSION);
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
		for (var e : ILLUSION.entrySet()) d.abilities.putIfAbsent(e.getKey(), e.getValue());
		// the Decay path was rebalanced after its first release: a file written before gets the new values once
		boolean rebalance = d.decayBalance < DECAY_BALANCE;
		for (var e : DECAY.entrySet()) { if (rebalance) d.abilities.put(e.getKey(), e.getValue()); else d.abilities.putIfAbsent(e.getKey(), e.getValue()); }
		for (SkillNode n : Skills.all()) {
			Skill s = Skills.get(n.id());
			if (s != null && rebalance && n.path() == PathType.DECAY) d.skills.put(n.id(), new SkillValues(s.cost(), s.cooldown()));
			if (s != null) d.skills.putIfAbsent(n.id(), new SkillValues(s.cost(), s.cooldown()));
			if (n.kind() != SkillNode.Kind.SECRET) d.tree.putIfAbsent(n.id(), new NodeValues(n.cost(), n.minLevel()));
		}
		d.decayBalance = DECAY_BALANCE;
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
			case WATER -> D.damage.water;
			case NATURE -> D.damage.nature;
			case TIME -> D.damage.time;
			case LIGHT -> D.damage.light;
			case BONE -> D.damage.bone;
			case DECAY -> D.damage.decay;
			case ILLUSION -> D.damage.illusion;
		};
	}
}
