package com.maxi.paths.mirror;

import com.maxi.fx.Fx;
import com.maxi.magic.Pose;
import com.maxi.magic.Skills;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * The Mirror path's spells (plan 2026-12-03-mirror-path). Task 1: stubs that only sound and sparkle, so the tree builds and every
 * skill can be bound and cast. The real spells replace them task by task:
 *   mirror_parry     Spiegeln: the reflection window (Task 3)
 *   mirror_copy      Abbild: fires the stored copy (Task 3)
 *   mirror_doubles   Spiegelbilder: 20 s of chrome doubles (Task 2/4)
 *   mirror_shards    Quecksilberklingen: five ricocheting blades (MirrorShards, MirrorShard)
 *   mirror_wall      Spiegelwand: a mirror wall that throws projectiles back (MirrorWall)
 *   mirror_lance     Quecksilberlanze: the arm stretches into a spike, held = reel (MirrorLance)
 *   mirror_prison    Spiegelkabinett: four panels close round the target (MirrorPrison)
 *   mirror_flow      Spiegelsprung: melt into a puddle and flow away (MirrorFlow)
 *   mirror_bloom     Quecksilberblüte: a forest of chrome spikes erupts round the walker; foes struck become statues (MirrorBloom)
 *   mirror_liquid    Flüssiges Metall (mastery): the liquid-metal body (Task 5)
 * Passives (mirror_p_*) are read where they apply: Mirror.passive (regen), MagicData.maxMercury (caps), the later tasks (the rest).
 */
public final class MirrorSkills {
	private MirrorSkills() {}

	public static void register() {
		// every attack comes out of the body: the casting arm turns to liquid chrome first (MirrorArm), the attack grows out of it
		Skills.skill("mirror_parry", 8, 24, Pose.SELF, 10, (p, d, pw) -> arm(p, MirrorParry.open(p, d), 14, false));
		Skills.skill("mirror_copy", 15, 100, Pose.PUSH, 12, (p, d, pw) -> arm(p, MirrorCopies.fire(p, d), 18, false));
		Skills.skill("mirror_doubles", 35, 600, Pose.RAISE, 16, (p, d, pw) -> arm(p, MirrorDoubles.cast(p, d, pw), 22, true));
		Skills.skill("mirror_shards", 12, 120, Pose.THRUST, 14, MirrorShards::cast);
		Skills.skill("mirror_wall", 25, 300, Pose.SLAM, 14, MirrorWall::cast);
		// held: the first tick stabs, holding on reels (MirrorLance)
		Skills.channel("mirror_lance", 20, 200, Pose.THRUST, 26, MirrorLance::channel); // 26 = most ticks held (mirror_lance_reel_ticks + 2)
		Skills.skill("mirror_prison", 30, 400, Pose.RAISE, 16, (p, d, pw) -> arm(p, MirrorPrison.cast(p, d, pw), 20, false));
		Skills.skill("mirror_flow", 15, 160, Pose.SELF, 12, (p, d, pw) -> arm(p, MirrorFlow.cast(p, d, pw), 10, true));
		// the showpiece: the rig clip mirror_bloom (30 ticks) keys the slam at tick 11 (MirrorBloomSpikes.SLAM); MirrorBloom turns both arms to chrome itself
		Skills.skill("mirror_bloom", 60, 900, Pose.SLAM, 30, MirrorBloom::cast);
		// Task 4: the rules of wall, lance, prison and flow tick on the server; the doubles echo shards and lance from their own chests
		MirrorWall.init();
		MirrorLance.init();
		MirrorPrison.init();
		MirrorFlow.init();
		MirrorBloom.init();
		MirrorDoubles.registerEcho("mirror_shards", MirrorShards::echoCast);
		MirrorDoubles.registerEcho("mirror_lance", MirrorLance::echoCast);
		// Task 5: the mastery (MirrorLiquid: the liquid-metal body; its rules tick on the server and its look is sent by MirrorLiquid.sync)
		MirrorLiquid.init();
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(srv -> MirrorArm.clear());
		Skills.skill("mirror_liquid", 80, 2400, Pose.RAISE, 40, (p, d, pw) -> MirrorLiquid.start(p, d));
	}

	/** After a cast that went through: the casting arm (or both) runs to chrome for ticks. Passes the result on. */
	private static boolean arm(ServerPlayer p, boolean ok, int ticks, boolean both) {
		if (ok) { if (both) MirrorArm.both(p, ticks); else MirrorArm.pulse(p, ticks); }
		return ok;
	}

	/** Stand-in spell: a layered chrome sound and a burst of silver at the hand. Always succeeds. */
	private static boolean stub(ServerPlayer p, SoundEvent s, float pitch, int beads) {
		ServerLevel l = p.serverLevel();
		Vec3 at = Mirror.hand(p);
		Mirror.sound(l, at, s, 0.8f, pitch);
		Mirror.sound(l, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.35f, 1.9f);
		Mirror.chromeBurst(l, at, beads, 0.25);
		Fx.send(l, ParticleTypes.END_ROD, at, 2, 0.1, 0.03);
		return true;
	}
}
