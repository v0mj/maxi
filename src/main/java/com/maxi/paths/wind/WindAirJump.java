package com.maxi.paths.wind;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.registry.ModParticles;
import com.maxi.registry.ModSounds;
import com.maxi.magic.Targeting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Luftsprung: every wind walker jumps again in the air (the jump key while airborne; the client asks, the server decides).
 * Each jump costs Atem. Schwung powers it: 1 jump, +1 for every 40 momentum (at most 3), and the more momentum the higher and
 * farther it carries. The jumps come back on landing. Storm-ready (momentum 100) jumps throw a wider ring and howl.
 */
public final class WindAirJump {
	private WindAirJump() {}

	/** Air jumps used since the player last stood on the ground. */
	private static final Map<UUID, Integer> USED = new HashMap<>();

	static double v(String key) { return Wind.v(key); }

	public static void forget(UUID id) { USED.remove(id); }
	public static void clear() { USED.clear(); }

	/** Wind.tick: standing on the ground (or in water, or climbing) gives the jumps back. */
	static void tick(ServerPlayer p) {
		if (p.onGround() || p.isInWater() || p.onClimbable()) USED.remove(p.getUUID());
	}

	/** How many air jumps this much momentum allows. */
	public static int allowed(MagicData d) {
		return (int) Math.min(v("wind_air_jump_max"), 1 + Math.floor(d.momentum / v("wind_air_jump_momentum_per_extra")));
	}

	/**
	 * The speed a Luftsprung gives: most of the sideways speed kept, a push along the look, the fall replaced by the lift; the more
	 * momentum, the higher and farther. The client predicts it with the same numbers (MaxiClient), so the leap starts on the press.
	 */
	public static Vec3 launch(net.minecraft.world.entity.player.Player p, MagicData d) {
		float k = Mth.clamp(d.momentum / d.maxMomentum(), 0f, 1f);
		double up = Mth.lerp(k, v("wind_air_jump_up"), v("wind_air_jump_up_full"));
		double push = Mth.lerp(k, v("wind_air_jump_push"), v("wind_air_jump_push_full"));
		Vec3 flat = Targeting.flat(p.getLookAngle());
		Vec3 old = p.getDeltaMovement();
		return new Vec3(old.x * 0.6 + flat.x * push, up, old.z * 0.6 + flat.z * push);
	}

	/** Breath one Luftsprung costs. */
	public static double cost() { return v("wind_air_jump_breath"); }

	public static void jump(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.WIND) || !p.isAlive() || p.isSpectator() || p.onGround() || p.isInWater() || p.isPassenger()
				|| p.isFallFlying() || p.getAbilities().flying) return;
		int used = USED.getOrDefault(p.getUUID(), 0);
		float cost = (float) v("wind_air_jump_breath");
		ServerLevel l = p.serverLevel();
		if (used >= allowed(d) || d.breath < cost) {
			// out of breath or jumps: a weak puff, nothing more
			Wind.sound(l, p.position(), SoundEvents.BREEZE_IDLE_AIR, 0.3f, 1.8f);
			return;
		}
		USED.put(p.getUUID(), used + 1);
		d.breath -= cost;
		d.dirty = true;

		float k = Mth.clamp(d.momentum / d.maxMomentum(), 0f, 1f);
		boolean storm = d.stormReady;
		p.setDeltaMovement(launch(p, d));
		p.hurtMarked = true;
		p.fallDistance = 0;
		// the body: a ninja-runner leap (coil, kick off the air, run on through it with the arms straight back, knees up to land)
		com.maxi.net.Net.pose(p, com.maxi.magic.Pose.LEAP.ordinal(), 18, "wind_air_jump");

		Vec3 feet = p.position();
		// the air step under the feet: a ring that opens, a burst of wisps outward, each jump a little higher in pitch
		WindCombat.ring(l, feet.add(0, 0.05, 0), new Vec3(0, 1, 0), storm ? 2.6f : 1.2f + 0.6f * k, storm ? 14 : 10);
		Fx.send(l, ParticleTypes.SMALL_GUST, feet.add(0, 0.1, 0), 1, 0, 0);
		int n = 6 + (int) (6 * k);
		for (int i = 0; i < n; i++) {
			double a = i * Mth.TWO_PI / n;
			Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
			Fx.moving(l, WindCombat.glow(i % 2 == 0 ? ModParticles.WIND_WISP : ModParticles.WIND_PUFF, i % 3 == 0 ? WindFxEntity.PALE_JADE : WindFxEntity.AIR_WHITE,
					0.9f + 0.4f * k, 12, 0), feet.add(out.scale(0.3)).add(0, 0.1, 0), out.scale(0.18 + 0.12 * k).add(0, -0.03, 0));
		}
		float pitch = 1.1f + 0.15f * used;
		Wind.sound(l, feet, SoundEvents.BREEZE_JUMP, 0.6f, pitch);
		Wind.sound(l, feet, ModSounds.WIND_WHOOSH, 0.5f + 0.3f * k, pitch + 0.1f);
		if (storm) {
			Wind.sound(l, feet, ModSounds.WIND_GUST, 0.7f, 0.9f);
			Fx.send(l, ParticleTypes.GUST, feet.add(0, 0.2, 0), 1, 0, 0);
		}
	}
}
