package com.maxi.paths.time;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.registry.ModEffects;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Time: slow it, rewind it, skip through it, echo it, stop it. */
public final class TimeSkills {
	static final int GOLD = PathType.TIME.color, CYAN = 0x7AE8FF;

	private TimeSkills() {}

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	public static void register() {
		Skills.skill("time_slow", 20, 200, Pose.PUSH, 12, TimeSkills::slow);
		Skills.skill("time_rewind", 30, 400, Pose.SELF, 12, TimeSkills::rewind);
		Skills.skill("time_haste", 25, 600, Pose.SELF, 12, TimeSkills::haste);
		Skills.skill("time_blink", 12, 60, Pose.THRUST, 8, TimeSkills::blink);
		Skills.skill("time_echo", 18, 160, Pose.PUSH, 12, TimeSkills::echo);
		Skills.skill("time_foresight", 20, 400, Pose.SELF, 12, TimeSkills::foresight);
		Skills.skill("time_age", 22, 200, Pose.PUSH, 12, TimeSkills::age);
		Skills.skill("time_stasis", 30, 300, Pose.PUSH, 14, TimeSkills::stasis);
		Skills.skill("time_stop", 80, 3000, Pose.RAISE, 30, TimeSkills::stop);
		Skills.skill("time_accelerate", 30, 600, Pose.CHANNEL, 16, TimeSkills::accelerate);
		Skills.skill("time_dilation", 35, 600, Pose.CHANNEL, 16, TimeSkills::dilation);
	}

	/** Chronos trickles back on its own, everywhere. */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.TIME)) return;
		float rate = d.unlocked.contains("time_p_regen") ? v("time_chronos_regen_upgraded") : v("time_chronos_regen");
		d.chronos = Math.min(d.maxChronos(), d.chronos + rate * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
	}

	static void tick(ServerLevel l, BlockPos at, float pitch) {
		l.playSound(null, at, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 1f, pitch);
	}

	static boolean slow(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 c = Targeting.lookPoint(p, Config.dmg("time_slow_range"));
		float r = v("time_slow_radius");
		int life = ti("time_slow_duration_ticks");
		TimeFxEntity.spawn(l, TimeFxEntity.BUBBLE, c, life, r, -1);
		TimeControl.slowField(l, c, r, life, p, Config.dmg("time_slow_speed_factor"));
		l.playSound(null, BlockPos.containing(c), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.5f, 0.5f);
		return true;
	}

	static boolean rewind(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int back = (int) (20 * (d.unlocked.contains("time_p_rewind") ? v("time_rewind_seconds_upgraded") : v("time_rewind_seconds")));
		Vec3 to = TimeControl.pastPos(p, back);
		if (to == null) return false;
		float hp = TimeControl.pastHealth(p, back);
		// a trail of light retraces the way back
		List<Vec3> path = TimeControl.pastPath(p, back);
		for (int i = 0; i < path.size(); i++) {
			Vec3 at = path.get(i).add(0, 1, 0);
			Fx.send(l, Fx.opt(ModParticles.GLOW, CYAN, 0.45f, 20 + i, 0), at, 1, 0.05, 0);
			if (i % 3 == 0) Fx.send(l, ParticleTypes.REVERSE_PORTAL, at, 3, 0.2, 0.02);
		}
		Fx.burst(l, p.position().add(0, 1, 0), CYAN, 20, 0.4, 0.4f);
		p.teleportTo(to.x, to.y, to.z);
		p.setHealth(Math.max(p.getHealth(), Math.min(p.getMaxHealth(), hp)));
		p.fallDistance = 0;
		p.clearFire();
		Fx.burst(l, to.add(0, 1, 0), CYAN, 30, 0.5, 0.5f);
		l.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1f, 0.6f);
		l.playSound(null, p.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1f, 1.8f);
		return true;
	}

	static boolean haste(ServerPlayer p, MagicData d, float power) {
		int dur = d.unlocked.contains("time_p_haste") ? ti("time_haste_duration_ticks_upgraded") : ti("time_haste_duration_ticks");
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, ti("time_haste_speed_level"), false, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, dur, 2, false, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.JUMP, dur, 0, false, false, true));
		ServerLevel l = p.serverLevel();
		Fx.ring(l, p.position().add(0, 0.2, 0), 1.2, GOLD, 30, 0.4f, 0.35);
		l.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1f, 2f);
		return true;
	}

	static boolean blink(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		double dist = Config.dmg("time_blink_distance");
		BlockHitResult hit = l.clip(new ClipContext(eye, eye.add(look.scale(dist)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(dist)) : hit.getLocation().subtract(look.scale(0.6));
		Vec3 feet = end.subtract(0, p.getEyeHeight(), 0);
		// afterimages along the jump
		for (int i = 0; i <= 8; i++) {
			Vec3 at = p.position().lerp(feet, i / 8.0).add(0, 1, 0);
			Fx.send(l, Fx.opt(ModParticles.GLOW, GOLD, 0.6f, 14, 0), at, 3, 0.25, 0);
		}
		p.teleportTo(feet.x, feet.y, feet.z);
		p.fallDistance = 0;
		l.playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1f, 1.4f);
		return true;
	}

	static boolean echo(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, Config.dmg("time_echo_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		TimeControl.markEcho(t, ti("time_echo_delay_ticks"));
		ServerLevel l = p.serverLevel();
		for (int i = 0; i < 3; i++) Fx.ring(l, t.position().add(0, 0.3 + i * 0.6, 0), 0.8, CYAN, 20, 0.3f, 0);
		l.playSound(null, t.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1f, 1.6f);
		return true;
	}

	static boolean foresight(ServerPlayer p, MagicData d, float power) {
		d.foresightUntil = p.serverLevel().getGameTime() + ti("time_foresight_duration_ticks");
		Fx.ring(p.serverLevel(), p.position().add(0, 1.8, 0), 0.5, CYAN, 20, 0.3f, 0);
		p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.5f);
		return true;
	}

	/** Foresight: the next hit you would take, you have already stepped aside from. */
	public static boolean dodge(ServerPlayer p, MagicData d) {
		if (d.foresightUntil <= p.serverLevel().getGameTime()) return false;
		d.foresightUntil = 0;
		d.dirty = true;
		ServerLevel l = p.serverLevel();
		Vec3 side = new Vec3(-p.getLookAngle().z, 0, p.getLookAngle().x).normalize().scale(l.random.nextBoolean() ? 1.6 : -1.6);
		Fx.send(l, Fx.opt(ModParticles.GLOW, CYAN, 0.6f, 14, 0), p.position().add(0, 1, 0), 10, 0.3, 0);
		p.teleportTo(p.getX() + side.x, p.getY(), p.getZ() + side.z);
		l.playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1f, 1.8f);
		MagicServer.tell(p, "msg.maxi.time.dodged");
		return true;
	}

	static boolean age(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, Config.dmg("time_age_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		ServerLevel l = p.serverLevel();
		int dur = ti("time_age_duration_ticks");
		t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, dur, 1));
		t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dur, 1));
		Scheduler.repeat(10, 20, Math.max(1, dur / 20), i -> {
			if (!t.isAlive()) return false;
			SpellDamage.hurt(t, p, p, PathType.TIME, v("time_age_tick") * power);
			Fx.send(l, ParticleTypes.ASH, t.position().add(0, t.getBbHeight() * 0.5, 0), 14, 0.4, 0.01);
			Fx.send(l, ParticleTypes.WHITE_ASH, t.position().add(0, t.getBbHeight(), 0), 6, 0.3, 0.01);
			return true;
		});
		l.playSound(null, t.blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.6f, 1.8f);
		return true;
	}

	static boolean stasis(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, Config.dmg("time_stasis_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		int dur = ti("time_stasis_duration_ticks");
		TimeControl.freeze(t, dur, true, p);
		t.addEffect(new MobEffectInstance(ModEffects.BOUND, dur, 0, false, false));
		TimeFxEntity.spawn(p.serverLevel(), TimeFxEntity.CRYSTAL, t.position(), dur, Math.max(t.getBbWidth(), t.getBbHeight()) * 0.7f + 0.4f, t.getId());
		p.serverLevel().playSound(null, t.blockPosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 1.5f, 0.6f);
		return true;
	}

	static boolean stop(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		float r = v("time_stop_radius");
		int dur = ti("time_stop_duration_ticks");
		TimeFxEntity.spawn(l, TimeFxEntity.CLOCK, p.position(), dur, r, -1);
		for (var e : l.getEntities(p, p.getBoundingBox().inflate(r), x -> x.position().distanceTo(p.position()) <= r)) {
			if (e instanceof TimeFxEntity) continue;
			if (e instanceof LivingEntity le && !SpellDamage.canHit(p, le)) continue;
			TimeControl.freeze(e, dur, false, p);
		}
		Net.shake(l, p.position(), r * 2, 0.6f, 20);
		l.playSound(null, p.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 3f, 0.5f);
		l.playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 2f, 0.5f);
		return true;
	}

	static boolean accelerate(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int dur = ti("time_accelerate_duration_ticks");
		int r = ti("time_accelerate_radius");
		int extra = ti("time_accelerate_furnace_speed");
		TimeFxEntity.spawn(l, TimeFxEntity.CLOCK, p.position(), dur, r, -1);
		BlockPos c = p.blockPosition();
		Scheduler.repeat(0, 1, dur, i -> {
			for (int k = 0; k < 30; k++) {
				BlockPos b = c.offset(l.random.nextInt(r * 2 + 1) - r, l.random.nextInt(5) - 2, l.random.nextInt(r * 2 + 1) - r);
				BlockState s = l.getBlockState(b);
				if (s.isRandomlyTicking()) {
					s.randomTick(l, b, l.random);
					if (l.random.nextInt(4) == 0) Fx.send(l, ParticleTypes.HAPPY_VILLAGER, net.minecraft.world.phys.Vec3.atCenterOf(b), 1, 0.3, 0);
				}
			}
			if (i % 2 == 0) for (BlockPos b : BlockPos.betweenClosed(c.offset(-r, -2, -r), c.offset(r, 2, r))) {
				BlockEntity be = l.getBlockEntity(b);
				if (be instanceof AbstractFurnaceBlockEntity f) for (int n = 0; n < extra; n++) AbstractFurnaceBlockEntity.serverTick(l, b, l.getBlockState(b), f);
			}
			if (i % 10 == 0) tick(l, c, 1.8f);
			return true;
		});
		return true;
	}

	static boolean dilation(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int dur = ti("time_dilation_duration_ticks");
		float r = v("time_dilation_radius");
		TimeControl.slowField(l, p.position(), r, dur, p, Config.dmg("time_dilation_speed_factor"));
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, 1, false, false, true));
		TimeFxEntity.spawn(l, TimeFxEntity.BUBBLE, p.position(), dur, r, p.getId());
		l.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 2f, 0.4f);
		return true;
	}
}
