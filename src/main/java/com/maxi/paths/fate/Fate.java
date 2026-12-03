package com.maxi.paths.fate;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.fx.GlowOptions;
import com.maxi.magic.*;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Fate ("Verhängnis"), the Fate path's signature mechanic. Every creature can carry misfortune ("Unglück") 0..100; the
 * server owns it here. It climbs for a pursuer of a Fate walker (a mob that targets them, a creature that hit them in the
 * last fate_pursue_ticks, the creature the spirit gazes at: three times as fast) and drains once it stops pursuing. Tiers at
 * 25 / 50 / 75 / 100 bring misfortunes on an interval, every one made to look like an accident: a calamity of the tier (or a lower
 * one) that the terrain round the creature picks (Calamity: a slip, glass rain, a falling tree, a plane crash ...; at IV then back
 * to fate_tier_4_reset). Players take half the misfortune and half the damage. Nothing destroys or leaves a block.
 * Omen, the caster's resource, fills from every misfortune and every kill of an unlucky creature.
 */
public final class Fate {
	private Fate() {}

	/** Who the owner's spirit is looking at (null: nobody). FateSpirit sets it; the misfortune code reads it for the x3. */
	public static java.util.function.Function<ServerPlayer, LivingEntity> GAZE = p -> null;
	/** Makes the owner's spirit flicker to a spot and look at a creature (mastery jumps). FateSpirit sets it. */
	public static java.util.function.BiConsumer<ServerPlayer, LivingEntity> FLICKER_TO = (p, e) -> {};

	/** Scoreboard tag on every arrow made here; "maxi_fate_<owner uuid>" tells whom it must never hit. */
	static final String TAG = "maxi_fate", OWNER_TAG = "maxi_fate_";

	// the path's own particles: thin gold dust, ash, a little soul
	static final GlowOptions GOLD = Fx.opt(ModParticles.GLOW, PathType.FATE.color, 0.16f, 18, -0.004f);
	static final GlowOptions MOTE = Fx.opt(ModParticles.GLOW, PathType.FATE.color, 0.10f, 24, 0.003f);
	static final GlowOptions SPARK = Fx.opt(ModParticles.SPARK, PathType.FATE.color, 0.14f, 12, 0f);

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	public static int tier(float v) { return v >= v("fate_tier_4") ? 4 : v >= v("fate_tier_3") ? 3 : v >= v("fate_tier_2") ? 2 : v >= v("fate_tier_1") ? 1 : 0; }

	/** The misfortune on one creature. */
	static final class State {
		final ServerLevel level;
		float v;
		long pursuedUntil, gazeUntil, next;
		UUID owner;
		int lastTier;
		boolean striking;
		State(ServerLevel level) { this.level = level; }
	}

	private static final Map<Integer, State> STATES = new HashMap<>();
	/** Per Fate walker: who hit them and when (attacker entity id -> game time). */
	private static final Map<UUID, Map<Integer, Long>> HITS = new HashMap<>();

	public static float unluck(Entity e) { State s = STATES.get(e.getId()); return s == null ? 0 : s.v; }
	public static int tierOf(Entity e) { return tier(unluck(e)); }

	/** How far the owner's spirit sees (Langer Blick widens it). For FateSpirit. */
	public static float gazeRange(MagicData d) { return v(d.unlocked.contains("fate_p_gaze") ? "fate_gaze_range_upgraded" : "fate_gaze_range"); }

	static float dmgMul(LivingEntity e) { return e instanceof Player ? v("fate_player_damage_multiplier") : 1f; }

	/**
	 * Adds misfortune to e from p (amount before the player halving); false when it cannot take any (an ally, the caster
	 * itself, creative players).
	 */
	public static boolean add(ServerPlayer p, LivingEntity e, float amount) {
		if (e == null || !e.isAlive() || e == p || amount <= 0 || !SpellDamage.canHit(p, e) || SpellDamage.ally(p, e)) return false;
		if (!(e.level() instanceof ServerLevel l)) return false;
		if (e instanceof Player) amount *= v("fate_player_unluck_multiplier");
		State s = STATES.computeIfAbsent(e.getId(), k -> new State(l));
		s.v = Math.min(100, s.v + amount);
		if (p != null) s.owner = p.getUUID();
		return true;
	}

	public static void gain(ServerPlayer p, float amount) {
		MagicData d = MagicState.get(p);
		if (p == null || !d.has(PathType.FATE) || amount <= 0) return;
		d.omen = Math.min(d.maxOmen(), d.omen + amount);
		d.dirty = true;
	}

	/** Whether e is hunting p now: a mob that targets it, or misfortune of p's that is still being fed. */
	public static boolean pursuing(ServerPlayer p, LivingEntity e) {
		if (e instanceof Mob m && m.getTarget() == p) return true;
		State s = STATES.get(e.getId());
		return s != null && p.getUUID().equals(s.owner) && p.serverLevel().getGameTime() <= s.pursuedUntil;
	}

	/** Every creature within r of p that hunts p (not allies). */
	public static List<LivingEntity> pursuers(ServerPlayer p, double r) {
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : Targeting.around(p, p.position(), r)) if (e != p && !SpellDamage.ally(p, e) && pursuing(p, e)) out.add(e);
		return out;
	}

	static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) { l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch); }
	static Vec3 mid(LivingEntity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }

	// ---------------------------------------------------------------- hooks from ServerEvents

	/** A creature was hurt (server, after damage): a Fate walker's attacker is marked, struck by Wer mich schlägt, and counted for Abrechnung. */
	public static void onHurt(LivingEntity e, DamageSource src, float taken) {
		if (!(e instanceof ServerPlayer p) || taken <= 0) return;
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.FATE)) return;
		Entity a = src.getEntity();
		if (!(a instanceof LivingEntity att) || att == p || !SpellDamage.canHit(p, att) || SpellDamage.ally(p, att)) {
			FateSkills.absorbed(p, null, taken);
			return;
		}
		HITS.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(att.getId(), p.serverLevel().getGameTime());
		if (d.unlocked.contains("fate_p_ward") && add(p, att, v("fate_ward_unluck"))) ward(p.serverLevel(), att);
		FateSkills.absorbed(p, att, taken);
	}

	/** Hurt hook (server, allow-damage): a misfortune arrow of the walker's own never hurts them; the rest is probability distortion. True: the hit is cancelled. */
	public static boolean luck(ServerPlayer p, DamageSource src) {
		Entity direct = src.getDirectEntity();
		if (direct instanceof Projectile && direct.getTags().contains(OWNER_TAG + p.getUUID())) return true;
		return Distortion.luck(p, src);
	}

	/** Someone died: an unlucky creature's death feeds the Fate walker it was cursed by; its state goes. */
	public static void onDeath(LivingEntity dead) {
		State s = STATES.remove(dead.getId());
		if (dead instanceof ServerPlayer p) forget(p);
		if (s == null || s.v < v("fate_tier_1") || !(dead.level() instanceof ServerLevel l)) return;
		ServerPlayer owner = s.owner == null ? null : l.getServer().getPlayerList().getPlayer(s.owner);
		if (owner == null) return;
		gain(owner, v("fate_omen_per_kill"));
		Vec3 c = mid(dead);
		l.sendParticles(GOLD, c.x, c.y, c.z, 10, 0.3, 0.4, 0.3, 0.03);
		l.sendParticles(ParticleTypes.SOUL, c.x, c.y, c.z, 4, 0.2, 0.3, 0.2, 0.03);
		sound(l, c, SoundEvents.SOUL_ESCAPE.value(), 0.5f, 0.6f);
	}

	/** A pursuer struck by Wer mich schlägt: a small gold flick. */
	private static void ward(ServerLevel l, LivingEntity att) {
		Vec3 c = mid(att);
		l.sendParticles(GOLD, c.x, c.y + att.getBbHeight() * 0.3, c.z, 5, 0.25, 0.2, 0.25, 0.02);
		sound(l, c, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 0.6f);
	}

	public static void forget(ServerPlayer p) {
		HITS.remove(p.getUUID());
		STATES.remove(p.getId());
		FateSkills.forget(p);
	}

	/** Server stop: per-player and per-entity state keyed by game time or entity id must not leak into the next world. */
	public static void clearState() {
		STATES.clear();
		HITS.clear();
		FateSkills.clearState();
	}

	// ---------------------------------------------------------------- every tick

	/** Every second: omen seeps back (faster with Leises Omen). */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.FATE)) return;
		float rate = v("fate_omen_regen") * (d.unlocked.contains("fate_p_regen") ? v("fate_regen_multiplier") : 1f);
		d.omen = Math.min(d.maxOmen(), d.omen + rate * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
	}

	public static void tick(MinecraftServer server) {
		long now = server.overworld().getGameTime();
		if (now % 5 == 0) detect(server, now);
		for (Map.Entry<Integer, State> en : new ArrayList<>(STATES.entrySet())) {
			State s = en.getValue();
			if (STATES.get(en.getKey()) != s) continue;
			if (!(s.level.getEntity(en.getKey()) instanceof LivingEntity e) || !e.isAlive()) { STATES.remove(en.getKey(), s); continue; }
			ServerPlayer owner = s.owner == null ? null : server.getPlayerList().getPlayer(s.owner);
			boolean pursued = owner != null && now <= s.pursuedUntil;
			if (pursued) {
				float k = 1f;
				if (now <= s.gazeUntil) k = v("fate_gaze_multiplier");
				if (FateSkills.inevitable(owner)) k = Math.max(k, v("fate_inevitable_multiplier"));
				float rate = v("fate_unluck_per_second") * k / 20f * (e instanceof Player ? v("fate_player_unluck_multiplier") : 1f);
				if (!s.striking) s.v = Math.min(100, s.v + rate);
			} else if (!s.striking) {
				s.v = Math.max(0, s.v - v("fate_drain_per_second") / 20f);
			}
			int t = tier(s.v);
			if (t != s.lastTier) { if (t > s.lastTier) tierUp(s.level, e, t); s.lastTier = t; }
			if (owner != null) misfortunes(s, e, owner, t, now);
			mark(s.level, e, t, now);
			if (s.v <= 0 && !pursued && !s.striking) STATES.remove(en.getKey(), s);
		}
		FateSkills.tick(server, now);
	}

	/** Finds who hunts each Fate walker and keeps their state fed. */
	private static void detect(MinecraftServer server, long now) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!p.isAlive() || p.isSpectator() || !MagicState.get(p).has(PathType.FATE)) continue;
			ServerLevel l = p.serverLevel();
			for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40), m -> m.isAlive() && m.getTarget() == p)) feed(p, m, now, false);
			LivingEntity g = GAZE.apply(p);
			if (g != null && g.isAlive()) feed(p, g, now, true);
			Map<Integer, Long> hits = HITS.get(p.getUUID());
			if (hits != null) {
				for (Iterator<Map.Entry<Integer, Long>> it = hits.entrySet().iterator(); it.hasNext(); ) {
					Map.Entry<Integer, Long> h = it.next();
					if (now - h.getValue() > ti("fate_pursue_ticks")) { it.remove(); continue; }
					if (l.getEntity(h.getKey()) instanceof LivingEntity a && a.isAlive()) feed(p, a, now, false);
					else it.remove();
				}
			}
		}
	}

	private static void feed(ServerPlayer p, LivingEntity e, long now, boolean gaze) {
		if (e == p || !SpellDamage.canHit(p, e) || SpellDamage.ally(p, e) || !(e.level() instanceof ServerLevel l)) return;
		State s = STATES.computeIfAbsent(e.getId(), k -> new State(l));
		s.owner = p.getUUID();
		s.pursuedUntil = now + 7;
		if (gaze) s.gazeUntil = now + 7;
	}

	// ---------------------------------------------------------------- tiers and misfortunes

	/** A tier further: a low chime and a flick of gold. */
	private static void tierUp(ServerLevel l, LivingEntity e, int t) {
		Vec3 c = mid(e);
		sound(l, c, SoundEvents.BELL_RESONATE, 0.35f + t * 0.05f, 0.5f + t * 0.1f);
		l.sendParticles(GOLD, c.x, c.y + e.getBbHeight() * 0.5, c.z, 6 + t * 3, e.getBbWidth() * 0.4, 0.2, e.getBbWidth() * 0.4, 0.02);
		l.sendParticles(ParticleTypes.ASH, c.x, c.y, c.z, 8, e.getBbWidth() * 0.5, e.getBbHeight() * 0.4, e.getBbWidth() * 0.5, 0.01);
	}

	/** A faint gold mote over the head from tier II up, more often the higher it is. */
	private static void mark(ServerLevel l, LivingEntity e, int t, long now) {
		if (t < 2 || (now + e.getId()) % (t >= 4 ? 8 : t == 3 ? 14 : 20) != 0) return;
		l.sendParticles(MOTE, e.getX(), e.getY() + e.getBbHeight() + 0.45, e.getZ(), 1, 0.12, 0.05, 0.12, 0);
	}

	private static void misfortunes(State s, LivingEntity e, ServerPlayer owner, int t, long now) {
		// tier IV: a big calamity, then back to fate_tier_4_reset
		if (t >= 4 && !s.striking) { strike(s, e, owner); return; }
		if (t < 1) { s.next = 0; return; }
		if (s.next == 0) { s.next = now + ti("fate_misfortune_interval_ticks") / 2 + e.getRandom().nextInt(20); return; }
		if (now < s.next || s.striking) return;
		int interval = ti("fate_misfortune_interval_ticks");
		s.next = now + interval * 3L / 4 + e.getRandom().nextInt(Math.max(1, interval / 2));
		// a calamity of a random tier up to the creature's own (terrain picks which one: Calamity)
		Calamity.strike(owner, e, 1 + e.getRandom().nextInt(Math.min(3, t)));
		gain(owner, v("fate_omen_per_misfortune"));
	}

	/** I: it slips: a small push the way it was heading, slowness, a little damage. */
	static void slip(ServerPlayer owner, LivingEntity e, float dmg, int slowTicks, int slowAmp, double push) {
		ServerLevel l = (ServerLevel) e.level();
		Vec3 dir = Targeting.flat(e.getDeltaMovement().horizontalDistanceSqr() > 0.004 ? e.getDeltaMovement() : e.getLookAngle());
		if (dmg > 0) SpellDamage.hurt(e, owner, owner, PathType.FATE, dmg);
		// after the hit, which pushes it away from the caster
		e.setDeltaMovement(dir.x * push, 0.18, dir.z * push);
		e.hurtMarked = true;
		e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, slowAmp, false, false, true));
		Vec3 f = e.position();
		sound(l, f, SoundEvents.PLAYER_SMALL_FALL, 0.9f, 0.8f);
		sound(l, f, SoundEvents.WOOL_FALL, 0.6f, 0.7f);
		l.sendParticles(ParticleTypes.ASH, f.x, f.y + 0.1, f.z, 8, 0.3, 0.05, 0.3, 0.02);
		l.sendParticles(ParticleTypes.CLOUD, f.x, f.y + 0.05, f.z, 3, 0.25, 0.02, 0.25, 0.01);
		l.sendParticles(GOLD, f.x, f.y + 0.2, f.z, 4, 0.25, 0.1, 0.25, 0.02);
	}

	/** II: an arrow from nowhere, aimed at it. False when there is no clear spot to shoot from. */
	static boolean arrow(ServerPlayer owner, LivingEntity e, float dmg) {
		ServerLevel l = (ServerLevel) e.level();
		RandomSource r = l.random;
		Vec3 target = mid(e);
		double dist = v("fate_arrow_distance");
		Vec3 from = null;
		for (int i = 0; i < 8; i++) {
			double a = r.nextDouble() * Mth.TWO_PI, d = i < 5 ? dist : dist * 0.5;
			Vec3 cand = target.add(Math.cos(a) * d, 0.8 + r.nextDouble() * 2.5, Math.sin(a) * d);
			if (l.clip(new ClipContext(cand, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() == HitResult.Type.MISS) { from = cand; break; }
		}
		if (from == null) return false;
		float speed = 2.2f;
		double flight = from.distanceTo(target) / speed;
		Vec3 vel = e.getDeltaMovement();
		Vec3 aim = target.add(vel.x * flight, 0.025 * flight * flight, vel.z * flight);
		Arrow ar = new Arrow(l, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
		// a player is hit without an owner so a server's PvP switch never blocks it; the tag keeps it off the caster
		if (!(e instanceof Player)) ar.setOwner(owner);
		ar.addTag(TAG);
		ar.addTag(OWNER_TAG + owner.getUUID());
		ar.pickup = AbstractArrow.Pickup.DISALLOWED;
		ar.setBaseDamage(Math.max(0.1, dmg / speed));
		Vec3 dir = aim.subtract(from).normalize();
		ar.shoot(dir.x, dir.y, dir.z, speed, 0f);
		l.addFreshEntity(ar);
		com.maxi.magic.Scheduler.after(100, ar::discard);
		sound(l, from, SoundEvents.ARROW_SHOOT, 0.6f, 0.6f);
		l.sendParticles(MOTE, from.x, from.y, from.z, 5, 0.15, 0.15, 0.15, 0.01);
		l.sendParticles(ParticleTypes.ENCHANT, from.x, from.y, from.z, 6, 0.3, 0.3, 0.3, 0.4);
		return true;
	}

	/** IV: a short hush and a gold ring first, then a tier IV calamity (Calamity). */
	private static void strike(State s, LivingEntity e, ServerPlayer owner) {
		s.striking = true;
		ServerLevel l = s.level;
		sound(l, e.position(), SoundEvents.BELL_RESONATE, 0.8f, 0.5f);
		sound(l, e.position(), SoundEvents.AMBIENT_CAVE.value(), 0.7f, 0.6f);
		for (int i = 0; i < 6; i++) {
			int step = i;
			com.maxi.magic.Scheduler.after(i * 3, () -> {
				if (!e.isAlive()) return;
				Fx.ring(l, e.position().add(0, 0.1, 0), 1.8 - step * 0.25, PathType.FATE.color, 8, 0.12f, -0.04);
			});
		}
		com.maxi.magic.Scheduler.after(18, () -> {
			s.striking = false;
			if (!e.isAlive()) return;
			s.v = v("fate_tier_4_reset");
			s.lastTier = tier(s.v);
			Calamity.strike(owner, e, 4);
			if (owner != null) gain(owner, v("fate_omen_per_misfortune"));
		});
	}
}
