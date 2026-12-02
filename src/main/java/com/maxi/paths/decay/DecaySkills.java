package com.maxi.paths.decay;

import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.*;

import static com.maxi.paths.decay.Decay.ti;
import static com.maxi.paths.decay.Decay.v;

/**
 * The Decay path's spells. Everything is decided here on the server; the client only draws (DecayEntity models, the rot on
 * bodies from Decay's sync, rig clips decay_* named after the skills).
 *   decay_flesh      Flesh Deterioration: held; a stream of rot to the foe you look at, its decay climbing faster the
 *                    longer you hold; let go after decay_flesh_burst_ticks for a finishing burst
 *   decay_ground     Rotting Ground: a patch of rot where you look; foes on it keep rotting
 *   decay_decompose  Decomposition: spends a foe's decay in one burst of damage
 *   decay_roots      Corrupted Roots: black roots burst up and hold the foes there
 *   decay_plague     Plague Cloud: a cloud of rot drifting forward
 *   decay_wave       Entropy Wave: a wave of decay rolling forward, rotting everything it passes
 *   decay_grasp      Withering Grasp: two huge rotting hands rise round a foe and crush it
 *   decay_collapse   Collapse: everything near that is far enough gone bursts, the rot jumping to those beside it
 *   decay_transform  Decay Transformation: for a while rot takes hold faster and everything costs less
 *   decay_final      The Final Decay (mastery): 15 s as entropy itself: a blight round you, every spell stronger
 */
public final class DecaySkills {
	private DecaySkills() {}

	public static void register() {
		Skills.channel("decay_flesh", 8, 60, Pose.RAISE, ti("decay_flesh_max_ticks") > 0 ? ti("decay_flesh_max_ticks") : 140, DecaySkills::flesh);
		Skills.skill("decay_ground", 20, 200, Pose.SLAM, 14, DecaySkills::ground);
		Skills.skill("decay_decompose", 22, 140, Pose.THRUST, 14, DecaySkills::decompose);
		Skills.skill("decay_roots", 24, 280, Pose.RAISE, 16, DecaySkills::roots);
		Skills.skill("decay_plague", 26, 300, Pose.THRUST, 16, DecaySkills::plague);
		Skills.skill("decay_wave", 28, 220, Pose.THRUST, 16, DecaySkills::wave);
		Skills.skill("decay_grasp", 34, 360, Pose.RAISE, 18, DecaySkills::grasp);
		Skills.skill("decay_collapse", 38, 440, Pose.SLAM, 18, DecaySkills::collapse);
		Skills.skill("decay_transform", 35, 1200, Pose.RAISE, 30, DecaySkills::transform);
		Skills.skill("decay_final", 80, 2400, Pose.RAISE, 40, DecaySkills::finalDecay);
	}

	static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) { l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch); }

	static Vec3 ground(ServerLevel l, Vec3 at) {
		BlockPos g = Targeting.ground(l, at.x, at.y + 1, at.z);
		return g == null ? at : new Vec3(at.x, g.getY() + 1.0, at.z);
	}

	static Vec3 mid(LivingEntity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }

	static List<LivingEntity> foes(ServerPlayer p, Vec3 c, double r) {
		List<LivingEntity> out = new ArrayList<>(Targeting.around(p, c, r));
		out.removeIf(e -> e == p || SpellDamage.ally(p, e));
		return out;
	}

	static boolean hurt(ServerPlayer p, LivingEntity e, float dmg) { return SpellDamage.hurt(e, p, p, PathType.DECAY, dmg * Decay.pvp(e)); }

	/** The hand the rot flows from (right hand, a little ahead). */
	public static Vec3 hand(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		return p.getEyePosition().add(look.scale(0.6)).subtract(0, 0.35, 0).add(new Vec3(-look.z, 0, look.x).normalize().scale(0.35));
	}

	/** Rot bursting out of a body: chunks of flesh, dust, a green flash of light. */
	static void burst(ServerLevel l, Vec3 c, float size) {
		l.sendParticles(Decay.FLESH, c.x, c.y, c.z, (int) (10 + size * 10), 0.3 * size, 0.35 * size, 0.3 * size, 0.18);
		l.sendParticles(Decay.ROT, c.x, c.y, c.z, (int) (14 + size * 12), 0.45 * size, 0.45 * size, 0.45 * size, 0);
		l.sendParticles(Fx.opt(ModParticles.TOXIC, 0x7FC93A, 0.4f, 16, 0.02f), c.x, c.y, c.z, (int) (8 + size * 8), 0.4 * size, 0.4 * size, 0.4 * size, 0.06);
		l.sendParticles(Decay.BONE, c.x, c.y, c.z, (int) (4 + size * 4), 0.3, 0.3, 0.3, 0.1);
		sound(l, c, SoundEvents.SLIME_DEATH, 1.2f, 0.5f);
		sound(l, c, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 0.5f * size, 1.5f);
		sound(l, c, SoundEvents.HONEY_BLOCK_BREAK, 1.2f, 0.4f);
	}

	// ---------------------------------------------------------------- transformation and the Final Decay

	private static final Map<UUID, Long> TRANSFORMED = new HashMap<>(), FINAL = new HashMap<>();

	public static boolean transformed(ServerPlayer p) { return TRANSFORMED.getOrDefault(p.getUUID(), 0L) > p.serverLevel().getGameTime(); }
	public static boolean finalDecay(ServerPlayer p) { return FINAL.getOrDefault(p.getUUID(), 0L) > p.serverLevel().getGameTime(); }

	// ---------------------------------------------------------------- Flesh Deterioration (held)

	/** The foe each caster is draining, and since when. */
	private static final Map<UUID, int[]> DRAIN = new HashMap<>();

	static boolean flesh(ServerPlayer p, MagicData d, float power, int t) {
		ServerLevel l = p.serverLevel();
		float range = v("decay_flesh_range");
		if (t == 0) {
			LivingEntity target = Targeting.lookEntity(p, range);
			if (target == null || SpellDamage.ally(p, target) || !SpellDamage.canHit(p, target)) { MagicServer.tell(p, "msg.maxi.decay.no_target"); return false; }
			DRAIN.put(p.getUUID(), new int[]{target.getId(), 0});
			sound(l, p.position(), SoundEvents.SCULK_CATALYST_BLOOM, 1f, 0.5f);
		}
		int[] dr = DRAIN.get(p.getUUID());
		if (dr == null) return false;
		dr[1] = t;
		LivingEntity target = l.getEntity(dr[0]) instanceof LivingEntity le && le.isAlive() ? le : null;
		// broken off: dead, out of reach, out of sight
		if (target == null || target.distanceTo(p) > range + 2 || !p.hasLineOfSight(target)) { endDrain(p, l, false); return false; }
		if (t % 20 == 10 && !MagicServer.upkeep(p, d, PathType.DECAY, v("decay_flesh_upkeep_per_second"))) { MagicServer.tell(p, "msg.maxi.cost.decay"); endDrain(p, l, false); return false; }
		Decay.DRAINED.put(target.getId(), p.getId());
		// the longer it is held, the faster the flesh goes
		float ramp = 1f + Math.min(2f, t / 40f);
		Decay.apply(p, target, v("decay_flesh_rate") * ramp);
		if (t % 10 == 9) Decay.quietHurt(p, target, v("decay_flesh_tick_damage") * power * ramp);
		// the hand gathers rot; bits of the body tear away towards it
		Vec3 h = hand(p), c = mid(target);
		if (t % 2 == 0) l.sendParticles(Fx.opt(ModParticles.TOXIC, 0x7FC93A, 0.16f, 12, -0.01f), h.x, h.y, h.z, 2, 0.08, 0.08, 0.08, 0.01);
		if (t % 3 == 0) l.sendParticles(Decay.SICK, h.x, h.y, h.z, 1, 0.1, 0.1, 0.1, 0);
		if (t % 4 == 0) l.sendParticles(Decay.FLAKES, c.x, c.y, c.z, 3, target.getBbWidth() * 0.4, target.getBbHeight() * 0.3, target.getBbWidth() * 0.4, 0);
		if (t % 10 == 0) {
			sound(l, h, SoundEvents.SCULK_VEIN_PLACE, 0.8f, 0.5f + Math.min(0.6f, t / 200f));
			sound(l, c, SoundEvents.SLIME_SQUISH_SMALL, 0.8f, 0.6f);
		}
		if (t % 20 == 0) sound(l, c, SoundEvents.WARDEN_HEARTBEAT, 0.7f, 0.6f + Math.min(0.6f, t / 120f));
		if (t == ti("decay_flesh_burst_ticks")) { sound(l, h, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.5f, 1.4f); l.sendParticles(Fx.opt(ModParticles.TOXIC, 0x7FC93A, 0.3f, 14, 0f), h.x, h.y, h.z, 10, 0.15, 0.15, 0.15, 0.05); }
		return true;
	}

	/** Called when any channel ends (MagicServer.stopChannel): Flesh Deterioration's finishing burst when held long enough. */
	public static void channelEnded(ServerPlayer p, String skill, int t) {
		if (!skill.equals("decay_flesh")) return;
		endDrain(p, p.serverLevel(), t >= ti("decay_flesh_burst_ticks"));
	}

	private static void endDrain(ServerPlayer p, ServerLevel l, boolean burst) {
		int[] dr = DRAIN.remove(p.getUUID());
		if (dr == null) return;
		Decay.DRAINED.remove(dr[0]);
		if (!burst || !(l.getEntity(dr[0]) instanceof LivingEntity target) || !target.isAlive()) return;
		float power = MagicState.get(p).power(PathType.DECAY);
		hurt(p, target, (v("decay_flesh_burst") + Decay.intensity(target) * v("decay_flesh_burst_per_decay")) * power);
		Decay.apply(p, target, 10);
		burst(l, mid(target), 1.2f);
		Net.beam(l, hand(p), mid(target), PathType.DECAY.color, 1);
		Net.shake(l, mid(target), 6, 0.25f, 4);
	}

	/** Tick the grasping hand closes on its prey: the end of its rise clip (1.6 s, geo/decay_hand). */
	static final int GRASP_CRUSH = 32;

	// ---------------------------------------------------------------- spells

	static boolean ground(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, v("decay_ground_range"));
		Vec3 at = ground(l, t != null && !SpellDamage.ally(p, t) ? t.position() : Targeting.lookPoint(p, v("decay_ground_range")));
		float r = v("decay_ground_radius") * (finalDecay(p) ? 1.5f : 1f);
		DecayEntity e = DecayEntity.spawn(l, DecayEntity.GROUND, p, at, r / 3.5f, ti("decay_ground_ticks"));
		e.power = power;
		BlockState under = l.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
		if (!under.isAir()) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), at.x, at.y + 0.1, at.z, 30, r * 0.5, 0.1, r * 0.5, 0.1);
		l.sendParticles(Decay.ROT, at.x, at.y + 0.2, at.z, 30, r * 0.5, 0.1, r * 0.5, 0);
		sound(l, at, SoundEvents.SCULK_BLOCK_SPREAD, 1.5f, 0.5f);
		sound(l, at, SoundEvents.MUD_BREAK, 1.5f, 0.6f);
		return true;
	}

	static boolean decompose(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, v("decay_decompose_range"));
		if (t == null || SpellDamage.ally(p, t) || Decay.intensity(t) < Decay.CONTAMINATION) { MagicServer.tell(p, "msg.maxi.decay.no_rot"); return false; }
		float spent = Decay.consume(t, 0.6f), had = spent / 0.6f;
		// the Verdict (docs/decay-style.md): a guillotine blade forms above the condemned and falls through it on the same tick
		// the damage lands (its rise clip ends at 0.25 s = 5 ticks); purely visual
		DecayEntity.spawn(l, DecayEntity.VERDICT, p, t.position(), Math.max(0.8f, t.getBbHeight() / 1.8f), 30);
		float dmg = (v("decay_decompose") + had * v("decay_decompose_per_decay")) * power * (finalDecay(p) ? 1.5f : 1f);
		// the body caves in a moment after the hand closes
		Scheduler.after(5, () -> {
			if (!t.isAlive()) return;
			hurt(p, t, dmg);
			burst(l, mid(t), 0.6f + had / 60f);
			Net.shake(l, mid(t), 6, 0.2f + had / 300f, 4);
			Net.shockwave(l, mid(t), 28, Math.min(1f, 0.45f + had / 120f));
			l.sendParticles(com.maxi.fx.Fx.opt(com.maxi.registry.ModParticles.FLASH, 0xC21E1E, 2.6f, 5, 0), mid(t).x, mid(t).y, mid(t).z, 1, 0, 0, 0, 0);
		});
		Net.beam(l, hand(p), mid(t), PathType.DECAY.color, 1);
		Decay.gain(p, spent * 0.15f);
		sound(l, p.position(), SoundEvents.SCULK_CLICKING, 1.2f, 0.6f);
		return true;
	}

	static boolean roots(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, v("decay_roots_range"));
		Vec3 at = ground(l, t != null && !SpellDamage.ally(p, t) ? t.position() : Targeting.lookPoint(p, v("decay_roots_range")));
		float r = v("decay_roots_radius") * (finalDecay(p) ? 1.6f : 1f);
		int life = ti("decay_roots_hold_ticks") + DecayEntity.END + 20;
		// roots break out round every foe there and wind up round its body; with nobody there, they rise and grasp at air
		List<LivingEntity> caught = foes(p, at, r);
		if (caught.isEmpty()) DecayEntity.spawn(l, DecayEntity.ROOTS, p, at, 1f, life).power = power;
		for (LivingEntity o : caught) {
			Vec3 g = ground(l, o.position());
			DecayEntity e = DecayEntity.spawn(l, DecayEntity.ROOTS, p, g, Math.max(0.8f, o.getBbHeight() / 1.8f), life);
			e.power = power;
			e.anchor = o.position();
			e.setTarget(o);
			BlockState under = l.getBlockState(BlockPos.containing(g.x, g.y - 0.5, g.z));
			if (!under.isAir()) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), g.x, g.y + 0.1, g.z, 24, 0.7, 0.1, 0.7, 0.12);
		}
		sound(l, at, SoundEvents.ROOTED_DIRT_BREAK, 2f, 0.5f);
		sound(l, at, SoundEvents.WARDEN_DIG, 0.8f, 1.2f);
		return true;
	}

	static boolean plague(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 dir = Targeting.flat(p.getLookAngle());
		if (dir.lengthSqr() < 1e-4) return false;
		dir = dir.normalize();
		Vec3 at = ground(l, p.position().add(dir.scale(3.2)));
		DecayEntity e = DecayEntity.spawn(l, DecayEntity.CLOUD, p, at, finalDecay(p) ? 1.4f : 1f, ti("decay_plague_ticks"));
		e.velocity = dir.scale(v("decay_plague_speed"));
		e.power = power;
		sound(l, at, SoundEvents.BREEZE_INHALE, 1.2f, 0.5f);
		sound(l, at, SoundEvents.SCULK_CATALYST_BLOOM, 1.4f, 0.6f);
		return true;
	}

	static boolean wave(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 dir = Targeting.flat(p.getLookAngle());
		if (dir.lengthSqr() < 1e-4) return false;
		dir = dir.normalize();
		Vec3 at = ground(l, p.position().add(dir.scale(1)));
		int life = (int) (v("decay_wave_length") / 0.7f) + DecayEntity.END;
		DecayEntity e = DecayEntity.spawn(l, DecayEntity.WAVE, p, at, finalDecay(p) ? 1.4f : 1f, life);
		e.velocity = dir.scale(0.7);
		e.power = power;
		sound(l, at, SoundEvents.WARDEN_SONIC_CHARGE, 0.8f, 0.6f);
		sound(l, at, SoundEvents.SCULK_BLOCK_SPREAD, 2f, 0.4f);
		return true;
	}

	static boolean grasp(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, v("decay_grasp_range"));
		if (t == null || SpellDamage.ally(p, t)) { MagicServer.tell(p, "msg.maxi.decay.no_target"); return false; }
		Vec3 at = ground(l, t.position());
		DecayEntity e = DecayEntity.spawn(l, DecayEntity.HAND, p, at, Math.max(1f, t.getBbWidth() * 1.3f), ti("decay_grasp_hold_ticks") + GRASP_CRUSH + DecayEntity.END);
		e.setYRot(p.getYRot());
		e.yRotO = e.getYRot();
		e.setTarget(t);
		e.power = power;
		BlockState under = l.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
		if (!under.isAir()) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), at.x, at.y + 0.1, at.z, 40, 1.2, 0.2, 1.2, 0.2);
		sound(l, at, SoundEvents.ROOTED_DIRT_BREAK, 2f, 0.5f);
		return true;
	}

	static boolean collapse(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		List<LivingEntity> gone = foes(p, p.position(), v("decay_collapse_radius"));
		gone.removeIf(e -> Decay.intensity(e) < v("decay_collapse_min_decay"));
		if (gone.isEmpty()) { MagicServer.tell(p, "msg.maxi.decay.no_rot"); return false; }
		gone.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		sound(l, p.position(), SoundEvents.SCULK_SHRIEKER_SHRIEK, 1f, 0.5f);
		// one body after another, nearest first
		for (int i = 0; i < gone.size(); i++) {
			LivingEntity e = gone.get(i);
			Scheduler.after(4 + i * 3, () -> {
				if (!e.isAlive()) return;
				float had = Decay.consume(e, 1f);
				hurt(p, e, (v("decay_collapse") + had * v("decay_collapse_per_decay")) * power * (finalDecay(p) ? 1.5f : 1f));
				burst(l, mid(e), 1f + had / 80f);
				Net.shake(l, mid(e), 8, 0.3f, 4);
				for (LivingEntity o : foes(p, mid(e), v("decay_spread_radius")))
					if (o != e && Decay.apply(p, o, v("decay_collapse_spread"))) Net.beam(l, mid(e), mid(o), PathType.DECAY.color, 3);
			});
		}
		return true;
	}

	static boolean transform(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int life = ti("decay_transform_ticks");
		TRANSFORMED.put(p.getUUID(), l.getGameTime() + life);
		Net.pose(p, Pose.RAISE.ordinal(), 30, "decay_transform");
		Vec3 c = p.position().add(0, 1.1, 0);
		l.sendParticles(Decay.FLESH, c.x, c.y, c.z, 20, 0.4, 0.6, 0.4, 0.1);
		l.sendParticles(Decay.ROT, c.x, c.y, c.z, 30, 0.6, 0.8, 0.6, 0);
		l.sendParticles(Fx.opt(ModParticles.TOXIC, 0x7FC93A, 0.35f, 24, -0.02f), c.x, c.y, c.z, 20, 0.5, 0.8, 0.5, 0.04);
		sound(l, c, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1.2f, 0.6f);
		sound(l, c, SoundEvents.SCULK_CATALYST_BLOOM, 1.5f, 0.5f);
		Decay.updateLook(p, d);
		Scheduler.after(life + 1, () -> { if (p.isAlive()) Decay.updateLook(p, MagicState.get(p)); });
		return true;
	}

	static boolean finalDecay(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int life = ti(d.unlocked.contains("decay_p_transform") ? "decay_final_ticks_enhanced" : "decay_final_ticks");
		long until = l.getGameTime() + life;
		FINAL.put(p.getUUID(), until);
		// two seconds of the body coming apart, then the blight bursts out round it
		Net.pose(p, Pose.RAISE.ordinal(), 40, "decay_final");
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 36, 4, false, false, false));
		sound(l, p.position(), SoundEvents.WARDEN_HEARTBEAT, 2f, 0.5f);
		sound(l, p.position(), SoundEvents.ZOMBIE_VILLAGER_CURE, 1.2f, 0.5f);
		Scheduler.repeat(0, 4, 9, i -> {
			if (!p.isAlive()) return false;
			Vec3 c = p.position().add(0, 1.1, 0);
			l.sendParticles(Decay.FLESH, c.x, c.y, c.z, 4, 0.3, 0.5, 0.3, 0.06);
			l.sendParticles(Fx.opt(ModParticles.TOXIC, 0x7FC93A, 0.3f, 18, -0.03f), c.x, c.y, c.z, 6, 0.4, 0.6, 0.4, 0.03);
			if (i % 2 == 0) sound(l, c, SoundEvents.SLIME_SQUISH, 0.8f, 0.5f + i * 0.04f);
			return true;
		});
		Decay.updateLook(p, d);
		Scheduler.after(36, () -> {
			if (!p.isAlive()) return;
			Vec3 at = ground(l, p.position());
			DecayEntity e = DecayEntity.spawn(l, DecayEntity.BLIGHT, p, at, 1f, life - 36);
			e.power = power;
			float r = v("decay_final_radius");
			for (LivingEntity o : foes(p, at, r)) { Decay.apply(p, o, 20); SpellDamage.knock(o, at, 0.6, 0.3); }
			burst(l, at.add(0, 1, 0), 2f);
			l.sendParticles(Decay.ROT, at.x, at.y + 0.3, at.z, 40, r * 0.4, 0.2, r * 0.4, 0.02);
			sound(l, at, SoundEvents.WARDEN_ROAR, 1f, 0.6f);
			sound(l, at, SoundEvents.SCULK_SHRIEKER_SHRIEK, 1.5f, 0.4f);
			Net.shake(l, at, 20, 0.6f, 12);
		});
		Scheduler.after(life + 1, () -> { if (p.isAlive()) Decay.updateLook(p, MagicState.get(p)); });
		return true;
	}

	// ---------------------------------------------------------------- lasting effects

	static void tickEffect(ServerLevel l, DecayEntity e, ServerPlayer p) {
		int t = e.tickCount;
		switch (e.kind()) {
			case DecayEntity.GROUND -> {
				float r = 3.5f * e.size();
				if (t % 10 == 0 && !e.ending()) for (LivingEntity o : foes(p, e.position(), r)) if (o.onGround() || o.getY() - e.getY() < 1) Decay.apply(p, o, v("decay_ground_rate"));
				if (t % 4 == 0) {
					double a = l.random.nextDouble() * Math.PI * 2, d = Math.sqrt(l.random.nextDouble()) * r;
					l.sendParticles(Decay.SICK, e.getX() + Math.cos(a) * d, e.getY() + 0.2, e.getZ() + Math.sin(a) * d, 1, 0.05, 0.3, 0.05, 0);
					l.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, e.getX() + Math.cos(a) * d, e.getY() + 0.3, e.getZ() + Math.sin(a) * d, 0, 0, 0.04, 0, 1);
				}
				if (t % 30 == 0) sound(l, e.position(), SoundEvents.MUD_STEP, 1f, 0.5f);
			}
			case DecayEntity.ROOTS -> {
				if (!(e.target() instanceof LivingEntity o)) return;
				if (!o.isAlive()) { e.close(); return; }
				if (!e.ending()) {
					// held where the roots caught it, whatever it tries
					if (o.position().distanceToSqr(e.anchor) > 0.09) { if (o instanceof ServerPlayer sp) sp.teleportTo(e.anchor.x, o.getY(), e.anchor.z); else o.setPos(e.anchor.x, o.getY(), e.anchor.z); }
					o.setDeltaMovement(0, Math.min(0, o.getDeltaMovement().y), 0);
					o.hurtMarked = true;
					o.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 4, 6, false, false, false));
				}
				// the roots reach the body and bite (0.6 s into their rise), then tighten once a second (the loop's squeeze)
				if (t == 12) {
					hurt(p, o, v("decay_roots") * e.power);
					Decay.apply(p, o, v("decay_roots_decay"));
					Vec3 c = mid(o);
					l.sendParticles(Decay.FLESH, c.x, c.y, c.z, 8, 0.25, 0.4, 0.25, 0.08);
					sound(l, c, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.6f, 0.5f);
				}
				if (t >= 22 && (t - 22) % 20 == 0 && !e.ending()) {
					Decay.quietHurt(p, o, v("decay_roots") * 0.35f * e.power);
					Decay.apply(p, o, 3);
					sound(l, mid(o), SoundEvents.ROOTED_DIRT_STEP, 1f, 0.5f);
					sound(l, mid(o), SoundEvents.BONE_BLOCK_HIT, 0.5f, 0.6f);
				}
			}
			case DecayEntity.CLOUD -> {
				e.setPos(e.position().add(e.velocity));
				float r = v("decay_plague_radius") * e.size();
				if (t % 10 == 0 && !e.ending()) for (LivingEntity o : foes(p, e.position().add(0, 1, 0), r)) Decay.apply(p, o, v("decay_plague_rate"));
				if (t % 2 == 0) {
					l.sendParticles(Decay.SICK, e.getX(), e.getY() + 1.2, e.getZ(), 3, r * 0.4, 0.6, r * 0.4, 0);
					l.sendParticles(Decay.FLAKES, e.getX(), e.getY() + 1.6, e.getZ(), 1, r * 0.4, 0.4, r * 0.4, 0);
				}
				if (t % 25 == 0) sound(l, e.position(), SoundEvents.BREEZE_IDLE_GROUND, 0.6f, 0.4f);
			}
			case DecayEntity.WAVE -> {
				if (!e.ending()) e.setPos(ground(l, e.position().add(e.velocity)));
				else return;
				Vec3 side = new Vec3(-e.velocity.z, 0, e.velocity.x).normalize();
				float half = 1.4f + Math.min(2.2f, t * 0.12f) * e.size();
				for (LivingEntity o : foes(p, e.position(), half + 1)) {
					if (!e.hit.add(o.getId())) continue;
					double lat = Math.abs(o.position().subtract(e.position()).dot(side));
					if (lat > half + o.getBbWidth()) { e.hit.remove(o.getId()); continue; }
					hurt(p, o, v("decay_wave") * e.power);
					Decay.apply(p, o, v("decay_wave_decay"));
					SpellDamage.knock(o, e.position().subtract(e.velocity.scale(3)), 0.35, 0.15);
				}
				for (int k = -2; k <= 2; k++) {
					Vec3 at = e.position().add(side.scale(k * half / 2));
					l.sendParticles(Decay.ROT, at.x, at.y + 0.3, at.z, 2, 0.2, 0.2, 0.2, 0);
					if (k % 2 == 0) l.sendParticles(Decay.FLAKES, at.x, at.y + 0.8, at.z, 1, 0.2, 0.3, 0.2, 0);
				}
				if (t % 4 == 0) sound(l, e.position(), SoundEvents.SCULK_VEIN_BREAK, 0.9f, 0.5f);
			}
			case DecayEntity.HAND -> {
				if (!(e.target() instanceof LivingEntity o) || !o.isAlive()) { e.close(); return; }
				int crush = GRASP_CRUSH, hold = ti("decay_grasp_hold_ticks");
				if (t < 18 && t % 3 == 0) {
					// the ground cracks and heaves before anything shows
					BlockState under = l.getBlockState(BlockPos.containing(e.anchor.x, e.anchor.y - 0.5, e.anchor.z));
					if (!under.isAir()) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), e.anchor.x, e.anchor.y + 0.1, e.anchor.z, 8, 0.9, 0.05, 0.9, 0.1);
					if (t % 6 == 0) sound(l, e.anchor, SoundEvents.ROOTED_DIRT_BREAK, 1.2f, 0.45f);
				}
				if (t == 12) sound(l, e.anchor, SoundEvents.WARDEN_EMERGE, 1f, 1.1f);
				if (t < crush + hold) {
					// held in the closing fingers, lifted a little
					Vec3 at = e.anchor.add(0, t < crush ? 0 : Math.min(0.6, (t - crush) * 0.05), 0);
					if (o instanceof ServerPlayer sp) sp.teleportTo(at.x, at.y, at.z); else o.setPos(at.x, at.y, at.z);
					o.setDeltaMovement(Vec3.ZERO);
					o.hurtMarked = true;
				}
				if (t == crush) {
					hurt(p, o, v("decay_grasp") * e.power * (finalDecay(p) ? 1.5f : 1f));
					Decay.apply(p, o, v("decay_grasp_decay"));
					burst(l, mid(o), 1.1f);
					sound(l, mid(o), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 1f, 0.6f);
					sound(l, mid(o), SoundEvents.SKELETON_HURT, 1f, 0.5f);
					Net.shake(l, mid(o), 10, 0.4f, 6);
				}
				if (t > crush && t < crush + hold && t % 8 == 0) { Decay.apply(p, o, 4); sound(l, mid(o), SoundEvents.BONE_BLOCK_HIT, 0.8f, 0.5f); }
				if (t == crush + hold) e.close();
			}
			case DecayEntity.BLIGHT -> {
				// the blight follows its walker; everything near rots
				e.setPos(ground(l, p.position()));
				float r = v("decay_final_radius");
				if (t % 10 == 0 && !e.ending()) for (LivingEntity o : foes(p, e.position(), r)) Decay.apply(p, o, v("decay_final_rate"));
				if (t % 2 == 0) {
					double a = l.random.nextDouble() * Math.PI * 2, d = Math.sqrt(l.random.nextDouble()) * r;
					l.sendParticles(Decay.ROT, e.getX() + Math.cos(a) * d, e.getY() + 0.15, e.getZ() + Math.sin(a) * d, 1, 0.05, 0.05, 0.05, 0);
					l.sendParticles(Fx.opt(ModParticles.TOXIC, 0x7FC93A, 0.2f, 30, -0.015f), e.getX() + Math.cos(a) * d * 0.5, e.getY() + 0.3, e.getZ() + Math.sin(a) * d * 0.5, 1, 0.05, 0.05, 0.05, 0.01);
				}
				if (t % 40 == 0) sound(l, e.position(), SoundEvents.SCULK_CATALYST_BLOOM, 0.7f, 0.5f);
			}
			default -> {}
		}
	}
}
