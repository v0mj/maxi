package com.maxi.magic;

import com.maxi.Config;
import com.maxi.Maxi;
import com.maxi.fx.Fx;
import com.maxi.net.Net;
import com.maxi.paths.earth.EarthSkills;
import com.maxi.paths.earth.TerrainHealer;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Hold B: a gathering stance. You move slowly, your path's resource refills much faster and its
 * energy spirals in toward you. Taking damage, casting or letting go ends it.
 */
public final class ChargeStance {
	private static final ResourceLocation SLOW = Maxi.id("charge_slow");
	private static final Map<UUID, Integer> ACTIVE = new HashMap<>();
	private static final Map<UUID, Float> SOUL_FRACTION = new HashMap<>();

	private ChargeStance() {}

	public static boolean active(ServerPlayer p) { return ACTIVE.containsKey(p.getUUID()); }

	public static void start(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (d.paths.isEmpty() || active(p) || MagicServer.channelling(p) || p.isSpectator()) return;
		ACTIVE.put(p.getUUID(), 0);
		AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) speed.addOrReplacePermanentModifier(new AttributeModifier(SLOW, Config.dmg("charge_move_speed_multiplier") - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		int mask = 0;
		for (PathType pt : d.paths) mask |= 1 << pt.ordinal();
		Net.chargeFx(p, mask);
		p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6f, 1.6f);
	}

	public static void stop(ServerPlayer p) {
		if (ACTIVE.remove(p.getUUID()) == null) return;
		AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) speed.removeModifier(SLOW);
		Net.chargeFx(p, 0);
		p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.5f, 1.6f);
	}

	public static void interrupt(ServerPlayer p) {
		if (!active(p)) return;
		stop(p);
		MagicServer.tell(p, "msg.maxi.charge.broken");
	}

	public static void tick(ServerPlayer p, MagicData d) {
		Integer t0 = ACTIVE.get(p.getUUID());
		if (t0 == null) return;
		if (!p.isAlive() || d.paths.isEmpty()) { stop(p); return; }
		int t = t0 + 1;
		ACTIVE.put(p.getUUID(), t);
		if (t % 40 == 1) Net.chargeFx(p, maskOf(d));   // late viewers pick it up too

		for (PathType path : d.paths) {
			switch (path) {
				case EARTH -> d.stamina = Math.min(d.maxStamina(), d.stamina + (float) Config.dmg("charge_earth_stamina_per_second") / 20f);
				case BLOOD -> d.blood = Math.min(d.maxBlood(), d.blood + (float) Config.dmg("charge_blood_per_second") / 20f);
				case WATER -> d.water = Math.min(d.maxWater(), d.water + (float) Config.dmg("charge_water_per_second") / 20f);
				case NATURE -> d.sap = Math.min(d.maxSap(), d.sap + (float) Config.dmg("charge_nature_sap_per_second") / 20f);
				case TIME -> d.chronos = Math.min(d.maxChronos(), d.chronos + (float) Config.dmg("charge_time_chronos_per_second") / 20f);
				case LIGHT -> d.light = Math.min(d.maxLight(), d.light + (float) Config.dmg("charge_light_per_second") / 20f);
				case BONE -> d.essence = Math.min(d.maxEssence(), d.essence + (float) Config.dmg("charge_bone_essence_per_second") / 20f);
				case DECAY -> d.entropy = Math.min(d.maxEntropy(), d.entropy + (float) Config.dmg("charge_decay_entropy_per_second") / 20f);
				case ILLUSION -> d.mirage = Math.min(d.maxMirage(), d.mirage + (float) Config.dmg("charge_illusion_mirage_per_second") / 20f);
				case NECRO -> {
					float f = SOUL_FRACTION.getOrDefault(p.getUUID(), 0f) + (float) Config.dmg("charge_necro_souls_per_second") / 20f;
					while (f >= 1) { f -= 1; d.souls = Math.min(d.maxSouls(), d.souls + 1); }
					SOUL_FRACTION.put(p.getUUID(), f);
				}
			}
		}
		if (t % 4 == 0) d.dirty = true;
		if (t % 2 == 0) {
			PathType path = d.paths.get((t / 2) % d.paths.size());
			swirl(p.serverLevel(), p, path, t);
		}
		if (t % 40 == 0) p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 0.6f + (t % 80) / 160f);
	}

	/** Server-side particles, different for every path (the big aura is drawn on the client). */
	private static void swirl(ServerLevel l, ServerPlayer p, PathType path, int t) {
		Vec3 pos = p.position();
		Vec3 chest = pos.add(0, p.getBbHeight() * 0.55, 0);
		var r = l.random;
		switch (path) {
			case EARTH -> { // dust puffs off the cracks and pebbles hopping up
				double a = r.nextDouble() * Mth.TWO_PI, d = 0.6 + r.nextDouble() * 1.6;
				Vec3 at = pos.add(Math.cos(a) * d, 0.05, Math.sin(a) * d);
				BlockState s = l.getBlockState(BlockPos.containing(at).below());
				if (!TerrainHealer.bendable(s)) s = Blocks.STONE.defaultBlockState();
				Fx.send(l, new BlockParticleOption(ParticleTypes.DUST_PILLAR, s), at, 2, 0.1, 0.05);
				Fx.moving(l, new BlockParticleOption(ParticleTypes.BLOCK, s), at, new Vec3(0, 0.25, 0));
				if (t % 16 == 0) {
					double b = r.nextDouble() * Mth.TWO_PI;
					BlockPos g = Targeting.ground(l, pos.x + Math.cos(b) * 2.2, pos.y - 1, pos.z + Math.sin(b) * 2.2);
					if (g != null) EarthSkills.bumpBlock(l, g, 0.25f);
				}
			}
			case BLOOD -> { // drops falling off the tendrils, a red mist at the pool
				Vec3 at = chest.add(r.nextGaussian() * 0.6, r.nextDouble() * 0.4, r.nextGaussian() * 0.6);
				Fx.moving(l, Fx.opt(ModParticles.BLOOD, 0x8A0010, 0.18f, 22, 1f), at, Vec3.ZERO);
				if (t % 8 == 0) Fx.send(l, ParticleTypes.DAMAGE_INDICATOR, chest, 1, 0.2, 0);
			}
			case NECRO -> { // souls drifting up from the sigil, sculk souls at the head
				double a = r.nextDouble() * Mth.TWO_PI;
				Fx.moving(l, ParticleTypes.SOUL, pos.add(Math.cos(a) * 1.5, 0.1, Math.sin(a) * 1.5), new Vec3(0, 0.05, 0));
				if (t % 6 == 0) Fx.moving(l, ParticleTypes.SCULK_SOUL, pos.add(0, p.getBbHeight() + 0.3, 0), new Vec3(r.nextGaussian() * 0.02, 0.04, r.nextGaussian() * 0.02));
				if (t % 4 == 0) Fx.send(l, ParticleTypes.SMOKE, pos.add(0, 0.1, 0), 2, 1.0, 0.01);
			}
			case WATER -> { // splashes on the ripples and drips from the band
				double a = r.nextDouble() * Mth.TWO_PI, d = 0.5 + r.nextDouble() * 2.2;
				Fx.send(l, ParticleTypes.SPLASH, pos.add(Math.cos(a) * d, 0.1, Math.sin(a) * d), 3, 0.1, 0.1);
				Fx.send(l, ParticleTypes.DRIPPING_WATER, chest.add(Math.cos(a) * 1.25, -0.2, Math.sin(a) * 1.25), 1, 0.05, 0);
			}
			case TIME -> { // golden sparks ticking round like a second hand, sand trickling down
				double a = -t * 0.105;
				Fx.moving(l, Fx.opt(ModParticles.SPARK, PathType.TIME.color, 0.35f, 10, 0), pos.add(Math.cos(a) * 1.9, 0.08, Math.sin(a) * 1.9), Vec3.ZERO);
				Fx.moving(l, new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), chest.add(r.nextGaussian() * 0.3, 1.0, r.nextGaussian() * 0.3), Vec3.ZERO);
				if (t % 10 == 0) Fx.send(l, ParticleTypes.END_ROD, chest, 1, 0.5, 0.01);
			}
			case LIGHT -> { // motes of light rising round you, a slow halo of sparks
				double a = t * 0.08;
				Fx.moving(l, Fx.opt(ModParticles.GLOW, PathType.LIGHT.color, 0.22f, 22, -0.01f), pos.add(Math.cos(a) * 1.5, 0.1, Math.sin(a) * 1.5), new Vec3(0, 0.04, 0));
				if (t % 4 == 0) Fx.send(l, ParticleTypes.END_ROD, chest, 1, 0.8, 0.01);
			}
			case DECAY -> { // sickly green motes drawn in to the feet, flakes of rot drifting down
				double a = t * 0.09;
				Fx.moving(l, Fx.opt(ModParticles.GLOW, PathType.DECAY.color, 0.18f, 20, 0.01f), pos.add(Math.cos(a) * 1.5, 0.15, Math.sin(a) * 1.5), new Vec3(0, 0.03, 0));
				if (t % 3 == 0) Fx.moving(l, new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.PODZOL.defaultBlockState()), chest.add(r.nextGaussian() * 0.4, 0.6, r.nextGaussian() * 0.4), Vec3.ZERO);
			}
			case ILLUSION -> { // slivers of mirror glass circling you, a silver glint, lavender motes folding in
				double a = t * 0.1;
				for (int k = 0; k < 2; k++) {
					double b = a + k * Math.PI;
					Fx.moving(l, Fx.opt(ModParticles.GLOW, k == 0 ? 0xD8D0F0 : PathType.ILLUSION.color, 0.15f, 14, 0), pos.add(Math.cos(b) * 1.4, 0.9 + Math.sin(t * 0.2 + k) * 0.5, Math.sin(b) * 1.4), Vec3.ZERO);
				}
				if (t % 6 == 0) Fx.moving(l, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PURPLE_STAINED_GLASS.defaultBlockState()), chest.add(r.nextGaussian() * 0.5, 0.3, r.nextGaussian() * 0.5), Vec3.ZERO);
			}
			case BONE -> { // pale ash rising off the ground, splinters of bone
				double a = t * 0.07;
				Fx.moving(l, ParticleTypes.WHITE_ASH, pos.add(Math.cos(a) * 1.6, 0.1, Math.sin(a) * 1.6), new Vec3(0, 0.05, 0));
				if (t % 5 == 0) Fx.send(l, new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE)), pos.add(0, 0.3, 0), 2, 1.2, 0.05);
			}
			case NATURE -> { // petals drifting down, spores and little sparkles of growth
				Fx.moving(l, ParticleTypes.CHERRY_LEAVES, pos.add(r.nextGaussian() * 1.4, p.getBbHeight() + 1, r.nextGaussian() * 1.4), Vec3.ZERO);
				if (t % 4 == 0) Fx.send(l, ParticleTypes.SPORE_BLOSSOM_AIR, chest, 3, 1.2, 0);
				if (t % 6 == 0) Fx.send(l, ParticleTypes.HAPPY_VILLAGER, pos.add(0, 0.2, 0), 2, 1.3, 0);
			}
		}
	}

	static int maskOf(MagicData d) {
		int mask = 0;
		for (PathType pt : d.paths) mask |= 1 << pt.ordinal();
		return mask;
	}

	public static void clear() { ACTIVE.clear(); SOUL_FRACTION.clear(); }
}
