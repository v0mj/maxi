package com.maxi.paths.fate;

import com.maxi.Maxi;
import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.*;

import static com.maxi.paths.fate.Fate.ti;
import static com.maxi.paths.fate.Fate.v;

/**
 * The Fate path's spells. The spirit's own (send, swap, possess) live in FateSpiritSkills.
 *   fate_trip        Stolperstein: every pursuer near trips
 *   fate_burden      Fallende Last: a tier III calamity on the target (Calamity)
 *   fate_stray       Verirrter Pfeil: six arrows from random directions
 *   fate_reckoning   Abrechnung (held): damage taken is split back across your attackers
 *   fate_dread       Lähmende Stille: pursuers near freeze
 *   fate_inevitable  Das Unausweichliche (mastery): for 15 s the misfortune of every pursuer grows x3 and the spirit hops
 *                    from the most doomed to the next
 * Passives (fate_p_ward, fate_p_luck) are hooked in Fate; fate_p_gaze is read by the spirit through Fate.gazeRange.
 */
public final class FateSkills {
	private FateSkills() {}

	static final ResourceLocation NO_JUMP = Maxi.id("fate_dread_jump");

	public static void register() {
		Skills.skill("fate_send", 10, 100, Pose.PUSH, 12, FateSpiritSkills::send);
		Skills.skill("fate_swap", 14, 160, Pose.SELF, 12, FateSpiritSkills::swap);
		// a normal cast for now; the spirit mode makes it a toggle
		Skills.skill("fate_possess", 20, 300, Pose.RAISE, 16, FateSpiritSkills::possess);
		Skills.skill("fate_trip", 18, 240, Pose.SLAM, 14, (p, d, pw) -> pointed(p, trip(p, d, pw)));
		Skills.skill("fate_burden", 24, 300, Pose.RAISE, 16, (p, d, pw) -> pointed(p, burden(p, d, pw)));
		Skills.skill("fate_stray", 24, 300, Pose.THRUST, 14, (p, d, pw) -> pointed(p, stray(p, d, pw)));
		Skills.skill("fate_dread", 26, 360, Pose.SELF, 14, (p, d, pw) -> pointed(p, dread(p, d, pw)));
		Skills.skill("fate_inevitable", 80, 2400, Pose.RAISE, 40, (p, d, pw) -> pointed(p, inevitable(p, d, pw)));
		Skills.channel("fate_reckoning", 22, 400, Pose.CHANNEL, Fate.ti("fate_reckoning_ticks"), FateSkills::reckoning);
	}

	/** The spirit points at the foe too, alongside the caster's own pointing pose. */
	static boolean pointed(ServerPlayer p, boolean ok) { if (ok) FateSpirit.act(p, FateSpirit.ACT_POINT); return ok; }

	static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) { l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch); }

	/** A quiet sound and a little gold dust and ash round the caster (placeholder for the spirit's spells until they are real). */
	static boolean stub(ServerPlayer p, SoundEvent s, float pitch) {
		ServerLevel l = p.serverLevel();
		Vec3 c = p.position().add(0, p.getBbHeight() * 0.55, 0);
		sound(l, c, s, 0.8f, pitch);
		l.sendParticles(Fx.opt(ModParticles.GLOW, PathType.FATE.color, 0.18f, 18, -0.005f), c.x, c.y, c.z, 6, 0.4, 0.5, 0.4, 0.01);
		l.sendParticles(ParticleTypes.ASH, c.x, c.y, c.z, 8, 0.5, 0.5, 0.5, 0.01);
		return true;
	}

	/** The creature to hit: under the crosshair, else the one the spirit looks at, never an ally. Null when there is none. */
	private static LivingEntity target(ServerPlayer p, double range) {
		LivingEntity t = Targeting.lookEntity(FateSpirit.aimer(p), range); // aims from the spirit while it is possessed
		if (t == null) {
			LivingEntity g = Fate.GAZE.apply(p);
			if (g != null && g.isAlive() && g.distanceTo(p) <= range * 1.5) t = g;
		}
		return t == null || t == p || SpellDamage.ally(p, t) || !SpellDamage.canHit(p, t) ? null : t;
	}

	// ---------------------------------------------------------------- Stolperstein

	/** Every pursuer near trips: knocked forward and down, slowed hard for a moment, a little damage, more misfortune. */
	static boolean trip(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		List<LivingEntity> ps = Fate.pursuers(p, v("fate_trip_radius"));
		if (ps.isEmpty()) { MagicServer.tell(p, "msg.maxi.fate.no_pursuer"); return false; }
		sound(l, p.position(), SoundEvents.BELL_RESONATE, 0.4f, 0.6f);
		for (LivingEntity e : ps) {
			Fate.slip(p, e, v("fate_trip_damage") * power * Fate.dmgMul(e), ti("fate_trip_slow_ticks"), 3, 0.5);
			Fate.add(p, e, v("fate_trip_unluck"));
			Vec3 c = Fate.mid(e);
			Net.beam(l, p.position().add(0, 1.0, 0), c, PathType.FATE.color, 1);
			sound(l, e.position(), SoundEvents.PLAYER_BIG_FALL, 0.8f, 0.8f);
			l.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 0.1, e.getZ(), 6, 0.3, 0.05, 0.3, 0.03);
		}
		return true;
	}

	// ---------------------------------------------------------------- Fallende Last, Verirrter Pfeil

	/** A tier III calamity on the target: the terrain round it decides whether a tree, a beam, a heart or a boulder gives out. */
	static boolean burden(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = target(p, v("fate_burden_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.fate.no_target"); return false; }
		return Calamity.strike(p, t, 3);
	}

	/** Arrows out of nowhere, from random directions. */
	static boolean stray(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = target(p, v("fate_stray_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.fate.no_target"); return false; }
		float dmg = v("fate_stray_damage") * power * Fate.dmgMul(t);
		Scheduler.repeat(0, 3, ti("fate_stray_arrows"), i -> {
			if (!t.isAlive() || !p.isAlive() || p.serverLevel() != t.level()) return false;
			Fate.arrow(p, t, dmg);
			return true;
		});
		return true;
	}

	// ---------------------------------------------------------------- Abrechnung (held)

	private static final class Reck { float total; final Map<Integer, Float> by = new HashMap<>(); long since; }
	private static final Map<UUID, Reck> RECK = new HashMap<>();

	/** Held: the damage you take is gathered; when the hold ends it is split back across the ones who dealt it. */
	static boolean reckoning(ServerPlayer p, MagicData d, float power, int t) {
		ServerLevel l = p.serverLevel();
		if (t == 0) {
			Reck r = new Reck();
			r.since = l.getGameTime();
			RECK.put(p.getUUID(), r);
			sound(l, p.position(), SoundEvents.BELL_RESONATE, 0.6f, 0.5f);
			sound(l, p.position(), SoundEvents.AMBIENT_CAVE.value(), 0.5f, 0.7f);
		}
		if (!RECK.containsKey(p.getUUID())) return false;
		if (t % 2 == 0) {
			Vec3 c = p.position().add(0, 0.15 + (t % 20) * 0.08, 0);
			double a = t * 0.35;
			l.sendParticles(Fate.MOTE, c.x + Math.cos(a) * 0.9, c.y, c.z + Math.sin(a) * 0.9, 1, 0, 0, 0, 0);
			l.sendParticles(Fate.MOTE, c.x - Math.cos(a) * 0.9, c.y, c.z - Math.sin(a) * 0.9, 1, 0, 0, 0, 0);
		}
		if (t % 20 == 10) sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.4f, 0.6f);
		return t < Fate.ti("fate_reckoning_ticks");
	}

	/** Damage reached a Fate walker (Fate.onHurt): kept while Abrechnung is held. attacker may be null (the world did it). */
	static void absorbed(ServerPlayer p, LivingEntity attacker, float taken) {
		Reck r = RECK.get(p.getUUID());
		if (r == null || !MagicServer.channelling(p)) return;
		r.total += taken;
		if (attacker != null) r.by.merge(attacker.getId(), taken, Float::sum);
		ServerLevel l = p.serverLevel();
		Vec3 c = p.position().add(0, p.getBbHeight() * 0.5, 0);
		sound(l, c, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 0.5f);
		l.sendParticles(Fate.GOLD, c.x, c.y, c.z, 6, 0.3, 0.4, 0.3, 0.03);
	}

	/** The hold is over: what was taken goes back, split evenly across the attackers still there. */
	private static void settle(MinecraftServer server, ServerPlayer p, Reck r) {
		ServerLevel l = p.serverLevel();
		List<LivingEntity> att = new ArrayList<>();
		for (int id : r.by.keySet()) if (l.getEntity(id) instanceof LivingEntity e && e.isAlive() && e != p && SpellDamage.canHit(p, e)) att.add(e);
		Vec3 from = p.position().add(0, p.getBbHeight() * 0.6, 0);
		if (att.isEmpty() || r.total <= 0) {
			sound(l, from, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.4f, 0.8f);
			return;
		}
		float each = r.total * v("fate_reckoning_share") / att.size();
		sound(l, from, SoundEvents.BELL_RESONATE, 0.7f, 0.7f);
		for (LivingEntity e : att) {
			Vec3 c = Fate.mid(e);
			Net.beam(l, from, c, PathType.FATE.color, 3);
			Vec3 vel = e.getDeltaMovement();
			SpellDamage.hurt(e, p, p, PathType.FATE, each * Fate.dmgMul(e));
			e.setDeltaMovement(vel);
			e.hurtMarked = true;
			l.sendParticles(Fate.GOLD, c.x, c.y, c.z, 10, 0.3, 0.4, 0.3, 0.04);
			l.sendParticles(Fate.SPARK, c.x, c.y, c.z, 5, 0.3, 0.4, 0.3, 0.08);
			l.sendParticles(ParticleTypes.ASH, c.x, c.y, c.z, 6, 0.3, 0.4, 0.3, 0.02);
			sound(l, c, SoundEvents.CHAIN_BREAK, 0.7f, 0.8f);
		}
	}

	// ---------------------------------------------------------------- Lähmende Stille

	private static final class Frozen { final ServerLevel level; final long until; Frozen(ServerLevel l, long u) { level = l; until = u; } }
	private static final Map<Integer, Frozen> FROZEN = new HashMap<>();

	/** The spirit goes still and so do the pursuers near: no walking, no jumping for fate_dread_ticks. */
	static boolean dread(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		List<LivingEntity> ps = Fate.pursuers(p, v("fate_dread_radius"));
		if (ps.isEmpty()) { MagicServer.tell(p, "msg.maxi.fate.no_pursuer"); return false; }
		int ticks = ti("fate_dread_ticks");
		sound(l, p.position(), SoundEvents.BELL_RESONATE, 0.7f, 0.4f);
		sound(l, p.position(), SoundEvents.SOUL_ESCAPE.value(), 0.6f, 0.5f);
		Fx.ring(l, p.position().add(0, 0.2, 0), 1.0, PathType.FATE.color, 14, 0.14f, 0.18);
		for (LivingEntity e : ps) {
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 6, false, false, true));
			AttributeInstance a = e.getAttribute(Attributes.JUMP_STRENGTH);
			if (a != null) { a.removeModifier(NO_JUMP); a.addTransientModifier(new AttributeModifier(NO_JUMP, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)); }
			Vec3 vel = e.getDeltaMovement();
			e.setDeltaMovement(0, Math.min(vel.y, 0), 0);
			e.hurtMarked = true;
			FROZEN.put(e.getId(), new Frozen(l, l.getGameTime() + ticks));
			Vec3 c = Fate.mid(e);
			Net.beam(l, p.position().add(0, 1.0, 0), c, PathType.FATE.color, 1);
			l.sendParticles(Fate.GOLD, c.x, c.y, c.z, 8, 0.3, 0.5, 0.3, 0.02);
			sound(l, c, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 0.5f);
		}
		return true;
	}

	private static void thaw(int id, Frozen f) {
		if (f.level.getEntity(id) instanceof LivingEntity e) {
			AttributeInstance a = e.getAttribute(Attributes.JUMP_STRENGTH);
			if (a != null) a.removeModifier(NO_JUMP);
		}
	}

	// ---------------------------------------------------------------- Das Unausweichliche (mastery)

	private static final Map<UUID, Long> INEV = new HashMap<>();
	private static final Map<UUID, Long> HOP = new HashMap<>();
	private static final Map<UUID, Integer> LAST = new HashMap<>();

	public static boolean inevitable(ServerPlayer p) { return INEV.getOrDefault(p.getUUID(), 0L) > p.serverLevel().getGameTime(); }

	/** 15 s: every pursuer's misfortune grows x3, the spirit hops to the most doomed one after another, whoever hits 100 is struck. */
	static boolean inevitable(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		INEV.put(p.getUUID(), now + ti("fate_inevitable_ticks"));
		HOP.put(p.getUUID(), now);
		Vec3 c = p.position().add(0, 1.0, 0);
		sound(l, c, SoundEvents.BELL_RESONATE, 1f, 0.4f);
		sound(l, c, SoundEvents.SOUL_ESCAPE.value(), 0.8f, 0.5f);
		sound(l, c, SoundEvents.AMBIENT_CAVE.value(), 0.8f, 0.6f);
		Fx.ring(l, p.position().add(0, 0.2, 0), 0.8, PathType.FATE.color, 24, 0.16f, 0.25);
		Fx.flash(l, c, PathType.FATE.color, 3f);
		l.sendParticles(ParticleTypes.SOUL, c.x, c.y, c.z, 10, 0.5, 0.7, 0.5, 0.04);
		l.sendParticles(Fate.GOLD, c.x, c.y, c.z, 16, 0.6, 0.8, 0.6, 0.05);
		return true;
	}

	// ---------------------------------------------------------------- per tick, forgetting

	static void tick(MinecraftServer server, long now) {
		// Abrechnung: settle once the hold is over
		for (Iterator<Map.Entry<UUID, Reck>> it = RECK.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Reck> en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p == null) { it.remove(); continue; }
			if (MagicServer.channelling(p) || now <= en.getValue().since + 1) continue;
			it.remove();
			if (p.isAlive()) settle(server, p, en.getValue());
		}
		// Lähmende Stille: the jump comes back
		for (Iterator<Map.Entry<Integer, Frozen>> it = FROZEN.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<Integer, Frozen> en = it.next();
			Frozen f = en.getValue();
			boolean alive = f.level.getEntity(en.getKey()) instanceof LivingEntity e && e.isAlive();
			if (alive && now < f.until) {
				LivingEntity e = (LivingEntity) f.level.getEntity(en.getKey());
				if ((now + e.getId()) % 6 == 0) {
					f.level.sendParticles(Fate.MOTE, e.getX(), e.getY() + 0.1, e.getZ(), 2, e.getBbWidth() * 0.4, 0.05, e.getBbWidth() * 0.4, 0);
					f.level.sendParticles(ParticleTypes.ASH, e.getX(), e.getY() + 0.8, e.getZ(), 2, e.getBbWidth() * 0.4, 0.4, e.getBbWidth() * 0.4, 0.005);
				}
				continue;
			}
			it.remove();
			thaw(en.getKey(), f);
		}
		// the mastery: hop the spirit to the most doomed pursuer; a quiet tell on the caster
		for (Iterator<Map.Entry<UUID, Long>> it = INEV.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Long> en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p == null || !p.isAlive()) { it.remove(); HOP.remove(en.getKey()); LAST.remove(en.getKey()); continue; }
			ServerLevel l = p.serverLevel();
			if (now >= en.getValue()) {
				it.remove();
				HOP.remove(en.getKey());
				LAST.remove(en.getKey());
				sound(l, p.position(), SoundEvents.BELL_RESONATE, 0.6f, 0.6f);
				Vec3 c = p.position().add(0, 1.0, 0);
				l.sendParticles(Fate.GOLD, c.x, c.y, c.z, 10, 0.5, 0.7, 0.5, 0.02);
				continue;
			}
			if (now % 6 == 0) {
				double a = now * 0.15;
				Vec3 c = p.position().add(0, 0.2 + (now % 40) * 0.04, 0);
				l.sendParticles(Fate.MOTE, c.x + Math.cos(a) * 1.1, c.y, c.z + Math.sin(a) * 1.1, 1, 0, 0, 0, 0);
				l.sendParticles(Fate.MOTE, c.x - Math.cos(a) * 1.1, c.y, c.z - Math.sin(a) * 1.1, 1, 0, 0, 0, 0);
			}
			if (now >= HOP.getOrDefault(en.getKey(), 0L)) {
				HOP.put(en.getKey(), now + Math.max(1, ti("fate_inevitable_hop_ticks")));
				// the most doomed that is not the one it just looked at (the one it just left is next in line)
				int last = LAST.getOrDefault(en.getKey(), -1);
				LivingEntity best = null;
				float bestV = -1;
				for (LivingEntity e : Fate.pursuers(p, 48)) {
					float u = Fate.unluck(e);
					if (u >= v("fate_tier_4") || e.getId() == last) continue;
					if (u > bestV) { bestV = u; best = e; }
				}
				if (best != null) {
					LAST.put(en.getKey(), best.getId());
					Fate.FLICKER_TO.accept(p, best);
					Net.beam(l, p.position().add(0, 1.0, 0), Fate.mid(best), PathType.FATE.color, 1);
				}
			}
		}
	}

	/** Disconnect / death of p: nothing of p's is left running. */
	static void forget(ServerPlayer p) {
		RECK.remove(p.getUUID());
		INEV.remove(p.getUUID());
		HOP.remove(p.getUUID());
		LAST.remove(p.getUUID());
	}

	/** Server stop. */
	static void clearState() {
		for (Map.Entry<Integer, Frozen> en : FROZEN.entrySet()) thaw(en.getKey(), en.getValue());
		FROZEN.clear();
		RECK.clear();
		INEV.clear();
		HOP.clear();
		LAST.clear();
	}
}
