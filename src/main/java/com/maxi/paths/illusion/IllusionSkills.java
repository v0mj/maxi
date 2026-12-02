package com.maxi.paths.illusion;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.magic.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * The six Illusion abilities: Mirror Doubles, Phantom Step, False Assault, Mirror Prison, Reality Misdirection and the mastery
 * Infinite Reflections. Everything here is decided on the server; the doubles are CloneEntity (they deal no damage, only the
 * one real blow of False Assault does), the glass and mirrors are IllusionFxEntity. Mirage and the deception rules live in
 * {@link Illusion}.
 */
public final class IllusionSkills {
	private IllusionSkills() {}

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	public static void register() {
		Skills.skill("illusion_doubles", 25, 300, Pose.SELF, 14, IllusionSkills::doubles);
		Skills.skill("illusion_step", 12, 80, Pose.LEAP, 8, IllusionSkills::step);
		Skills.skill("illusion_assault", 30, 240, Pose.THRUST, 14, IllusionSkills::assault);
		Skills.skill("illusion_prison", 35, 400, Pose.RAISE, 16, IllusionSkills::prison);
		Skills.skill("illusion_misdirect", 20, 240, Pose.SELF, 12, IllusionSkills::misdirect);
		Skills.skill("illusion_infinite", 80, 2400, Pose.RAISE, 40, IllusionSkills::infinite);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> Illusion.clear());
	}

	static void clear() { CHAIN.clear(); }

	private static void later(int ticks, Runnable r) {
		if (ticks <= 0) r.run(); else Scheduler.after(ticks, r);
	}

	/** The ground at c when there is some close below it, else c. */
	private static Vec3 onGround(ServerLevel l, Vec3 c) {
		BlockPos g = Targeting.ground(l, c.x, c.y, c.z);
		return g != null && c.y - (g.getY() + 1) < 3.5 && c.y - (g.getY() + 1) > -2 ? new Vec3(c.x, g.getY() + 1, c.z) : null;
	}

	// ---------------------------------------------------------------- Mirror Doubles

	/** Doubles step out of mirror shards with your look, armour and weapon, copy your moves a moment late and may fool nearby foes. */
	static boolean doubles(ServerPlayer p, MagicData d, float power) {
		boolean inf = Illusion.infinite(p);
		int n = ti(inf ? "illusion_doubles_count_infinite" : "illusion_doubles_count");
		float life = ti("illusion_doubles_ticks");
		if (Illusion.has(p, "illusion_p_replication")) life *= v("illusion_replication_life_multiplier");
		if (inf) life *= v("illusion_infinite_life_multiplier");
		Illusion.Cast cast = Illusion.cast();
		List<CloneEntity> made = Illusion.spawnMimics(p, n, (int) life, p.position(), cast);
		ServerLevel l = p.serverLevel();
		Illusion.sound(l, p.position(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.2f, 1.5f);
		Illusion.glow(l, p.position().add(0, 1, 0), Illusion.LAVENDER, 6, 0.5, 0.04);
		Illusion.deceive(p, made, Illusion.chance(p), cast, false);
		return true;
	}

	// ---------------------------------------------------------------- Phantom Step

	/** Steps taken in the current chain (mastery), and when its window closes. */
	private static final class Chain { int used; long windowEnd; }
	private static final Map<UUID, Chain> CHAIN = new HashMap<>();

	/**
	 * A swift dash the way you move (the look when you stand): a double stays where you were and carries your motion on, foes
	 * hunting you may follow it, a mirror folds shut where you vanish and opens where you stop. In the mastery up to
	 * illusion_step_chain dashes follow each other with no wait until the last (or the window) ends.
	 */
	static boolean step(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		UUID id = p.getUUID();
		boolean inf = Illusion.infinite(p);
		Vec3 vel = Illusion.velocity(p);
		Vec3 dir = Targeting.flat(vel.lengthSqr() > 0.0036 ? vel : p.getLookAngle());
		double dist = v("illusion_step_distance");
		Vec3 from = p.position();
		double free = 0;
		for (double s = 0.5; s <= dist; s += 0.5) {
			if (!l.noCollision(p, p.getBoundingBox().move(dir.x * s, 0, dir.z * s))) break;
			free = s;
		}
		if (free < 1.5) return false;

		// the chain of steps (mastery)
		Chain chain = CHAIN.get(id);
		if (!inf || chain == null || now > chain.windowEnd || chain.used >= ti("illusion_step_chain")) {
			chain = new Chain();
			chain.windowEnd = now + ti("illusion_step_chain_window_ticks");
			if (inf) CHAIN.put(id, chain); else CHAIN.remove(id);
		}
		chain.used++;

		// the double that stays behind, running on a moment
		Illusion.Cast cast = Illusion.cast();
		double sp = Mth.clamp(vel.length(), 0.12, 0.28);
		CloneEntity decoy = CloneEntity.spawn(l, p, from, CloneEntity.MOMENTUM, 60).momentum(dir.scale(sp), ti("illusion_step_decoy_ticks")).cast(cast);
		float yaw = Illusion.yawOf(dir.x, dir.z);
		IllusionFxEntity.spawn(l, IllusionFxEntity.FOLD, from, 22, 1f, -1, 0, yaw, 0, Vec3.ZERO);
		Illusion.glass(l, from.add(0, 1, 0), 8, 0.4);
		Illusion.sound(l, from, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2f, 1.4f);
		Illusion.deceive(p, List.of(decoy), Illusion.chance(p), cast, true);

		// the dash itself: a few ticks of strong motion; the world's own physics stops us at walls
		double per = free / 5.2;
		Scheduler.repeat(0, 1, 4, i -> {
			if (!p.isAlive() || p.serverLevel() != l) return false;
			p.setDeltaMovement(dir.x * per, p.onGround() ? 0 : p.getDeltaMovement().y, dir.z * per);
			p.hurtMarked = true;
			p.fallDistance = 0;
			return true;
		});
		p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 5, 0, false, false, false));
		Scheduler.after(5, () -> {
			if (!p.isAlive() || p.serverLevel() != l) return;
			Vec3 to = p.position();
			IllusionFxEntity.spawn(l, IllusionFxEntity.FOLD, to, 22, 1f, -1, 0, yaw, 0, Vec3.ZERO);
			Illusion.glow(l, to.add(0, 1, 0), Illusion.SILVER, 5, 0.4, 0.05);
			Illusion.sound(l, to, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2f, 1.9f);
			Illusion.sound(l, to, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.6f);
		});
		Illusion.markStep(p);

		// set after MagicServer has put the normal cooldown: the next step of the chain is ready almost at once
		if (inf && chain.used < ti("illusion_step_chain")) {
			Chain ch = chain;
			Scheduler.after(1, () -> d.cooldowns.put("illusion_step", l.getGameTime() + 6));
			if (ch.used == 1) Scheduler.after(ti("illusion_step_chain_window_ticks") + 1, () -> {
				if (CHAIN.get(id) != ch) return;
				CHAIN.remove(id);
				d.cooldowns.put("illusion_step", l.getGameTime() + Config.cooldown(Skills.get("illusion_step")));
				d.dirty = true;
			});
		} else if (inf) {
			CHAIN.remove(id);
		}
		return true;
	}

	// ---------------------------------------------------------------- False Assault

	/**
	 * Illusions rush the foe you look at from all sides, one arriving every few ticks. Each looks like it strikes; the server
	 * picked one at random that really does (the rest only throw glass sparks and make a sound).
	 */
	static boolean assault(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Illusion.lookFoe(p, v("illusion_assault_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.illusion.no_target"); return false; }
		boolean inf = Illusion.infinite(p);
		int n = Math.max(1, ti(inf ? "illusion_assault_clones_infinite" : "illusion_assault_clones"));
		int waves = inf ? Math.max(1, ti("illusion_assault_waves_infinite")) : 1;
		float dmg = v("illusion_assault") * power * (inf ? v("illusion_infinite_multiplier") : 1f);
		Illusion.Cast cast = Illusion.cast();
		int gap = n * 3 + 14;
		Illusion.sound(l, p.position(), SoundEvents.ILLUSIONER_CAST_SPELL, 1.2f, 1.3f);
		for (int w = 0; w < waves; w++) {
			int real = l.random.nextInt(n);
			double start = l.random.nextDouble() * Math.PI * 2;
			for (int i = 0; i < n; i++) {
				double a = start + i * Math.PI * 2 / n;
				boolean isReal = i == real;
				later(w * gap + i * 3, () -> rush(p, t, a, isReal, dmg, cast));
			}
		}
		return true;
	}

	private static final int ARRIVE = 10;

	private static void rush(ServerPlayer p, LivingEntity t, double angle, boolean real, float dmg, Illusion.Cast cast) {
		if (!p.isAlive() || !t.isAlive() || t.level() != p.level()) return;
		ServerLevel l = p.serverLevel();
		Vec3 want = t.position().add(Math.cos(angle) * v("illusion_assault_radius"), 0, Math.sin(angle) * v("illusion_assault_radius"));
		Vec3 at = Illusion.standable(l, p, want, t.position());
		CloneEntity c = CloneEntity.spawn(l, p, at, CloneEntity.ASSAULT, ARRIVE + 14).assault(t, ARRIVE).cast(cast);
		IllusionFxEntity.spawn(l, IllusionFxEntity.SHARDS, at, 12, 0.8f, -1);
		Illusion.sound(l, at, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.5f, 1.7f);
		Scheduler.after(ARRIVE, () -> {
			if (!p.isAlive() || !t.isAlive() || t.level() != p.level()) return;
			Vec3 hit = t.position().add(0, t.getBbHeight() * 0.55, 0);
			Illusion.glass(l, hit, 8, 0.3);
			Illusion.glow(l, hit, Illusion.SILVER, 3, 0.2, 0.05);
			Illusion.sound(l, hit, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.5f);
			Illusion.sound(l, hit, SoundEvents.GLASS_BREAK, 0.5f, 1.5f);
			if (!real) return;
			if (SpellDamage.hurt(t, c, p, PathType.ILLUSION, dmg)) {
				SpellDamage.knock(t, c.position(), 0.6, 0.25);
				Illusion.strike(p, t, cast);
				Fx.flash(l, hit, Illusion.CYAN, 1.4f);
				Illusion.sound(l, hit, SoundEvents.PLAYER_ATTACK_STRONG, 1f, 1.2f);
			}
		});
	}

	// ---------------------------------------------------------------- Mirror Prison

	/** A ring of floating mirrors where you look: the foes inside are slow and cannot leave; phantoms feint at them; at the end it shatters. */
	static boolean prison(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		boolean inf = Illusion.infinite(p);
		Vec3 c = onGround(l, Targeting.lookPoint(p, v("illusion_prison_range")));
		if (c == null) c = onGround(l, p.position().add(Targeting.flat(p.getLookAngle()).scale(Math.min(6, v("illusion_prison_range")))));
		if (c == null) c = p.position();
		float radius = v(inf ? "illusion_prison_radius_infinite" : "illusion_prison_radius");
		int ticks = ti("illusion_prison_ticks");
		IllusionFxEntity fx = IllusionFxEntity.spawn(l, IllusionFxEntity.PRISON, c, ticks + 12, radius, -1);
		int n = Math.max(1, ti(inf ? "illusion_prison_phantoms_infinite" : "illusion_prison_phantoms"));
		double ringR = Math.max(1.5, radius - 1.2), a0 = l.random.nextDouble() * Math.PI * 2;
		List<CloneEntity> phantoms = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			double a = a0 + i * Math.PI * 2 / n;
			Vec3 at = c.add(Math.cos(a) * ringR, 0, Math.sin(a) * ringR);
			phantoms.add(CloneEntity.spawn(l, p, at, CloneEntity.PHANTOM, ticks).ring(c, ringR, a, i % 2 == 0 ? 0.045 : -0.045));
			IllusionFxEntity.spawn(l, IllusionFxEntity.SHARDS, at, 14, 0.8f, -1);
		}
		Illusion.openPrison(p, c, radius, ticks, fx, phantoms, Illusion.cast(), power);
		Fx.ring(l, c.add(0, 0.15, 0), radius, Illusion.LAVENDER, 32, 0.25f, 0.02);
		Illusion.sound(l, c, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.6f, 1.2f);
		Illusion.sound(l, c, SoundEvents.BEACON_POWER_SELECT, 1.2f, 1.6f);
		Illusion.sound(l, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4f, 0.9f);
		return true;
	}

	// ---------------------------------------------------------------- Reality Misdirection

	/**
	 * Marks the foe you look at (in the mastery every hostile near you) and leaves a false self beside you. If a marked foe
	 * strikes you in the window, the blow lands on the false self, which shatters, and you are already a few blocks away.
	 */
	static boolean misdirect(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		boolean inf = Illusion.infinite(p);
		List<LivingEntity> targets = new ArrayList<>();
		if (inf) for (LivingEntity e : Illusion.foes(p, p.position(), v("illusion_misdirect_radius_infinite"))) if (e instanceof Enemy) targets.add(e);
		LivingEntity look = Illusion.lookFoe(p, v("illusion_misdirect_range"));
		if (look != null && !targets.contains(look)) targets.add(look);
		if (targets.isEmpty()) { MagicServer.tell(p, "msg.maxi.illusion.no_target"); return false; }
		int window = ti("illusion_misdirect_window_ticks");
		Vec3 here = p.position();
		Vec3 at = Illusion.standable(l, p, here.add(Illusion.local(new Vec3(2, 0, 0.3), p.yBodyRot)), here);
		if (at == here) at = Illusion.standable(l, p, here.add(Illusion.local(new Vec3(-2, 0, 0.3), p.yBodyRot)), here);
		CloneEntity decoy = CloneEntity.spawn(l, p, at, CloneEntity.DECOY, window + 10);
		IllusionFxEntity.spawn(l, IllusionFxEntity.SHARDS, at, 14, 1f, -1);
		Illusion.openMisdirect(p, targets, decoy, window, inf);
		List<Mob> mobs = new ArrayList<>();
		for (LivingEntity t : targets) {
			if (t instanceof Mob m) mobs.add(m);
			Illusion.glow(l, t.position().add(0, t.getBbHeight() * 0.6, 0), Illusion.LAVENDER, 4, 0.3, 0.03);
		}
		Illusion.deceiveMobs(p, mobs, List.of(decoy), 1.0, null, true);
		Illusion.sound(l, here, SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 1.2f, 1.3f);
		Illusion.sound(l, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.4f);
		return true;
	}

	// ---------------------------------------------------------------- Infinite Reflections (mastery)

	/** For illusion_infinite_ticks: a mirror crown, orbiting doubles, afterimages, and every other ability at its strongest. */
	static boolean infinite(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int dur = ti("illusion_infinite_ticks");
		IllusionFxEntity crown = IllusionFxEntity.spawn(l, IllusionFxEntity.CROWN, p.position(), dur, 1f, p.getId(), 0f, 0, 0, Vec3.ZERO);
		int n = Math.max(1, ti("illusion_infinite_orbiters"));
		List<CloneEntity> orbiters = new ArrayList<>();
		double a0 = l.random.nextDouble() * Math.PI * 2;
		for (int i = 0; i < n; i++) {
			double a = a0 + i * Math.PI * 2 / n;
			Vec3 at = Illusion.standable(l, p, p.position().add(Math.cos(a) * 2.5, 0, Math.sin(a) * 2.5), p.position());
			orbiters.add(CloneEntity.spawn(l, p, at, CloneEntity.ORBIT, dur).orbit(a));
			IllusionFxEntity.spawn(l, IllusionFxEntity.SHARDS, at, 14, 1f, -1);
		}
		Illusion.openInfinite(p, crown, orbiters, dur);
		Vec3 c = p.position();
		for (int k = 0; k < 3; k++) Fx.ring(l, c.add(0, 0.1 + k * 0.7, 0), 1.3 - k * 0.2, k == 1 ? Illusion.SILVER : Illusion.LAVENDER, 24, 0.3f, 0.05);
		Fx.flash(l, c.add(0, 1.2, 0), Illusion.VIOLET, 3.5f);
		Illusion.glass(l, c.add(0, 1, 0), 16, 0.7);
		Illusion.sound(l, c, SoundEvents.ILLUSIONER_CAST_SPELL, 1.6f, 1f);
		Illusion.sound(l, c, SoundEvents.BELL_RESONATE, 1.6f, 1.1f);
		Illusion.sound(l, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6f, 0.8f);
		return true;
	}
}
