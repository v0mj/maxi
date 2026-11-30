package com.maxi.paths.blood;

import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.paths.SpellProjectile;
import com.maxi.registry.ModEffects;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class BloodSkills {
	public static final int BLOOD = 0xFF2236, DARK = 0x8A0010;

	private BloodSkills() {}

	public static void register() {
		Skills.skill("blood_slash", 10, 14, Pose.SWEEP, 10, BloodSkills::slash);
		Skills.channel("blood_siphon", 0, 60, Pose.PULL, 120, BloodSkills::siphonHold);
		Skills.skill("blood_lance", 14, 24, Pose.THRUST, 10, BloodSkills::lance);
		Skills.skill("blood_shield", 30, 500, Pose.SELF, 16, BloodSkills::shield);
		Skills.skill("blood_bind", 20, 200, Pose.PUSH, 14, BloodSkills::bind);
		Skills.skill("blood_mist", 15, 80, Pose.LEAP, 10, BloodSkills::mist);
		Skills.skill("blood_frenzy", 30, 600, Pose.SELF, 16, BloodSkills::frenzy);
		Skills.skill("blood_hemorrhage", 25, 240, Pose.CHANNEL, 18, BloodSkills::hemorrhage);
		Skills.skill("blood_exsanguinate", 50, 2400, Pose.CHANNEL, 60, BloodSkills::exsanguinate);
		Skills.skill("blood_geyser", 30, 300, Pose.RAISE, 16, BloodSkills::geyser);
		Skills.skill("blood_heartsight", 15, 600, Pose.SELF, 12, BloodSkills::heartsight);
	}

	static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }

	/** Adds bleeding stacks. Bloodless things (undead, golems) ignore it. */
	public static void bleed(LivingEntity t, Entity owner, int stacks, int duration) {
		if (!ModEffects.canBleed(t) || !t.isAlive()) return;
		int max = 3;
		if (owner instanceof ServerPlayer sp && MagicState.get(sp).unlocked.contains("blood_p_bleed")) max = 5;
		MobEffectInstance cur = t.getEffect(ModEffects.BLEEDING);
		int amp = cur == null ? stacks - 1 : Math.min(max, cur.getAmplifier() + stacks);
		int dur = cur == null ? duration : Math.max(duration, cur.getDuration());
		t.addEffect(new MobEffectInstance(ModEffects.BLEEDING, dur, Math.min(max, amp), false, true, true));
	}

	static void gainBlood(ServerPlayer p, MagicData d, float amount) {
		d.blood = Math.min(d.maxBlood(), d.blood + amount);
		d.dirty = true;
	}

	/** Leech Throw: three fat leeches arc out and latch onto whatever they hit. */
	static boolean slash(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 look = Targeting.lookPoint(p, com.maxi.Config.dmg("blood_slash_range")).subtract(p.getEyePosition()).normalize();
		Vec3 side = new Vec3(-look.z, 0, look.x);
		int n = d.unlocked.contains("blood_p_bleed") ? 4 : 3;
		for (int i = 0; i < n; i++) {
			double off = (i - (n - 1) / 2.0) * 0.12;
			Vec3 v = look.add(side.scale(off)).normalize().scale(1.15).add(0, 0.18, 0);
			LeechEntity.throwAt(l, p, p.getEyePosition().add(look.scale(0.6)).add(side.scale(off * 3)).add(0, -0.25, 0), v, power);
		}
		l.playSound(null, p.blockPosition(), SoundEvents.SLIME_JUMP_SMALL, SoundSource.PLAYERS, 1.2f, 0.6f);
		l.playSound(null, p.blockPosition(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1f, 0.6f);
		return true;
	}

	static boolean siphon(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		double range = d.unlocked.contains("blood_p_range") ? 20 : 12;
		List<LivingEntity> bleeding = Targeting.around(p, p.position(), range).stream().filter(t -> t.hasEffect(ModEffects.BLEEDING)).toList();
		if (bleeding.isEmpty()) { MagicServer.tell(p, "msg.maxi.blood.no_bleeding"); return false; }
		boolean leech = d.unlocked.contains("blood_p_leech");
		for (LivingEntity t : bleeding) {
			int amp = t.getEffect(ModEffects.BLEEDING).getAmplifier();
			SpellDamage.hurt(t, p, p, PathType.BLOOD, 1.5f * power);
			gainBlood(p, d, 8 + amp * 4);
			if (leech) p.heal(1.5f);
			Net.beam(l, t.position().add(0, t.getBbHeight() * 0.6, 0), p.position().add(0, 1.1, 0), BLOOD, 1);
		}
		Fx.flash(l, p.position().add(0, 1.1, 0), BLOOD, 2.5f);
		l.playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5f, 1.2f);
		l.playSound(null, p.blockPosition(), SoundEvents.HONEY_DRINK, SoundSource.PLAYERS, 1f, 0.6f);
		return true;
	}

	/** Held: blood keeps streaming out of every bleeding enemy into you. */
	/** Held: streams of blood flow out of every bleeding or leeched creature into you. */
	static boolean siphonHold(ServerPlayer p, MagicData d, float power, int t) {
		if (t % 6 != 0) return true;
		ServerLevel l = p.serverLevel();
		double range = d.unlocked.contains("blood_p_range") ? 20 : 12;
		Set<Integer> leeched = new HashSet<>();
		for (LeechEntity le : l.getEntitiesOfClass(LeechEntity.class, p.getBoundingBox().inflate(range), x -> x.state() == LeechEntity.LATCHED && x.getOwner() == p)) leeched.add(le.host());
		List<LivingEntity> victims = Targeting.around(p, p.position(), range).stream()
				.filter(v -> v.hasEffect(ModEffects.BLEEDING) || leeched.contains(v.getId())).toList();
		if (victims.isEmpty()) { if (t == 0) MagicServer.tell(p, "msg.maxi.blood.no_bleeding"); return false; }
		boolean leech = d.unlocked.contains("blood_p_leech");
		Vec3 me = p.position().add(0, 1.1, 0);
		for (LivingEntity v : victims) {
			SpellDamage.hurt(v, p, p, PathType.BLOOD, (leeched.contains(v.getId()) ? (float) com.maxi.Config.dmg("blood_siphon_tick_leeched") : (float) com.maxi.Config.dmg("blood_siphon_tick")) * power);
			gainBlood(p, d, 5);
			p.heal((float) com.maxi.Config.dmg(leech ? "blood_siphon_heal_per_pulse_leech_passive" : "blood_siphon_heal_per_pulse"));
			Vec3 from = v.position().add(0, v.getBbHeight() * 0.6, 0);
			com.maxi.paths.fluid.FluidFxEntity.spawn(l, 2, com.maxi.paths.fluid.FluidFxEntity.STREAM, from, 8, 0.16f, 0, me.subtract(from), -1);
		}
		if (t % 12 == 0) l.playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.2f, 1.2f);
		return true;
	}

	static boolean lance(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		com.maxi.paths.Familiars.fire(p, SpellProjectile.BLOOD_LANCE, 6, 3.2, (float) com.maxi.Config.dmg("blood_lance") * power, 2);
		l.playSound(null, p.blockPosition(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1f, 0.6f);
		return true;
	}

	/** Leech Carapace: leeches swarm over you as armour; whoever hits you gets one stuck on them. */
	static boolean shield(ServerPlayer p, MagicData d, float power) {
		p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, (int) com.maxi.Config.dmg("blood_shield_absorption_ticks"), power > 1 ? 2 : 1, false, false, true));
		d.carapaceUntil = p.serverLevel().getGameTime() + (int) com.maxi.Config.dmg("blood_shield_duration_ticks");
		ServerLevel l = p.serverLevel();
		Fx.bloodSplash(l, p.position().add(0, 1, 0), 16, 0.2);
		l.playSound(null, p.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.5f, 0.5f);
		return true;
	}

	static boolean bind(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, com.maxi.Config.dmg("blood_bind_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		ServerLevel l = p.serverLevel();
		t.addEffect(new MobEffectInstance(ModEffects.BOUND, (int) ((int) com.maxi.Config.dmg("blood_bind_duration_ticks") * power), 0));
		bleed(t, p, (int) com.maxi.Config.dmg("blood_bind_bleed_stacks"), (int) com.maxi.Config.dmg("blood_bind_bleed_ticks"));
		com.maxi.fx.TetherEntity.link(l, p, t, (int) ((int) com.maxi.Config.dmg("blood_bind_duration_ticks_2") * power));
		Fx.bloodSplash(l, t.position().add(0, t.getBbHeight() * 0.5, 0), 16, 0.2);
		l.playSound(null, t.blockPosition(), SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.PLAYERS, 2f, 0.5f);
		return true;
	}

	static boolean mist(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 f = Targeting.flat(p.getLookAngle());
		p.setDeltaMovement(f.x * 2.2, 0.15, f.z * 2.2);
		p.hurtMarked = true;
		d.mistUntil = now(p) + (int) com.maxi.Config.dmg("blood_mist_duration_ticks");
		Set<Integer> hit = new HashSet<>();
		Scheduler.repeat(0, 1, 9, i -> {
			Vec3 at = p.position().add(0, 0.9, 0);
			for (int k = 0; k < 6; k++)
				Fx.moving(l, Fx.opt(k % 2 == 0 ? ModParticles.BLOOD : ModParticles.GLOW, k % 2 == 0 ? DARK : BLOOD, 0.35f, 18, 0.1f),
						at.add(l.random.nextGaussian() * 0.4, l.random.nextGaussian() * 0.5, l.random.nextGaussian() * 0.4), Vec3.ZERO);
			for (LivingEntity t : Targeting.around(p, at, com.maxi.Config.dmg("blood_mist_radius"))) {
				if (!hit.add(t.getId())) continue;
				SpellDamage.hurt(t, p, p, PathType.BLOOD, (float) com.maxi.Config.dmg("blood_mist") * power);
				bleed(t, p, (int) com.maxi.Config.dmg("blood_mist_bleed_stacks"), (int) com.maxi.Config.dmg("blood_mist_bleed_ticks"));
			}
			return true;
		});
		l.playSound(null, p.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1.5f, 0.6f);
		return true;
	}

	static boolean frenzy(ServerPlayer p, MagicData d, float power) {
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, (int) com.maxi.Config.dmg("blood_frenzy_movement_speed_ticks"), 1, false, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, (int) com.maxi.Config.dmg("blood_frenzy_damage_boost_ticks"), power > 1 ? 1 : 0, false, false, true));
		d.frenzyUntil = now(p) + (int) com.maxi.Config.dmg("blood_frenzy_duration_ticks");
		ServerLevel l = p.serverLevel();
		Fx.burst(l, p.position().add(0, 1, 0), BLOOD, 40, 0.4, 0.4f);
		Fx.bloodSplash(l, p.position().add(0, 1, 0), 20, 0.3);
		l.playSound(null, p.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1f, 1.4f);
		return true;
	}

	/** Burst: every leech you have latched on pops; bleeding creatures burst too. */
	static boolean hemorrhage(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int popped = 0;
		for (LeechEntity le : l.getEntitiesOfClass(LeechEntity.class, p.getBoundingBox().inflate(32), x -> x.getOwner() == p)) {
			le.burst(l, power);
			popped++;
		}
		for (LivingEntity t : Targeting.around(p, p.position(), com.maxi.Config.dmg("blood_hemorrhage_radius")).stream().filter(v -> v.hasEffect(ModEffects.BLEEDING)).toList()) {
			MobEffectInstance e = t.getEffect(ModEffects.BLEEDING);
			float dmg = ((float) com.maxi.Config.dmg("blood_burst_bleed_base") + (e.getAmplifier() + 1) * (float) com.maxi.Config.dmg("blood_burst_bleed_per_stack")) * power;
			t.removeEffect(ModEffects.BLEEDING);
			SpellDamage.hurt(t, p, p, PathType.BLOOD, dmg);
			Fx.bloodSplash(l, t.position().add(0, t.getBbHeight() * 0.55, 0), 16, 0.35);
			popped++;
		}
		if (popped == 0) { MagicServer.tell(p, "msg.maxi.blood.no_bleeding"); return false; }
		return true;
	}

	/** Leech Flood: a tide of leeches pours out of you onto every living thing far around. */
	static boolean exsanguinate(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		List<LivingEntity> victims = Targeting.around(p, p.position(), com.maxi.Config.dmg("blood_exsanguinate_radius")).stream().filter(ModEffects::canBleed).toList();
		if (victims.isEmpty()) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		int i = 0;
		for (LivingEntity t : victims) {
			for (int k = 0; k < 3; k++) {
				int delay = i++ % 20;
				Scheduler.after(1 + delay, () -> {
					if (!t.isAlive()) return;
					Vec3 from = p.position().add(0, 1.4, 0);
					Vec3 to = t.position().add(0, t.getBbHeight() * 0.6, 0);
					Vec3 d2 = to.subtract(from);
					double ticks = Math.max(6, d2.horizontalDistance() / 0.9);
					LeechEntity.throwAt(l, p, from, new Vec3(d2.x / ticks, d2.y / ticks + 0.045 * ticks / 2, d2.z / ticks), power);
				});
			}
		}
		Net.shake(l, p.position(), 30, 0.5f, 30);
		l.playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 3f, 0.6f);
		l.playSound(null, p.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 2f, 0.4f);
		return true;
	}

	/** Leech Nest: the ground under the target splits and leeches leap out at everything nearby. */
	static boolean geyser(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 t = Targeting.lookPoint(p, com.maxi.Config.dmg("blood_geyser_range"));
		BlockPos g = Targeting.ground(l, t.x, t.y, t.z);
		Vec3 base = g == null ? t : Vec3.atBottomCenterOf(g.above());
		com.maxi.paths.earth.EarthSkills.waveRing(l, p, base, 2, 0, 0.35f);
		l.playSound(null, BlockPos.containing(base), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.5f, 0.5f);
		Scheduler.repeat(4, 3, 8, i -> {
			LivingEntity v = Targeting.nearest(p, base, 7);
			Vec3 dir = v == null ? new Vec3(l.random.nextGaussian(), 0, l.random.nextGaussian()).normalize()
					: v.position().add(0, v.getBbHeight() * 0.5, 0).subtract(base).normalize();
			LeechEntity.throwAt(l, p, base.add(0, 0.2, 0), dir.scale(0.6).add(0, 0.55, 0), power);
			Fx.bloodSplash(l, base, 6, 0.25);
			l.playSound(null, BlockPos.containing(base), SoundEvents.SLIME_JUMP_SMALL, SoundSource.PLAYERS, 1f, 0.6f + i * 0.05f);
			return true;
		});
		return true;
	}

	static boolean heartsight(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int n = 0;
		for (LivingEntity t : Targeting.around(p, p.position(), com.maxi.Config.dmg("blood_heartsight_radius"))) {
			if (!ModEffects.canBleed(t)) continue;
			t.addEffect(new MobEffectInstance(MobEffects.GLOWING, (int) com.maxi.Config.dmg("blood_heartsight_glowing_ticks"), 0, false, false));
			n++;
		}
		for (int i = 0; i < 3; i++) Fx.ring(l, p.position().add(0, 1, 0), 1, BLOOD, 40, 0.5f, 0.6 + i * 0.3);
		l.playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 3f, 1f);
		MagicServer.tell(p, "msg.maxi.blood.heartsight", n);
		return true;
	}

	/** Frenzy lifesteal: called after a player deals melee damage. */
	public static void onMeleeHit(ServerPlayer p, LivingEntity target, float dealt) {
		MagicData d = MagicState.get(p);
		if (d.frenzyUntil > now(p)) {
			p.heal(dealt * 0.3f);
			bleed(target, p, 1, 100);
			Fx.bloodSplash(p.serverLevel(), target.position().add(0, target.getBbHeight() * 0.6, 0), 8, 0.2);
		}
		if (d.has(PathType.BLOOD) && target.hasEffect(ModEffects.BLEEDING)) gainBlood(p, d, 2);
	}

	@SuppressWarnings("unused")
	private static double unused() { return Mth.PI; }
}
