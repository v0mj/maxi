package com.maxi;

import com.maxi.boss.BossSpawning;
import com.maxi.boss.Rituals;
import com.maxi.magic.MagicState;
import com.maxi.magic.ServerEvents;
import com.maxi.magic.Skills;
import com.maxi.net.Net;
import com.maxi.registry.*;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Maxi implements ModInitializer {
	public static final String ID = "maxi";
	public static final Logger LOG = LoggerFactory.getLogger(ID);

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(ID, path);
	}

	@Override
	public void onInitialize() {
		ModParticles.init();
		ModSounds.init();
		com.maxi.paths.light.LightFx.init();
		com.maxi.paths.nature.NatureFx.init();
		com.maxi.paths.blood.BloodFx.init();
		com.maxi.paths.time.TimeFx.init();
		ModEffects.init();
		ModEntities.init();
		ModItems.init();
		MagicState.init();
		Skills.init();
		Net.init();
		com.maxi.perf.Perf.init();
		ServerEvents.init();
		com.maxi.paths.fate.FateSpirit.init();
		com.maxi.paths.mirror.MirrorDoubles.init();
		Rituals.init();
		com.maxi.magic.MaxiAdvancements.init();
		BossSpawning.init();
		LootInjector.init();
		MaxiCommands.init();
		Config.reset();
	}
}
