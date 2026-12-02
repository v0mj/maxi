package com.maxi.client.fx;

import com.maxi.fx.Fx;
import com.maxi.fx.GlowOptions;
import com.maxi.paths.bone.BoneEntity;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Spectral trail of a bone javelin in flight (docs/bone-style.md: spectral motes that drift, bone that tumbles): every client
 * tick a javelin that moved leaves a few small turquoise motes on the stretch it just flew, starting at its tip, and now and
 * then a splinter of bone. Client only, driven by what the client sees; the particles go through the shared Maxi particle budget
 * (BoneParticle providers -> MaxiParticle.budget), so a storm of spears cannot flood the screen.
 */
public final class BoneTrailClient {
	private BoneTrailClient() {}

	/** Small, short-lived motes: the same turquoise as the spear tip's glow (#7FD9D3), a faint rise. */
	static final GlowOptions MOTE = Fx.opt(ModParticles.SPECTRAL, 0x7FD9D3, 0.55f, 9, -0.004f);
	/** A tiny ivory splinter that tumbles off the shaft. */
	static final GlowOptions SPLINTER = Fx.opt(ModParticles.BONE_SHARD, 0xFFFFFF, 0.55f, 14, 1.1f);

	/** Distance from the javelin's centre to its tip at size 1 (blocks; the tip cube ends 9.5 px = 0.6 blocks ahead). */
	private static final double TIP = 0.6;
	/** Closer than this to the camera no trail is drawn: your own spear leaving your hand must not fill the view. */
	private static final double NEAR = 1.6;
	/** A javelin that moved less than this in a tick is not in flight (a storm spear waiting its turn still circles, so it trails too). */
	private static final double MIN_MOVE = 0.05;

	public static void init() {
		ClientTickEvents.END_WORLD_TICK.register(BoneTrailClient::tick);
	}

	private static void tick(ClientLevel level) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
		for (Entity en : level.entitiesForRendering()) {
			if (!(en instanceof BoneEntity e) || e.kind() != BoneEntity.JAVELIN || e.tickCount < 1) continue;
			Vec3 from = new Vec3(e.xo, e.yo, e.zo), to = e.position();
			if (from.distanceToSqr(to) < MIN_MOVE * MIN_MOVE || to.distanceToSqr(cam) < NEAR * NEAR) continue;
			trail(level, e, from, to);
		}
	}

	/** Motes along the stretch from -> to the javelin flew this tick, measured at its tip; the splinter sometimes. */
	static void trail(ClientLevel level, BoneEntity e, Vec3 from, Vec3 to) {
		RandomSource r = level.random;
		Vec3 dir = e.getViewVector(1f);               // the tip points along the view vector (BoneRenderer turns it so)
		Vec3 tip = dir.scale(TIP * e.size());
		for (int i = 0; i < 2; i++) {
			double t = r.nextDouble();                // somewhere on this tick's path
			Vec3 at = from.lerp(to, t).add(tip);
			double j = 0.03 * e.size();
			level.addParticle(MOTE, at.x + r.nextGaussian() * j, at.y + r.nextGaussian() * j, at.z + r.nextGaussian() * j,
					-dir.x * 0.015, -dir.y * 0.015 + 0.004, -dir.z * 0.015);
		}
		if (r.nextInt(5) == 0) {
			Vec3 at = from.lerp(to, r.nextDouble()).add(tip.scale(0.2)); // from the shaft, not the tip
			level.addParticle(SPLINTER, at.x, at.y, at.z, r.nextGaussian() * 0.02 - dir.x * 0.03, -0.01 + r.nextGaussian() * 0.01, r.nextGaussian() * 0.02 - dir.z * 0.03);
		}
	}
}
