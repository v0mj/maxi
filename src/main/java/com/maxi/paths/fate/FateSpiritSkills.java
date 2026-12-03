package com.maxi.paths.fate;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicServer;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Targeting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The spirit's own spells (plan docs/superpowers/plans/2026-12-03-fate-path.md): send and swap (task 2), possess (task 5).
 * Kept apart from FateSkills so the spirit tasks and the misfortune task never edit the same file.
 */
public final class FateSpiritSkills {
	private FateSpiritSkills() {}

	/** Hinsehen: the spirit flickers to the aimed target / spot and looks at it. */
	static boolean send(ServerPlayer p, MagicData d, float power) {
		FateSpirit s = FateSpirit.ensure(p);
		if (s == null) return false;
		ServerLevel l = p.serverLevel();
		double range = Fate.v("fate_send_range");
		int ticks = Fate.ti("fate_gaze_ticks");
		Vec3 hand = p.position().add(0, p.getBbHeight() * 0.6, 0);
		// while the spirit is flown the aim comes from its eyes, not from the body (FateSpirit.castOrigin)
		Entity from = FateSpirit.aimer(p);
		LivingEntity t = Targeting.lookEntity(from, range);
		if (t == p) t = null; // the body that stands there is not a target
		if (t != null && !SpellDamage.ally(p, t)) {
			s.sendTo(t, ticks); // flown: it only looks; free: it flickers there
			// a quiet gold ring at the creature's feet: it has been seen
			Fx.ring(l, t.position().add(0, 0.1, 0), t.getBbWidth() * 0.5 + 0.5, PathType.FATE.color, 10, 0.16f, 0);
		} else if (s.possessed()) {
			MagicServer.tell(p, "msg.maxi.fate.no_target");
			return false;
		} else {
			Vec3 look = from.getLookAngle();
			Vec3 at = Targeting.lookPoint(from, range);
			s.holdAt(at, look, FateSpirit.yawTo(p.position(), at), ticks, true);
			Fx.ring(l, at, 0.7, PathType.FATE.color, 8, 0.14f, 0);
		}
		l.playSound(null, hand.x, hand.y, hand.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.35f, 0.5f);
		Fx.send(l, Fx.opt(com.maxi.registry.ModParticles.GLOW, PathType.FATE.color, 0.14f, 14, -0.004f), hand, 5, 0.25, 0.02);
		return true;
	}

	/** Platztausch: you and the spirit swap places. */
	static boolean swap(ServerPlayer p, MagicData d, float power) {
		FateSpirit s = FateSpirit.ensure(p);
		if (s == null) return false;
		ServerLevel l = p.serverLevel();
		Vec3 from = p.position(), there = s.restingPos();
		boolean flown = s.possessed();
		if (from.distanceTo(there) > Fate.v("fate_swap_range")) { MagicServer.tell(p, "msg.maxi.fate.spirit_far"); return false; }
		Vec3 to = freeSpot(l, p, from, there);
		if (to.distanceToSqr(from) < 0.25) { MagicServer.tell(p, "msg.maxi.fate.no_room"); return false; }
		// the spirit takes the place you stood in, looking after you, and stays a while; you step out where it was
		if (flown) s.endPossession(p, true); // the body steps to where the spirit flew; the spirit takes its place
		FateSpirit.flickerFx(l, from);
		s.holdAt(from, Vec3.ZERO, FateSpirit.yawTo(from, to), 60, false);
		p.teleportTo(to.x, to.y, to.z);
		p.fallDistance = 0;
		FateSpirit.flickerFx(l, to);
		return true;
	}

	/**
	 * Geist-Modus (toggle): the camera goes into the spirit and the owner flies it (client input: Net.PossessInputC2S), the body
	 * stays put. Casting again ends it before it reaches here (MagicServer.cast: no cost, no cooldown check), so a cast that does
	 * arrive while it runs just ends it too, unpaid. It also ends after fate_possess_ticks and when the body takes any damage.
	 */
	static boolean possess(ServerPlayer p, MagicData d, float power) {
		FateSpirit s = FateSpirit.ensure(p);
		if (s == null) return false;
		if (s.possessed()) { s.endPossession(p, false); return false; }
		return s.beginPossession(p, Fate.ti("fate_possess_ticks"));
	}

	/** Where the player's body fits on the way from `from` to `to`: walks back from the target (and tries up to a block higher) until the hitbox is free (as TimeSkills.freeSpot). */
	private static Vec3 freeSpot(ServerLevel l, ServerPlayer p, Vec3 from, Vec3 to) {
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
}
