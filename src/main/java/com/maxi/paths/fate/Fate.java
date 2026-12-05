package com.maxi.paths.fate;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.fx.GlowOptions;
import com.maxi.fx.Sfx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.registry.ModParticles;
import com.maxi.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Zuendung path's resources (plan 2026-12-04-bomb-path; the path keeps the id "fate"), ticked every server tick for every
 * walker (MagicServer.tickPlayer):
 * <ul>
 *   <li><b>Pulver</b> (powder) pays the skills: fate_powder_regen per second, paused fate_powder_pause_ticks after a payment
 *   ({@link #paid}, called by MagicServer.pay / upkeep).</li>
 *   <li><b>Hitze</b> (heat, 0..100) is built by explosions ({@link #addHeat}, BombBlast) and sinks after fate_heat_decay_delay_ticks
 *   without one. At 100 it is big-ready: the next skill explosion is a Grossbombe ({@link #consumeBig}), then 0. While big-ready
 *   it holds at 100 (the charge does not leak away). Glutnacht (fate_ember) keeps it at 30 or more.</li>
 * </ul>
 */
public final class Fate {
	private Fate() {}

	/** Ember glow and the path's own spark. */
	static final GlowOptions EMBER = Fx.opt(ModParticles.GLOW, 0xFF6A22, 0.16f, 16, -0.004f);
	static final GlowOptions SPARK = Fx.opt(ModParticles.SPARK, 0xFFB45A, 0.12f, 10, 0f);

	/** Game time of each walker's last payment (powder regen waits after it) and last explosion (heat waits before it sinks). */
	private static final Map<UUID, Long> PAID = new HashMap<>(), BLAST = new HashMap<>();

	static double v(String k) { return Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	/** Logout: nothing per player outlives the session. */
	public static void forget(ServerPlayer p) { PAID.remove(p.getUUID()); BLAST.remove(p.getUUID()); }

	/** Server stop: game times belong to the world that stops. */
	public static void clearState() { PAID.clear(); BLAST.clear(); }

	/** Powder was paid now: the regen pauses a moment. */
	public static void paid(ServerPlayer p) { PAID.put(p.getUUID(), p.serverLevel().getGameTime()); }

	public static void tick(ServerPlayer p, MagicData d) {
		long now = p.serverLevel().getGameTime();
		UUID id = p.getUUID();

		// ---- powder
		float maxP = d.maxPowder();
		Long paid = PAID.get(id);
		if (d.powder < maxP && (paid == null || now - paid >= ti("fate_powder_pause_ticks") || now < paid)) {
			d.powder = Math.min(maxP, d.powder + (float) (v("fate_powder_regen") / 20.0 * Config.D.resources.regenMultiplier));
			if (p.tickCount % 4 == 0 || d.powder >= maxP) d.dirty = true;
		}

		// ---- heat: sinks after a while without a blast, never while big-ready, never below Glutnacht's floor
		float floor = d.unlocked.contains("fate_ember") ? (float) v("fate_heat_ember_floor") : 0f;
		Long last = BLAST.get(id);
		boolean quiet = last == null || now - last >= ti("fate_heat_decay_delay_ticks") || now < last;
		if (!d.bigReady && quiet && d.heat > floor) {
			d.heat = Math.max(floor, d.heat - (float) (v("fate_heat_decay_per_second") / 20.0));
			if (p.tickCount % 10 == 0 || d.heat <= floor) d.dirty = true;
		}
		if (d.heat < floor) { d.heat = floor; d.dirty = true; }
		if (d.bigReady && d.heat < d.maxHeat()) { d.heat = d.maxHeat(); d.dirty = true; }

		// big-ready: a lit fuse at the walker's side, a flame lick now and then and a few sparks
		if (d.bigReady && p.tickCount % 6 == 0) {
			ServerLevel l = p.serverLevel();
			Vec3 at = p.position().add(0, 1.1, 0);
			l.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 1, 0.3, 0.4, 0.3, 0.005);
			if (p.tickCount % 18 == 0) l.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 2, 0.3, 0.4, 0.3, 0.05);
		}
	}

	/** An explosion of this walker went off now (BombBlast): the heat waits again before it sinks. */
	public static void noteBlast(ServerPlayer p) { BLAST.put(p.getUUID(), p.serverLevel().getGameTime()); }

	/** Heat from an explosion (Glut doubles it). At 100 the walker is big-ready: a fuse hiss and sparks. */
	public static void addHeat(ServerPlayer p, float amount) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.FATE) || amount <= 0 || d.bigReady) return;
		if (d.unlocked.contains("fate_p_glow")) amount *= (float) v("fate_heat_glow_multiplier");
		float max = d.maxHeat();
		d.heat = Math.min(max, d.heat + amount);
		d.dirty = true;
		if (d.heat >= max) {
			d.bigReady = true;
			ServerLevel l = p.serverLevel();
			Vec3 at = p.position().add(0, 1.1, 0);
			Sfx.play(l, at, ModSounds.BOMB_FUSE, 0.9f, 1f);
			l.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 10, 0.35, 0.5, 0.35, 0.02);
			l.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.35, 0.5, 0.35, 0.12);
			Fx.send(l, EMBER, at, 8, 0.4, 0.03);
		}
	}

	/** Takes the Grossbombe charge if there is one: heat back to 0. False when not big-ready. */
	public static boolean consumeBig(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.bigReady) return false;
		d.bigReady = false;
		d.heat = 0;
		d.dirty = true;
		return true;
	}
}
