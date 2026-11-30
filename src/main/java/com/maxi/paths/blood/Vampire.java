package com.maxi.paths.blood;

import com.maxi.Config;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.registry.ModEffects;
import com.maxi.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Blood: the vampire lord. A blood scythe with a three-blow combo (the third throws a blood wave),
 * five spells (bat swarm, blood drain, blood moon, blood chains, night cloak), the mastery Vampire
 * Lord and two secret scrolls (servants of the night, blood rain). Every hit drinks a little life.
 * Visuals: NightEntity (Blockbench models) + BloodFx events.
 */
public final class Vampire {
	private Vampire() {}

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	public static void register() {
		Skills.skill("blood_bats", 12, 100, Pose.LEAP, 10, Vampire::bats);
		Skills.channel("blood_drain", 6, 160, Pose.PULL, 80, Vampire::drain);
		Skills.skill("blood_moon", 35, 600, Pose.RAISE, 16, Vampire::moon);
		Skills.skill("blood_chains", 20, 220, Pose.PULL, 14, Vampire::chains);
		Skills.skill("blood_cloak", 20, 360, Pose.SELF, 12, Vampire::cloak);
		Skills.skill("blood_lord", 70, 2400, Pose.RAISE, 24, Vampire::lord);
		Skills.skill("blood_servants", 40, 900, Pose.RAISE, 16, Vampire::servants);
		Skills.skill("blood_rain", 35, 600, Pose.RAISE, 16, Vampire::rain);
	}

	static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
		l.playSound(null, BlockPos.containing(at), s, SoundSource.PLAYERS, vol, pitch);
	}

	static boolean friend(ServerPlayer p, LivingEntity e) { return e == p || SpellDamage.ally(p, e); }

	static List<LivingEntity> foes(ServerPlayer p, Vec3 c, double r) {
		List<LivingEntity> out = new ArrayList<>(Targeting.around(p, c, r));
		out.removeIf(e -> friend(p, e));
		return out;
	}

	static Vec3 ground(ServerLevel l, Vec3 at) {
		BlockPos g = Targeting.ground(l, at.x, at.y + 1, at.z);
		return g == null ? at : new Vec3(at.x, g.getY() + 1.0, at.z);
	}

	static Vec3 mid(LivingEntity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }

	// ---------------------------------------------------------------- lasting states

	/** Game time until which each state lasts, per player. */
	private static final Map<UUID, Long> MOON = new HashMap<>(), CLOAK = new HashMap<>(), LORD = new HashMap<>();

	static boolean active(Map<UUID, Long> m, ServerPlayer p) { return m.getOrDefault(p.getUUID(), 0L) > p.serverLevel().getGameTime(); }

	public static boolean isLord(ServerPlayer p) { return active(LORD, p); }

	/**
	 * Every vampire hit goes through here: the night cloak's critical blow, the blood moon's healing and
	 * bleeding, and the life drunk from every hit (double for the vampire lord). Returns whether it hit.
	 */
	static boolean bite(ServerPlayer p, LivingEntity v, Entity direct, float dmg, float drain) {
		MagicData d = MagicState.get(p);
		ServerLevel l = p.serverLevel();
		boolean crit = direct == p && active(CLOAK, p);
		if (crit) {
			dmg *= d.unlocked.contains("blood_p_crit") ? v("blood_crit_upgraded") : v("blood_crit_multiplier");
			CLOAK.remove(p.getUUID());
			p.removeEffect(MobEffects.INVISIBILITY);
			BloodFx.mist(l, mid(v), 1.2f);
			sound(l, v.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.2f, 0.7f);
			sound(l, v.position(), SoundEvents.PHANTOM_BITE, 1.2f, 0.6f);
		}
		if (!SpellDamage.hurt(v, direct, p, PathType.BLOOD, dmg)) return false;
		boolean moon = active(MOON, p);
		if (moon) drain += v("blood_moon_heal");
		if (active(LORD, p)) drain *= 2;
		if (d.unlocked.contains("blood_p_leech")) drain *= 1.5f;
		if (ModEffects.canBleed(v)) {
			p.heal(dmg * drain);
			d.blood = Math.min(d.maxBlood(), d.blood + v("blood_gain_per_hit"));
			d.dirty = true;
			Blood.bleed(v, p, moon || crit ? 2 : 1, 100);
			BloodFx.drain(l, p.position().add(0, 1, 0), 0.4f + drain);
		}
		BloodFx.splash(l, mid(v), crit ? 1.4f : 0.6f);
		return true;
	}

	// ---------------------------------------------------------------- scythe

	public static boolean giveScythe(ServerPlayer p) {
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(ModItems.BLOOD_SCYTHE)) inv.setItem(i, ItemStack.EMPTY);
		ItemStack held = p.getMainHandItem();
		if (!held.isEmpty()) {
			ItemStack copy = held.copy();
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			if (!inv.add(copy)) { p.setItemInHand(InteractionHand.MAIN_HAND, copy); return false; }
		}
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BLOOD_SCYTHE));
		BloodFx.mist(p.serverLevel(), p.position().add(0, 1, 0), 0.8f);
		sound(p.serverLevel(), p.position(), SoundEvents.SOUL_ESCAPE.value(), 1.2f, 0.6f);
		return true;
	}

	static boolean hasScythe(ServerPlayer p) {
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(ModItems.BLOOD_SCYTHE)) return true;
		return false;
	}

	/** Marks every scythe the player carries as grown (the vampire lord's) or normal; the renderer scales it. */
	static void growScythe(ServerPlayer p, boolean grown) {
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.is(ModItems.BLOOD_SCYTHE)) continue;
			if (grown) s.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(1));
			else s.remove(DataComponents.CUSTOM_MODEL_DATA);
		}
	}

	private static final Map<UUID, Long> SWING_READY = new HashMap<>(), COMBO_AT = new HashMap<>();
	private static final Map<UUID, Integer> COMBO = new HashMap<>();

	/** One blow of the three-hit combo: a wide swing, the swing back, then a blood wave thrown forward. */
	public static void swing(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.BLOOD) || !p.getMainHandItem().is(ModItems.BLOOD_SCYTHE) || p.isSpectator()) return;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		if (SWING_READY.getOrDefault(p.getUUID(), 0L) > now) return;
		int step = now - COMBO_AT.getOrDefault(p.getUUID(), 0L) > 30 ? 0 : COMBO.getOrDefault(p.getUUID(), 0);
		COMBO.put(p.getUUID(), (step + 1) % 3);
		COMBO_AT.put(p.getUUID(), now);
		SWING_READY.put(p.getUUID(), now + (step == 2 ? 17 : 12));
		Net.pose(p, (step == 2 ? Pose.THRUST : Pose.SWEEP).ordinal(), step == 2 ? 18 : 14, "blood_m1_" + step);
		boolean lord = active(LORD, p);
		float power = d.power(PathType.BLOOD) * (lord ? v("blood_lord_multiplier") : 1f);
		float reach = lord ? 4.6f : 3.6f;
		// the blow lands when the clip's blade crosses the front (player_animations/scythe.json): tick 5 of 14, tick 6 of 18
		Scheduler.after(step == 2 ? 6 : 5, () -> {
			if (!p.isAlive()) return;
			Vec3 fwd = Targeting.flat(p.getLookAngle());
			if (step < 2) {
				// the arc of the blade, drawn round you
				boolean any = false;
				for (LivingEntity v : foes(p, p.position().add(0, 1, 0), reach)) {
					Vec3 to = Targeting.flat(v.position().subtract(p.position()));
					if (to.lengthSqr() > 0.01 && to.normalize().dot(fwd) < -0.15) continue;
					any |= bite(p, v, p, v("blood_m1") * power, v("blood_m1_drain"));
					SpellDamage.knock(v, p.position(), 0.35, 0.15);
				}
				if (any) Net.scytheHit(p);
				sound(l, p.position(), any ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.PLAYER_ATTACK_NODAMAGE, 1f, 0.6f + step * 0.15f);
				sound(l, p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.5f, 1.6f);
			} else {
				boolean big = d.unlocked.contains("blood_p_wave");
				NightEntity w = NightEntity.spawn(l, NightEntity.WAVE, p, p.getEyePosition().subtract(0, 0.5, 0).add(fwd.scale(0.8)), (big ? 1.5f : 1.1f) * (lord ? 1.3f : 1f), 22);
				w.velocity = Targeting.flat(p.getLookAngle()).scale(v("blood_wave_speed")).add(0, p.getLookAngle().y * 0.4, 0);
				w.power = power;
				sound(l, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.5f);
				sound(l, p.position(), SoundEvents.WITHER_SHOOT, 0.5f, 1.5f);
			}
		});
	}

	/** A plain melee hit (no scythe): under the blood moon it still drinks and bleeds. */
	public static void onMeleeHit(ServerPlayer p, LivingEntity target, float dealt) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.BLOOD) || !ModEffects.canBleed(target)) return;
		if (active(MOON, p)) { p.heal(dealt * v("blood_moon_heal")); Blood.bleed(target, p, 1, 100); }
		d.blood = Math.min(d.maxBlood(), d.blood + 1);
		d.dirty = true;
	}

	// ---------------------------------------------------------------- spells

	/** Bat swarm: you burst into bats, dash forward and bite everything in the way. */
	static boolean bats(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int ticks = ti("blood_bats_ticks");
		Vec3 dir = p.getLookAngle();
		dir = new Vec3(dir.x, Math.max(-0.2, Math.min(0.35, dir.y)), dir.z).normalize();
		p.setDeltaMovement(dir.scale(v("blood_bats_speed")));
		p.hurtMarked = true;
		p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks + 6, 0, false, false, false));
		d.mistUntil = l.getGameTime() + ticks;
		NightEntity s = NightEntity.spawn(l, NightEntity.BATS, p, p.position(), 1f, ticks + 9);
		s.follow = true;
		s.power = power;
		s.velocity = dir;
		BloodFx.mist(l, p.position().add(0, 1, 0), 1f);
		sound(l, p.position(), SoundEvents.BAT_TAKEOFF, 1.5f, 0.8f);
		sound(l, p.position(), SoundEvents.PHANTOM_FLAP, 1.2f, 1.2f);
		return true;
	}

	private static final Map<UUID, Integer> DRAINING = new HashMap<>(), STREAMS = new HashMap<>();

	/** Blood drain (held): a stream of blood flows from the foe you look at into your hand and heals you. */
	static boolean drain(ServerPlayer p, MagicData d, float power, int t) {
		ServerLevel l = p.serverLevel();
		float range = v("blood_drain_range");
		Entity cur = t == 0 ? null : l.getEntity(DRAINING.getOrDefault(p.getUUID(), -1));
		LivingEntity v = cur instanceof LivingEntity le ? le : null;
		if (v == null || !v.isAlive() || v.distanceTo(p) > range + 2) {
			LivingEntity look = Targeting.lookEntity(p, range);
			if (look == null || friend(p, look)) { DRAINING.remove(p.getUUID()); return t < 10; } // a moment to find a target
			v = look;
			DRAINING.put(p.getUUID(), v.getId());
			sound(l, v.position(), SoundEvents.HONEY_DRINK, 1f, 0.5f);
		}
		float yaw = p.yBodyRot * ((float) Math.PI / 180f);
		Vec3 hand = p.position().add(0, 1.3, 0).add(new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)).scale(0.7)).add(new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)).scale(0.3));
		NightEntity s = l.getEntity(STREAMS.getOrDefault(p.getUUID(), -1)) instanceof NightEntity ne && ne.isAlive() ? ne : null;
		if (s == null) {
			s = NightEntity.spawn(l, NightEntity.STREAM, p, hand, 1f, 6);
			s.setYRot(0); s.yRotO = 0;
			STREAMS.put(p.getUUID(), s.getId());
		}
		s.setTarget(v);
		s.setPos(hand);
		s.setLife(s.tickCount + 4);
		if (t % 10 == 0) {
			if (bite(p, v, null, v("blood_drain_tick") * power, 0)) {
				p.heal(v("blood_drain_heal") * power * (active(LORD, p) ? 2 : 1));
				v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 1, false, false));
				BloodFx.drain(l, hand, 0.8f);
			}
			sound(l, p.position(), SoundEvents.HONEY_DRINK, 0.8f, 0.6f + l.random.nextFloat() * 0.2f);
		}
		if (t % 16 == 0) sound(l, v.position(), SoundEvents.WARDEN_HEARTBEAT, 0.9f, 1.6f);
		return true;
	}

	/** Blood moon: a red moon above you; for 10 s every hit heals you and makes foes bleed. */
	static boolean moon(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int ticks = ti("blood_moon_ticks");
		MOON.put(p.getUUID(), l.getGameTime() + ticks);
		NightEntity m = NightEntity.spawn(l, NightEntity.MOON, p, p.position().add(0, 7, 0), 1f, ticks);
		m.follow = true;
		m.offset = new Vec3(0, 7, 0);
		BloodFx.drain(l, p.position().add(0, 1, 0), 1.5f);
		Net.shake(l, p.position(), 16, 0.15f, 10);
		sound(l, p.position(), SoundEvents.BELL_RESONATE, 2f, 0.5f);
		sound(l, p.position(), SoundEvents.WITHER_AMBIENT, 0.7f, 0.5f);
		return true;
	}

	/** Blood chains: chains of blood burst from the ground under foes round the spot you look at and drag them to you. */
	static boolean chains(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 c = ground(l, Targeting.lookPoint(p, v("blood_chains_range")));
		List<LivingEntity> fs = foes(p, c, v("blood_chains_radius"));
		fs.sort(Comparator.comparingDouble(e -> e.distanceToSqr(c)));
		for (LivingEntity f : fs.subList(0, Math.min(6, fs.size()))) {
			NightEntity ch = NightEntity.spawn(l, NightEntity.CHAINS, p, ground(l, f.position()), Math.max(1f, f.getBbWidth() * 1.6f), 24);
			ch.setTarget(f);
			ch.setYRot(0); ch.yRotO = 0;
			ch.power = power;
			bite(p, f, ch, v("blood_chains") * power, 0.1f);
			BloodFx.splash(l, f.position().add(0, 0.2, 0), 0.8f);
		}
		if (fs.isEmpty()) { NightEntity.spawn(l, NightEntity.CHAINS, p, c, 1f, 20); BloodFx.splash(l, c, 0.8f); }
		Net.shake(l, c, 16, 0.2f, 6);
		sound(l, c, SoundEvents.CHAIN_BREAK, 2f, 0.6f);
		sound(l, c, SoundEvents.CHAIN_PLACE, 2f, 0.5f);
		return true;
	}

	/** Night cloak: bat wings fold round you, you vanish for a few seconds and your next blow is critical. */
	static boolean cloak(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int ticks = ti("blood_cloak_ticks");
		CLOAK.put(p.getUUID(), l.getGameTime() + ticks + 60);
		Scheduler.after(9, () -> {
			if (!p.isAlive()) return;
			p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks, 0, false, false, true));
			p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 1, false, false, true));
			BloodFx.mist(l, p.position().add(0, 1, 0), 1.4f);
			sound(l, p.position(), SoundEvents.BAT_TAKEOFF, 1.2f, 0.6f);
		});
		NightEntity c = NightEntity.spawn(l, NightEntity.CLOAK, p, p.position(), 1f, 16);
		c.follow = true;
		for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24))) if (m.getTarget() == p) m.setTarget(null);
		sound(l, p.position(), SoundEvents.PHANTOM_FLAP, 1.5f, 0.6f);
		sound(l, p.position(), SoundEvents.ELYTRA_FLYING, 0.4f, 1.6f);
		return true;
	}

	/** Vampire Lord (mastery): great bat wings, you fly, the scythe grows and drinks twice as much. */
	static boolean lord(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int ticks = ti("blood_lord_ticks");
		LORD.put(p.getUUID(), l.getGameTime() + ticks);
		NightEntity w = NightEntity.spawn(l, NightEntity.WINGS, p, p.position(), 1f, ticks);
		w.follow = true;
		growScythe(p, true);
		if (!p.isCreative() && !p.isSpectator()) { p.getAbilities().mayfly = true; p.onUpdateAbilities(); }
		p.setDeltaMovement(p.getDeltaMovement().add(0, 0.8, 0));
		p.hurtMarked = true;
		BloodFx.mist(l, p.position().add(0, 1, 0), 2f);
		BloodFx.drain(l, p.position().add(0, 1, 0), 2f);
		Net.shake(l, p.position(), 24, 0.4f, 16);
		sound(l, p.position(), SoundEvents.ENDER_DRAGON_FLAP, 2f, 0.7f);
		sound(l, p.position(), SoundEvents.WITHER_SPAWN, 0.5f, 1.4f);
		return true;
	}

	/** Servants of the night (secret): two winged shadow vampires fight for you for 30 s and drink life for you. */
	static boolean servants(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		for (int i = 0; i < 2; i++) {
			Vec3 side = new Vec3(-p.getLookAngle().z, 0, p.getLookAngle().x).normalize().scale(i == 0 ? 1.6 : -1.6);
			Vec3 at = p.position().add(side).add(0, 1.2, 0);
			NightEntity s = NightEntity.spawn(l, NightEntity.SERVANT, p, at, 1f, ti("blood_servants_ticks"));
			s.power = power;
			s.nextStrike = 10 + i * 6;
			BloodFx.mist(l, at.add(0, 0.6, 0), 1.2f);
		}
		sound(l, p.position(), SoundEvents.EVOKER_PREPARE_SUMMON, 1.5f, 0.7f);
		sound(l, p.position(), SoundEvents.BAT_TAKEOFF, 1.5f, 0.5f);
		return true;
	}

	/** Blood rain (secret): a red cloud rains blood on an area: foes bleed and slow, you heal inside. */
	static boolean rain(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 c = ground(l, Targeting.lookPoint(p, v("blood_rain_range")));
		NightEntity r = NightEntity.spawn(l, NightEntity.CLOUD, p, c.add(0, 6, 0), v("blood_rain_radius"), ti("blood_rain_ticks"));
		r.power = power;
		BloodFx.mist(l, c.add(0, 6, 0), 2f);
		sound(l, c, SoundEvents.WEATHER_RAIN_ABOVE, 2f, 0.6f);
		sound(l, c, SoundEvents.AMBIENT_CAVE.value(), 1f, 0.6f);
		return true;
	}

	// ---------------------------------------------------------------- lasting effects

	static void tickEffect(ServerLevel l, NightEntity e, Entity owner) {
		if (!(owner instanceof ServerPlayer p)) return;
		int t = e.tickCount;
		switch (e.kind()) {
			case NightEntity.WAVE -> {
				Vec3 pos = e.position(), next = pos.add(e.velocity);
				for (LivingEntity v : foes(p, pos, 1.2 + e.size())) {
					if (!e.hit.add(v.getId())) continue;
					// the wave cutting into someone right in front of you still lands like the blade itself
					if (bite(p, v, e, v("blood_m1_wave") * e.power, v("blood_m1_drain")) && t <= 3 && e.hit.size() == 1) Net.scytheHit(p);
					SpellDamage.knock(v, pos.subtract(e.velocity), 0.5, 0.2);
					if (MagicState.get(p).unlocked.contains("blood_p_wave")) Blood.bleed(v, p, 1, 120);
					sound(l, v.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1f, 0.6f);
				}
				if (l.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() != HitResult.Type.MISS) {
					BloodFx.splash(l, pos, 1f);
					sound(l, pos, SoundEvents.SLIME_SQUISH, 1f, 0.6f);
					e.discard();
					return;
				}
				e.setPos(next);
			}
			case NightEntity.BATS -> {
				// keep the dash going, biting everything the swarm passes through
				if (t <= ti("blood_bats_ticks")) {
					p.setDeltaMovement(e.velocity.scale(v("blood_bats_speed")));
					p.hurtMarked = true;
					p.fallDistance = 0;
				}
				for (LivingEntity v : foes(p, p.position().add(0, 1, 0), 2.2)) {
					if (!e.hit.add(v.getId())) continue;
					bite(p, v, e, v("blood_bats") * e.power, 0.2f);
					sound(l, v.position(), SoundEvents.PHANTOM_BITE, 1f, 1.3f);
				}
				if (t % 3 == 0) sound(l, p.position(), SoundEvents.BAT_AMBIENT, 0.7f, 1f + l.random.nextFloat() * 0.4f);
				if (t == ti("blood_bats_ticks") + 6) { BloodFx.mist(l, p.position().add(0, 1, 0), 1f); p.setDeltaMovement(p.getDeltaMovement().scale(0.3)); p.hurtMarked = true; }
			}
			case NightEntity.MOON -> {
				if (t % 20 == 0) for (LivingEntity f : foes(p, p.position(), 10)) if (f.hasEffect(ModEffects.BLEEDING)) BloodFx.drain(l, mid(f), 0.3f);
				if (t % 40 == 0) sound(l, p.position(), SoundEvents.WARDEN_HEARTBEAT, 0.8f, 0.8f);
			}
			case NightEntity.CHAINS -> {
				if (!(e.target() instanceof LivingEntity f) || !f.isAlive()) return;
				e.setPos(ground(l, f.position()));
				if (t < 4) { f.setDeltaMovement(0, 0, 0); f.hurtMarked = true; return; }
				Vec3 to = p.position().subtract(f.position());
				double dist = to.horizontalDistance();
				if (dist > 2.2) {
					Vec3 pull = Targeting.flat(to).normalize().scale(Math.min(0.9, 0.25 + dist * 0.06));
					f.setDeltaMovement(pull.x, Math.max(f.getDeltaMovement().y, 0.05), pull.z);
					f.hurtMarked = true;
				} else e.setLife(Math.min(e.life(), t + 6));
				if (t % 6 == 0) sound(l, f.position(), SoundEvents.CHAIN_STEP, 1f, 0.7f);
			}
			case NightEntity.WINGS -> {
				p.fallDistance = 0;
				if (t % 16 == 0 && p.getAbilities().flying) sound(l, p.position(), SoundEvents.ENDER_DRAGON_FLAP, 0.6f, 1.3f);
			}
			case NightEntity.SERVANT -> servantTick(l, e, p, t);
			case NightEntity.CLOUD -> {
				float r = e.size();
				if (t % 10 != 0) return;
				Vec3 base = ground(l, e.position().subtract(0, 5, 0));
				for (LivingEntity a : l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(base, base).inflate(r, 3, r))) {
					if (a.position().subtract(base).horizontalDistance() > r) continue;
					if (friend(p, a)) { if (t % 20 == 0) { a.heal(v("blood_rain_heal") * e.power); BloodFx.drain(l, mid(a), 0.4f); } }
					else if (SpellDamage.canHit(p, a)) {
						Blood.bleed(a, p, 1, 80);
						a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1));
					}
				}
				if (t % 30 == 0) sound(l, base, SoundEvents.POINTED_DRIPSTONE_DRIP_LAVA, 1.5f, 0.6f);
			}
			default -> {}
		}
	}

	/** A servant flies to the nearest foe near its master, strikes it and drinks for the master; with none it hovers at his shoulder. */
	static void servantTick(ServerLevel l, NightEntity e, ServerPlayer p, int t) {
		LivingEntity f = e.target() instanceof LivingEntity tl && tl.isAlive() && tl.distanceTo(p) < 20 ? tl : null;
		if (f == null && t % 10 == 0) {
			f = foes(p, p.position(), 16).stream().filter(x -> !(x instanceof Player) || p.getLastHurtByMob() == x)
					.min(Comparator.comparingDouble(x -> x.distanceToSqr(e))).orElse(null);
			e.setTarget(f);
		}
		Vec3 goal;
		if (f != null) goal = f.position().add(0, f.getBbHeight() * 0.6, 0).add(e.position().subtract(f.position()).multiply(1, 0, 1).normalize().scale(1.1));
		else {
			double a = t * 0.05 + (e.getId() % 2) * Math.PI;
			goal = p.position().add(Math.cos(a) * 1.8, 1.6 + Math.sin(t * 0.1) * 0.2, Math.sin(a) * 1.8);
		}
		Vec3 d = goal.subtract(e.position());
		double len = d.length();
		if (len > 0.05) {
			Vec3 step = d.scale(Math.min(1, 0.45 / len));
			e.setPos(e.position().add(step));
			Vec3 face = f != null ? f.position().subtract(e.position()) : step;
			if (face.horizontalDistanceSqr() > 1e-4) e.setYRot((float) (Math.atan2(-face.x, face.z) * 180 / Math.PI));
		}
		if (e.phase() == 1 && t >= e.nextStrike - 10) e.setPhase(0);
		if (f != null && len < 1.6 && t >= e.nextStrike) {
			e.nextStrike = t + 18;
			e.setPhase(1);
			bite(p, f, e, v("blood_servant_hit") * e.power, 0.15f);
			BloodFx.drain(l, p.position().add(0, 1, 0), 0.3f);
			sound(l, f.position(), SoundEvents.PHANTOM_BITE, 1f, 0.8f);
		}
		if (t % 40 == 0) sound(l, e.position(), SoundEvents.BAT_AMBIENT, 0.6f, 0.6f);
	}

	static void onEnd(ServerLevel l, NightEntity e, Entity owner) {
		if (!(owner instanceof ServerPlayer p)) return;
		switch (e.kind()) {
			case NightEntity.WINGS -> endLord(p);
			case NightEntity.SERVANT -> { BloodFx.mist(l, e.position().add(0, 0.6, 0), 1f); sound(l, e.position(), SoundEvents.BAT_TAKEOFF, 1f, 0.7f); }
			case NightEntity.CLOAK -> BloodFx.mist(l, p.position().add(0, 1, 0), 0.8f);
			default -> {}
		}
	}

	static void endLord(ServerPlayer p) {
		LORD.remove(p.getUUID());
		growScythe(p, false);
		if (!p.isCreative() && !p.isSpectator()) {
			boolean wasFlying = p.getAbilities().flying;
			p.getAbilities().mayfly = false;
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
			if (wasFlying) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0));
		}
		BloodFx.mist(p.serverLevel(), p.position().add(0, 1, 0), 1.2f);
	}

	/** Every second: blood seeps back (faster at night); a lost scythe comes back; an expired lord form ends. */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.BLOOD)) return;
		ServerLevel l = p.serverLevel();
		float rate = v("blood_regen") * (l.isNight() ? 2f : 1f);
		d.blood = Math.min(d.maxBlood(), d.blood + rate * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
		if (!hasScythe(p) && p.getInventory().getFreeSlot() >= 0 && !p.isSpectator()) p.getInventory().add(new ItemStack(ModItems.BLOOD_SCYTHE));
		Long lordUntil = LORD.get(p.getUUID());
		if (lordUntil != null && lordUntil < l.getGameTime()) endLord(p);
	}
}
