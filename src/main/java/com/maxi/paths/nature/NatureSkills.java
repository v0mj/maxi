package com.maxi.paths.nature;

import com.maxi.fx.Fx;
import com.maxi.fx.FxBlockEntity;
import com.maxi.magic.*;
import com.maxi.paths.SpellProjectile;
import com.maxi.paths.earth.TerrainHealer;
import com.maxi.registry.ModEffects;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Nature: living green magic. Vines, thorns, roots, spores and the grass hand that grabs and throws. */
public final class NatureSkills {
	private NatureSkills() {}

	static final BlockState[] FLOWERS = {Blocks.POPPY.defaultBlockState(), Blocks.DANDELION.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(),
			Blocks.OXEYE_DAISY.defaultBlockState(), Blocks.ALLIUM.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState(), Blocks.PINK_TULIP.defaultBlockState()};

	public static void register() {
		Skills.skill("nature_vines", 10, 80, Pose.PUSH, 12, NatureSkills::vines);
		Skills.skill("nature_hand", 0, 6, Pose.PUSH, 10, NatureSkills::hand);
		Skills.skill("nature_thorns", 12, 30, Pose.THRUST, 10, NatureSkills::thorns);
		Skills.skill("nature_roots", 25, 140, Pose.SLAM, 14, NatureSkills::roots);
		Skills.skill("nature_bloom", 25, 400, Pose.CHANNEL, 18, NatureSkills::bloom);
		Skills.skill("nature_spores", 20, 200, Pose.PUSH, 12, NatureSkills::spores);
		Skills.skill("nature_bark", 20, 600, Pose.SELF, 14, NatureSkills::bark);
		Skills.skill("nature_overgrowth", 35, 300, Pose.SLAM, 18, NatureSkills::overgrowth);
		Skills.skill("nature_titan", 70, 2400, Pose.SLAM, 30, NatureSkills::titan);
		Skills.skill("nature_bees", 25, 600, Pose.PUSH, 12, NatureSkills::bees);
		Skills.skill("nature_pollen", 20, 200, Pose.PUSH, 12, NatureSkills::pollen);
	}

	static void gain(MagicData d, float n) { d.sap = Math.min(d.maxSap(), d.sap + n); d.dirty = true; }

	/** Every second: standing among green things (grass, moss, leaves, flowers) refills sap. */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.NATURE)) return;
		BlockState below = p.level().getBlockState(p.blockPosition().below());
		boolean green = below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.MOSS_BLOCK) || below.is(BlockTags.DIRT)
				|| p.level().getBlockStates(p.getBoundingBox().inflate(3)).anyMatch(s -> s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS));
		float rate = (d.unlocked.contains("nature_p_regen") ? 4 : 1.5f) * (float) com.maxi.Config.D.resources.regenMultiplier;
		gain(d, green ? rate : rate * 0.25f);
	}

	/** A thin green spike (vine, root, thorn) bursting out of the ground. */
	static void tendril(ServerLevel l, Vec3 at, BlockState look, float height, float width, int life) {
		BlockPos g = Targeting.ground(l, at.x, at.y + 0.5, at.z);
		Vec3 base = g == null ? at : Vec3.atBottomCenterOf(g.above());
		FxBlockEntity.spike(l, base, look, life, height, width);
	}

	static boolean vines(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, com.maxi.Config.dmg("nature_vines_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		ServerLevel l = p.serverLevel();
		double r = t.getBbWidth() * 0.7 + 0.4;
		for (int i = 0; i < 7; i++) {
			double a = i * Mth.TWO_PI / 7;
			tendril(l, t.position().add(Math.cos(a) * r, 0, Math.sin(a) * r), i % 2 == 0 ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.AZALEA_LEAVES.defaultBlockState(), t.getBbHeight() + 0.6f, 0.22f, 70);
		}
		t.addEffect(new MobEffectInstance(ModEffects.BOUND, (int) ((int) com.maxi.Config.dmg("nature_vines_duration_ticks") * power), 0));
		SpellDamage.hurt(t, p, p, PathType.NATURE, (float) com.maxi.Config.dmg("nature_vines") * power);
		l.playSound(null, t.blockPosition(), SoundEvents.BIG_DRIPLEAF_TILT_DOWN, SoundSource.PLAYERS, 1.5f, 0.6f);
		l.playSound(null, t.blockPosition(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.2f, 0.7f);
		return true;
	}

	private static final Map<UUID, NatureHandEntity> HANDS = new HashMap<>();

	/**
	 * Grass Hand, one key for everything: first press grows the hand out of your back, the next
	 * grabs what you aim at, the next throws it. Sneak + press withdraws the hand.
	 */
	static boolean hand(ServerPlayer p, MagicData d, float power) {
		NatureHandEntity h = HANDS.get(p.getUUID());
		if (h != null && (h.isRemoved() || h.state() == NatureHandEntity.WITHER)) { HANDS.remove(p.getUUID()); h = null; }
		if (h == null) {
			if (!MagicServer.upkeep(p, d, PathType.NATURE, 15)) { MagicServer.tell(p, "msg.maxi.cost.nature"); return false; }
			HANDS.put(p.getUUID(), NatureHandEntity.summon(p, power));
			MagicServer.tell(p, "msg.maxi.nature.hand_hint");
			return true;
		}
		if (p.isShiftKeyDown()) { h.dismiss(); HANDS.remove(p.getUUID()); return true; }
		if (h.holding()) { h.hurl(); return true; }
		if (!h.ready()) return false;
		LivingEntity t = Targeting.lookEntity(p, com.maxi.Config.dmg("nature_hand_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		if (!MagicServer.upkeep(p, d, PathType.NATURE, 6)) { MagicServer.tell(p, "msg.maxi.cost.nature"); return false; }
		h.reach(t);
		return true;
	}

	/** Scroll wheel while the hand is holding someone. */
	public static void handReach(ServerPlayer p, int dir) {
		NatureHandEntity h = HANDS.get(p.getUUID());
		if (h != null && !h.isRemoved()) h.adjustReach(dir, MagicState.get(p).unlocked.contains("nature_p_grip"));
	}

	static boolean thorns(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 dir = Targeting.lookPoint(p, com.maxi.Config.dmg("nature_thorns_range")).subtract(p.getEyePosition()).normalize();
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		float dmg = (d.unlocked.contains("nature_p_thorns") ? (float) com.maxi.Config.dmg("nature_thorns_sharp") : (float) com.maxi.Config.dmg("nature_thorns")) * power;
		for (int i = -2; i <= 2; i++) {
			Vec3 v = dir.add(side.scale(i * 0.07)).add(0, Math.abs(i) * -0.015, 0).normalize();
			SpellProjectile.shoot(l, p, SpellProjectile.THORN, p.getEyePosition().add(dir.scale(0.6)).add(side.scale(i * 0.15)).add(0, -0.2, 0), v, 2.6, dmg, 0);
		}
		l.playSound(null, p.blockPosition(), SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.PLAYERS, 1.2f, 0.7f);
		l.playSound(null, p.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1f, 1.3f);
		return true;
	}

	static boolean roots(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 dir = Targeting.flat(p.getLookAngle());
		Vec3 start = p.position().add(dir.scale(1.5));
		Set<Integer> hit = new HashSet<>();
		for (int i = 0; i < 11; i++) {
			int k = i;
			Scheduler.after(1 + i, () -> {
				Vec3 at = start.add(dir.scale(k * 1.2));
				Vec3 sd = new Vec3(-dir.z, 0, dir.x);
				tendril(l, at, Blocks.ROOTED_DIRT.defaultBlockState(), 1.6f, 0.32f, 24);
				tendril(l, at.add(sd.scale(0.6)), Blocks.MANGROVE_ROOTS.defaultBlockState(), 1.1f, 0.22f, 24);
				tendril(l, at.subtract(sd.scale(0.6)), Blocks.ROOTED_DIRT.defaultBlockState(), 0.9f, 0.2f, 24);
				for (LivingEntity v : Targeting.around(p, at.add(0, 0.6, com.maxi.Config.dmg("nature_roots_radius")), 1.4)) {
					if (!hit.add(v.getId())) continue;
					SpellDamage.hurt(v, p, p, PathType.NATURE, (float) com.maxi.Config.dmg("nature_roots") * power);
					v.addEffect(new MobEffectInstance(ModEffects.BOUND, (int) com.maxi.Config.dmg("nature_roots_bound_ticks"), 0));
					v.push(0, 0.5, 0);
					v.hurtMarked = true;
				}
				l.playSound(null, BlockPos.containing(at), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1f, 0.6f + k * 0.03f);
			});
		}
		return true;
	}

	static boolean bloom(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		TerrainHealer h = TerrainHealer.get(l);
		BlockPos c = p.blockPosition();
		int placed = 0;
		for (BlockPos b : BlockPos.betweenClosed(c.offset(-4, -2, -4), c.offset(4, 2, 4))) {
			if (b.distSqr(c) > 18 || l.random.nextInt(3) != 0) continue;
			BlockState below = l.getBlockState(b.below());
			if (!below.is(Blocks.GRASS_BLOCK) && !below.is(Blocks.MOSS_BLOCK) && !below.is(BlockTags.DIRT)) continue;
			if (!l.getBlockState(b).isAir()) continue;
			BlockPos at = b.immutable();
			int delay = (int) Math.sqrt(at.distSqr(c)) * 2;
			BlockState f = FLOWERS[l.random.nextInt(FLOWERS.length)];
			Scheduler.after(1 + delay, () -> {
				if (h.placeTemp(l, at, f, 200)) Fx.send(l, ParticleTypes.HAPPY_VILLAGER, Vec3.atCenterOf(at), 2, 0.2, 0);
			});
			placed++;
		}
		for (Player o : l.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(6))) o.addEffect(new MobEffectInstance(MobEffects.REGENERATION, (int) com.maxi.Config.dmg("nature_bloom_regeneration_ticks"), power > 1 ? 2 : 1));
		Fx.send(l, ParticleTypes.HAPPY_VILLAGER, p.position().add(0, 1, 0), 20, 2, 0);
		l.playSound(null, p.blockPosition(), SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.PLAYERS, 1.5f, 0.8f);
		l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.4f);
		return true;
	}

	static boolean spores(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 c = Targeting.lookPoint(p, com.maxi.Config.dmg("nature_spores_range"));
		l.playSound(null, BlockPos.containing(c), SoundEvents.SPORE_BLOSSOM_PLACE, SoundSource.PLAYERS, 2f, 0.6f);
		Scheduler.repeat(0, 5, 24, i -> {
			for (int k = 0; k < 6; k++) {
				Vec3 at = c.add(l.random.nextGaussian() * 1.6, 0.3 + l.random.nextDouble() * 1.8, l.random.nextGaussian() * 1.6);
				Fx.moving(l, k % 2 == 0 ? ParticleTypes.SPORE_BLOSSOM_AIR : ParticleTypes.FALLING_SPORE_BLOSSOM, at, new Vec3(0, 0.01, 0));
				if (k % 3 == 0) Fx.send(l, Fx.opt(ModParticles.GLOW, 0x8FD14F, 0.35f, 16, -0.01f), at, 1, 0, 0);
			}
			for (LivingEntity v : Targeting.around(p, c, com.maxi.Config.dmg("nature_spores_radius"))) {
				v.addEffect(new MobEffectInstance(MobEffects.POISON, (int) com.maxi.Config.dmg("nature_spores_poison_ticks"), power > 1 ? 1 : 0));
				v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) com.maxi.Config.dmg("nature_spores_movement_slowdown_ticks"), 1));
			}
			return true;
		});
		return true;
	}

	static boolean bark(ServerPlayer p, MagicData d, float power) {
		p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, (int) com.maxi.Config.dmg("nature_bark_absorption_ticks"), 1, false, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, (int) com.maxi.Config.dmg("nature_bark_damage_resistance_ticks"), 0, false, false, true));
		d.armorUntil = p.serverLevel().getGameTime() + (int) com.maxi.Config.dmg("nature_bark_duration_ticks");
		ServerLevel l = p.serverLevel();
		Fx.debris(l, p.position().add(0, 1, 0), Blocks.OAK_LOG.defaultBlockState(), 16, 0.5);
		l.playSound(null, p.blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 1.5f, 0.6f);
		return true;
	}

	static boolean overgrowth(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 c = p.position();
		for (int r = 2; r <= 6; r++) {
			int rr = r;
			Scheduler.after(r * 2, () -> {
				int n = rr * 4;
				for (int i = 0; i < n; i++) {
					double a = i * Mth.TWO_PI / n + rr;
					tendril(l, c.add(Math.cos(a) * rr, 0, Math.sin(a) * rr), i % 3 == 0 ? Blocks.AZALEA_LEAVES.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState(), 1.3f + l.random.nextFloat() * 0.6f, 0.22f, 40);
				}
				for (LivingEntity v : Targeting.around(p, c, rr + 0.5)) {
					if (v.position().distanceTo(c) < rr - 1.2) continue;
					SpellDamage.hurt(v, p, p, PathType.NATURE, (float) com.maxi.Config.dmg("nature_overgrowth") * power);
					v.addEffect(new MobEffectInstance(ModEffects.BOUND, (int) com.maxi.Config.dmg("nature_overgrowth_bound_ticks"), 0));
				}
				l.playSound(null, BlockPos.containing(c), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.5f, 0.5f + rr * 0.06f);
			});
		}
		return true;
	}

	static boolean titan(ServerPlayer p, MagicData d, float power) {
		GrassHandEntity.titan(p.serverLevel(), p, Targeting.lookPoint(p, com.maxi.Config.dmg("nature_titan_range")), power);
		return true;
	}

	static boolean bees(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, com.maxi.Config.dmg("nature_bees_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		ServerLevel l = p.serverLevel();
		for (int i = 0; i < 4; i++) {
			Bee b = EntityType.BEE.create(l);
			if (b == null) continue;
			b.moveTo(p.getX() + l.random.nextGaussian(), p.getY() + 1.5, p.getZ() + l.random.nextGaussian(), 0, 0);
			b.setAttached(MagicState.MINION_OWNER, p.getUUID());
			b.setPersistentAngerTarget(t.getUUID());
			b.setRemainingPersistentAngerTime(300);
			b.setTarget(t);
			l.addFreshEntity(b);
			Scheduler.after(300, () -> { if (b.isAlive()) { Fx.send(l, ParticleTypes.POOF, b.position(), 4, 0.1, 0.02); b.discard(); } });
		}
		l.playSound(null, p.blockPosition(), SoundEvents.BEEHIVE_EXIT, SoundSource.PLAYERS, 1.5f, 0.8f);
		l.playSound(null, p.blockPosition(), SoundEvents.BEE_LOOP_AGGRESSIVE, SoundSource.PLAYERS, 1.5f, 1f);
		return true;
	}

	static boolean pollen(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		for (LivingEntity v : Targeting.around(p, p.position(), com.maxi.Config.dmg("nature_pollen_radius"))) {
			Vec3 to = v.position().add(0, v.getBbHeight() / 2, 0).subtract(eye);
			if (to.normalize().dot(look) < 0.55) continue;
			v.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, (int) com.maxi.Config.dmg("nature_pollen_blindness_ticks"), 0));
			v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) com.maxi.Config.dmg("nature_pollen_movement_slowdown_ticks"), 2));
			v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, (int) com.maxi.Config.dmg("nature_pollen_weakness_ticks"), 0));
			SpellDamage.hurt(v, p, p, PathType.NATURE, (float) com.maxi.Config.dmg("nature_pollen") * power);
		}
		for (int i = 0; i < 40; i++) {
			Vec3 dir = look.add(l.random.nextGaussian() * 0.2, l.random.nextGaussian() * 0.2, l.random.nextGaussian() * 0.2).normalize();
			Fx.moving(l, i % 3 == 0 ? Fx.opt(ModParticles.GLOW, 0xF5D84A, 0.3f, 18, 0) : ParticleTypes.FALLING_SPORE_BLOSSOM, eye.add(look), dir.scale(0.35 + l.random.nextDouble() * 0.3));
		}
		l.playSound(null, p.blockPosition(), SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.PLAYERS, 1.5f, 1.4f);
		return true;
	}
}
