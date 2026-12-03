package com.maxi.paths.mirror;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicServer;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Targeting;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Quecksilberlanze (mirror_lance), a held skill: the first tick the arm runs out into a 12 block spike of liquid metal that stabs the
 * first creature in the line (big damage). Held on, the lance reels: if the target is the heavier (a boss, a big beast, a wall of rock)
 * it pulls you to it, otherwise it pulls the target to you. Let go (or arrive) and the spike runs back into the arm.
 * Echo-able: the doubles stab from their own chests at 35 % (no reel, registered in {@link MirrorSkills#register}).
 */
final class MirrorLance {
	private MirrorLance() {}

	/** The model's length in blocks (its 12 segments at 1.5). */
	private static final double MODEL_LEN = 12.0;
	/** How long the spike stays out at full length once it has grown (ticks) before it runs back into the arm. */
	private static final int HOLD = 8;
	/** Ticks it takes to run back into the arm (MirrorFormRenderer's retract is the same). */
	static final int RETRACT = 6;

	private static final class St {
		final ServerPlayer p; final MirrorFormEntity e;
		LivingEntity target; Vec3 anchor; boolean pullSelf; int t; boolean over;
		St(ServerPlayer p, MirrorFormEntity e) { this.p = p; this.e = e; }
	}

	private static final Map<UUID, St> ACTIVE = new HashMap<>();
	private static boolean inited;

	static void init() {
		if (inited) return;
		inited = true;
		ServerTickEvents.END_SERVER_TICK.register(MirrorLance::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> ACTIVE.clear());
	}

	/** Channel tick (Skills.channel): true while the reel goes on. */
	static boolean channel(ServerPlayer p, MagicData d, float power, int t) {
		if (t == 0) return stab(p, power);
		St s = ACTIVE.get(p.getUUID());
		return s != null && !s.over;
	}

	// ---------------------------------------------------------------- the stab

	private static boolean stab(ServerPlayer p, float power) {
		ServerLevel l = p.serverLevel();
		double range = Mirror.v("mirror_lance_range");
		Vec3 hand = Mirror.hand(p);
		LivingEntity t = Targeting.lookEntity(p, range);
		Vec3 aim = t != null ? t.position().add(0, t.getBbHeight() * 0.6, 0) : Targeting.lookPoint(p, range);
		Vec3 to = aim.subtract(hand);
		if (to.lengthSqr() < 1.0) { to = p.getLookAngle(); aim = hand.add(to.scale(2)); }
		Vec3 dir = to.normalize();
		double len = Math.min(range, Math.max(1.5, hand.distanceTo(aim)));
		boolean air = t == null && p.getEyePosition().distanceTo(aim) >= range - 0.6;

		int grow = Math.max(2, Mirror.ti("mirror_lance_grow_ticks"));
		int reel = Math.max(0, Mirror.ti("mirror_lance_reel_ticks"));
		MirrorFormEntity e = MirrorFormEntity.spawn(l, MirrorFormEntity.LANCE, hand, yawOf(dir), pitchOf(dir), p.getId(), grow + HOLD + reel + RETRACT + 2)
				.size((float) len);
		St st = new St(p, e);
		st.target = t;
		st.anchor = aim;
		st.pullSelf = !air && (t == null || heavier(t, p));
		ACTIVE.put(p.getUUID(), st);

		// the arm runs out: forming metal, then the ring of the point arriving
		MirrorFx.form(l, hand, 1f);
		Mirror.sound(l, hand, SoundEvents.TRIDENT_THROW.value(), 0.8f, 1.5f);
		Mirror.sound(l, hand, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5f, 1.7f);
		Mirror.chromeBurst(l, hand, 8, 0.15);
		spray(l, hand, dir, len);
		Vec3 tip = hand.add(dir.scale(len));
		float dmg = Mirror.v("mirror_lance") * power;
		if (t != null) {
			SpellDamage.hurt(t, e, p, PathType.MIRROR, dmg);
			SpellDamage.knock(t, hand, 0.35, 0.12);
		}
		impact(l, tip, dir, t != null);
		if (!MirrorDoubles.echoing()) MirrorDoubles.echo(p, "mirror_lance", power);
		// nothing to reel on: the spike only holds a moment
		boolean reeling = reel > 0 && (t != null || !air);
		// the arm stays chrome for as long as the spike is out (a reel that ends sooner shortens it, see tick)
		MirrorArm.pulse(p, grow + HOLD + RETRACT + (reeling ? reel : 0));
		if (reeling) e.mode(MirrorFormEntity.RUN); // the client lets a ripple run along it
		if (!reeling) { st.over = true; e.endIn(grow + HOLD + RETRACT); }
		return reeling;
	}

	/** A double's stab: the first creature in the line from its chest, no reel. */
	static void echoCast(ServerPlayer owner, MirrorDouble from, Vec3 origin, Vec3 aim, float power) {
		ServerLevel l = owner.serverLevel();
		double range = Mirror.v("mirror_lance_range");
		Vec3 to = aim.subtract(origin);
		if (to.lengthSqr() < 1.0) to = owner.getLookAngle();
		Vec3 dir = to.normalize();
		// the first creature along the line, else the first block
		LivingEntity hit = null;
		double best = range;
		var clip = l.clip(new net.minecraft.world.level.ClipContext(origin, origin.add(dir.scale(range)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, owner));
		if (clip.getType() != net.minecraft.world.phys.HitResult.Type.MISS) best = origin.distanceTo(clip.getLocation());
		for (LivingEntity c : Targeting.around(owner, origin.add(dir.scale(range * 0.5)), range * 0.5 + 1)) {
			Vec3 body = c.position().add(0, c.getBbHeight() * 0.5, 0);
			double along = body.subtract(origin).dot(dir);
			if (along < 0.5 || along > best) continue;
			if (origin.add(dir.scale(along)).distanceTo(body) > 0.6 + c.getBbWidth() * 0.5) continue;
			best = along; hit = c;
		}
		double len = Math.max(1.5, best);
		int grow = Math.max(2, Mirror.ti("mirror_lance_grow_ticks"));
		MirrorFx.spike(l, origin, dir, len, 0.8f, grow + HOLD + RETRACT, from.getId());
		Vec3 tip = origin.add(dir.scale(len));
		spray(l, origin, dir, len);
		if (hit != null) {
			float dmg = Mirror.v("mirror_lance") * power * (hit instanceof Player ? MirrorDoubles.pvpFactor() : 1f);
			SpellDamage.hurt(hit, from, owner, PathType.MIRROR, dmg);
			SpellDamage.knock(hit, origin, 0.3, 0.1);
		}
		impact(l, tip, dir, hit != null);
	}

	private static void impact(ServerLevel l, Vec3 tip, Vec3 dir, boolean creature) {
		MirrorFx.splash(l, tip, dir.scale(-0.5), creature ? 14 : 8);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, creature ? 2.0f : 1.4f, 12, 0), tip, 1, 0, 0);
		Fx.send(l, ParticleTypes.ELECTRIC_SPARK, tip, 6, 0.2, 0.3);
		Fx.send(l, ParticleTypes.END_ROD, tip, 3, 0.1, 0.08);
		Mirror.sound(l, tip, SoundEvents.TRIDENT_HIT, 0.8f, 1.2f);
		Mirror.sound(l, tip, SoundEvents.ANVIL_PLACE, 0.25f, 1.9f);
		Mirror.sound(l, tip, SoundEvents.HONEY_BLOCK_BREAK, 0.6f, 1.2f);
		// the crown the metal makes where it lands, facing back along the spike
		MirrorFx.crownModel(l, tip.subtract(dir.scale(0.1)), dir.scale(-1), creature ? 1.5f : 1.1f);
		Net.shake(l, tip, 14, creature ? 0.3f : 0.2f, 5);
	}

	/** Beads thrown off along the spike while it grows. */
	private static void spray(ServerLevel l, Vec3 from, Vec3 dir, double len) {
		int n = (int) Math.max(3, len * 1.2);
		for (int i = 0; i < n; i++) {
			double u = (i + l.random.nextDouble()) / n * len;
			Vec3 at = from.add(dir.scale(u));
			Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.7f + l.random.nextFloat() * 0.5f, 18, 1f), at,
					new Vec3(l.random.nextGaussian() * 0.04, 0.02 + l.random.nextDouble() * 0.05, l.random.nextGaussian() * 0.04));
		}
	}

	// ---------------------------------------------------------------- who is heavier

	/** A boss, a big beast or something nothing moves is "heavier" than a walker: then the lance pulls the walker to it. */
	private static boolean heavier(LivingEntity t, ServerPlayer p) {
		if (t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 0.8) return true;
		if (t.getMaxHealth() >= 100) return true; // a boss
		double wt = t.getBbWidth() * t.getBbWidth() * t.getBbHeight() * (1 + t.getMaxHealth() / 60.0);
		double wp = p.getBbWidth() * p.getBbWidth() * p.getBbHeight() * (1 + p.getMaxHealth() / 60.0);
		return wt > wp * 1.6;
	}

	// ---------------------------------------------------------------- the reel

	private static void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty()) return;
		for (Iterator<Map.Entry<UUID, St>> it = ACTIVE.entrySet().iterator(); it.hasNext(); ) {
			St s = it.next().getValue();
			ServerPlayer p = s.p;
			if (s.e.isRemoved() || !p.isAlive() || p.hasDisconnected()) { s.e.discard(); it.remove(); continue; }
			ServerLevel l = p.serverLevel();
			if (s.over) { if (s.e.remaining() <= 0) it.remove(); continue; }
			s.t++;
			Vec3 hand = Mirror.hand(p);
			Vec3 goal = s.target != null && s.target.isAlive() ? s.target.position().add(0, s.target.getBbHeight() * 0.6, 0) : s.anchor;
			Vec3 to = goal.subtract(hand);
			double dist = to.length();
			Vec3 dir = dist < 1e-3 ? p.getLookAngle() : to.scale(1 / dist);
			boolean held = MagicServer.channelling(p);
			boolean done = !held || s.t > Mirror.ti("mirror_lance_reel_ticks") || (s.target != null && !s.target.isAlive()) || dist < 2.0;
			// the spike follows the hand and the point it is fixed in
			s.e.setPos(hand);
			s.e.setYRot(yawOf(dir));
			s.e.setXRot(pitchOf(dir));
			s.e.size((float) Math.min(MODEL_LEN, Math.max(0.5, dist)));
			if (done) {
				s.over = true;
				s.e.mode(MirrorFormEntity.MELT); // reeling is over: no more ripple
				s.e.endIn(RETRACT + 1);
				MirrorArm.pulse(p, RETRACT + 1); // the arm lets go as the spike runs back
				if (dist < 2.2) {
					Vec3 at = s.pullSelf ? p.position() : goal;
					MirrorFx.crown(l, at.add(0, 0.1, 0), 0.6, 8);
					Mirror.sound(l, at, SoundEvents.SLIME_SQUISH, 0.5f, 0.8f);
				}
				MirrorFx.harden(l, hand, 0.8f);
				continue;
			}
			double speed = Mirror.v("mirror_lance_reel_speed");
			if (s.pullSelf) {
				p.setDeltaMovement(dir.scale(speed));
				p.hurtMarked = true;
				p.fallDistance = 0;
			} else if (s.target != null) {
				Vec3 back = p.position().add(0, p.getBbHeight() * 0.5, 0).subtract(goal);
				Vec3 bd = back.lengthSqr() < 1e-4 ? Vec3.ZERO : back.normalize();
				s.target.setDeltaMovement(bd.x * speed, Mth.clamp(bd.y * speed, -0.2, 0.35), bd.z * speed);
				s.target.hurtMarked = true;
				s.target.fallDistance = 0;
			}
			// the stream along the spike, the low hum of the metal being drawn
			if (s.t % 2 == 0) spray(l, hand, dir, Math.min(dist, 10));
			if (s.t % 6 == 1) Mirror.sound(l, hand.add(dir.scale(dist * 0.5)), SoundEvents.HONEY_BLOCK_SLIDE, 0.4f, 1.5f);
		}
	}

	private static float yawOf(Vec3 d) { return MirrorFx.yawOf(d); }
	private static float pitchOf(Vec3 d) { return MirrorFx.pitchOf(d); }
}
