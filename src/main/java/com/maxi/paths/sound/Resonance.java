package com.maxi.paths.sound;

import com.maxi.Config;
import com.maxi.Maxi;
import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Resonance Overlord: the resource, the combo, the interruption and the deep resonance that every sound ability shares.
 * Abilities hit through one {@link Cast} per spell, so a target pays out resonance once per cast, however often it is hit.
 */
public final class Resonance {
	private Resonance() {}

	static final int VIOLET = 0xA066FF;
	static final ResourceLocation MOVEMENT = Maxi.id("sound_movement");

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	/** Players with the mastery running (filled by SoundSkills). */
	static final Map<UUID, SoundFxEntity> OVERLORDS = new HashMap<>();
	/** Parry window per player: game time until which Frequency Break catches a blow. */
	private static final Map<UUID, Long> PARRY = new HashMap<>();
	private static final Map<UUID, Combo> COMBO = new HashMap<>();
	private static final Map<LivingEntity, Long> DISRUPT = new WeakHashMap<>();
	private static final Map<LivingEntity, Deep> DEEP = new WeakHashMap<>();

	private static final class Combo { String skill; long tick; int count; }
	private static final class Deep { UUID owner; int stacks; long expire; }

	public static boolean overlord(ServerPlayer p) {
		SoundFxEntity e = OVERLORDS.get(p.getUUID());
		return e != null && e.isAlive() && e.endAt() < 0;
	}

	public static Cast cast(ServerPlayer p, String skill, float power) { return new Cast(p, skill, power); }

	// ---------------------------------------------------------------- passive

	/** Every second: resonance trickles back; at high resonance your steps make no noise and are quicker. */
	public static void passive(ServerPlayer p, MagicData d) {
		AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (!d.has(PathType.SOUND)) {
			if (speed != null && speed.hasModifier(MOVEMENT)) speed.removeModifier(MOVEMENT);
			return;
		}
		d.resonance = Math.min(d.maxResonance(), d.resonance + v("sound_resonance_regen") * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
		if (speed == null) return;
		boolean fast = d.unlocked.contains("sound_p_movement") && d.resonance >= v("sound_movement_threshold") * d.maxResonance();
		if (fast && !speed.hasModifier(MOVEMENT))
			speed.addTransientModifier(new AttributeModifier(MOVEMENT, v("sound_movement_speed"), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		else if (!fast && speed.hasModifier(MOVEMENT)) speed.removeModifier(MOVEMENT);
	}

	// ---------------------------------------------------------------- parry

	/** Frequency Break: for ticks the next blow aimed at p is caught. */
	static void openParry(ServerPlayer p, int ticks) {
		PARRY.put(p.getUUID(), p.serverLevel().getGameTime() + ticks);
	}

	/** false cancels the damage: a blow caught in Frequency Break's window. */
	public static boolean allowDamage(LivingEntity e, DamageSource src, float amount) {
		if (!(e instanceof ServerPlayer p)) return true;
		Long until = PARRY.get(p.getUUID());
		if (until == null) return true;
		ServerLevel l = p.serverLevel();
		if (until < l.getGameTime()) { PARRY.remove(p.getUUID()); return true; }
		Entity direct = src.getDirectEntity(), cause = src.getEntity();
		LivingEntity attacker = cause instanceof LivingEntity le && le != p ? le : null;
		boolean shot = direct instanceof Projectile;
		if (attacker == null && !shot) return true;
		if (attacker != null && SpellDamage.ally(p, attacker)) return true;
		PARRY.remove(p.getUUID());
		if (attacker != null) applyDisrupt(attacker, ti("sound_disrupt_ticks"));
		if (direct instanceof Projectile pr) {
			pr.deflect(ProjectileDeflection.REVERSE, p, p, true);
			pr.setOwner(p);
		}
		MagicData d = MagicState.get(p);
		d.resonance = Math.min(d.maxResonance(), d.resonance + v("sound_break_parry_gain"));
		d.dirty = true;
		MagicServer.tell(p, "msg.maxi.sound.parry");
		Vec3 at = p.position().add(0, 1.2, 0);
		SoundFx.send(l, SoundFx.PARRY, at, 1.4f, attacker != null ? attacker.position().subtract(p.position()).normalize() : Vec3.ZERO);
		l.playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.2f, 1.1f);
		l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5f, 1.6f);
		return false;
	}

	// ---------------------------------------------------------------- disruption

	/** Whether the target is attacking right now (so stopping it is worth the bonus). */
	static boolean attacking(LivingEntity t) {
		if (t instanceof ServerPlayer sp) return sp.isUsingItem() || MagicServer.channelling(sp) || ChargeStance.active(sp);
		if (t instanceof Mob m) {
			LivingEntity tg = m.getTarget();
			if (tg == null) return false;
			if (m.isUsingItem()) return true;
			if (m instanceof Creeper c && c.getSwelling(1f) > 0) return true;
			return m.distanceTo(tg) < 4;
		}
		return false;
	}

	/** Stops the target's attack for ticks: no target, no swing, no bow, a creeper stops swelling, slower on its feet. */
	static void applyDisrupt(LivingEntity t, int ticks) {
		if (!(t.level() instanceof ServerLevel l)) return;
		long now = l.getGameTime();
		Long old = DISRUPT.get(t);
		boolean fresh = old == null || old < now;
		DISRUPT.put(t, Math.max(old == null ? 0 : old, now + ticks));
		if (fresh) {
			if (t instanceof Mob m) {
				m.getNavigation().stop();
				m.setTarget(null);
				m.stopUsingItem();
				if (m instanceof Creeper c) c.setSwellDir(-1);
				m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 1, false, false, true));
			} else if (t instanceof ServerPlayer sp) {
				sp.stopUsingItem();
				sp.resetAttackStrengthTicker();
				MagicServer.stopChannel(sp);
				ChargeStance.interrupt(sp);
			}
			Vec3 head = t.position().add(0, t.getBbHeight(), 0);
			Fx.ring(l, head.add(0, 0.1, 0), 0.5, VIOLET, 10, 0.16f, 0.02);
			Fx.ring(l, head.add(0, 0.35, 0), 0.35, VIOLET, 8, 0.12f, 0.01);
			l.playSound(null, t.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 1f, 0.5f);
		}
	}

	// ---------------------------------------------------------------- server tick

	public static void tick(MinecraftServer server) {
		int tc = server.getTickCount();
		if (!DISRUPT.isEmpty()) {
			for (Map.Entry<LivingEntity, Long> en : new ArrayList<>(DISRUPT.entrySet())) {
				LivingEntity e = en.getKey();
				if (e == null) continue;
				if (!e.isAlive() || en.getValue() < e.level().getGameTime()) { DISRUPT.remove(e); continue; }
				if (e instanceof Mob m) {
					if (m.getTarget() != null) m.setTarget(null);
					m.setAggressive(false);
					if (m.isUsingItem()) m.stopUsingItem();
					if (m instanceof Creeper c) c.setSwellDir(-1);
				}
			}
		}
		if (tc % 10 == 0 && !DEEP.isEmpty()) {
			for (Map.Entry<LivingEntity, Deep> en : new ArrayList<>(DEEP.entrySet())) {
				LivingEntity e = en.getKey();
				if (e == null) continue;
				Deep dp = en.getValue();
				if (!e.isAlive() || dp.expire < e.level().getGameTime()) { DEEP.remove(e); continue; }
				if (dp.stacks >= 3 && e.level() instanceof ServerLevel l) {
					Vec3 mid = e.position().add(0, e.getBbHeight() * 0.5, 0);
					Fx.send(l, Fx.opt(ModParticles.GLOW, VIOLET, 0.14f, 14, 0), mid, 2, e.getBbWidth() * 0.5, 0.01);
				}
			}
		}
		if (tc % 40 == 0) {
			for (Iterator<Map.Entry<UUID, SoundFxEntity>> it = OVERLORDS.entrySet().iterator(); it.hasNext(); ) if (!it.next().getValue().isAlive()) it.remove();
			ServerLevel ow = server.overworld();
			long now = ow.getGameTime();
			COMBO.values().removeIf(c -> now - c.tick > ti("sound_combo_window_ticks") + 40);
			PARRY.entrySet().removeIf(en -> en.getValue() < now);
		}
	}

	private static float deepFactor(LivingEntity t, UUID owner) {
		Deep dp = DEEP.get(t);
		if (dp == null || !owner.equals(dp.owner) || dp.expire < t.level().getGameTime()) return 1f;
		return 1f + dp.stacks * v("sound_deep_per_stack");
	}

	private static void addDeep(LivingEntity t, UUID owner) {
		long now = t.level().getGameTime();
		Deep dp = DEEP.get(t);
		if (dp == null || !owner.equals(dp.owner) || dp.expire < now) { dp = new Deep(); dp.owner = owner; dp.stacks = 0; DEEP.put(t, dp); }
		dp.stacks = Math.min(ti("sound_deep_max_stacks"), dp.stacks + 1);
		dp.expire = now + ti("sound_deep_ticks");
	}

	// ---------------------------------------------------------------- one spell

	/** One spell cast: damage with the power, mastery and deep-resonance factors, and the resonance it pays out. */
	public static final class Cast {
		private final ServerPlayer p;
		private final String skill;
		private final float power;
		private final boolean overlord;
		private final Set<Integer> rewarded = new HashSet<>(), interrupted = new HashSet<>();
		private float gained;
		private boolean started;

		Cast(ServerPlayer p, String skill, float power) {
			this.p = p;
			this.skill = skill;
			this.power = power;
			this.overlord = Resonance.overlord(p);
		}

		public boolean overlord() { return overlord; }

		public boolean hit(LivingEntity t, float dmg) { return hit(t, dmg, false, 0); }

		/** force: the hit always interrupts (for ticks); otherwise it may, by chance. */
		public boolean hit(LivingEntity t, float dmg, boolean force, int ticks) {
			if (!SpellDamage.canHit(p, t)) return false;
			MagicData d = MagicState.get(p);
			boolean was = attacking(t);
			float factor = power * (overlord ? v("sound_overlord_multiplier") : 1f);
			if (d.unlocked.contains("sound_p_deep")) factor *= deepFactor(t, p.getUUID());
			if (!SpellDamage.hurt(t, null, p, PathType.SOUND, dmg * factor)) return false;
			if (d.unlocked.contains("sound_p_deep")) addDeep(t, p.getUUID());
			if (rewarded.add(t.getId())) reward(d);
			float chance = d.unlocked.contains("sound_p_disrupt") ? v("sound_interrupt_chance_disruptive") : v("sound_interrupt_chance");
			if (force || p.getRandom().nextFloat() < chance) interrupt(t, force && ticks > 0 ? ticks : ti("sound_disrupt_ticks"), was, d);
			return true;
		}

		/** Interrupts a target outside a hit (the cage wall). */
		public void disrupt(LivingEntity t, int ticks) {
			interrupt(t, ticks, attacking(t), MagicState.get(p));
		}

		private void interrupt(LivingEntity t, int ticks, boolean wasAttacking, MagicData d) {
			applyDisrupt(t, ticks);
			if (wasAttacking && interrupted.add(t.getId())) {
				d.resonance = Math.min(d.maxResonance(), d.resonance + v("sound_gain_interrupt"));
				d.dirty = true;
				MagicServer.tell(p, "msg.maxi.sound.interrupt");
			}
		}

		private void reward(MagicData d) {
			boolean first = !started;
			float g = first ? v("sound_gain_per_hit") : v("sound_gain_per_extra_target");
			if (d.unlocked.contains("sound_p_feedback")) g += v("sound_feedback_per_hit");
			if (first) {
				started = true;
				ServerLevel l = p.serverLevel();
				long now = l.getGameTime();
				Combo c = COMBO.computeIfAbsent(p.getUUID(), k -> new Combo());
				if (c.count > 0 && !skill.equals(c.skill) && now - c.tick <= ti("sound_combo_window_ticks")) c.count = Math.min(ti("sound_combo_max"), c.count + 1);
				else c.count = 1;
				c.skill = skill;
				c.tick = now;
				if (c.count >= 2) {
					MagicServer.tell(p, "msg.maxi.sound.combo", c.count);
					l.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8f, 0.8f + c.count * 0.2f);
				}
				g += (c.count - 1) * v("sound_gain_combo_step");
			}
			g = Math.min(g, v("sound_gain_cast_cap") - gained);
			if (g <= 0) return;
			gained += g;
			d.resonance = Math.min(d.maxResonance(), d.resonance + g);
			d.dirty = true;
		}
	}
}
