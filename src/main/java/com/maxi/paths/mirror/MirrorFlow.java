package com.maxi.paths.mirror;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.Targeting;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Spiegelsprung (mirror_flow): you melt into a chrome puddle (0.3 s), run along the ground fast to the aimed spot (or to one of your
 * doubles: you swap places with it) and rise out of the puddle there. Unhurtable while it lasts. The body is hidden on the client
 * (MirrorFlowClient) and drawn as the melting figure and the puddle (MirrorFormRenderer, kind FLOW); the walker's own movement is
 * driven by velocity, so the camera glides.
 */
final class MirrorFlow {
	private MirrorFlow() {}

	private static final class St {
		final ServerPlayer p; final MirrorFormEntity e; final Vec3 start; Vec3 dest; MirrorDouble swap;
		int phase; long since; Vec3 last; int stuck;
		St(ServerPlayer p, MirrorFormEntity e, Vec3 start, Vec3 dest, MirrorDouble swap, long now) {
			this.p = p; this.e = e; this.start = start; this.dest = dest; this.swap = swap; this.since = now; this.last = start;
		}
	}

	private static final int MELT = 0, RUN = 1, FORM = 2;
	/** Ticks the re-forming figure takes (the client's form front). */
	private static final int FORM_TICKS = 8;

	private static final Map<UUID, St> ACTIVE = new HashMap<>();
	private static boolean inited;

	static void init() {
		if (inited) return;
		inited = true;
		ServerTickEvents.END_SERVER_TICK.register(MirrorFlow::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> ACTIVE.clear());
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> { St s = ACTIVE.remove(h.player.getUUID()); if (s != null) s.e.discard(); });
		// a puddle takes no harm (the void and a kill command still do)
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) ->
				!(e instanceof ServerPlayer p && ACTIVE.containsKey(p.getUUID())) || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || src.is(DamageTypes.GENERIC_KILL));
	}

	/** True while the walker is a puddle (the cooldown and the costs are not touched by it, the mastery does that). */
	static boolean flowing(ServerPlayer p) { return ACTIVE.containsKey(p.getUUID()); }

	static boolean cast(ServerPlayer p, MagicData d, float power) {
		if (ACTIVE.containsKey(p.getUUID())) return false;
		ServerLevel l = p.serverLevel();
		double range = Mirror.v("mirror_flow_range");
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		// a double near the line of sight is a swap
		MirrorDouble swap = null;
		double bestOff = 1.4;
		for (MirrorDouble m : MirrorDoubles.standing(p)) {
			Vec3 c = m.position().add(0, 1.0, 0);
			Vec3 rel = c.subtract(eye);
			double along = rel.dot(look);
			if (along < 1.0 || along > range + 2) continue;
			double off = rel.subtract(look.scale(along)).length();
			if (off < bestOff) { bestOff = off; swap = m; }
		}
		Vec3 dest;
		if (swap != null) {
			dest = swap.position();
		} else {
			Vec3 aim = Targeting.lookPoint(p, range);
			Vec3 flat = new Vec3(aim.x - p.getX(), 0, aim.z - p.getZ());
			double dist = flat.length();
			if (dist > range) flat = flat.scale(range / dist);
			if (dist < 2.0) { flat = Targeting.flat(look).scale(Math.min(range, 6.0)); }
			double nx = p.getX() + flat.x, nz = p.getZ() + flat.z;
			double fy = MirrorDouble.floorY(l, nx, Math.max(p.getY(), aim.y) + 2.0, nz, 12.0);
			if (Double.isNaN(fy)) fy = p.getY();
			dest = new Vec3(nx, fy, nz);
		}
		long now = l.getGameTime();
		Vec3 start = p.position();
		MirrorFormEntity e = MirrorFormEntity.spawn(l, MirrorFormEntity.FLOW, start, p.getYRot(), 0, p.getId(), 600);
		e.mode(MirrorFormEntity.MELT);
		St st = new St(p, e, start, dest, swap, now);
		ACTIVE.put(p.getUUID(), st);

		// you melt: the lava pour and the slide, a crown at the feet, the body running down
		MirrorFx.form(l, start, 1.2f);
		Mirror.sound(l, start, SoundEvents.SLIME_SQUISH, 0.8f, 0.6f);
		Mirror.sound(l, start, SoundEvents.HONEY_BLOCK_BREAK, 0.7f, 1.1f);
		MirrorFx.crown(l, start.add(0, 0.05, 0), 0.7, 10);
		MirrorFx.crownModel(l, start, 1.0f);
		for (int i = 0; i < 10; i++)
			Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.9f, 20, 1f), start.add((l.random.nextDouble() - 0.5) * 0.5, 0.3 + l.random.nextDouble() * 1.4, (l.random.nextDouble() - 0.5) * 0.5), new Vec3(0, -0.04, 0));
		return true;
	}

	// ---------------------------------------------------------------- the tick

	private static void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty()) return;
		for (Iterator<St> it = ACTIVE.values().iterator(); it.hasNext(); ) {
			St s = it.next();
			ServerPlayer p = s.p;
			if (!p.isAlive() || p.hasDisconnected() || s.e.isRemoved()) { s.e.discard(); it.remove(); continue; }
			ServerLevel l = p.serverLevel();
			long now = l.getGameTime();
			switch (s.phase) {
				case MELT -> {
					s.e.setPos(p.position());
					p.fallDistance = 0;
					if (now - s.since >= Math.max(2, Mirror.ti("mirror_flow_melt_ticks"))) {
						s.phase = RUN; s.since = now; s.last = p.position();
						s.e.mode(MirrorFormEntity.RUN);
						Mirror.sound(l, p.position(), SoundEvents.BUCKET_EMPTY_LAVA, 0.5f, 1.8f);
					}
				}
				case RUN -> run(s, l, now);
				default -> {
					if (now - s.since >= FORM_TICKS) { finish(s); it.remove(); }
					else { s.e.setPos(p.position()); p.setDeltaMovement(Vec3.ZERO); p.fallDistance = 0; }
				}
			}
		}
	}

	private static void run(St s, ServerLevel l, long now) {
		ServerPlayer p = s.p;
		Vec3 pos = p.position();
		Vec3 to = new Vec3(s.dest.x - pos.x, 0, s.dest.z - pos.z);
		double dist = to.length();
		double speed = Mirror.v("mirror_flow_speed");
		// stuck against something solid for three ticks: come up here
		if (now - s.since > 2 && pos.distanceToSqr(s.last) < 0.04 * speed * speed) s.stuck++; else s.stuck = 0;
		s.last = pos;
		boolean arrived = dist <= Math.max(0.9, speed) || now - s.since >= Mirror.ti("mirror_flow_max_ticks") || s.stuck >= 3;
		if (arrived) { rise(s, l, now); return; }
		Vec3 dir = to.scale(1 / dist);
		double step = Math.min(speed, dist);
		double nx = pos.x + dir.x * step, nz = pos.z + dir.z * step;
		double fy = MirrorDouble.floorY(l, nx, pos.y + 1.2, nz, 3.0);
		double vy = Double.isNaN(fy) ? p.getDeltaMovement().y : Mth.clamp((fy - pos.y) * 0.8, -0.7, 0.5);
		p.setDeltaMovement(dir.x * step, vy, dir.z * step);
		p.hurtMarked = true;
		p.fallDistance = 0;
		s.e.setPos(pos);
		s.e.setYRot((float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
		// the stream behind it
		Vec3 foot = pos.add(0, 0.12, 0);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.7f, 16, 1f), foot.subtract(dir.scale(0.4)), 2, 0.25, 0.02);
		if ((now & 1) == 0) Fx.send(l, ParticleTypes.END_ROD, foot, 1, 0.2, 0.01);
		if (now % 5 == 0) Mirror.sound(l, pos, SoundEvents.HONEY_BLOCK_SLIDE, 0.35f, 1.7f);
	}

	/** The puddle stops and the figure rises out of it (a swap puts the walker exactly on the double's place). */
	private static void rise(St s, ServerLevel l, long now) {
		ServerPlayer p = s.p;
		Vec3 at = p.position();
		if (at.distanceTo(s.dest) < 3.0) { // on the spot (a swap: exactly on the double's place)
			at = s.dest;
			p.connection.teleport(at.x, at.y, at.z, p.getYRot(), p.getXRot());
		} else {
			double fy = MirrorDouble.floorY(l, at.x, at.y + 1.0, at.z, 3.0);
			if (!Double.isNaN(fy) && Math.abs(fy - at.y) > 0.05) { at = new Vec3(at.x, fy, at.z); p.connection.teleport(at.x, at.y, at.z, p.getYRot(), p.getXRot()); }
		}
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		s.phase = FORM;
		s.since = now;
		s.e.setPos(at);
		s.e.mode(MirrorFormEntity.FORM);
		MirrorDoubles.fxForm(l, at);
		MirrorFx.crown(l, at.add(0, 0.05, 0), 0.8, 12);
		MirrorFx.crownModel(l, at, 1.1f);
		// the double the walker swapped with sinks where the walker started and flows after them
		if (s.swap != null && !s.swap.isRemoved()) {
			s.swap.setPos(s.start);
			MirrorDoubles.fxMelt(l, s.start, 0.8f);
			MirrorFx.crown(l, s.start.add(0, 0.05, 0), 0.7, 10);
		}
	}

	private static void finish(St s) {
		s.e.discard();
		ServerLevel l = s.p.serverLevel();
		MirrorDoubles.fxHarden(l, s.p.position());
	}
}
