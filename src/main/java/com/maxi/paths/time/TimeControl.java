package com.maxi.paths.time;

import com.maxi.fx.Fx;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * The machinery behind time magic: zones where the world's own clock is stopped or slowed (Time Stop, Stasis, Time Bubble,
 * Dilation; the real work is in {@link TimeZones}), damage echoes, and each player's recent past for Rewind.
 */
public final class TimeControl {
	private static final Map<LivingEntity, float[]> ECHOES = new WeakHashMap<>(); // [damageTaken, untilTick]
	private static final Map<UUID, ArrayDeque<double[]>> PAST = new HashMap<>();  // x,y,z,health per tick

	private TimeControl() {}

	public static void init() { TimeZones.initEvents(); }

	/** Is this entity held in stopped time? */
	public static boolean frozen(Entity e) { return TimeZones.stopped(e); }

	/** One entity held in stopped time for ticks (Stasis stores the blows it takes and lands them, multiplied, when it is let go). */
	public static void freeze(Entity e, int ticks, boolean stasis, Entity owner) {
		if (e == owner || e.isRemoved() || !(e.level() instanceof ServerLevel l)) return;
		TimeZones.single(l, e, 0f, ticks, owner, stasis, stasis ? TimeZones.stasisMult() : 1f);
	}

	/** Time Stop: a sphere where time stands still. Whatever is inside, or comes in later, does not tick; the caster is free. */
	public static void stopField(ServerLevel l, Vec3 c, double r, int ticks, Entity owner) {
		TimeZones.sphere(l, c, r, 0f, ticks, owner, false, 1f);
	}

	/** Time Bubble / Dilation: a sphere where time runs at factor of its speed; follow = it moves with its owner (Dilation). */
	public static void slowField(ServerLevel l, Vec3 c, double r, int ticks, Entity owner, double factor, boolean follow) {
		TimeZones.sphere(l, c, r, (float) factor, ticks, owner, follow, 1f);
	}

	/** Stopped time stores a creature's damage instead of dealing it (returns true if it was absorbed). */
	public static boolean absorb(LivingEntity e, DamageSource src, float amount) { return TimeZones.absorb(e, src, amount); }

	public static void forgetPast(ServerPlayer p) {
		PAST.remove(p.getUUID());
		TimeZones.forget(p);
	}

	public static void markEcho(LivingEntity t, int ticks) {
		ECHOES.put(t, new float[]{0, t.level().getGameTime() + ticks});
	}

	/** Damage taken while echo-marked is remembered, to be dealt again when the echo fires. */
	public static void recordDamage(LivingEntity e, float amount) {
		float[] ec = ECHOES.get(e);
		if (ec != null) ec[0] += amount;
	}

	public static Vec3 pastPos(ServerPlayer p, int ticksAgo) {
		ArrayDeque<double[]> q = PAST.get(p.getUUID());
		if (q == null || q.isEmpty()) return null;
		double[] s = q.size() > ticksAgo ? q.toArray(new double[0][])[q.size() - 1 - ticksAgo] : q.peekFirst();
		return new Vec3(s[0], s[1], s[2]);
	}

	public static float pastHealth(ServerPlayer p, int ticksAgo) {
		ArrayDeque<double[]> q = PAST.get(p.getUUID());
		if (q == null || q.isEmpty()) return p.getHealth();
		double[] s = q.size() > ticksAgo ? q.toArray(new double[0][])[q.size() - 1 - ticksAgo] : q.peekFirst();
		return (float) s[3];
	}

	public static List<Vec3> pastPath(ServerPlayer p, int ticks) {
		List<Vec3> out = new ArrayList<>();
		ArrayDeque<double[]> q = PAST.get(p.getUUID());
		if (q == null) return out;
		double[][] arr = q.toArray(new double[0][]);
		for (int i = arr.length - 1; i >= Math.max(0, arr.length - 1 - ticks); i -= 2) out.add(new Vec3(arr[i][0], arr[i][1], arr[i][2]));
		return out;
	}

	public static void tick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ArrayDeque<double[]> q = PAST.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
			q.addLast(new double[]{p.getX(), p.getY(), p.getZ(), p.getHealth()});
			while (q.size() > 200) q.removeFirst();
		}
		// stopped and slowed time: zones end, stored blows land, held players stay put
		TimeZones.tickServer(server);
		// echoes ring out
		for (Iterator<Map.Entry<LivingEntity, float[]>> it = ECHOES.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<LivingEntity, float[]> en = it.next();
			LivingEntity e = en.getKey();
			float[] ec = en.getValue();
			if (!e.isAlive()) { it.remove(); continue; }
			if (e.level().getGameTime() >= ec[1]) {
				it.remove();
				if (e.level() instanceof ServerLevel l && ec[0] <= 0) {
					// nothing to echo: the mark just fades with a soft chime
					TimeFx.send(l, TimeFx.CHIME, e.position().add(0, e.getBbHeight() * 0.5, 0), 0.6f);
					l.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 0.8f);
				}
				if (ec[0] > 0 && e.level() instanceof ServerLevel l) {
					SpellDamage.hurt(e, null, null, PathType.TIME, ec[0] * (float) com.maxi.Config.dmg("time_echo_repeat_multiplier"));
					TimeFx.send(l, TimeFx.BLAST, e.position().add(0, e.getBbHeight() * 0.5, 0), 1.2f);
					for (int i = 0; i < 3; i++) Fx.ring(l, e.position().add(0, 0.2 + i * 0.6, 0), 0.6 + i * 0.3, 0xC2CEFF, 24, 0.35f, 0.2);
					Fx.send(l, ParticleTypes.SONIC_BOOM, e.position().add(0, e.getBbHeight() * 0.5, 0), 1, 0, 0);
					l.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.5f, 1.2f);
				}
			}
		}
	}

	public static void clear() {
		TimeZones.clear();
		ECHOES.clear();
		PAST.clear();
	}
}
