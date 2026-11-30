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
		public double earth = 1, blood = 1, necro = 1, water = 1, nature = 1, time = 1, light = 1;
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
		public String _abilitiesInfo = "every ability number: plain/_tick = damage in half-hearts (_tick = per hit while it lasts), _ticks = duration (20 = 1 s), _range/_radius = blocks, _max/_upgrade = resource caps. Path damage multipliers apply on top of damage";
		public Map<String, Double> abilities = new LinkedHashMap<>();
		public String _skillsInfo = "cost in the path's resource; cooldown in ticks (20 ticks = 1 second)";
		public Map<String, SkillValues> skills = new LinkedHashMap<>();
		public String _treeInfo = "skill tree: points to unlock and minimum path level";
		public Map<String, NodeValues> tree = new LinkedHashMap<>();
	}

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
		Map.entry("blood_leech_bite_per_second", 1.5),
		Map.entry("blood_leech_lifetime_ticks", 200.0),
		Map.entry("blood_leech_burst_base", 4.0),
		Map.entry("blood_leech_burst_per_drank", 0.8),
		Map.entry("blood_siphon_tick_leeched", 1.6),
		Map.entry("blood_siphon_tick", 1.0),
		Map.entry("blood_lance", 8.0),
		Map.entry("blood_mist", 4.0),
		Map.entry("blood_burst_bleed_base", 2.0),
		Map.entry("blood_burst_bleed_per_stack", 2.5),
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
		Map.entry("nature_vines", 3.0),
		Map.entry("nature_thorns_sharp", 5.5),
		Map.entry("nature_thorns", 4.0),
		Map.entry("nature_roots", 7.0),
		Map.entry("nature_overgrowth", 6.0),
		Map.entry("nature_pollen", 2.0),
		Map.entry("nature_titan", 20.0),
		Map.entry("nature_barkskin_thorns_sharp", 4.0),
		Map.entry("nature_barkskin_thorns", 2.5),
		Map.entry("nature_hand_throw_force_grip", 4.6),
		Map.entry("nature_hand_throw_force", 3.7),
		Map.entry("earth_gravity_range", 32.0),
		Map.entry("earth_gravity_radius", 8.0),
		Map.entry("earth_barrage_range", 48.0),
		Map.entry("earth_skin_duration_ticks", 400.0),
		Map.entry("earth_leap_duration_ticks", 140.0),
		Map.entry("earth_meteor_range", 64.0),
		Map.entry("earth_magma_duration_ticks", 400.0),
		Map.entry("blood_slash_range", 24.0),
		Map.entry("blood_shield_absorption_ticks", 600.0),
		Map.entry("blood_shield_duration_ticks", 600.0),
		Map.entry("blood_bind_range", 28.0),
		Map.entry("blood_bind_duration_ticks", 70.0),
		Map.entry("blood_bind_duration_ticks_2", 70.0),
		Map.entry("blood_bind_bleed_stacks", 1.0),
		Map.entry("blood_bind_bleed_ticks", 120.0),
		Map.entry("blood_mist_radius", 1.8),
		Map.entry("blood_mist_bleed_stacks", 2.0),
		Map.entry("blood_mist_bleed_ticks", 140.0),
		Map.entry("blood_mist_duration_ticks", 9.0),
		Map.entry("blood_frenzy_movement_speed_ticks", 240.0),
		Map.entry("blood_frenzy_damage_boost_ticks", 240.0),
		Map.entry("blood_frenzy_duration_ticks", 240.0),
		Map.entry("blood_hemorrhage_radius", 18.0),
		Map.entry("blood_exsanguinate_radius", 24.0),
		Map.entry("blood_geyser_range", 32.0),
		Map.entry("blood_heartsight_radius", 48.0),
		Map.entry("blood_heartsight_glowing_ticks", 300.0),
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
		Map.entry("nature_vines_range", 24.0),
		Map.entry("nature_vines_duration_ticks", 60.0),
		Map.entry("nature_hand_range", 18.0),
		Map.entry("nature_thorns_range", 48.0),
		Map.entry("nature_roots_radius", 0.0),
		Map.entry("nature_roots_bound_ticks", 30.0),
		Map.entry("nature_bloom_regeneration_ticks", 160.0),
		Map.entry("nature_spores_range", 24.0),
		Map.entry("nature_spores_radius", 3.5),
		Map.entry("nature_spores_poison_ticks", 60.0),
		Map.entry("nature_spores_movement_slowdown_ticks", 60.0),
		Map.entry("nature_bark_absorption_ticks", 600.0),
		Map.entry("nature_bark_damage_resistance_ticks", 600.0),
		Map.entry("nature_bark_duration_ticks", 600.0),
		Map.entry("nature_overgrowth_bound_ticks", 50.0),
		Map.entry("nature_titan_range", 40.0),
		Map.entry("nature_bees_range", 28.0),
		Map.entry("nature_pollen_radius", 8.0),
		Map.entry("nature_pollen_blindness_ticks", 80.0),
		Map.entry("nature_pollen_movement_slowdown_ticks", 80.0),
		Map.entry("nature_pollen_weakness_ticks", 80.0),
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
		Map.entry("necro_power_passive_multiplier", 1.25),
		Map.entry("water_power_passive_multiplier", 1.25),
		Map.entry("nature_power_passive_multiplier", 1.25),
		Map.entry("blood_leech_drink_interval_ticks", 20.0),
		Map.entry("blood_leech_blood_per_bite", 4.0),
		Map.entry("nature_hand_hold_ticks_grip", 300.0),
		Map.entry("nature_hand_hold_ticks", 200.0),
		Map.entry("nature_hand_reach_max_grip", 9.0),
		Map.entry("nature_hand_reach_max", 7.0),
		Map.entry("nature_hand_upkeep_per_half_second", 0.8),
		Map.entry("charge_move_speed_multiplier", 0.35),
		Map.entry("charge_earth_stamina_per_second", 14.0),
		Map.entry("charge_blood_per_second", 5.0),
		Map.entry("charge_necro_souls_per_second", 0.6),
		Map.entry("charge_water_per_second", 6.0),
		Map.entry("charge_nature_sap_per_second", 9.0),
		Map.entry("blood_leech_heal_per_bite", 0.5),
		Map.entry("blood_siphon_heal_per_pulse", 0.4),
		Map.entry("blood_siphon_heal_per_pulse_leech_passive", 1.0),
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
		Map.entry("light_ray", 6.0),
		Map.entry("light_ray_range", 32.0),
		Map.entry("light_ray_bounces", 2.0),
		Map.entry("light_flash", 2.0),
		Map.entry("light_flash_radius", 7.0),
		Map.entry("light_flash_blind_ticks", 80.0),
		Map.entry("light_dash", 5.0),
		Map.entry("light_dash_distance", 12.0),
		Map.entry("light_prism_ticks", 200.0),
		Map.entry("light_prism_ray", 3.0),
		Map.entry("light_prism_radius", 12.0),
		Map.entry("light_mirror_ticks", 120.0),
		Map.entry("light_lance", 14.0),
		Map.entry("light_lance_radius", 3.5),
		Map.entry("light_lance_range", 30.0),
		Map.entry("light_dawn_heal", 6.0),
		Map.entry("light_dawn_regen_ticks", 200.0),
		Map.entry("light_dawn_radius", 8.0),
		Map.entry("light_beam_tick", 1.5),
		Map.entry("light_beam_range", 24.0),
		Map.entry("light_beam_upkeep", 0.8),
		Map.entry("light_holy_multiplier", 1.5),
		Map.entry("light_sun_radius", 18.0),
		Map.entry("light_sun_ray", 8.0),
		Map.entry("light_sun_ticks", 100.0),
		Map.entry("light_sun_burst", 12.0),
		Map.entry("light_halo_ticks", 400.0),
		Map.entry("light_halo_tick", 3.0),
		Map.entry("light_veil_ticks", 300.0),
		Map.entry("light_flight_ticks", 200.0),
		Map.entry("light_flight_speed", 0.12),
		Map.entry("light_flight_touch", 3.0),
		Map.entry("light_m1", 5.0),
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
	private static final java.util.List<String> ORDER = java.util.List.of("earth_shot", "earth_barrage_per_block", "earth_spike", "earth_leap_landing", "earth_tremor", "earth_meteor", "earth_gravity_tick", "earth_magma_bonus", "blood_leech_bite_per_second", "blood_leech_lifetime_ticks", "blood_leech_burst_base", "blood_leech_burst_per_drank", "blood_siphon_tick_leeched", "blood_siphon_tick", "blood_lance", "blood_mist", "blood_burst_bleed_base", "blood_burst_bleed_per_stack", "blood_bleed_tick_base", "blood_bleed_tick_per_stack", "necro_reap", "necro_bolt", "necro_soulstorm_tick", "necro_curse", "necro_cage", "necro_corpse_burst", "water_bolt", "water_whip_tick", "water_wave", "water_tsunami", "water_bubble_tick", "water_whirlpool_tick", "water_tide", "water_ice", "water_steam", "nature_vines", "nature_thorns_sharp", "nature_thorns", "nature_roots", "nature_overgrowth", "nature_pollen", "nature_titan", "nature_barkskin_thorns_sharp", "nature_barkskin_thorns", "nature_hand_throw_force_grip", "nature_hand_throw_force", "earth_gravity_range", "earth_gravity_radius", "earth_barrage_range", "earth_skin_duration_ticks", "earth_leap_duration_ticks", "earth_meteor_range", "earth_magma_duration_ticks", "blood_slash_range", "blood_shield_absorption_ticks", "blood_shield_duration_ticks", "blood_bind_range", "blood_bind_duration_ticks", "blood_bind_duration_ticks_2", "blood_bind_bleed_stacks", "blood_bind_bleed_ticks", "blood_mist_radius", "blood_mist_bleed_stacks", "blood_mist_bleed_ticks", "blood_mist_duration_ticks", "blood_frenzy_movement_speed_ticks", "blood_frenzy_damage_boost_ticks", "blood_frenzy_duration_ticks", "blood_hemorrhage_radius", "blood_exsanguinate_radius", "blood_geyser_range", "blood_heartsight_radius", "blood_heartsight_glowing_ticks", "necro_reap_radius", "necro_soulstorm_radius", "necro_sacrifice_absorption_ticks", "necro_call_damage_boost_ticks", "necro_call_movement_speed_ticks", "necro_call_glowing_ticks", "necro_curse_range", "necro_cage_range", "necro_corpse_burst_radius", "necro_try_lich_veil_absorption_ticks", "necro_try_lich_veil_damage_resistance_ticks", "water_whip_range", "water_whip_radius", "water_bubble_range", "water_bubble_duration_ticks", "water_heal_regeneration_ticks", "water_whirlpool_range", "water_whirlpool_radius", "water_tide_range", "water_tide_radius", "water_ice_range", "water_ice_bound_ticks", "water_steam_radius", "water_steam_blindness_ticks", "nature_vines_range", "nature_vines_duration_ticks", "nature_hand_range", "nature_thorns_range", "nature_roots_radius", "nature_roots_bound_ticks", "nature_bloom_regeneration_ticks", "nature_spores_range", "nature_spores_radius", "nature_spores_poison_ticks", "nature_spores_movement_slowdown_ticks", "nature_bark_absorption_ticks", "nature_bark_damage_resistance_ticks", "nature_bark_duration_ticks", "nature_overgrowth_bound_ticks", "nature_titan_range", "nature_bees_range", "nature_pollen_radius", "nature_pollen_blindness_ticks", "nature_pollen_movement_slowdown_ticks", "nature_pollen_weakness_ticks", "earth_stamina_max", "earth_stamina_upgrade_1", "earth_stamina_upgrade_2", "earth_stamina_regen_per_tick_upgraded", "earth_stamina_regen_per_tick", "earth_orbit_blocks", "earth_orbit_upgrade_1", "earth_orbit_upgrade_2", "blood_max", "blood_upgrade_1", "blood_upgrade_2", "blood_second_heart_multiplier", "necro_souls_max_upgraded", "necro_souls_max", "necro_minions_base", "necro_minions_upgrade_1", "necro_minions_upgrade_2", "water_max", "water_upgrade_1", "water_upgrade_2", "nature_sap_max", "nature_sap_upgrade_1", "nature_sap_upgrade_2", "earth_power_passive_multiplier", "blood_power_passive_multiplier", "necro_power_passive_multiplier", "water_power_passive_multiplier", "nature_power_passive_multiplier", "blood_leech_drink_interval_ticks", "blood_leech_blood_per_bite", "nature_hand_hold_ticks_grip", "nature_hand_hold_ticks", "nature_hand_reach_max_grip", "nature_hand_reach_max", "nature_hand_upkeep_per_half_second", "charge_move_speed_multiplier", "charge_earth_stamina_per_second", "charge_blood_per_second", "charge_necro_souls_per_second", "charge_water_per_second", "charge_nature_sap_per_second", "blood_leech_heal_per_bite", "blood_siphon_heal_per_pulse", "blood_siphon_heal_per_pulse_leech_passive", "time_chronos_max", "time_chronos_upgrade_1", "time_chronos_upgrade_2", "time_chronos_regen", "time_chronos_regen_upgraded", "time_power_passive_multiplier", "charge_time_chronos_per_second", "time_slow_range", "time_slow_radius", "time_slow_duration_ticks", "time_slow_speed_factor", "time_rewind_seconds", "time_rewind_seconds_upgraded", "time_haste_duration_ticks", "time_haste_duration_ticks_upgraded", "time_haste_speed_level", "time_blink_distance", "time_echo_range", "time_echo_delay_ticks", "time_echo_repeat_multiplier", "time_foresight_duration_ticks", "time_age_range", "time_age_duration_ticks", "time_age_tick", "time_stasis_range", "time_stasis_duration_ticks", "time_stasis_release_multiplier", "time_stop_radius", "time_stop_duration_ticks", "time_accelerate_duration_ticks", "time_accelerate_radius", "time_accelerate_furnace_speed", "time_dilation_duration_ticks", "time_dilation_radius", "time_dilation_speed_factor", "light_max", "light_upgrade_1", "light_upgrade_2", "light_regen", "light_regen_upgraded", "light_power_passive_multiplier", "charge_light_per_second", "light_ray", "light_ray_range", "light_ray_bounces", "light_flash", "light_flash_radius", "light_flash_blind_ticks", "light_dash", "light_dash_distance", "light_prism_ticks", "light_prism_ray", "light_prism_radius", "light_mirror_ticks", "light_lance", "light_lance_radius", "light_lance_range", "light_dawn_heal", "light_dawn_regen_ticks", "light_dawn_radius", "light_beam_tick", "light_beam_range", "light_beam_upkeep", "light_holy_multiplier", "light_sun_radius", "light_sun_ray", "light_sun_ticks", "light_sun_burst", "light_halo_ticks", "light_halo_tick", "light_veil_ticks", "light_flight_ticks", "light_flight_speed", "light_flight_touch", "light_m1");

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
			case WATER -> D.damage.water;
			case NATURE -> D.damage.nature;
			case TIME -> D.damage.time;
			case LIGHT -> D.damage.light;
		};
	}
}
