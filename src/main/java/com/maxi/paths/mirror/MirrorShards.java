package com.maxi.paths.mirror;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.Scheduler;
import com.maxi.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Quecksilberklingen (mirror_shards): the casting arm runs to chrome and a fan of five chrome blades grows out of it in front of the
 * walker, hangs there a moment (MirrorShard.hanging), then flies and glances off the first block it hits. Echo-able: the doubles throw a fan of three from their own chests at 35 % (registered in
 * {@link MirrorSkills#register}).
 */
final class MirrorShards {
	private MirrorShards() {}

	static boolean cast(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 hand = Mirror.hand(p);
		int n = Math.max(1, Mirror.ti("mirror_shards_count"));
		float dmg = Mirror.v("mirror_shards") * power;
		double speed = Mirror.v("mirror_shards_speed"), range = Mirror.v("mirror_shards_range");
		int bounces = Math.max(0, Mirror.ti("mirror_shards_ricochets"));
		// the arm runs to chrome, the blades grow out of it as a fan in front of you, hang there a moment, then fly
		MirrorArm.pulse(p, MirrorShard.HANG_TICKS + n + 8);
		MirrorFx.form(l, hand, 0.8f);
		Mirror.sound(l, hand, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.35f, 1.9f);
		Mirror.sound(l, hand, SoundEvents.TRIDENT_THROW.value(), 0.4f, 1.9f);
		Mirror.chromeBurst(l, hand, 6, 0.12);
		Fx.send(l, ParticleTypes.END_ROD, hand, 3, 0.1, 0.05);
		for (int k = 0; k < n; k++) MirrorShard.hanging(l, p, k, n, dmg, speed, range, bounces, MirrorShard.HANG_TICKS + k);
		if (!MirrorDoubles.echoing()) MirrorDoubles.echo(p, "mirror_shards", power);
		return true;
	}

	/** The echo of a double: three blades from its chest, at the (already scaled) power. */
	static void echoCast(ServerPlayer owner, MirrorDouble from, Vec3 origin, Vec3 aim, float power) {
		volley(owner, origin, aim, power, Math.max(2, (int) Math.ceil(Mirror.ti("mirror_shards_count") * 0.6)), true, false);
	}

	/**
	 * Throws n blades from from towards aim in a fan, spread 7 degrees apart sideways, a little up and down, one tick apart (the echo of a
	 * double: the doubles do not hang their blades, they are chrome copies already).
	 */
	private static void volley(ServerPlayer owner, Vec3 from, Vec3 aim, float power, int n, boolean echo, boolean fromHand) {
		ServerLevel l = owner.serverLevel();
		Vec3 base = aim.subtract(from);
		if (base.lengthSqr() < 2.25) base = owner.getLookAngle();
		base = base.normalize();
		double speed = Mirror.v("mirror_shards_speed");
		double range = Mirror.v("mirror_shards_range");
		float dmg = Mirror.v("mirror_shards") * power;
		int bounces = Math.max(0, Mirror.ti("mirror_shards_ricochets"));
		for (int i = 0; i < n; i++) {
			final int k = i;
			double off = (k - (n - 1) / 2.0) * 7.0;
			Vec3 dir = tilt(yaw(base, off), (k % 2 == 0 ? 1 : -1) * 0.025 * (1 + k / 2));
			Runnable shoot = () -> {
				if (!owner.isAlive()) return;
				Vec3 at = fromHand ? Mirror.hand(owner) : from;
				MirrorShard.shoot(l, owner, at, dir, speed, dmg, range, bounces, echo);
				Fx.send(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.8f, 14, 1f), at, 1, 0.05, 0.02);
				Mirror.sound(l, at, SoundEvents.TRIDENT_RETURN, 0.18f, 1.9f + 0.05f * k);
			};
			if (k == 0) shoot.run(); else Scheduler.after(k, shoot);
		}
	}

	private static Vec3 yaw(Vec3 v, double deg) {
		double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
		return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
	}

	private static Vec3 tilt(Vec3 v, double dy) { return new Vec3(v.x, v.y + dy, v.z).normalize(); }
}
