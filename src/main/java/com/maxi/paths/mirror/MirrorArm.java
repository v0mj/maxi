package com.maxi.paths.mirror;

import com.maxi.fx.Fx;
import com.maxi.magic.Scheduler;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The arm morph every Mirror attack starts with (plan 2026-12-03-mirror-chrome-attacks, Task A): the casting arm turns to liquid chrome
 * (the metal runs from the hand up to the shoulder in 3 ticks, holds, and runs back in the last 5 ticks), and the attack grows out of
 * it. This class only tells the clients (Net.MirrorArmS2C: the walker and everyone who sees them; the client side is
 * MirrorBodyClient.armChrome, drawn by MirrorBodyLayer in third person and first person) and adds the juice: a soft liquid sound and a
 * few mercury beads that run off the arm.
 * <p>
 * A pulse sent for an arm that is still chrome moves the end of that pulse (longer or shorter) and starts nothing again: the lance keeps
 * its arm chrome for as long as it is out and shortens the pulse when it lets go.
 */
public final class MirrorArm {
	private MirrorArm() {}

	/** Game time each arm's pulse runs out at (the key is the walker and the side). */
	private static final Map<String, Long> END = new HashMap<>();

	private static String key(UUID id, boolean left) { return id + (left ? "L" : "R"); }

	/** The walker's main arm turns to chrome for ticks. */
	public static void pulse(ServerPlayer p, int ticks) { pulse(p, p.getMainArm(), ticks); }

	/** Both arms (the doubles rising, the wall surging, the flow). */
	public static void both(ServerPlayer p, int ticks) {
		pulse(p, HumanoidArm.RIGHT, ticks);
		pulse(p, HumanoidArm.LEFT, ticks);
	}

	/** One arm turns to chrome for ticks (see the class comment for a pulse that is already running). */
	public static void pulse(ServerPlayer p, HumanoidArm arm, int ticks) {
		if (ticks <= 0 || p.isRemoved() || p.isSpectator()) return;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		boolean left = arm == HumanoidArm.LEFT;
		String k = key(p.getUUID(), left);
		Long end = END.get(k);
		boolean fresh = end == null || end <= now;
		END.put(k, now + ticks);
		Net.MirrorArmS2C m = new Net.MirrorArmS2C(p.getId(), left, ticks);
		ServerPlayNetworking.send(p, m);
		for (ServerPlayer sp : PlayerLookup.tracking(p)) ServerPlayNetworking.send(sp, m);
		if (!fresh) return;
		// the metal runs out of the arm: a soft liquid sound and beads that run off it
		Vec3 at = Mirror.hand(p, arm);
		MirrorFx.form(l, at, 0.45f);
		int beads = 3 + l.random.nextInt(2);
		for (int i = 0; i < beads; i++) {
			int d = 2 + i * 3;
			Scheduler.after(d, () -> {
				if (!p.isAlive() || p.isRemoved()) return;
				Vec3 h = Mirror.hand(p, arm).add(0, -0.05, 0);
				var r = l.random;
				Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.8f + r.nextFloat() * 0.4f, 22, 1f),
						h.add(r.nextGaussian() * 0.06, 0, r.nextGaussian() * 0.06), new Vec3(r.nextGaussian() * 0.01, -0.03, r.nextGaussian() * 0.01));
			});
		}
	}

	/** Forgets what is running (a stopping server, a reset). */
	public static void clear() { END.clear(); }
}
