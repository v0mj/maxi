package com.maxi.paths.wind;

import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import com.maxi.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Atemraub (wind_breath, held up to 4 s, 6 s with Lange Stille): pulls the air out of the target's lungs. The victim rises half a
 * block and flails (players: the rig clip wind_breath_victim; mobs wobble), loses its air (its bubbles drain), and takes damage
 * rising from 1 to 4 per second (1.5x faster with Lange Stille). Players cannot sprint or cast while it lasts and take half.
 * Undead, golems and things that breathe water are only held. Bosses: half the time. A stream of jade-white air flows from the
 * victim's mouth into the caster's raised hand. Storm: every foe in a 30 degree cone.
 */
public final class WindBreath {
	private WindBreath() {}

	private static double v(String k) { return Wind.v(k); }

	private static final class Victim {
		final LivingEntity e; final double baseY; final boolean exempt, boss; final int startAir, end, start;
		Victim(LivingEntity e, int end, int start) {
			this.start = start;
			this.e = e;
			this.baseY = e.getY();
			this.exempt = exempt(e);
			this.boss = boss(e);
			this.startAir = e.getAirSupply();
			this.end = boss ? (int) Math.round(end * v("wind_breath_boss_multiplier")) : end;
		}
	}

	private static final class Cast {
		final List<Victim> victims = new ArrayList<>();
		boolean found;
		long last;
	}

	/** Casters and their victims; choked players and until when (refreshed every tick while held). */
	private static final Map<UUID, Cast> CASTS = new HashMap<>();
	private static final Map<UUID, Long> CHOKED = new HashMap<>();

	/** Whether this player's air is being pulled out right now: no casting, no sprinting. */
	public static boolean choked(ServerPlayer p) {
		Long until = CHOKED.get(p.getUUID());
		return until != null && until >= p.serverLevel().getGameTime();
	}

	static boolean exempt(LivingEntity e) {
		return e.getType().is(EntityTypeTags.UNDEAD) || e instanceof AbstractGolem || e.canBreatheUnderwater() || e instanceof ArmorStand;
	}

	static boolean boss(LivingEntity e) {
		return e instanceof com.maxi.boss.BossBase || e instanceof EnderDragon || e instanceof WitherBoss;
	}

	static int ticks(MagicData d) {
		return (int) Math.round(v(d.unlocked.contains("wind_p_stillness") ? "wind_breath_ticks_upgraded" : "wind_breath_ticks"));
	}

	/** The channel, every tick while held (t from 0). */
	static boolean tick(ServerPlayer p, MagicData d, float pw, int t) {
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		Cast c = CASTS.get(p.getUUID());
		if (t == 0 || c == null) {
			if (c != null) releaseAll(l, c);
			c = new Cast();
			CASTS.put(p.getUUID(), c);
			WindSecrets.onBreathCast(p);
			Wind.sound(l, Wind.hand(p), SoundEvents.BREEZE_INHALE, 0.8f, 0.8f);
		}
		c.last = now;
		int max = ticks(d);
		Vec3 hand = hand(p);
		if (c.victims.isEmpty()) {
			if (c.found) return false; // they all broke free (or died)
			acquire(p, d, c, max, t);
			if (c.victims.isEmpty()) {
				// nobody in reach yet: the clawed hand pulls at empty air for a moment, then lets go
				if (t % 3 == 0) Fx.moving(l, WindCombat.glow(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 0.6f, 8, 0), hand.add(p.getLookAngle().scale(1.2)), p.getLookAngle().scale(-0.12));
				return t < 10;
			}
		}
		double range = v("wind_breath_range");
		for (Iterator<Victim> it = c.victims.iterator(); it.hasNext(); ) {
			Victim vi = it.next();
			LivingEntity e = vi.e;
			boolean gone = !e.isAlive() || e.isRemoved() || e.level() != l || t - vi.start >= vi.end || e.distanceTo(p) > range + 4
					|| (t % 5 == 0 && !sees(p, e));
			if (gone) { release(l, vi); it.remove(); continue; }
			hold(p, l, vi, t - vi.start, d, pw, hand);
		}
		return !c.victims.isEmpty() && t < max + 10;
	}

	/** Finds the victims: the one aimed at, or (storm) every foe in the cone. */
	private static void acquire(ServerPlayer p, MagicData d, Cast c, int max, int t) {
		double range = v("wind_breath_range");
		List<LivingEntity> found = new ArrayList<>();
		if (d.stormReady) {
			Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
			double half = Math.toRadians(v("wind_breath_storm_cone_degrees") / 2);
			for (LivingEntity x : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range),
					x -> !x.isSpectator() && SpellDamage.canHit(p, x) && (x instanceof Enemy || x instanceof Player || (x instanceof Mob m && m.getTarget() == p)))) {
				Vec3 to = x.getEyePosition().subtract(eye);
				double dist = to.length();
				if (dist > range || dist < 0.5) continue;
				// the cone, widened by the body's own width so near foes at its edge count
				double ang = Math.acos(Math.max(-1, Math.min(1, to.normalize().dot(look)))) - Math.atan2(x.getBbWidth() * 0.5, dist);
				if (ang <= half && sees(p, x)) found.add(x);
			}
			if (!found.isEmpty()) Wind.consumeStorm(p);
		}
		if (found.isEmpty()) {
			LivingEntity x = Targeting.lookEntity(p, range);
			if (x != null && !x.isSpectator()) found.add(x);
		}
		if (found.isEmpty()) return;
		c.found = true;
		ServerLevel l = p.serverLevel();
		for (LivingEntity x : found) {
			c.victims.add(new Victim(x, max, t));
			if (x instanceof ServerPlayer vp) {
				// a choked player lets go of whatever they were holding
				MagicServer.stopChannel(vp);
				ChargeStance.stop(vp);
				vp.setSprinting(false);
			}
			Vec3 m = mouth(x);
			Wind.sound(l, m, ModSounds.WIND_CHOKE, 0.9f, 1f + l.random.nextFloat() * 0.15f);
			Fx.send(l, ParticleTypes.SMALL_GUST, m, 1, 0, 0);
		}
		Wind.sound(l, hand(p), ModSounds.WIND_WHOOSH, 0.6f, 0.7f);
	}

	private static void hold(ServerPlayer p, ServerLevel l, Victim vi, int t, MagicData d, float pw, Vec3 hand) {
		LivingEntity e = vi.e;
		long now = l.getGameTime();
		// lifted half a block, wobbling (bosses stay down)
		double ty = vi.baseY + (vi.boss ? 0 : v("wind_breath_lift"));
		double w = Math.sin((now + e.getId()) * 0.8) * 0.05, w2 = Math.cos((now + e.getId()) * 0.6) * 0.05;
		e.setDeltaMovement(w, (ty - e.getY()) * 0.3 + 0.08, w2);
		e.hurtMarked = true;
		e.fallDistance = 0;
		if (e instanceof ServerPlayer vp) {
			CHOKED.put(vp.getUUID(), now + 2);
			vp.setSprinting(false);
			// the flailing clip, sent again before it runs out
			if (t % 10 == 0) Net.pose(vp, Pose.CHANNEL.ordinal(), 14, "wind_breath_victim");
		} else if (!vi.boss) {
			// mobs flail: a twitching head and body
			float jerk = (float) Math.sin(now * 1.3 + e.getId()) * 12f;
			e.setYRot(e.getYRot() + jerk * 0.3f);
			e.setYHeadRot(e.getYHeadRot() + jerk);
			e.setXRot(-20f + (float) Math.sin(now * 0.9) * 15f);
		}
		// the air leaves the lungs: the bubbles drain over the first 70 % of the hold
		if (!vi.exempt) {
			double frac = Math.min(1, t / (vi.end * 0.7));
			e.setAirSupply((int) Math.round(vi.startAir * (1 - frac)));
		}
		// damage, rising (Lange Stille: 1.5x faster); twice a second
		if (!vi.exempt && t > 0 && t % 10 == 0) {
			double ramp = d.unlocked.contains("wind_p_stillness") ? v("wind_breath_ramp_upgraded") : 1;
			double f = Math.min(1, t * ramp / v("wind_breath_ticks"));
			double dps = v("wind_breath_damage_start") + (v("wind_breath_damage_end") - v("wind_breath_damage_start")) * f;
			float amount = (float) (dps * 0.5 * pw * (e instanceof Player ? v("wind_pvp_breath_multiplier") : 1));
			Vec3 keep = e.getDeltaMovement();
			if (WindCombat.hit(p, e, amount) && t == 10) Wind.gainMomentum(p, (float) v("wind_momentum_per_skill_hit"));
			e.setDeltaMovement(keep); // the blow does not knock it out of the hold
		}
		// the stream: jade-white air spirals from the mouth into the raised hand
		Vec3 m = mouth(e), span = hand.subtract(m);
		double len = span.length();
		if (len > 0.3) {
			Vec3 dir = span.scale(1 / len);
			Vec3 a = dir.cross(new Vec3(0, 1, 0));
			if (a.lengthSqr() < 1e-4) a = new Vec3(1, 0, 0);
			a = a.normalize();
			Vec3 b = a.cross(dir).normalize();
			double speed = 0.55;
			for (int k = 0; k < 7; k++) {
				double f = l.random.nextDouble();
				double ang = f * 14 + t * 0.7 + k * 1.6, rad = 0.14 + 0.16 * Math.sin(f * Math.PI);
				Vec3 at = m.add(span.scale(f)).add(a.scale(Math.cos(ang) * rad)).add(b.scale(Math.sin(ang) * rad));
				int life = Math.max(3, (int) Math.round(len * (1 - f) / speed));
				Fx.moving(l, WindCombat.glow(ModParticles.WIND_WISP, f < 0.5 ? WindFxEntity.AIR_WHITE : WindFxEntity.PALE_JADE, 0.9f, life, 0), at, dir.scale(speed));
				if (k == 0) Fx.moving(l, WindCombat.glow(ModParticles.WIND_PUFF, WindFxEntity.PALE_JADE, 0.75f, life, 0), at, dir.scale(speed));
			}
			if (t % 3 == 0) Fx.send(l, ParticleTypes.BUBBLE_POP, m, 2, 0.08, 0.02);
			if (t % 4 == 0) Fx.moving(l, WindCombat.glow(ModParticles.WIND_PUFF, WindFxEntity.JADE, 0.5f, 8, 0), hand, Vec3.ZERO);
		}
		if (t % 20 == 10) Wind.sound(l, m, ModSounds.WIND_CHOKE, 0.5f, 0.9f + l.random.nextFloat() * 0.3f);
		if (t % 30 == 15) Wind.sound(l, hand, SoundEvents.BREEZE_INHALE, 0.35f, 1.3f);
	}

	/** The victim breathes again: a gasp of air, its clip ends. Its bubbles come back by themselves. */
	private static void release(ServerLevel l, Victim vi) {
		LivingEntity e = vi.e;
		if (e instanceof ServerPlayer vp) {
			CHOKED.remove(vp.getUUID());
			if (vp.isAlive()) Net.pose(vp, Pose.NONE.ordinal(), 1, "");
		}
		if (!e.isAlive()) return;
		Vec3 m = mouth(e);
		for (int k = 0; k < 5; k++) Fx.moving(l, WindCombat.glow(ModParticles.WIND_PUFF, WindFxEntity.AIR_WHITE, 0.7f, 12, 0), m,
				new Vec3(l.random.nextGaussian() * 0.06, 0.05, l.random.nextGaussian() * 0.06));
		Wind.sound(l, m, ModSounds.WIND_GUST, 0.4f, 1.6f);
	}

	private static void releaseAll(ServerLevel l, Cast c) {
		for (Victim vi : c.victims) release(l, vi);
		c.victims.clear();
	}

	/** Where the air leaves: just in front of the mouth. */
	static Vec3 mouth(LivingEntity e) {
		return e.getEyePosition().add(e.getLookAngle().scale(0.25)).add(0, -0.12, 0);
	}

	/** The raised, clawed hand of the wind_breath pose: up and forward on the main arm's side. */
	static Vec3 hand(ServerPlayer p) {
		return Wind.hand(p).add(0, 0.45, 0).add(p.getLookAngle().scale(0.1));
	}

	private static boolean sees(ServerPlayer p, LivingEntity e) {
		Vec3 a = p.getEyePosition(), b = e.getEyePosition();
		return p.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}

	/** Every server tick: a channel that was let go (or broke) frees its victims. */
	static void tick(MinecraftServer server) {
		if (CASTS.isEmpty()) return;
		for (Iterator<Map.Entry<UUID, Cast>> it = CASTS.entrySet().iterator(); it.hasNext(); ) {
			var en = it.next();
			Cast c = en.getValue();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p != null && c.last >= p.serverLevel().getGameTime() - 1 && MagicServer.channelling(p)) continue;
			if (p != null) releaseAll(p.serverLevel(), c);
			else for (Victim vi : c.victims) if (vi.e instanceof ServerPlayer vp) CHOKED.remove(vp.getUUID());
			it.remove();
		}
	}

	static void forget(UUID id) {
		CASTS.remove(id);
		CHOKED.remove(id);
	}

	static void clear() { CASTS.clear(); CHOKED.clear(); }
}
