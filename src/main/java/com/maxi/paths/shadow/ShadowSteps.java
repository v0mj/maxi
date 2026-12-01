package com.maxi.paths.shadow;

import com.maxi.Config;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicServer;
import com.maxi.magic.PathType;
import com.maxi.magic.Pose;
import com.maxi.magic.Skills;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Shadow path. So far one skill: Shadow Step, a teleport in three Blockbench clips (dissolve, travel, re-form) run by
 * one ShadowStepEntity; see there for the timeline.
 */
public final class ShadowSteps {
	private ShadowSteps() {}

	/** Who is mid-step (their step entity): no other casting until it is over. */
	private static final Map<UUID, ShadowStepEntity> ACTIVE = new HashMap<>();

	/**
	 * Distance (px) the galaxy of shadow_step_travel has flown at a time (s), from the clip's keyframes (fx_cloud position z,
	 * towards -z). Used to find when it reaches the start of the arriving galaxy.
	 */
	private static final float[][] TRAVEL = {{0.11f, -1.2f}, {0.14f, 5f}, {0.2f, 24f}, {0.27f, 58f}, {0.34f, 105f}, {0.4f, 165f}};
	/** shadow_step_in: the arriving galaxy starts this far (px) before the destination. */
	private static final float ARRIVE_FROM = 46f;

	static float v(String k) { return (float) Config.dmg(k); }

	public static void register() {
		Skills.skill("shadow_step", 25, 80, Pose.NONE, 0, ShadowSteps::step);
		Skills.channel("shadow_event_horizon", 20, 240, Pose.NONE, 600, ShadowSteps::horizon);
	}

	public static boolean busy(ServerPlayer p) {
		ShadowStepEntity e = ACTIVE.get(p.getUUID());
		if (e != null && (e.isRemoved() || e.tickCount > e.end() * 20)) { ACTIVE.remove(p.getUUID()); return false; }
		return e != null;
	}

	/** Umbra trickles back on its own (called once a second). */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.SHADOW) || d.umbra >= d.maxUmbra()) return;
		d.umbra = Math.min(d.maxUmbra(), d.umbra + v("shadow_umbra_regen") * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
	}

	static boolean step(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 dest = destination(p, v("shadow_step_range"), v("shadow_step_min_distance"));
		if (dest == null) { MagicServer.tell(p, "msg.maxi.shadow.no_room"); return false; }
		float dist = (float) dest.distanceTo(p.position());
		float sw = switchTime((dist * 16f) - ARRIVE_FROM);
		ShadowStepEntity e = ShadowStepEntity.spawn(l, p, dest, sw, v("shadow_step_dissolve_speed"), v("shadow_step_reform_speed"));
		ACTIVE.put(p.getUUID(), e);
		Vec3 at = p.position();
		ShadowStepEntity.sound(l, at.add(0, 1, 0), SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.9f, 1.3f);
		ShadowStepEntity.sound(l, at.add(0, 1, 0), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 1.2f);
		l.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 0.2, at.z, 10, 0.5, 0.05, 0.5, 0.02);
		return true;
	}

	/**
	 * Event Horizon, held: the first tick summons its entity (which runs the whole cast on its own clock); while the hole is
	 * held it costs umbra every tick. Out of umbra, the channel stops and the hole collapses.
	 */
	static boolean horizon(ServerPlayer p, MagicData d, float power, int t) {
		if (t == 0) { EventHorizonEntity.spawn(p.serverLevel(), p); return true; }
		if (t >= EventHorizonEntity.HOLD * 20) return MagicServer.upkeep(p, d, PathType.SHADOW, v("shadow_horizon_upkeep_per_second") / 20f);
		return true;
	}

	/** Seconds into the travel clip at which its galaxy has flown px pixels. */
	static float switchTime(float px) {
		if (px <= TRAVEL[0][1]) return TRAVEL[0][0];
		for (int i = 1; i < TRAVEL.length; i++) {
			float[] a = TRAVEL[i - 1], b = TRAVEL[i];
			if (px <= b[1]) return a[0] + (b[0] - a[0]) * (px - a[1]) / (b[1] - a[1]);
		}
		return TRAVEL[TRAVEL.length - 1][0];
	}

	/**
	 * Where the step lands: along the look, up to range, before any wall. A spot is lifted (up to 2 blocks) until the body
	 * fits, then set down on the ground below it (at most 3 blocks), so looking a little down or up still finds a place to
	 * stand. Null when nothing at least min away fits.
	 */
	static Vec3 destination(ServerPlayer p, float range, float min) {
		ServerLevel l = p.serverLevel();
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		BlockHitResult hit = l.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		double reach = hit.getType() == HitResult.Type.MISS ? range : hit.getLocation().distanceTo(eye) - 0.6;
		for (double r = reach; r >= min; r -= 0.5) {
			Vec3 feet = eye.add(look.scale(r)).subtract(0, p.getEyeHeight(), 0);
			Vec3 spot = null;
			for (double up = 0; up <= 2.0 && spot == null; up += 0.25) if (fits(p, feet.add(0, up, 0))) spot = feet.add(0, up, 0);
			if (spot == null) continue;
			for (double down = 0.25; down <= 3.0 && fits(p, spot.subtract(0, 0.25, 0)); down += 0.25) spot = spot.subtract(0, 0.25, 0);
			if (spot.distanceTo(p.position()) >= min) return spot;
		}
		return null;
	}

	static boolean fits(ServerPlayer p, Vec3 feet) {
		return p.serverLevel().noCollision(p, p.getBoundingBox().move(feet.subtract(p.position())));
	}
}
