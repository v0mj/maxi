package com.maxi.paths.water;

import com.maxi.fx.Fx;
import com.maxi.fx.FxBlockEntity;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.paths.earth.TerrainHealer;
import com.maxi.paths.fluid.FluidFxEntity;
import com.maxi.paths.fluid.FluidOrbEntity;
import com.maxi.paths.fluid.FluidOrbs;
import com.maxi.registry.ModEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Water: pull real water out of pools, rain or a bucket, and bend it. */
public final class WaterSkills {
	private WaterSkills() {}

	public static void register() {
		Skills.skill("water_draw", 0, 30, Pose.PULL, 16, WaterSkills::draw);
		Skills.skill("water_bolt", 10, 10, Pose.THRUST, 10, WaterSkills::bolt);
		Skills.channel("water_whip", 6, 40, Pose.SWEEP, 100, WaterSkills::whip);
		Skills.skill("water_wave", 25, 160, Pose.PUSH, 16, WaterSkills::wave);
		Skills.skill("water_bubble", 20, 200, Pose.PUSH, 14, WaterSkills::bubble);
		Skills.skill("water_heal", 25, 400, Pose.RAISE, 18, WaterSkills::heal);
		Skills.channel("water_whirlpool", 15, 300, Pose.CHANNEL, 160, WaterSkills::whirlpool);
		Skills.skill("water_tide", 30, 160, Pose.RAISE, 16, WaterSkills::tide);
		Skills.skill("water_tsunami", 70, 2400, Pose.PUSH, 30, WaterSkills::tsunami);
		Skills.skill("water_ice", 25, 300, Pose.PUSH, 14, WaterSkills::ice);
		Skills.skill("water_steam", 20, 120, Pose.PUSH, 12, WaterSkills::steam);
	}

	static void gain(MagicData d, float n) { d.water = Math.min(d.maxWater(), d.water + n); d.dirty = true; }

	/** Every second: rain, standing water and Tidecaller refill a little water. */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.WATER)) return;
		boolean wet = p.isInWaterOrRain() || p.level().getBlockStates(p.getBoundingBox().inflate(3)).anyMatch(s -> s.getFluidState().is(FluidTags.WATER));
		if (wet) gain(d, (d.unlocked.contains("water_p_regen") ? 4 : 1.5f) * (float) com.maxi.Config.D.resources.regenMultiplier);
	}

	static boolean draw(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int range = d.unlocked.contains("water_p_range") ? 14 : 8;
		List<BlockPos> sources = new ArrayList<>();
		BlockPos c = p.blockPosition();
		for (BlockPos b : BlockPos.betweenClosed(c.offset(-range, -4, -range), c.offset(range, 3, range))) {
			var s = l.getBlockState(b);
			if (s.getFluidState().is(FluidTags.WATER) && s.getFluidState().isSource() && s.is(Blocks.WATER)
					&& l.getBlockState(b.above()).getFluidState().isEmpty()) sources.add(b.immutable());
		}
		sources.sort(Comparator.comparingDouble(b -> b.distSqr(c)));
		TerrainHealer h = TerrainHealer.get(l);
		int drawn = 0;
		for (BlockPos b : sources) {
			if (drawn >= 4) break;
			if (h.takeFluid(l, b, 200) == null) continue;
			Vec3 at = Vec3.atCenterOf(b);
			FluidOrbs.draw(p, FluidOrbEntity.WATER, at);
			FluidFxEntity.splash(l, at.add(0, 0.5, 0), 0.7f, new Vec3(0, 0.6, 0), false);
			gain(d, 18);
			drawn++;
		}
		if (drawn == 0 && l.isRainingAt(p.blockPosition().above())) {
			for (int i = 0; i < 2; i++) FluidOrbs.draw(p, FluidOrbEntity.WATER, p.position().add(l.random.nextGaussian(), 4, l.random.nextGaussian()));
			gain(d, 25);
			drawn = 2;
		}
		if (drawn == 0) {
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				ItemStack st = p.getInventory().getItem(i);
				if (st.is(Items.WATER_BUCKET)) {
					p.getInventory().setItem(i, new ItemStack(Items.BUCKET));
					for (int k = 0; k < 2; k++) FluidOrbs.draw(p, FluidOrbEntity.WATER, p.position().add(0, 1, 0));
					gain(d, 40);
					drawn = 2;
					break;
				}
			}
		}
		if (drawn == 0) { MagicServer.tell(p, "msg.maxi.water.none"); return false; }
		l.playSound(null, p.blockPosition(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1f, 0.8f);
		l.playSound(null, p.blockPosition(), SoundEvents.AMBIENT_UNDERWATER_ENTER, SoundSource.PLAYERS, 0.6f, 1.2f);
		return true;
	}

	static float orbPower(MagicData d, float power) { return d.unlocked.contains("water_p_orbs") ? power * 1.3f : power; }

	static boolean bolt(ServerPlayer p, MagicData d, float power) {
		FluidOrbs.fire(p, FluidOrbEntity.WATER, 6, 1.8, (float) com.maxi.Config.dmg("water_bolt") * orbPower(d, power), 0);
		return true;
	}

	/** Held: a whip of water lashes toward the crosshair. */
	static boolean whip(ServerPlayer p, MagicData d, float power, int t) {
		if (t % 5 != 0) return true;
		if (t > 0 && !MagicServer.upkeep(p, d, PathType.WATER, 2)) return false;
		ServerLevel l = p.serverLevel();
		Vec3 hand = com.maxi.paths.SpellProjectile.shoulder(p, 1).subtract(0, 0.5, 0);
		Vec3 end = Targeting.lookPoint(p, com.maxi.Config.dmg("water_whip_range"));
		Vec3 sway = new Vec3(l.random.nextGaussian() * 0.5, l.random.nextGaussian() * 0.3, l.random.nextGaussian() * 0.5);
		FluidFxEntity.spawn(l, FluidOrbEntity.WATER, FluidFxEntity.STREAM, hand, 6, 0.28f, 0, end.add(sway).subtract(hand), p.getId());
		Vec3 dir = end.subtract(hand).normalize();
		for (LivingEntity v : Targeting.around(p, hand.add(end).scale(0.5), hand.distanceTo(end) / 2 + 1)) {
			Vec3 to = v.position().add(0, v.getBbHeight() / 2, com.maxi.Config.dmg("water_whip_radius")).subtract(hand);
			double along = to.dot(dir);
			if (along < 0 || along > hand.distanceTo(end) + 0.5 || to.subtract(dir.scale(along)).length() > 1.3) continue;
			SpellDamage.hurt(v, p, p, PathType.WATER, (float) com.maxi.Config.dmg("water_whip_tick") * power);
			v.push(dir.x * 0.6, 0.2, dir.z * 0.6);
			v.hurtMarked = true;
			v.clearFire();
		}
		l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.7f, 1.4f);
		return true;
	}

	/** A wall of water rolls forward, shoving and soaking everything. */
	public static void rollWave(ServerLevel l, ServerPlayer p, float width, float height, int life, float dmg, double push) {
		Vec3 flat = Targeting.flat(p.getLookAngle());
		Vec3 start = p.position().add(flat.scale(1.5));
		Vec3 vel = flat.scale(0.55);
		FluidFxEntity.spawn(l, FluidOrbEntity.WATER, FluidFxEntity.WAVE, start, life, width, height, vel, -1);
		Set<Integer> hit = new HashSet<>();
		Vec3 side = new Vec3(-flat.z, 0, flat.x);
		Scheduler.repeat(1, 1, life, i -> {
			Vec3 front = start.add(vel.scale(i));
			for (LivingEntity v : l.getEntitiesOfClass(LivingEntity.class, new AABB(front, front).inflate(width / 2 + 1, height, width / 2 + 1), x -> SpellDamage.canHit(p, x))) {
				Vec3 rel = v.position().subtract(front);
				if (Math.abs(rel.dot(side)) > width / 2 + 0.5 || Math.abs(rel.dot(flat)) > 1.4) continue;
				v.clearFire();
				v.setDeltaMovement(v.getDeltaMovement().scale(0.4).add(flat.scale(push)).add(0, 0.35, 0));
				v.hurtMarked = true;
				if (hit.add(v.getId())) SpellDamage.hurt(v, p, p, PathType.WATER, dmg);
			}
			if (i % 3 == 0) FluidFxEntity.splash(l, front.add(0, 0.3, 0), 0.6f, new Vec3(0, 0.5, 0), false);
			return true;
		});
		l.playSound(null, p.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 2f, 0.5f);
		l.playSound(null, p.blockPosition(), SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_RARE, SoundSource.PLAYERS, 2f, 0.8f);
	}

	static boolean wave(ServerPlayer p, MagicData d, float power) {
		rollWave(p.serverLevel(), p, 5, 2.2f, 24, (float) com.maxi.Config.dmg("water_wave") * power, 1.3);
		return true;
	}

	static boolean tsunami(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		rollWave(l, p, 11, 5f, 40, (float) com.maxi.Config.dmg("water_tsunami") * power, 2.0);
		Net.shake(l, p.position(), 40, 0.8f, 40);
		return true;
	}

	static boolean bubble(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, com.maxi.Config.dmg("water_bubble_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		ServerLevel l = p.serverLevel();
		int dur = (int) ((int) com.maxi.Config.dmg("water_bubble_duration_ticks") * power);
		FluidFxEntity.spawn(l, FluidOrbEntity.WATER, FluidFxEntity.BUBBLE, t.position(), dur, Math.max(t.getBbWidth(), t.getBbHeight()) * 0.75f + 0.3f, t.getBbHeight(), Vec3.ZERO, t.getId());
		t.addEffect(new MobEffectInstance(ModEffects.BOUND, dur, 0));
		t.clearFire();
		Scheduler.repeat(20, 20, dur / 20, i -> {
			if (!t.isAlive()) return false;
			if (!t.canBreatheUnderwater()) SpellDamage.hurt(t, p, p, PathType.WATER, (float) com.maxi.Config.dmg("water_bubble_tick") * power);
			return true;
		});
		l.playSound(null, t.blockPosition(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.PLAYERS, 2f, 0.8f);
		return true;
	}

	static boolean heal(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		FluidFxEntity.spawn(l, FluidOrbEntity.WATER, FluidFxEntity.COLUMN, p.position(), 30, 0.9f, 3.2f, Vec3.ZERO, -1);
		for (Player o : l.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(6))) {
			o.addEffect(new MobEffectInstance(MobEffects.REGENERATION, (int) com.maxi.Config.dmg("water_heal_regeneration_ticks"), power > 1 ? 2 : 1));
			o.clearFire();
		}
		l.playSound(null, p.blockPosition(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.PLAYERS, 1.5f, 1.2f);
		return true;
	}

	private static final Map<UUID, Vec3> POOLS = new HashMap<>();
	private static final Map<UUID, FluidFxEntity> VORTEX = new HashMap<>();

	/** Held: a whirlpool drifts after the crosshair and drags everything round and in. */
	static boolean whirlpool(ServerPlayer p, MagicData d, float power, int t) {
		ServerLevel l = p.serverLevel();
		Vec3 want = Targeting.lookPoint(p, com.maxi.Config.dmg("water_whirlpool_range"));
		Vec3 c = t == 0 ? want : POOLS.getOrDefault(p.getUUID(), want).lerp(want, 0.12);
		POOLS.put(p.getUUID(), c);
		FluidFxEntity fx = VORTEX.get(p.getUUID());
		if (t == 0 || fx == null || fx.isRemoved()) {
			fx = FluidFxEntity.spawn(l, FluidOrbEntity.WATER, FluidFxEntity.VORTEX, c, 170, 3.2f, 2.5f, Vec3.ZERO, -1);
			VORTEX.put(p.getUUID(), fx);
		}
		fx.setPos(c);
		if (!MagicServer.upkeep(p, d, PathType.WATER, 0.6f)) { fx.discard(); return false; }
		if (t % 2 == 0) {
			for (LivingEntity v : Targeting.around(p, c, com.maxi.Config.dmg("water_whirlpool_radius"))) {
				Vec3 to = c.add(0, 0.5, 0).subtract(v.position());
				Vec3 tangent = new Vec3(-to.z, 0, to.x).normalize();
				v.setDeltaMovement(v.getDeltaMovement().scale(0.6).add(to.normalize().scale(0.18)).add(tangent.scale(0.22)));
				v.hurtMarked = true;
				v.clearFire();
				if (t % 10 == 0) SpellDamage.hurt(v, p, p, PathType.WATER, (float) com.maxi.Config.dmg("water_whirlpool_tick") * power);
			}
		}
		if (t % 20 == 0) l.playSound(null, BlockPos.containing(c), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.PLAYERS, 1.5f, 0.7f);
		if (t >= 158) fx.discard();
		return true;
	}

	static boolean tide(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 t = Targeting.lookPoint(p, com.maxi.Config.dmg("water_tide_range"));
		BlockPos g = Targeting.ground(l, t.x, t.y, t.z);
		Vec3 base = g == null ? t : Vec3.atBottomCenterOf(g.above());
		FluidFxEntity.splash(l, base.add(0, 0.2, 0), 1.2f, new Vec3(0, 0.4, 0), false);
		Scheduler.after(10, () -> {
			FluidFxEntity.spawn(l, FluidOrbEntity.WATER, FluidFxEntity.COLUMN, base, 26, 1.3f, 5f, Vec3.ZERO, -1);
			for (LivingEntity v : Targeting.around(p, base.add(0, 1, com.maxi.Config.dmg("water_tide_radius")), 2.6)) {
				SpellDamage.hurt(v, p, p, PathType.WATER, (float) com.maxi.Config.dmg("water_tide") * power);
				v.setDeltaMovement(v.getDeltaMovement().add(0, 1.3, 0));
				v.hurtMarked = true;
				v.clearFire();
			}
			l.playSound(null, BlockPos.containing(base), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 2f, 0.6f);
		});
		return true;
	}

	static boolean ice(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, com.maxi.Config.dmg("water_ice_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.no_target"); return false; }
		ServerLevel l = p.serverLevel();
		float sz = Math.max(t.getBbWidth(), t.getBbHeight()) + 0.4f;
		FxBlockEntity.spawn(l, t.position(), Blocks.PACKED_ICE.defaultBlockState(), 100, sz, sz, false);
		t.addEffect(new MobEffectInstance(ModEffects.BOUND, (int) com.maxi.Config.dmg("water_ice_bound_ticks"), 0));
		t.setTicksFrozen(Math.max(t.getTicksFrozen(), 300));
		SpellDamage.hurt(t, p, p, PathType.WATER, (float) com.maxi.Config.dmg("water_ice") * power);
		l.playSound(null, t.blockPosition(), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1.5f, 0.6f);
		l.playSound(null, t.blockPosition(), SoundEvents.POWDER_SNOW_PLACE, SoundSource.PLAYERS, 1.5f, 0.8f);
		return true;
	}

	static boolean steam(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		for (LivingEntity v : Targeting.around(p, p.position(), com.maxi.Config.dmg("water_steam_radius"))) {
			Vec3 to = v.position().add(0, v.getBbHeight() / 2, 0).subtract(eye);
			if (to.normalize().dot(look) < 0.6) continue;
			SpellDamage.hurt(v, p, p, PathType.WATER, (float) com.maxi.Config.dmg("water_steam") * power);
			v.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, (int) com.maxi.Config.dmg("water_steam_blindness_ticks"), 0));
			SpellDamage.knock(v, p.position(), 0.6, 0.2);
		}
		FluidFxEntity.splash(l, eye.add(look), 1.4f, look, true);
		l.playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.5f, 0.6f);
		return true;
	}
}
