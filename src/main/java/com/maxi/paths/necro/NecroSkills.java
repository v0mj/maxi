package com.maxi.paths.necro;

import com.maxi.boss.BossBase;
import com.maxi.fx.Fx;
import com.maxi.fx.FxBlockEntity;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.paths.SpellProjectile;
import com.maxi.registry.ModEffects;
import com.maxi.registry.ModParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class NecroSkills {
	public static final int SOUL = 0x5CFFB4, PALE = 0xD0FFF0;

	private NecroSkills() {}

	public static void register() {
		Skills.skill("necro_reap", 0, 22, Pose.SWEEP, 10, NecroSkills::reap);
		Skills.skill("necro_raise", 0, 40, Pose.RAISE, 20, NecroSkills::raise);
		Skills.channel("necro_bolt", 2, 20, Pose.THRUST, 200, NecroSkills::boltHold);
		Skills.skill("necro_sacrifice", 0, 200, Pose.PULL, 14, NecroSkills::sacrifice);
		Skills.skill("necro_call", 10, 600, Pose.RAISE, 16, NecroSkills::call);
		Skills.skill("necro_curse", 6, 60, Pose.PUSH, 12, NecroSkills::curse);
		Skills.skill("necro_cage", 8, 200, Pose.SLAM, 14, NecroSkills::cage);
		Skills.skill("necro_corpse_burst", 4, 100, Pose.CHANNEL, 16, NecroSkills::corpseBurst);
		Skills.channel("necro_soulstorm", 6, 400, Pose.CHANNEL, 200, NecroSkills::stormHold);
	}

	public static void gainSouls(ServerPlayer p, MagicData d, int n) {
		d.souls = Math.min(d.maxSouls(), d.souls + n);
		d.dirty = true;
	}

	public static List<CorpseEntity> corpses(ServerPlayer p, double r) {
		List<CorpseEntity> l = new ArrayList<>(p.level().getEntitiesOfClass(CorpseEntity.class, p.getBoundingBox().inflate(r)));
		l.sort(Comparator.comparingDouble(p::distanceToSqr));
		return l;
	}

	static boolean reap(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		int hits = 0;
		for (LivingEntity t : Targeting.around(p, p.position(), com.maxi.Config.dmg("necro_reap_radius"))) {
			if (t.position().add(0, t.getBbHeight() / 2, 0).subtract(eye).normalize().dot(look) < 0.3) continue;
			if (SpellDamage.hurt(t, p, p, PathType.NECRO, (float) com.maxi.Config.dmg("necro_reap") * power)) hits++;
			Fx.souls(l, t.position().add(0, t.getBbHeight() * 0.6, 0), 4, 0.3);
		}
		if (hits > 0) gainSouls(p, d, hits * (d.unlocked.contains("necro_p_harvest") ? 2 : 1));
		Vec3 flat = Targeting.flat(look);
		Vec3 right = new Vec3(-flat.z, 0, flat.x);
		for (int i = 0; i <= 18; i++) {
			double a = 1.3 - i * 2.6 / 18;
			Vec3 at = eye.add(0, -0.2 - Math.cos(a) * 0.3, 0).add(flat.scale(Math.cos(a) * 2.6)).add(right.scale(Math.sin(a) * 2.6));
			Fx.moving(l, Fx.opt(ModParticles.SOUL, SOUL, 0.45f, 12, 0), at, right.scale(Math.cos(a) * -0.12));
			Fx.moving(l, Fx.opt(ModParticles.SPARK, PALE, 0.15f, 8, 0), at, Vec3.ZERO);
		}
		l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 0.5f);
		l.playSound(null, p.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1f, 0.8f);
		return true;
	}

	static boolean raise(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		List<CorpseEntity> list = corpses(p, 12);
		if (list.isEmpty()) { MagicServer.tell(p, "msg.maxi.necro.no_corpse"); return false; }
		int room = d.minionCap() - Minions.used(p.getUUID());
		if (room <= 0) { MagicServer.tell(p, "msg.maxi.necro.full", d.minionCap()); return false; }
		boolean creative = p.getAbilities().instabuild;
		int raised = 0;
		for (CorpseEntity c : list) {
			boolean boss = c.boss();
			int slots = boss ? 3 : 1;
			int cost = boss ? 40 : 5;
			if (boss && !d.unlocked.contains("necro_bossraise")) continue;
			if (slots > room || (!creative && d.souls < cost)) continue;
			EntityType<?> type = c.mobType();
			if (type == null) { c.discard(); continue; }
			Entity e = type.create(l);
			if (!(e instanceof Mob m)) { if (e != null) e.discard(); continue; }
			m.moveTo(c.getX(), c.getY() + (m instanceof net.minecraft.world.entity.FlyingMob ? 2 : 0), c.getZ(), c.getYRot(), 0);
			m.finalizeSpawn(l, l.getCurrentDifficultyAt(c.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
			if (m instanceof BossBase bb) bb.setMinion();
			Minions.make(m, p, boss);
			// rise out of the earth instead of popping into existence
			double y0 = m.getY();
			boolean flies = m instanceof net.minecraft.world.entity.FlyingMob || m.isNoGravity();
			if (!flies) {
				m.setNoAi(true);
				m.noPhysics = true;
				m.setPos(m.getX(), y0 - m.getBbHeight(), m.getZ());
				Scheduler.repeat(1, 1, 18, i -> {
					if (!m.isAlive()) return false;
					float k = (i + 1) / 18f;
					m.setPos(m.getX(), y0 - m.getBbHeight() * (1 - k * k * (3 - 2 * k)), m.getZ());
					m.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
					if (i == 17) { m.setNoAi(false); m.noPhysics = false; m.setPos(m.getX(), y0, m.getZ()); }
					return true;
				});
				com.maxi.paths.earth.EarthSkills.waveRing(l, p, c.position(), 2, 0, 0.3f);
			}
			l.addFreshEntity(m);
			if (!creative) d.souls -= cost;
			room -= slots;
			raised++;
			Vec3 at = c.position();
			for (int i = 0; i < 24; i++) {
				double a = i * 0.7;
				Fx.moving(l, Fx.opt(ModParticles.SOUL, SOUL, 0.5f, 24, -0.05f), at.add(Math.cos(a) * 0.6, i * 0.08, Math.sin(a) * 0.6), new Vec3(0, 0.1, 0));
			}
			Fx.flash(l, at.add(0, 1, 0), SOUL, boss ? 8f : 3f);
			Net.beam(l, p.position().add(0, 1.2, 0), at.add(0, 0.5, 0), SOUL, 3);
			l.playSound(null, c.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.PLAYERS, 1f, 0.7f);
			c.discard();
			if (room <= 0) break;
		}
		if (raised == 0) { MagicServer.tell(p, "msg.maxi.necro.cant_raise"); return false; }
		d.minionCount = Minions.used(p.getUUID());
		l.playSound(null, p.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 1f, 0.6f);
		return true;
	}

	static boolean bolt(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		com.maxi.paths.Familiars.fire(p, SpellProjectile.SOUL_BOLT, 5, 1.35, (float) com.maxi.Config.dmg("necro_bolt") * power, 0);
		return true;
	}

	/** Held: a soul every 8 ticks, 2 souls each after the first. */
	static boolean boltHold(ServerPlayer p, MagicData d, float power, int t) {
		if (t % 8 != 0) return true;
		if (t > 0 && !MagicServer.upkeep(p, d, PathType.NECRO, 2)) return false;
		return bolt(p, d, power);
	}

	/** Held: the soul vortex lasts as long as you feed it (1 soul per second). */
	static boolean stormHold(ServerPlayer p, MagicData d, float power, int t) {
		ServerLevel l = p.serverLevel();
		if (t == 0) l.playSound(null, p.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.7f, 1.8f);
		if (t % 20 == 19 && !MagicServer.upkeep(p, d, PathType.NECRO, 1)) return false;
		if (t % 3 != 0) return true;
		int i = t / 3;
		Vec3 c = p.position();
		for (int k = 0; k < 8; k++) {
			double a = i * 0.35 + k * Mth.TWO_PI / 8;
			double r = 2 + (k % 3) * 1.6;
			Vec3 at = c.add(Math.cos(a) * r, 0.4 + (k % 4) * 0.5, Math.sin(a) * r);
			Fx.moving(l, Fx.opt(ModParticles.SOUL, SOUL, 0.6f, 12, 0), at, new Vec3(-Math.sin(a) * 0.3, 0.02, Math.cos(a) * 0.3));
		}
		if (i % 2 == 0) for (LivingEntity v : Targeting.around(p, c, com.maxi.Config.dmg("necro_soulstorm_radius"))) {
			SpellDamage.hurt(v, p, p, PathType.NECRO, (float) com.maxi.Config.dmg("necro_soulstorm_tick") * power);
			if (i % 6 == 0) gainSouls(p, d, 1);
		}
		if (i % 8 == 0) l.playSound(null, p.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.5f, 0.6f);
		return true;
	}

	static boolean sacrifice(ServerPlayer p, MagicData d, float power) {
		Mob m = Minions.of(p.getUUID()).stream().filter(x -> x.distanceTo(p) < 20).min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
		if (m == null) { MagicServer.tell(p, "msg.maxi.necro.no_minion"); return false; }
		ServerLevel l = p.serverLevel();
		Net.beam(l, m.position().add(0, m.getBbHeight() * 0.5, 0), p.position().add(0, 1.1, 0), SOUL, 1);
		Fx.souls(l, m.position(), 24, m.getBbWidth());
		Fx.flash(l, m.position().add(0, 1, 0), SOUL, 4f);
		m.discard();
		p.heal(10 * power);
		p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, (int) com.maxi.Config.dmg("necro_sacrifice_absorption_ticks"), 1, false, false, true));
		gainSouls(p, d, 4);
		l.playSound(null, p.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 2f, 0.6f);
		return true;
	}

	static boolean call(ServerPlayer p, MagicData d, float power) {
		List<Mob> list = Minions.of(p.getUUID());
		if (list.isEmpty()) { MagicServer.tell(p, "msg.maxi.necro.no_minion"); return false; }
		ServerLevel l = p.serverLevel();
		int i = 0;
		for (Mob m : list) {
			if (m.level() != l) continue;
			double a = i++ * Mth.TWO_PI / list.size();
			Fx.souls(l, m.position(), 10, 0.5);
			m.teleportTo(p.getX() + Math.cos(a) * 2, p.getY(), p.getZ() + Math.sin(a) * 2);
			m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, (int) com.maxi.Config.dmg("necro_call_damage_boost_ticks"), 1));
			m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, (int) com.maxi.Config.dmg("necro_call_movement_speed_ticks"), 1));
			m.addEffect(new MobEffectInstance(MobEffects.GLOWING, (int) com.maxi.Config.dmg("necro_call_glowing_ticks"), 0));
			Fx.flash(l, m.position().add(0, 1, 0), SOUL, 2.5f);
		}
		Fx.ring(l, p.position().add(0, 0.2, 0), 2, SOUL, 40, 0.5f, 0.1);
		l.playSound(null, p.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 2f, 0.5f);
		return true;
	}

	static boolean curse(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, com.maxi.Config.dmg("necro_curse_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		ServerLevel l = p.serverLevel();
		applyCurse(t, 200);
		SpellDamage.hurt(t, p, p, PathType.NECRO, (float) com.maxi.Config.dmg("necro_curse") * power);
		Net.beam(l, p.position().add(0, 1.2, 0), t.position().add(0, t.getBbHeight() * 0.5, 0), 0x3A6A3A, 3);
		Fx.souls(l, t.position(), 12, 0.6);
		l.playSound(null, t.blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.8f, 1.5f);
		return true;
	}

	public static void applyCurse(LivingEntity t, int ticks) {
		t.addEffect(new MobEffectInstance(MobEffects.WITHER, ticks, 1));
		t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0));
		t.addEffect(new MobEffectInstance(ModEffects.CURSE, ticks, 0));
	}

	static boolean cage(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, com.maxi.Config.dmg("necro_cage_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		ServerLevel l = p.serverLevel();
		cageAt(l, p, t, 90);
		SpellDamage.hurt(t, p, p, PathType.NECRO, (float) com.maxi.Config.dmg("necro_cage") * power);
		return true;
	}

	public static void cageAt(ServerLevel l, Entity owner, LivingEntity t, int ticks) {
		t.addEffect(new MobEffectInstance(ModEffects.BOUND, ticks, 1));
		Vec3 c = t.position();
		com.maxi.fx.CageEntity.around(l, t, ticks);
		Fx.debris(l, c, Blocks.BONE_BLOCK.defaultBlockState(), 20, 0.6);
		l.playSound(null, t.blockPosition(), SoundEvents.SKELETON_HURT, SoundSource.PLAYERS, 1.5f, 0.5f);
		l.playSound(null, t.blockPosition(), SoundEvents.BONE_BLOCK_PLACE, SoundSource.PLAYERS, 2f, 0.6f);
	}

	static boolean corpseBurst(ServerPlayer p, MagicData d, float power) {
		List<CorpseEntity> list = corpses(p, 16);
		if (list.isEmpty()) { MagicServer.tell(p, "msg.maxi.necro.no_corpse"); return false; }
		ServerLevel l = p.serverLevel();
		int i = 0;
		for (CorpseEntity c : list) {
			Vec3 at = c.position().add(0, 0.5, 0);
			Scheduler.after(1 + i++ * 3, () -> {
				for (LivingEntity t : Targeting.around(p, at, com.maxi.Config.dmg("necro_corpse_burst_radius"))) {
					SpellDamage.hurt(t, c, p, PathType.NECRO, (float) com.maxi.Config.dmg("necro_corpse_burst") * power);
					SpellDamage.knock(t, at, 0.8, 0.4);
					applyCurse(t, 80);
				}
				Fx.burst(l, at, SOUL, 30, 0.6, 0.5f);
				Fx.debris(l, at, Blocks.BONE_BLOCK.defaultBlockState(), 20, 0.6);
				Fx.bloodSplash(l, at, 14, 0.4);
				l.playSound(null, c.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2f, 1.3f);
				c.discard();
			});
		}
		return true;
	}

	static boolean soulstorm(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		l.playSound(null, p.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.7f, 1.8f);
		Scheduler.repeat(0, 3, 40, i -> {
			if (!p.isAlive()) return false;
			Vec3 c = p.position();
			for (int k = 0; k < 8; k++) {
				double a = i * 0.35 + k * Mth.TWO_PI / 8;
				double r = 2 + (k % 3) * 1.6;
				Vec3 at = c.add(Math.cos(a) * r, 0.4 + (k % 4) * 0.5, Math.sin(a) * r);
				Fx.moving(l, Fx.opt(ModParticles.SOUL, SOUL, 0.6f, 12, 0), at, new Vec3(-Math.sin(a) * 0.3, 0.02, Math.cos(a) * 0.3));
			}
			if (i % 2 == 0) for (LivingEntity t : Targeting.around(p, c, com.maxi.Config.dmg("necro_soulstorm_radius"))) {
				SpellDamage.hurt(t, p, p, PathType.NECRO, (float) com.maxi.Config.dmg("necro_soulstorm_tick") * power);
				if (i % 6 == 0) gainSouls(p, d, 1);
			}
			if (i % 8 == 0) l.playSound(null, p.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.5f, 0.6f);
			return true;
		});
		return true;
	}

	/** Lich veil: once every ten minutes, death is refused. */
	public static boolean tryLichVeil(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		long now = p.serverLevel().getGameTime();
		if (!d.unlocked.contains("necro_lichveil") || d.lichVeilReady > now) return false;
		d.lichVeilReady = now + (long) com.maxi.Config.dmg("necro_lichveil_cooldown_ticks");
		d.dirty = true;
		p.setHealth(8);
		p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, (int) com.maxi.Config.dmg("necro_try_lich_veil_absorption_ticks"), 2));
		p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, (int) com.maxi.Config.dmg("necro_try_lich_veil_damage_resistance_ticks"), 3));
		ServerLevel l = p.serverLevel();
		Fx.souls(l, p.position(), 50, 1.5);
		Fx.flash(l, p.position().add(0, 1, 0), SOUL, 8f);
		l.playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1f, 0.5f);
		l.playSound(null, p.blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 1f, 0.5f);
		MagicServer.tell(p, "msg.maxi.necro.lichveil");
		return true;
	}

	@SuppressWarnings("unused")
	private static AABB unused() { return null; }
}
