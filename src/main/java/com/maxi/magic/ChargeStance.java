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
		if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(SLOW, Config.dmg("charge_move_speed_multiplier") - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		int mask = 0;
		for (PathType pt : d.paths) mask |= 1 << pt.ordinal();
		Net.chargeFx(p, mask);
		p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6f, 1.6f);
	}

	/** Join and logout: no charge survives, and a slow left in an old save (it used to be permanent) is taken off. */
	public static void forget(ServerPlayer p) {
		ACTIVE.remove(p.getUUID());
		SOUL_FRACTION.remove(p.getUUID());
		AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) speed.removeModifier(SLOW);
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
				case ALCHEMY -> d.reagents = Math.min(d.maxReagents(), d.reagents + (float) Config.dmg("charge_alchemy_reagents_per_second") / 20f);
				case NATURE -> d.sap = Math.min(d.maxSap(), d.sap + (float) Config.dmg("charge_nature_sap_per_second") / 20f);
				case TIME -> d.chronos = Math.min(d.maxChronos(), d.chronos + (float) Config.dmg("charge_time_chronos_per_second") / 20f);
				case LIGHT -> d.light = Math.min(d.maxLight(), d.light + (float) Config.dmg("charge_light_per_second") / 20f);
				case BONE -> d.essence = Math.min(d.maxEssence(), d.essence + (float) Config.dmg("charge_bone_essence_per_second") / 20f);
				case FATE -> d.powder = Math.min(d.maxPowder(), d.powder + (float) Config.dmg("charge_fate_powder_per_second") / 20f);
				case MIRROR -> d.mercury = Math.min(d.maxMercury(), d.mercury + (float) Config.dmg("charge_mirror_mercury_per_second") / 20f);
				case WIND -> d.breath = Math.min(d.maxBreath(), d.breath + (float) Config.dmg("charge_wind_breath_per_second") / 20f);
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
			case ALCHEMY -> { // bubbles of four colours rising round you as if from a cauldron, a faint witch-light
				double a = t * 0.12;
				int[] cols = {0x8CE03A, 0xFF7A2A, 0x8FE8FF, 0xB060FF};
				for (int k = 0; k < 2; k++) {
					double b = a + k * Math.PI;
					Fx.moving(l, Fx.opt(ModParticles.GLOW, cols[(t / 6 + k) % 4], 0.15f, 18, -0.02f), pos.add(Math.cos(b) * 1.3, 0.1, Math.sin(b) * 1.3), new Vec3(0, 0.05, 0));
				}
				if (t % 5 == 0) Fx.send(l, ParticleTypes.WITCH, chest, 1, 0.5, 0.02);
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
			case FATE -> { // embers drawn round the feet like a lit fuse, smoke curling up, now and then a spark
				double a = t * 0.12;
				Fx.moving(l, Fx.opt(ModParticles.GLOW, PathType.FATE.color, 0.14f, 20, -0.006f), pos.add(Math.cos(a) * 1.4, 0.12, Math.sin(a) * 1.4), new Vec3(0, 0.03, 0));
				if (t % 4 == 0) Fx.moving(l, ParticleTypes.SMOKE, chest.add(r.nextGaussian() * 0.5, 0.4, r.nextGaussian() * 0.5), new Vec3(0, 0.03, 0));
				if (t % 12 == 0) Fx.send(l, ParticleTypes.SMALL_FLAME, pos.add(Math.cos(a) * 1.4, 0.15, Math.sin(a) * 1.4), 1, 0.05, 0.01);
				if (t % 24 == 0) Fx.send(l, ParticleTypes.ELECTRIC_SPARK, chest, 2, 0.5, 0.05);
			}
			case MIRROR -> { // silver dust running round the feet like a bead of mercury, tiny glints off the shoulders
				double a = -t * 0.11;
				for (int k = 0; k < 2; k++) {
					double b = a + k * Math.PI;
					Fx.moving(l, Fx.opt(ModParticles.GLOW, PathType.MIRROR.color, 0.12f, 18, -0.01f), pos.add(Math.cos(b) * 1.3, 0.1 + 0.05 * k, Math.sin(b) * 1.3), new Vec3(0, 0.035, 0));
				}
				if (t % 6 == 0) Fx.send(l, ParticleTypes.END_ROD, chest.add(r.nextGaussian() * 0.5, 0.3, r.nextGaussian() * 0.5), 1, 0.15, 0.005);
				if (t % 30 == 0) l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.25f, 1.7f);
			}
			case WIND -> { // a white whirl of cloud wound round you, rising; now and then a small gust
				for (int k = 0; k < 2; k++) {
					double a = t * 0.27 + k * Math.PI, h = ((t * 0.05 + k * 0.5) % 1.0) * (p.getBbHeight() + 0.4);
					// tangential push, a little up: the air wheels round you
					Fx.moving(l, ParticleTypes.CLOUD, pos.add(Math.cos(a) * 1.3, h, Math.sin(a) * 1.3), new Vec3(-Math.sin(a) * 0.08, 0.02, Math.cos(a) * 0.08));
				}
				if (t % 10 == 0) Fx.send(l, ParticleTypes.SMALL_GUST, chest.add(r.nextGaussian() * 0.8, 0.2, r.nextGaussian() * 0.8), 1, 0, 0);
				if (t % 40 == 0) l.playSound(null, p.blockPosition(), SoundEvents.BREEZE_IDLE_AIR, SoundSource.PLAYERS, 0.3f, 1.2f);
			}
			case BONE -> { // pale ash rising off the ground, splinters of bone
				double a = t * 0.07;
				Fx.moving(l, ParticleTypes.WHITE_ASH, pos.add(Math.cos(a) * 1.6, 0.1, Math.sin(a) * 1.6), new Vec3(0, 0.05, 0));
				if (t % 5 == 0) Fx.send(l, new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE)), pos.add(0, 0.3, 0), 2, 1.2, 0.05);
			}
			case NATURE -> { // spring green (docs/life-style.md): a slow cyclone of painted leaves, petals drifting down, pollen rising
				for (int k = 0; k < 2; k++) {
					double a = t * 0.21 + k * Math.PI, h = r.nextDouble() * (p.getBbHeight() + 0.6);
					// tangential push, a little up: the leaves wheel round you
					Fx.moving(l, Fx.opt(ModParticles.LIFE_LEAF, 0xFFFFFF, 1.1f, 34, -0.01f), pos.add(Math.cos(a) * 1.5, h, Math.sin(a) * 1.5),
							new Vec3(-Math.sin(a) * 0.12, 0.03, Math.cos(a) * 0.12));
				}
				if (t % 4 == 0) Fx.moving(l, Fx.opt(ModParticles.LIFE_PETAL, 0xFFFFFF, 1f, 50, 0), pos.add(r.nextGaussian() * 1.4, p.getBbHeight() + 1, r.nextGaussian() * 1.4), Vec3.ZERO);
				double b = r.nextDouble() * Mth.TWO_PI;
				Fx.moving(l, Fx.opt(ModParticles.LIFE_POLLEN, 0xFFFFFF, 0.6f, 36, -0.03f), pos.add(Math.cos(b) * 1.6, 0.1, Math.sin(b) * 1.6), new Vec3(0, 0.03, 0));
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

	/** Server stop: per-player and per-entity state keyed by game time or entity id must not leak into the next world. */
	public static void clearState() { ACTIVE.clear(); SOUL_FRACTION.clear(); }
}
