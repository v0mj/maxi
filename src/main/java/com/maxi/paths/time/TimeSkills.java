package com.maxi.paths.time;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Time: slow it, rewind it, skip through it, echo it, stop it. No weapon and no left-click attack: every skill is a
 * spell. Each one shows a cracked-glass model (TimeFxEntity, client TimeRenderer), Quasar particles and a light
 * (TimeFx events, client TimeFxClient) and has its own pose (animations/player_rig.animation.json, tools/gen_time_poses.js).
 */
public final class TimeSkills {
	static final int BLUE = 0x4F6BFF, PALE = 0xC2CEFF;

	private TimeSkills() {}

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	public static void register() {
		Skills.skill("time_slow", 20, 200, Pose.PUSH, 12, TimeSkills::slow);
		Skills.skill("time_rewind", 30, 400, Pose.SELF, 14, TimeSkills::rewind);
		Skills.skill("time_haste", 25, 600, Pose.SELF, 12, TimeSkills::haste);
		Skills.skill("time_blink", 12, 60, Pose.THRUST, 8, TimeSkills::blink);
		Skills.skill("time_echo", 18, 160, Pose.PUSH, 12, TimeSkills::echo);
		Skills.skill("time_foresight", 20, 400, Pose.SELF, 14, TimeSkills::foresight);
		Skills.skill("time_age", 22, 200, Pose.PUSH, 14, TimeSkills::age);
		Skills.skill("time_stasis", 30, 300, Pose.PUSH, 14, TimeSkills::stasis);
		Skills.skill("time_stop", 80, 3000, Pose.RAISE, 30, TimeSkills::stop);
		Skills.skill("time_accelerate", 30, 600, Pose.CHANNEL, 18, TimeSkills::accelerate);
		Skills.skill("time_dilation", 35, 600, Pose.CHANNEL, 18, TimeSkills::dilation);
	}

	/** Chronos trickles back on its own, everywhere. */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.TIME)) return;
		float rate = d.unlocked.contains("time_p_regen") ? v("time_chronos_regen_upgraded") : v("time_chronos_regen");
		d.chronos = Math.min(d.maxChronos(), d.chronos + rate * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
	}

	static void tick(ServerLevel l, BlockPos at, float pitch) {
		l.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, pitch);
	}

	static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
		l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
	}

	/** Roughly where the casting hand is. */
	static Vec3 hand(ServerPlayer p) {
		return p.getEyePosition().add(p.getLookAngle().scale(0.7)).subtract(0, 0.35, 0);
	}

	/** A point in the air a little above the ground is set down on it (effects read as domes on the floor). */
	static Vec3 onGround(ServerLevel l, Vec3 c) {
		BlockPos g = Targeting.ground(l, c.x, c.y, c.z);
		return g != null && c.y - (g.getY() + 1) < 3.5 ? new Vec3(c.x, g.getY() + 1, c.z) : c;
	}

	static Vec3 mid(Entity e) { return e.position().add(0, e.getBbHeight() * 0.5, 0); }

	static boolean slow(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 c = onGround(l, Targeting.lookPoint(p, Config.dmg("time_slow_range")));
		float r = v("time_slow_radius");
		int life = ti("time_slow_duration_ticks");
		TimeFxEntity.spawn(l, TimeFxEntity.SLOW, c, life, r, -1);
		TimeControl.slowField(l, c, r, life, p, Config.dmg("time_slow_speed_factor"), false);
		TimeFx.send(l, TimeFx.CHIME, hand(p), 0.5f);
		TimeFx.send(l, TimeFx.BLAST, c, r * 0.5f);
		sound(l, c, SoundEvents.BEACON_POWER_SELECT, 1.5f, 0.5f);
		sound(l, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4f, 0.6f);
		return true;
	}

	static boolean rewind(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int back = (int) (20 * (d.unlocked.contains("time_p_rewind") ? v("time_rewind_seconds_upgraded") : v("time_rewind_seconds")));
		Vec3 to = TimeControl.pastPos(p, back);
		if (to == null) return false;
		float hp = TimeControl.pastHealth(p, back);
		Vec3 from = p.position();
		// a trail of light retraces the way back
		List<Vec3> path = TimeControl.pastPath(p, back);
		for (int i = 0; i < path.size(); i++) {
			Vec3 at = path.get(i).add(0, 1, 0);
			Fx.send(l, Fx.opt(ModParticles.TIME_CRACKLE, PALE, 1.0f, 20 + i, 0), at, 1, 0.05, 0);
			if (i % 3 == 0) Fx.send(l, ParticleTypes.REVERSE_PORTAL, at, 3, 0.2, 0.02);
		}
		// where you were: a crack closes behind you; where you land: the shards over you fly back together
		TimeFxEntity.spawn(l, TimeFxEntity.RIFT, from.add(0, 1, 0), 14, 1.1f, -1, 0, p.getYRot());
		TimeFx.send(l, TimeFx.BLINK, from.add(0, 1, 0), 1);
		p.teleportTo(to.x, to.y, to.z);
		p.setHealth(Math.max(p.getHealth(), Math.min(p.getMaxHealth(), hp)));
		p.fallDistance = 0;
		p.clearFire();
		TimeFxEntity.spawn(l, TimeFxEntity.REWIND, to, 46, 0.75f, p.getId(), p.getBbHeight() + 0.45f, 0);
		TimeFx.send(l, TimeFx.BLINK, to.add(0, 1, 0), 1);
		TimeFx.send(l, TimeFx.CHIME, to.add(0, 0.2, 0), 1);
		sound(l, from, SoundEvents.ENDER_EYE_DEATH, 0.8f, 0.6f);
		sound(l, to, SoundEvents.ENDERMAN_TELEPORT, 1f, 0.5f);
		sound(l, to, SoundEvents.GLASS_BREAK, 1f, 1.6f);
		sound(l, to, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 0.7f);
		return true;
	}

	static boolean haste(ServerPlayer p, MagicData d, float power) {
		int dur = d.unlocked.contains("time_p_haste") ? ti("time_haste_duration_ticks_upgraded") : ti("time_haste_duration_ticks");
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, ti("time_haste_speed_level"), false, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, dur, 2, false, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.JUMP, dur, 0, false, false, true));
		ServerLevel l = p.serverLevel();
		TimeFxEntity.spawn(l, TimeFxEntity.HASTE, p.position(), 50, 0.95f, p.getId(), 0.1f, 0);
		TimeFx.send(l, TimeFx.CHIME, p.position().add(0, 1, 0), 1);
		Fx.ring(l, p.position().add(0, 0.2, 0), 1.2, BLUE, 30, 0.4f, 0.35);
		sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 2f);
		// the glass in your chest chimes faster and higher
		for (int i = 0; i < 6; i++) { float pitch = 1.1f + i * 0.15f; Scheduler.after(10 - i - i / 2, () -> tick(l, p.blockPosition(), pitch)); }
		// while hasted, running leaves a trail of shards at your heels
		Scheduler.repeat(4, 2, dur / 2, i -> {
			if (!p.isAlive() || !p.hasEffect(MobEffects.MOVEMENT_SPEED)) return false;
			Vec3 mv = p.getDeltaMovement();
			if (mv.x * mv.x + mv.z * mv.z > 0.01) Fx.send(l, Fx.opt(ModParticles.TIME_SHARD, i % 2 == 0 ? BLUE : PALE, 1.0f, 12, 0.01f), p.position().add(0, 0.25, 0), 2, 0.15, 0);
			return true;
		});
		return true;
	}

	/** Where the body fits on the way from `from` to `to`: walks back from the target (and tries up to a block higher) until the hitbox is free. */
	static Vec3 freeSpot(ServerLevel l, ServerPlayer p, Vec3 from, Vec3 to) {
		Vec3 d = to.subtract(from);
		double len = d.length();
		for (double back = 0; back <= len; back += 0.25) {
			Vec3 at = len < 1e-4 ? to : to.subtract(d.scale(back / len));
			for (double up = 0; up <= 1.0; up += 0.5) {
				Vec3 c = at.add(0, up, 0);
				if (l.noCollision(p, p.getBoundingBox().move(c.subtract(p.position())))) return c;
			}
		}
		return from;
	}

	static boolean blink(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		double dist = Config.dmg("time_blink_distance");
		BlockHitResult hit = l.clip(new ClipContext(eye, eye.add(look.scale(dist)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(dist)) : hit.getLocation().subtract(look.scale(0.6));
		Vec3 from = p.position(), feet = freeSpot(l, p, from, end.subtract(0, p.getEyeHeight(), 0)); // never inside a wall or the floor
		// a crack where you vanish and one where you step out, afterimages between
		TimeFxEntity.spawn(l, TimeFxEntity.RIFT, from.add(0, 1, 0), 12, 1.05f, -1, 0, p.getYRot());
		TimeFxEntity.spawn(l, TimeFxEntity.RIFT, feet.add(0, 1, 0), 12, 1.05f, -1, 0, p.getYRot());
		for (int i = 0; i <= 8; i++) {
			Vec3 at = from.lerp(feet, i / 8.0).add(0, 1, 0);
			Fx.send(l, Fx.opt(i % 2 == 0 ? ModParticles.TIME_CRACKLE : ModParticles.TIME_SHARD, i % 2 == 0 ? BLUE : PALE, 1.1f, 14, 0), at, 3, 0.25, 0);
		}
		TimeFx.send(l, TimeFx.BLINK, from.add(0, 1, 0), 1);
		p.teleportTo(feet.x, feet.y, feet.z);
		p.fallDistance = 0;
		TimeFx.send(l, TimeFx.BLINK, feet.add(0, 1, 0), 1);
		sound(l, from, SoundEvents.GLASS_BREAK, 1f, 1.5f);
		sound(l, feet, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.6f);
		return true;
	}

	static boolean echo(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, Config.dmg("time_echo_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		int delay = ti("time_echo_delay_ticks");
		TimeControl.markEcho(t, delay);
		ServerLevel l = p.serverLevel();
		// a ring of shards round the target counts down to the echo
		TimeFxEntity.spawn(l, TimeFxEntity.ECHO, t.position(), delay, t.getBbWidth() * 0.6f + 0.55f, t.getId(), t.getBbHeight() * 0.5f, 0);
		TimeFx.send(l, TimeFx.CHIME, mid(t), 1);
		TimeFx.send(l, TimeFx.CHIME, hand(p), 0.5f);
		for (int i = 0; i < 3; i++) Fx.ring(l, t.position().add(0, 0.3 + i * 0.6, 0), 0.8, PALE, 20, 0.3f, 0);
		sound(l, t.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, 1.4f);
		for (int s = 20; s < delay; s += 20) { float pitch = 1.2f + s / (float) delay; Scheduler.after(s, () -> { if (t.isAlive()) tick(l, t.blockPosition(), pitch); }); }
		return true;
	}

	static boolean foresight(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int dur = ti("time_foresight_duration_ticks");
		d.foresightUntil = l.getGameTime() + dur;
		// a few small shards over your head while you see the next blow coming
		TimeFxEntity.spawn(l, TimeFxEntity.FORESIGHT, p.position(), dur, 0.42f, p.getId(), p.getBbHeight() + 0.3f, 0);
		TimeFx.send(l, TimeFx.CHIME, p.getEyePosition().add(0, 0.4, 0), 0.8f);
		Fx.ring(l, p.position().add(0, 1.8, 0), 0.5, PALE, 20, 0.3f, 0);
		sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 1.5f);
		sound(l, p.position(), SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.8f);
		return true;
	}

	/** Foresight: the next hit you would take, you have already stepped aside from. */
	public static boolean dodge(ServerPlayer p, MagicData d) {
		if (d.foresightUntil <= p.serverLevel().getGameTime()) return false;
		d.foresightUntil = 0;
		d.dirty = true;
		ServerLevel l = p.serverLevel();
		for (TimeFxEntity e : l.getEntitiesOfClass(TimeFxEntity.class, p.getBoundingBox().inflate(4), x -> x.kind() == TimeFxEntity.FORESIGHT && x.target() == p.getId())) e.fadeOut();
		Vec3 side = new Vec3(-p.getLookAngle().z, 0, p.getLookAngle().x).normalize().scale(l.random.nextBoolean() ? 1.6 : -1.6);
		Vec3 from = p.position();
		// step aside only where the body fits; a wall on that side sends you the other way
		Vec3 to = freeSpot(l, p, from, from.add(side));
		if (to.distanceToSqr(from) < 0.25) to = freeSpot(l, p, from, from.subtract(side));
		TimeFxEntity.spawn(l, TimeFxEntity.RIFT, from.add(0, 1, 0), 10, 0.9f, -1, 0, p.getYRot() + 90);
		Fx.send(l, Fx.opt(ModParticles.TIME_CRACKLE, PALE, 1.1f, 14, 0), from.add(0, 1, 0), 10, 0.3, 0);
		TimeFx.send(l, TimeFx.BLINK, from.add(0, 1, 0), 1);
		p.teleportTo(to.x, to.y, to.z);
		TimeFx.send(l, TimeFx.CHIME, p.position().add(0, 1, 0), 0.6f);
		sound(l, p.position(), SoundEvents.GLASS_BREAK, 1f, 1.8f);
		sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.9f);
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
		// shards over its head fall away with its time
		TimeFxEntity.spawn(l, TimeFxEntity.AGE, t.position(), dur, 0.7f, t.getId(), t.getBbHeight() + 0.45f, 0);
		TimeFx.send(l, TimeFx.CHIME, hand(p), 0.5f);
		Scheduler.repeat(10, 20, Math.max(1, dur / 20), i -> {
			if (!t.isAlive()) return false;
			SpellDamage.hurt(t, p, p, PathType.TIME, v("time_age_tick") * power);
			Fx.send(l, ParticleTypes.ASH, mid(t), 14, 0.4, 0.01);
			Fx.send(l, ParticleTypes.WHITE_ASH, t.position().add(0, t.getBbHeight(), 0), 6, 0.3, 0.01);
			TimeFx.send(l, TimeFx.SAND, t.position().add(0, t.getBbHeight() + 0.1, 0), 1);
			sound(l, t.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 0.5f, 0.6f);
			return true;
		});
		sound(l, t.position(), SoundEvents.WITHER_AMBIENT, 0.5f, 1.8f);
		sound(l, t.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 0.5f);
		return true;
	}

	static boolean stasis(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, Config.dmg("time_stasis_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		int dur = ti("time_stasis_duration_ticks");
		ServerLevel l = p.serverLevel();
		TimeControl.freeze(t, dur, true, p); // it does not tick at all now, so it needs no Bound effect to stand still
		TimeFxEntity.spawn(l, TimeFxEntity.STASIS, t.position(), dur, Math.max(0.5f, t.getBbWidth() * 0.75f + 0.2f), t.getId());
		TimeFx.send(l, TimeFx.CHIME, mid(t), 1);
		TimeFx.send(l, TimeFx.CHIME, hand(p), 0.5f);
		sound(l, t.position(), SoundEvents.AMETHYST_CLUSTER_PLACE, 1.5f, 0.6f);
		sound(l, t.position(), SoundEvents.BEACON_ACTIVATE, 0.8f, 1.6f);
		return true;
	}

	static boolean stop(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		float r = v("time_stop_radius");
		int dur = ti("time_stop_duration_ticks");
		Vec3 c = p.position();
		TimeFxEntity.spawn(l, TimeFxEntity.STOP, c, dur, r, -1);
		TimeFxEntity.spawn(l, TimeFxEntity.DOME, c, dur, r, -1);
		// time itself stops inside the sphere: nothing in it gets a tick (arrows that fly in later hang at its edge); you are free
		TimeControl.stopField(l, c, r, dur, p);
		TimeFx.send(l, TimeFx.BLAST, c, r * 0.4f);
		Net.shake(l, c, r * 2, 0.6f, 20);
		sound(l, c, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 3f, 0.5f);
		sound(l, c, SoundEvents.BEACON_DEACTIVATE, 2f, 0.5f);
		sound(l, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 2f, 0.5f);
		// time running again: a soft chime and a ripple outwards
		Scheduler.after(dur, () -> {
			TimeFx.send(l, TimeFx.RESUME, c, r * 0.4f);
			sound(l, c, SoundEvents.BEACON_DEACTIVATE, 2f, 1.2f);
			sound(l, c, SoundEvents.BEACON_ACTIVATE, 1.2f, 1.4f);
		});
		return true;
	}

	static boolean accelerate(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int dur = ti("time_accelerate_duration_ticks");
		int r = ti("time_accelerate_radius");
		int extra = ti("time_accelerate_furnace_speed");
		TimeFxEntity.spawn(l, TimeFxEntity.GEARS, p.position(), dur, r, -1);
		TimeFx.send(l, TimeFx.CHIME, p.position().add(0, 0.5, 0), r);
		sound(l, p.position(), SoundEvents.BEACON_POWER_SELECT, 1.2f, 1.6f);
		BlockPos c = p.blockPosition();
		Scheduler.repeat(0, 1, dur, i -> {
			for (int k = 0; k < 30; k++) {
				BlockPos b = c.offset(l.random.nextInt(r * 2 + 1) - r, l.random.nextInt(5) - 2, l.random.nextInt(r * 2 + 1) - r);
				BlockState s = l.getBlockState(b);
				if (s.isRandomlyTicking()) {
					s.randomTick(l, b, l.random);
					if (l.random.nextInt(4) == 0) Fx.send(l, ParticleTypes.HAPPY_VILLAGER, Vec3.atCenterOf(b), 1, 0.3, 0);
				}
			}
			if (i % 2 == 0) for (BlockPos b : BlockPos.betweenClosed(c.offset(-r, -2, -r), c.offset(r, 2, r))) {
				BlockEntity be = l.getBlockEntity(b);
				if (be instanceof AbstractFurnaceBlockEntity f) for (int n = 0; n < extra; n++) AbstractFurnaceBlockEntity.serverTick(l, b, l.getBlockState(b), f);
			}
			if (i % 5 == 0) tick(l, c, 1.8f);
			if (i % 6 == 0) Fx.send(l, Fx.opt(ModParticles.TIME_SHARD, i % 12 == 0 ? BLUE : PALE, 1.1f, 16, -0.02f),
					Vec3.atCenterOf(c).add(l.random.nextGaussian() * r * 0.4, -0.3, l.random.nextGaussian() * r * 0.4), 2, 0.3, 0.02);
			return true;
		});
		return true;
	}

	static boolean dilation(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int dur = ti("time_dilation_duration_ticks");
		float r = v("time_dilation_radius");
		// the field travels with you: everyone else in it lives at a fraction of the speed of time
		TimeControl.slowField(l, p.position(), r, dur, p, Config.dmg("time_dilation_speed_factor"), true);
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, 1, false, false, true));
		TimeFxEntity.spawn(l, TimeFxEntity.DILATION, p.position(), dur, r, p.getId());
		TimeFx.send(l, TimeFx.BLAST, p.position(), r * 0.4f);
		sound(l, p.position(), SoundEvents.BEACON_POWER_SELECT, 2f, 0.4f);
		sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.5f, 0.5f);
		return true;
	}
}
