package com.maxi.boss;

import com.maxi.fx.Fx;
import com.maxi.magic.PathType;
import com.maxi.magic.Scheduler;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Targeting;
import com.maxi.net.Net;
import com.maxi.paths.SpellProjectile;
import com.maxi.paths.blood.BloodSkills;
import com.maxi.paths.earth.EarthSkills;
import com.maxi.paths.earth.FlyingBlockEntity;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Spell attacks the bosses share with the player paths. */
public final class BossAttacks {
	private BossAttacks() {}

	public static void tremor(ServerLevel l, Entity owner, Vec3 c, int radius, float dmg) {
		Set<Integer> hit = new HashSet<>();
		Net.shake(l, c, 32, 1.0f, 20);
		l.playSound(null, BlockPos.containing(c), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.HOSTILE, 3f, 0.4f);
		Scheduler.repeat(1, 2, radius, r0 -> {
			int r = r0 + 1;
			int n = 6 * r;
			for (int i = 0; i < n; i++) {
				double a = i * Mth.TWO_PI / n;
				EarthSkills.eruption(l, owner, c.add(Math.cos(a) * r, 0, Math.sin(a) * r), 0, 0, 1f + l.random.nextFloat() * 0.5f, 0.9f, null);
			}
			for (LivingEntity t : Targeting.around(owner, c, r + 0.6)) {
				if (t.position().distanceTo(c) < r - 1.3 || !hit.add(t.getId())) continue;
				SpellDamage.hurt(t, owner, owner, PathType.EARTH, dmg);
				SpellDamage.knock(t, c, 0.8, 0.9);
			}
			return owner.isAlive();
		});
	}

	public static void spikeLine(ServerLevel l, Entity owner, Vec3 from, Vec3 target, float dmg) {
		Vec3 dir = Targeting.flat(target.subtract(from));
		Set<Integer> hit = new HashSet<>();
		int n = (int) Math.min(18, from.distanceTo(target) / 1.25 + 3);
		for (int i = 0; i < n; i++) {
			int k = i;
			Scheduler.after(1 + i, () -> {
				Vec3 at = from.add(dir.scale(1.5 + k * 1.25));
				EarthSkills.eruption(l, owner, at, dmg, 0.8, 2.0f, 1.2f, hit);
				l.playSound(null, BlockPos.containing(at), SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.HOSTILE, 1.2f, 0.5f);
			});
		}
	}

	public static void boulder(ServerLevel l, Entity owner, Vec3 from, LivingEntity target, float dmg, float size) {
		Vec3 to = target.position().add(0, target.getBbHeight() * 0.4, 0).add(target.getDeltaMovement().scale(8));
		Vec3 d = to.subtract(from);
		double flat = Math.sqrt(d.x * d.x + d.z * d.z);
		double ticks = Math.max(8, flat / 1.1);
		double g = 0.02;
		Vec3 v = new Vec3(d.x / ticks, d.y / ticks + 0.5 * g * ticks, d.z / ticks);
		BlockState s = l.random.nextBoolean() ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState();
		FlyingBlockEntity.thrown(l, owner, from, s, v, dmg, size);
		l.playSound(null, BlockPos.containing(from), SoundEvents.BREEZE_SHOOT, SoundSource.HOSTILE, 2f, 0.4f);
	}

	public static void lances(ServerLevel l, Entity owner, Vec3 from, LivingEntity target, int n, double spread, float dmg) {
		Vec3 base = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(from).normalize();
		Vec3 side = new Vec3(-base.z, 0, base.x);
		for (int i = 0; i < n; i++) {
			double off = n == 1 ? 0 : (i - (n - 1) / 2.0) * spread;
			int k = i;
			Scheduler.after(1 + k * 2, () -> SpellProjectile.shoot(l, owner, SpellProjectile.BLOOD_LANCE, from, base.add(side.scale(off)).normalize(), 2.4, dmg, 0));
		}
		l.playSound(null, BlockPos.containing(from), SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 1.5f, 0.5f);
	}

	public static void bolts(ServerLevel l, Entity owner, Vec3 from, LivingEntity target, int n, float dmg) {
		Vec3 base = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(from).normalize();
		Vec3 side = new Vec3(-base.z, 0, base.x);
		for (int i = 0; i < n; i++) {
			double off = n == 1 ? 0 : (i - (n - 1) / 2.0) * 0.35;
			SpellProjectile.shoot(l, owner, SpellProjectile.SOUL_BOLT, from, base.add(side.scale(off)).add(0, 0.2, 0).normalize(), 1.0, dmg, 0);
		}
		l.playSound(null, BlockPos.containing(from), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 2f, 0.7f);
	}

	public static void geyser(ServerLevel l, Entity owner, Vec3 at, float dmg) {
		BlockPos g = Targeting.ground(l, at.x, at.y, at.z);
		Vec3 base = g == null ? at : Vec3.atBottomCenterOf(g.above());
		Fx.ring(l, base.add(0, 0.1, 0), 2.4, BloodSkills.BLOOD, 36, 0.45f, 0);
		l.playSound(null, BlockPos.containing(base), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.HOSTILE, 2f, 0.5f);
		Scheduler.after(16, () -> {
			for (LivingEntity v : Targeting.around(owner, base.add(0, 1, 0), 2.6)) {
				SpellDamage.hurt(v, owner, owner, PathType.BLOOD, dmg);
				BloodSkills.bleed(v, owner, 2, 140);
				v.setDeltaMovement(v.getDeltaMovement().add(0, 1.1, 0));
				v.hurtMarked = true;
			}
			for (int i = 0; i < 50; i++) {
				Vec3 vel = new Vec3(l.random.nextGaussian() * 0.12, 0.6 + l.random.nextDouble() * 0.6, l.random.nextGaussian() * 0.12);
				Fx.moving(l, Fx.opt(i % 3 == 0 ? ModParticles.GLOW : ModParticles.BLOOD, i % 3 == 0 ? BloodSkills.BLOOD : BloodSkills.DARK, 0.3f, 30, 1f), base, vel);
			}
			Fx.flash(l, base.add(0, 1, 0), BloodSkills.BLOOD, 6f);
			l.playSound(null, BlockPos.containing(base), SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 2f, 0.5f);
		});
	}

	public static void soulAura(ServerLevel l, Entity owner, double r, float dmg, int tick) {
		Vec3 c = owner.position();
		for (int k = 0; k < 10; k++) {
			double a = tick * 0.3 + k * Mth.TWO_PI / 10;
			Vec3 at = c.add(Math.cos(a) * r * 0.7, 0.5 + (k % 3) * 0.7, Math.sin(a) * r * 0.7);
			Fx.moving(l, Fx.opt(ModParticles.SOUL, 0x5CFFB4, 0.7f, 12, 0), at, new Vec3(-Math.sin(a) * 0.3, 0.02, Math.cos(a) * 0.3));
		}
		if (tick % 10 == 0) for (LivingEntity t : Targeting.around(owner, c, r)) SpellDamage.hurt(t, owner, owner, PathType.NECRO, dmg);
	}
}
