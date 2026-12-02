package com.maxi.paths.decay;

import com.maxi.Config;
import com.maxi.Maxi;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.fx.Fx;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.*;

/**
 * Decay, the Decay path's signature mechanic. Every creature can carry decay intensity 0..100; the server owns it here.
 * Stages by intensity: 1 Contamination (10+), 2 Deterioration (35+), 3 Decomposition (60+), 4 Terminal Decay (85+).
 * It slows the creature in proportion (a transient speed modifier, capped at decay_max_slow), hurts it every second (more
 * per stage, as the path's spell damage, credited to whoever applied it), and at the terminal stage it takes
 * decay_terminal_vulnerability more damage from everything. It fades once nothing feeds it, and a body cannot be held at
 * terminal for ever: after decay_terminal_max_ticks it falls back to decay_terminal_fall_back. Players take it at
 * decay_player_resistance (PvP). Clients get it as Net.DecayS2C and draw the rot on the body (client DecayClient /
 * DecayLayer); the Decay walker's own body is described by Net.DecayLookS2C (tier by path level, never a penalty).
 */
public final class Decay {
	private Decay() {}

	public static final int CONTAMINATION = 10, DETERIORATION = 35, DECOMPOSITION = 60, TERMINAL = 85;
	static final ResourceLocation SLOW = Maxi.id("decay_slow");
	// the Decay path's own particles (docs/decay-style.md; client BoneParticle): toxic motes, dark rot dust, spores, rot chunks
	static final com.maxi.fx.GlowOptions SICK = com.maxi.fx.Fx.opt(com.maxi.registry.ModParticles.TOXIC, 0x7FC93A, 0.9f, 18, -0.01f);
	static final com.maxi.fx.GlowOptions ROT = com.maxi.fx.Fx.opt(com.maxi.registry.ModParticles.SPORE, 0x2A1D13, 0.6f, 30, 0.002f);
	static final com.maxi.fx.GlowOptions FLAKES = com.maxi.fx.Fx.opt(com.maxi.registry.ModParticles.SPORE, 0xFFFFFF, 0.7f, 50, -0.004f);
	static final com.maxi.fx.GlowOptions FLESH = com.maxi.fx.Fx.opt(com.maxi.registry.ModParticles.ROT_CHUNK, 0xFFFFFF, 1.1f, 30, 1.0f);
	static final com.maxi.fx.GlowOptions BONE = com.maxi.fx.Fx.opt(com.maxi.registry.ModParticles.ROT_CHUNK, 0xFFFFFF, 0.8f, 26, 1.1f);

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	public static int stage(float v) { return v >= TERMINAL ? 4 : v >= DECOMPOSITION ? 3 : v >= DETERIORATION ? 2 : v >= CONTAMINATION ? 1 : 0; }

	/** The decay on one creature. */
	static final class State {
		final ServerLevel level;
		float v, sentV = -1, slowSet;
		long last, terminalSince = -1;
		UUID owner;
		int sentFlags, drainer = -1, lastStage;
		State(ServerLevel level) { this.level = level; }
	}

	private static final Map<Integer, State> STATES = new HashMap<>();
	/** Who drains whom with Flesh Deterioration (victim id -> caster id), for the struggle and the stream on the clients. */
	static final Map<Integer, Integer> DRAINED = new HashMap<>();

	public static float intensity(Entity e) { State s = STATES.get(e.getId()); return s == null ? 0 : s.v; }
	public static int stageOf(Entity e) { return stage(intensity(e)); }

	/** How much harder decay takes hold for this caster now (passives, transformation, the Final Decay). */
	static float strength(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		float k = d.unlocked.contains("decay_p_accel") ? v("decay_accel_multiplier") : 1f;
		if (DecaySkills.transformed(p)) k *= v("decay_transform_multiplier");
		if (DecaySkills.finalDecay(p)) k *= v("decay_final_multiplier");
		return k;
	}

	/**
	 * Adds decay to e from p (amount before the caster's multipliers); false when it cannot take any (an ally, the caster
	 * itself, creative players). Feeds the caster entropy.
	 */
	public static boolean apply(ServerPlayer p, LivingEntity e, float amount) {
		if (e == null || !e.isAlive() || e == p || amount <= 0 || !SpellDamage.canHit(p, e) || SpellDamage.ally(p, e)) return false;
		if (!(e.level() instanceof ServerLevel l)) return false;
		float add = amount * (p == null ? 1f : strength(p));
		if (e instanceof ServerPlayer) add *= v("decay_player_resistance");
		if (e instanceof com.maxi.boss.BossBase) add *= 0.5f;
		State s = STATES.computeIfAbsent(e.getId(), k -> new State(l));
		float before = s.v;
		s.v = Math.min(100, s.v + add);
		s.last = l.getGameTime();
		if (p != null) s.owner = p.getUUID();
		if (p != null) gain(p, (s.v - before) * v("decay_entropy_per_decay"));
		return true;
	}

	/** Sets e's decay outright (dev demos only: LightDemo.decayStages). */
	public static void set(LivingEntity e, float v, ServerPlayer owner) {
		if (!(e.level() instanceof ServerLevel l)) return;
		State s = STATES.computeIfAbsent(e.getId(), k -> new State(l));
		s.v = v;
		s.last = l.getGameTime();
		s.owner = owner == null ? null : owner.getUUID();
	}

	/** Takes decay off e (Decomposition and Collapse spend it); returns what was taken. */
	public static float consume(LivingEntity e, float fraction) {
		State s = STATES.get(e.getId());
		if (s == null) return 0;
		float taken = s.v * fraction;
		s.v -= taken;
		return taken;
	}

	/** Decay damage against a player is scaled down (PvP: decay_player_damage_multiplier); 1 for anything else. */
	public static float pvp(LivingEntity e) { return e instanceof net.minecraft.world.entity.player.Player ? v("decay_player_damage_multiplier") : 1f; }

	/** Damage from rot: it eats, it does not push (the body keeps its motion; a player is told so). */
	public static boolean quietHurt(ServerPlayer owner, LivingEntity e, float dmg) {
		Vec3 v = e.getDeltaMovement();
		boolean hit = SpellDamage.hurt(e, owner, owner, PathType.DECAY, dmg * pvp(e));
		if (hit) { e.setDeltaMovement(v); e.hurtMarked = true; }
		return hit;
	}

	public static void gain(ServerPlayer p, float amount) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.DECAY) || amount <= 0) return;
		d.entropy = Math.min(d.maxEntropy(), d.entropy + amount);
		d.dirty = true;
	}

	/** A skill's entropy cost for p now (the transformation makes everything cheaper). */
	public static float cost(ServerPlayer p, Skill s) {
		float c = Config.cost(s);
		return DecaySkills.transformed(p) || DecaySkills.finalDecay(p) ? c * v("decay_transform_cost_multiplier") : c;
	}

	/**
	 * Damage multiplier for a hit (server, from LivingEntityMixin): a body in terminal decay takes more; a Decay walker
	 * with Decay Resistance takes less from creatures that are rotting.
	 */
	public static float damageFactor(LivingEntity e, DamageSource src) {
		float k = 1f;
		if (stageOf(e) >= 4) k *= 1f + v("decay_terminal_vulnerability");
		if (e instanceof ServerPlayer p && src.getEntity() instanceof LivingEntity a && stageOf(a) >= 2 && MagicState.get(p).unlocked.contains("decay_p_resist"))
			k *= 1f - v("decay_resist");
		return k;
	}

	// ---------------------------------------------------------------- every tick

	public static void tick(MinecraftServer server) {
		// over a copy: rot that kills spreads to the neighbours (onDeath, apply), which adds to and removes from STATES
		for (Map.Entry<Integer, State> en : new ArrayList<>(STATES.entrySet())) {
			State s = en.getValue();
			if (STATES.get(en.getKey()) != s) continue;
			Entity ent = s.level.getEntity(en.getKey());
			if (!(ent instanceof LivingEntity e) || !e.isAlive()) { STATES.remove(en.getKey(), s); continue; }
			long now = s.level.getGameTime();
			ServerPlayer owner = s.owner == null ? null : server.getPlayerList().getPlayer(s.owner);
			boolean lasting = owner != null && MagicState.get(owner).unlocked.contains("decay_p_lasting");
			// fading once nothing feeds it (a player shakes it off sooner and faster: decay_player_fade_multiplier)
			float pf = e instanceof ServerPlayer ? Math.max(0.1f, v("decay_player_fade_multiplier")) : 1f;
			if (now - s.last > ti(lasting ? "decay_fade_delay_ticks_lasting" : "decay_fade_delay_ticks") / pf)
				s.v = Math.max(0, s.v - v(lasting ? "decay_fade_per_second_lasting" : "decay_fade_per_second") * pf / 20f);
			// never held at the brink for ever
			int st = stage(s.v);
			if (st >= 4) { if (s.terminalSince < 0) s.terminalSince = now; else if (now - s.terminalSince > ti("decay_terminal_max_ticks")) { s.v = v("decay_terminal_fall_back"); s.terminalSince = -1; } }
			else s.terminalSince = -1;
			st = stage(s.v);
			slow(e, s);
			if (st != s.lastStage) { if (st > s.lastStage) stageUp(s.level, e, st); s.lastStage = st; }
			// the rot eats at it every second
			if (st > 0 && (now + e.getId()) % 20 == 0) {
				float power = owner == null ? 1f : MagicState.get(owner).power(PathType.DECAY);
				float dmg = v("decay_tick_damage") * st * power;
				float hp = e.getHealth();
				quietHurt(owner, e, dmg);
				if (owner != null && MagicState.get(owner).unlocked.contains("decay_p_regen")) owner.heal((hp - e.getHealth()) * v("decay_regen_heal"));
			}
			fx(s.level, e, st, now);
			int flags = DRAINED.containsKey(e.getId()) ? 1 : 0;
			int drainer = DRAINED.getOrDefault(e.getId(), -1);
			if (Math.abs(s.v - s.sentV) >= 1.5f || flags != s.sentFlags || drainer != s.drainer || (s.v <= 0 && s.sentV > 0)) sync(e, s, flags, drainer);
			if (s.v <= 0 && flags == 0) { slow(e, s); STATES.remove(en.getKey(), s); }
		}
	}

	private static void sync(LivingEntity e, State s, int flags, int drainer) {
		s.sentV = s.v; s.sentFlags = flags; s.drainer = drainer;
		Net.DecayS2C msg = new Net.DecayS2C(e.getId(), s.v, flags, drainer);
		for (ServerPlayer sp : PlayerLookup.tracking(e)) ServerPlayNetworking.send(sp, msg);
		if (e instanceof ServerPlayer sp) ServerPlayNetworking.send(sp, msg);
	}

	/** The slow follows the intensity, never past decay_max_slow (a body is never frozen in place). */
	private static void slow(LivingEntity e, State s) {
		float want = s.v <= 0 ? 0 : v(e instanceof ServerPlayer ? "decay_max_slow_player" : "decay_max_slow") * (float) Math.pow(s.v / 100f, 1.15);
		if (Math.abs(want - s.slowSet) < 0.015f && !(want == 0 && s.slowSet != 0)) return;
		s.slowSet = want;
		AttributeInstance a = e.getAttribute(Attributes.MOVEMENT_SPEED);
		if (a == null) return;
		a.removeModifier(SLOW);
		if (want > 0) a.addTransientModifier(new AttributeModifier(SLOW, -want, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	private static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) { l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch); }

	/** A stage further gone: a wet tearing sound and a shower of rot. */
	private static void stageUp(ServerLevel l, LivingEntity e, int st) {
		Vec3 c = e.position().add(0, e.getBbHeight() * 0.6, 0);
		sound(l, c, SoundEvents.SLIME_SQUISH, 0.6f + st * 0.15f, 0.6f - st * 0.05f);
		sound(l, c, SoundEvents.HONEY_BLOCK_BREAK, 0.7f, 0.5f);
		if (st >= 3) sound(l, c, SoundEvents.SKELETON_HURT, 0.5f, 0.5f);
		l.sendParticles(FLESH, c.x, c.y, c.z, 4 + st * 3, e.getBbWidth() * 0.4, e.getBbHeight() * 0.3, e.getBbWidth() * 0.4, 0.08);
		l.sendParticles(ROT, c.x, c.y, c.z, 6 + st * 4, e.getBbWidth() * 0.4, e.getBbHeight() * 0.35, e.getBbWidth() * 0.4, 0);
		if (st >= 3) l.sendParticles(BONE, c.x, c.y, c.z, 6, 0.3, 0.3, 0.3, 0.05);
	}

	/** Bits of the body falling away, more and darker the further gone. */
	private static void fx(ServerLevel l, LivingEntity e, int st, long now) {
		if (st == 0) return;
		int every = st >= 4 ? 3 : st == 3 ? 5 : st == 2 ? 8 : 14;
		if ((now + e.getId()) % every != 0) return;
		double w = e.getBbWidth() * 0.45, h = e.getBbHeight();
		Vec3 c = e.position().add(0, h * 0.55, 0);
		l.sendParticles(FLAKES, c.x, c.y, c.z, st, w, h * 0.3, w, 0);
		if (st >= 2) l.sendParticles(SICK, c.x, c.y, c.z, 1, w, h * 0.35, w, 0);
		if (st >= 3 && (now / every) % 2 == 0) l.sendParticles(FLESH, c.x, c.y, c.z, 1, w, h * 0.3, w, 0.02);
		if (st >= 4) l.sendParticles(BONE, c.x, c.y - h * 0.2, c.z, 1, w, 0.1, w, 0.01);
		if (st >= 3 && (now + e.getId()) % 40 == 0) sound(l, c, SoundEvents.ZOMBIE_INFECT, 0.4f, 0.5f);
	}

	// ---------------------------------------------------------------- deaths and the walker's own body

	/** A rotting creature died: its rot feeds the killer's entropy, and with Decay Spreading it bursts onto those near. */
	public static void onDeath(LivingEntity dead) {
		State s = STATES.remove(dead.getId());
		DRAINED.remove(dead.getId());
		if (s == null || s.v < CONTAMINATION || !(dead.level() instanceof ServerLevel l)) return;
		ServerPlayer owner = s.owner == null ? null : l.getServer().getPlayerList().getPlayer(s.owner);
		if (owner == null) return;
		gain(owner, v("decay_entropy_per_kill") * (0.5f + stage(s.v) * 0.25f));
		Vec3 c = dead.position().add(0, dead.getBbHeight() * 0.5, 0);
		l.sendParticles(FLESH, c.x, c.y, c.z, 12, 0.3, 0.3, 0.3, 0.1);
		l.sendParticles(Fx.opt(ModParticles.TOXIC, 0x7FC93A, 0.3f, 18, 0.01f), c.x, c.y, c.z, 10, 0.4, 0.4, 0.4, 0.04);
		if (MagicState.get(owner).unlocked.contains("decay_p_spread") || DecaySkills.finalDecay(owner)) spread(owner, l, c, s.v, dead);
	}

	/** Rot jumping to everything near a point (Decay Spreading, Collapse, the Final Decay). */
	static void spread(ServerPlayer p, ServerLevel l, Vec3 c, float from, Entity except) {
		float share = from * v("decay_spread_share");
		for (LivingEntity o : Targeting.around(p, c, v("decay_spread_radius"))) {
			if (o == except || SpellDamage.ally(p, o)) continue;
			if (apply(p, o, share)) Net.beam(l, c, o.position().add(0, o.getBbHeight() * 0.55, 0), PathType.DECAY.color, 3);
		}
		sound(l, c, SoundEvents.SCULK_BLOCK_SPREAD, 1f, 0.6f);
	}

	/** Last look sent per player: tier and mode bits (Net.DecayLookS2C). */
	private static final Map<UUID, Integer> LOOK = new HashMap<>();

	/** How far a Decay walker's own body has gone (0..4), by path level: it never hinders them. */
	public static int tier(MagicData d) {
		if (!d.has(PathType.DECAY)) return 0;
		int lvl = d.level(PathType.DECAY);
		return lvl >= 20 ? 4 : lvl >= 12 ? 3 : lvl >= 6 ? 2 : 1;
	}

	static int look(ServerPlayer p, MagicData d) {
		int mode = (d.unlocked.contains("decay_p_aura") ? 1 : 0) | (d.unlocked.contains("decay_p_aura2") ? 2 : 0)
				| (DecaySkills.transformed(p) ? 4 : 0) | (DecaySkills.finalDecay(p) ? 8 : 0);
		return tier(d) | mode << 4;
	}

	/** Sends p's look to everyone who sees p when it changed (and to a viewer who just began to see p: sendLook). */
	static void updateLook(ServerPlayer p, MagicData d) {
		int lk = look(p, d);
		Integer old = LOOK.put(p.getUUID(), lk);
		if (old != null && old == lk) return;
		Net.DecayLookS2C msg = new Net.DecayLookS2C(p.getId(), lk & 15, lk >> 4);
		ServerPlayNetworking.send(p, msg);
		for (ServerPlayer sp : PlayerLookup.tracking(p)) ServerPlayNetworking.send(sp, msg);
	}

	/** A viewer begins to see seen: its rot, and if it is a Decay walker its own look. */
	public static void startTracking(ServerPlayer viewer, Entity seen) {
		State s = STATES.get(seen.getId());
		if (s != null) ServerPlayNetworking.send(viewer, new Net.DecayS2C(seen.getId(), s.v, s.sentFlags, s.drainer));
		if (!(seen instanceof ServerPlayer p)) return;
		int lk = look(p, MagicState.get(p));
		if (lk != 0) ServerPlayNetworking.send(viewer, new Net.DecayLookS2C(p.getId(), lk & 15, lk >> 4));
	}

	public static void forget(ServerPlayer p) { LOOK.remove(p.getUUID()); }

	/** Every second: entropy seeps back; the aura (passive) rots the foes round you; the look is kept up to date. */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.DECAY)) { if (LOOK.containsKey(p.getUUID())) updateLook(p, d); return; }
		float rate = v("decay_entropy_regen") * (d.unlocked.contains("decay_p_regen") ? v("decay_regen_multiplier") : 1f);
		d.entropy = Math.min(d.maxEntropy(), d.entropy + rate * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
		boolean a1 = d.unlocked.contains("decay_p_aura"), a2 = d.unlocked.contains("decay_p_aura2");
		if (a1 || a2) {
			float r = v(a2 ? "decay_aura_radius_2" : "decay_aura_radius"), rate2 = v(a2 ? "decay_aura_rate_2" : "decay_aura_rate");
			if (DecaySkills.finalDecay(p)) { r *= 1.6f; rate2 *= 2f; }
			for (LivingEntity o : Targeting.around(p, p.position(), r)) if (!SpellDamage.ally(p, o)) apply(p, o, rate2);
		}
		updateLook(p, d);
	}
}
