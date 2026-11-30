package com.maxi.paths.time;

import com.maxi.fx.Fx;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * The machinery behind time magic: frozen entities (Time Stop, Stasis), slow fields (Time Bubble,
 * Dilation), damage echoes, and each player's recent past for Rewind.
 */
public final class TimeControl {
	/** Something held still in time. Stasis stores the damage it would have taken and releases it. */
	static final class Frozen {
		final Vec3 pos, vel;
		final boolean hadNoAi, hadNoGravity;
		long until;
		final boolean stasis;
		float stored;
		Entity owner;
		Frozen(Entity e, long until, boolean stasis, Entity owner) {
			pos = e.position();
			vel = e.getDeltaMovement();
			hadNoAi = e instanceof Mob m && m.isNoAi();
			hadNoGravity = e.isNoGravity();
			this.until = until;
			this.stasis = stasis;
			this.owner = owner;
		}
	}

	/** A field of slow time; follow = it moves with its owner (Dilation). */
	record Field(ServerLevel level, Vec3 origin, double radius, long until, Entity owner, double factor, boolean follow) {
		Vec3 center() { return follow && owner != null && owner.isAlive() ? owner.position() : origin; }
	}

	private static final Map<Entity, Frozen> FROZEN = new WeakHashMap<>();
	private static final List<Field> FIELDS = new ArrayList<>();
	private static final Map<LivingEntity, float[]> ECHOES = new WeakHashMap<>(); // [damageTaken, untilTick]
	private static final Map<UUID, ArrayDeque<double[]>> PAST = new HashMap<>();  // x,y,z,health per tick

	private TimeControl() {}

	public static boolean frozen(Entity e) { return FROZEN.containsKey(e); }

	public static void freeze(Entity e, int ticks, boolean stasis, Entity owner) {
		if (e == owner || e.isRemoved()) return;
		long until = e.level().getGameTime() + ticks;
		Frozen f = FROZEN.get(e);
		if (f != null) { f.until = Math.max(f.until, until); return; }
		FROZEN.put(e, new Frozen(e, until, stasis, owner));
		if (e instanceof Mob m) m.setNoAi(true);
		e.setNoGravity(true);
	}

	private static void release(Entity e, Frozen f) {
		if (e instanceof Mob m && !f.hadNoAi) m.setNoAi(false);
		if (!f.hadNoGravity) e.setNoGravity(false);
		if (e instanceof Projectile) e.setDeltaMovement(f.vel);
		if (f.stasis && f.stored > 0 && e instanceof LivingEntity le && e.level() instanceof ServerLevel l) {
			SpellDamage.hurt(le, f.owner, f.owner, PathType.TIME, f.stored * (float) com.maxi.Config.dmg("time_stasis_release_multiplier"));
			Fx.burst(l, le.position().add(0, le.getBbHeight() / 2, 0), PathType.TIME.color, 20, 0.5, 0.4f);
			TimeFx.send(l, TimeFx.SHATTER, le.position().add(0, le.getBbHeight() / 2, 0), 1);
			l.playSound(null, le.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.5f, 0.6f);
			l.playSound(null, le.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.5f, 0.8f);
		} else if (f.stasis && e.level() instanceof ServerLevel l) {
			// nothing stored: the crystal still breaks open
			TimeFx.send(l, TimeFx.SHATTER, e.position().add(0, e.getBbHeight() / 2, 0), 0.6f);
			l.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2f, 1.1f);
		}
	}

	/** Stasis: damage against a held creature is stored instead (returns true if it was absorbed). */
	public static boolean absorb(LivingEntity e, float amount) {
		Frozen f = FROZEN.get(e);
		if (f == null || !f.stasis) return false;
		f.stored += amount;
		return true;
	}

	public static void slowField(ServerLevel l, Vec3 c, double r, int ticks, Entity owner, double factor, boolean follow) {
		FIELDS.add(new Field(l, c, r, l.getGameTime() + ticks, owner, factor, follow));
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
		// frozen things hang exactly where time stopped them
		for (Iterator<Map.Entry<Entity, Frozen>> it = FROZEN.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<Entity, Frozen> en = it.next();
			Entity e = en.getKey();
			Frozen f = en.getValue();
			if (e.isRemoved() || e.level().getGameTime() >= f.until) { if (!e.isRemoved()) release(e, f); it.remove(); continue; }
			e.setDeltaMovement(Vec3.ZERO);
			if (e instanceof ServerPlayer sp) sp.teleportTo(f.pos.x, f.pos.y, f.pos.z);
			else e.setPos(f.pos);
			e.hurtMarked = true;
			if (e.level() instanceof ServerLevel l && e.tickCount % 8 == 0)
				Fx.send(l, Fx.opt(ModParticles.SPARK, PathType.TIME.color, 0.3f, 10, 0), e.position().add(0, e.getBbHeight() * 0.5, 0), 2, e.getBbWidth() * 0.6, 0);
		}
		// slow fields: everything inside crawls
		for (Iterator<Field> it = FIELDS.iterator(); it.hasNext(); ) {
			Field f = it.next();
			if (f.level().getGameTime() > f.until()) { it.remove(); continue; }
			Vec3 c = f.center();
			for (Entity e : f.level().getEntities((Entity) null, new AABB(c, c).inflate(f.radius()), x -> x != f.owner() && x.position().distanceTo(c) <= f.radius())) {
				if (frozen(e) || e instanceof TimeFxEntity) continue;
				if (e instanceof Projectile pr && pr.getOwner() == f.owner()) continue;
				if (!(e instanceof LivingEntity) && !(e instanceof Projectile)) continue;
				if (e instanceof LivingEntity le && !SpellDamage.canHit(f.owner(), le)) continue;
				e.setDeltaMovement(e.getDeltaMovement().scale(f.factor()));
				e.hurtMarked = true;
				if (e instanceof LivingEntity le) le.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 5, 3, false, false));
				// slowed things shed faint cyan light, so you can see who is caught
				if (e.tickCount % 6 == 0) Fx.send(f.level(), Fx.opt(ModParticles.GLOW, 0x7AE8FF, 0.35f, 18, -0.01f), e.position().add(0, e.getBbHeight() * 0.6, 0), 1, e.getBbWidth() * 0.5, 0);
			}
		}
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
					for (int i = 0; i < 3; i++) Fx.ring(l, e.position().add(0, 0.2 + i * 0.6, 0), 0.6 + i * 0.3, 0x7AE8FF, 24, 0.35f, 0.2);
					Fx.send(l, ParticleTypes.SONIC_BOOM, e.position().add(0, e.getBbHeight() * 0.5, 0), 1, 0, 0);
					l.playSound(null, e.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.5f, 1.5f);
				}
			}
		}
	}

	public static void clear() {
		for (Map.Entry<Entity, Frozen> en : FROZEN.entrySet()) if (!en.getKey().isRemoved()) release(en.getKey(), en.getValue());
		FROZEN.clear(); FIELDS.clear(); ECHOES.clear(); PAST.clear();
	}
}
