package com.maxi.paths.wind;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Wind path's resources (plan 2026-12-03-wind-path), ticked every server tick for every wind walker (MagicServer.tickPlayer):
 * <ul>
 *   <li><b>Atem</b> (breath) pays the skills: 6/s, x1.5 while moving, x1.5 in the air, x1.25 above Y 100 (they stack), nothing
 *   while the eyes are under water.</li>
 *   <li><b>Schwung</b> (momentum, 0..100) is built by speed (sprinting, falling, Windsprung, hits) and drained by standing still
 *   (after 1 s). At 100 it is storm-ready: the next wind skill is its storm version ({@link #consumeStorm}), then 0.</li>
 * </ul>
 * Speed is measured from the player's own position tick to tick (the server does not know a player's velocity).
 */
public final class Wind {
	private Wind() {}

	/** Where each wind walker stood last tick, and how long they have been standing still. */
	private static final Map<UUID, Vec3> LAST = new HashMap<>();
	private static final Map<UUID, Integer> STILL = new HashMap<>();

	static double v(String key) { return Config.dmg(key); }

	/** Logout and server stop: nothing per player outlives the session. */
	public static void forget(ServerPlayer p) { LAST.remove(p.getUUID()); STILL.remove(p.getUUID()); }
	public static void clear() { LAST.clear(); STILL.clear(); }

	public static void tick(ServerPlayer p, MagicData d) {
		Vec3 now = p.position();
		Vec3 last = LAST.put(p.getUUID(), now);
		Vec3 step = last == null || last.distanceToSqr(now) > 64 ? Vec3.ZERO : now.subtract(last); // a teleport is no speed
		double speed = step.horizontalDistance();
		boolean airborne = !p.onGround() && !p.isPassenger() && !p.getAbilities().flying;
		WindAirJump.tick(p);

		// ---- breath
		float maxB = d.maxBreath();
		if (d.breath < maxB && !p.isUnderWater()) {
			double rate = v("wind_breath_regen") / 20.0;
			if (speed > v("wind_breath_moving_speed")) rate *= v("wind_breath_regen_moving");
			if (airborne) rate *= v("wind_breath_regen_airborne");
			if (p.getY() > v("wind_breath_high_y")) rate *= v("wind_breath_regen_high");
			d.breath = Math.min(maxB, d.breath + (float) (rate * Config.D.resources.regenMultiplier));
			if (p.tickCount % 4 == 0) d.dirty = true;
		}

		// ---- momentum
		float gain = 0;
		if (p.isSprinting()) gain += (float) (v("wind_momentum_sprint_per_tick") * Math.min(1.5, speed / v("wind_momentum_sprint_speed")));
		if (step.y < -v("wind_momentum_fall_speed")) gain += (float) v("wind_momentum_fall_per_tick");
		int still = speed < v("wind_momentum_still_speed") && !airborne ? STILL.getOrDefault(p.getUUID(), 0) + 1 : 0;
		STILL.put(p.getUUID(), still);
		float before = d.momentum;
		if (gain > 0) addMomentum(p, d, gain);
		else if (still > v("wind_momentum_still_ticks") && d.momentum > 0) d.momentum = Math.max(0, d.momentum - (float) v("wind_momentum_decay_per_tick"));
		float max = d.maxMomentum();
		if (d.stormReady && d.momentum < max) { d.stormReady = false; d.dirty = true; } // it slipped away: standing still too long
		if (d.momentum != before && (p.tickCount % 4 == 0 || d.momentum <= 0 || d.momentum >= max)) d.dirty = true; // the ends always arrive

		// the deed that awakens Schallbruch: momentum held at 100 for 10 s in a row
		if (d.momentum >= max) {
			d.momentumFullTicks++;
			if (d.momentumFullTicks == (int) v("wind_sonic_deed_ticks")) WindSecrets.awaken(p, "wind_sonic");
		} else d.momentumFullTicks = 0;
	}

	/** Momentum from an event (a dash, a combo hit, a skill hit); Rueckenwind doubles it. */
	public static void gainMomentum(ServerPlayer p, float amount) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.WIND) || amount <= 0) return;
		addMomentum(p, d, amount);
		d.dirty = true;
	}

	private static void addMomentum(ServerPlayer p, MagicData d, float amount) {
		if (d.unlocked.contains("wind_p_tailwind")) amount *= (float) v("wind_momentum_tailwind_multiplier");
		float max = d.maxMomentum();
		d.momentum = Math.min(max, d.momentum + amount);
		if (d.momentum >= max && !d.stormReady) {
			d.stormReady = true;
			d.dirty = true;
			// the storm is ready: a soft howl and a puff of air round the body
			ServerLevel l = p.serverLevel();
			sound(l, p.position(), SoundEvents.BREEZE_IDLE_AIR, 0.6f, 0.7f);
			sound(l, p.position(), SoundEvents.BREEZE_CHARGE, 0.3f, 1.6f);
			Fx.send(l, ParticleTypes.SMALL_GUST, p.position().add(0, 1, 0), 3, 0.5, 0);
		}
	}

	/**
	 * Takes the storm charge if there is one (the cast becomes its storm version): momentum back to 0. False when not storm-ready.
	 * Task 3 calls this at the start of each wind skill; the combo's third hit too.
	 */
	public static boolean consumeStorm(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.stormReady) return false;
		d.stormReady = false;
		d.momentum = 0;
		d.momentumFullTicks = 0;
		d.dirty = true;
		return true;
	}

	/** Where the casting hand is: a little in front of the chest, on the side of the main arm. */
	public static Vec3 hand(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		Vec3 right = new Vec3(-look.z, 0, look.x).normalize();
		return p.getEyePosition().add(look.scale(0.7)).add(right.scale(p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 0.3 : -0.3)).add(0, -0.45, 0);
	}

	public static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
		com.maxi.fx.Sfx.play(l, at, s, vol, pitch);
	}
}
