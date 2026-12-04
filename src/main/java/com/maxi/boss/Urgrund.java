package com.maxi.boss;

import com.maxi.fx.Fx;
import com.maxi.magic.PathType;
import com.maxi.net.Net;
import com.maxi.paths.blood.Blood;
import com.maxi.paths.necro.NecroSkills;
import com.maxi.registry.ModEffects;
import com.maxi.registry.ModItems;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** The final boss: the primordial ground of all three paths. Earth, then Blood, then Death. */
public class Urgrund extends BossBase {
	public static final int CAST = 1, SLAM = 2, SUMMON = 3, SHIFT = 4;

	@Override
	protected String clip(int a) { return switch (a) { case CAST -> "cast"; case SLAM -> "slam"; case SUMMON -> "summon"; case SHIFT -> "shift"; default -> null; }; }

	@Override
	protected int clipTicks(int a) { return a == SHIFT ? 40 : 22; }
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(Urgrund.class, EntityDataSerializers.INT);
	private int a = 40, b = 80, c = 120, shiftGuard;
	private double orbit;

	public Urgrund(EntityType<? extends Monster> type, Level level) {
		super(type, level, BossEvent.BossBarColor.PURPLE);
		setNoGravity(true);
		xpReward = 800;
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 900).add(Attributes.ARMOR, 14).add(Attributes.ATTACK_DAMAGE, 16)
				.add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.KNOCKBACK_RESISTANCE, 1)
				.add(Attributes.SCALE, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder bld) {
		super.defineSynchedData(bld);
		bld.define(PHASE, 0);
	}

	public int phase() { return entityData.get(PHASE); }

	public int colour() {
		return switch (phase()) { case 1 -> PathType.BLOOD.color; case 2 -> PathType.NECRO.color; default -> PathType.EARTH.color; };
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(7, new net.minecraft.world.entity.ai.goal.LookAtPlayerGoal(this, Player.class, 48f));
		targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal(this));
		targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity t = getTarget();
		Vec3 v = getDeltaMovement().scale(0.85);
		if (t != null && t.isAlive()) {
			orbit += 0.015;
			Vec3 want = t.position().add(Math.cos(orbit) * 9, 4 + Math.sin(tickCount * 0.04) * 1.5, Math.sin(orbit) * 9);
			Vec3 to = want.subtract(position());
			if (to.length() > 0.5) v = v.add(to.normalize().scale(0.04));
			getLookControl().setLookAt(t, 30, 30);
		}
		setDeltaMovement(v);
		if (level().isClientSide) {
			int col = colour();
			double y = getY() + getBbHeight() * (0.2 + random.nextDouble() * 0.7);
			double a = random.nextDouble() * Math.PI * 2, r = 1.2 + random.nextDouble();
			var kind = phase() == 2 ? com.maxi.registry.ModParticles.SOUL : phase() == 1 ? com.maxi.registry.ModParticles.BLOOD : com.maxi.registry.ModParticles.GLOW;
			level().addParticle(new com.maxi.fx.GlowOptions(kind, phase() == 1 ? 0x8A0010 : col, 0.4f, 30, phase() == 1 ? 0.8f : -0.02f), getX() + Math.cos(a) * r, y, getZ() + Math.sin(a) * r, 0, 0.02, 0);
		}
	}

	@Override
	public boolean hurt(DamageSource src, float amount) {
		if (shiftGuard > 0 && !src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		return super.hurt(src, amount);
	}

	@Override
	protected void bossTick(ServerLevel l, LivingEntity t) {
		if (shiftGuard > 0) shiftGuard--;
		int want = getHealth() > getMaxHealth() * 0.66f ? 0 : getHealth() > getMaxHealth() * 0.33f ? 1 : 2;
		if (want != phase() && !isMinion()) {
			entityData.set(PHASE, want);
			play(SHIFT);
			shiftGuard = 50;
			a = 60; b = 90; c = 130;
			Fx.burst(l, center(), colour(), 120, 1.2, 0.8f);
			Fx.flash(l, center(), colour(), 16f);
			Net.shake(l, position(), 64, 1.4f, 40);
			l.playSound(null, blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 3f, 0.6f);
			l.playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 3f, 0.5f);
			return;
		}
		a--; b--; c--;
		Vec3 hand = position().add(0, getBbHeight() * 0.75, 0);
		float p = power();
		switch (phase()) {
			case 0 -> {
				if (a <= 0) { play(CAST); a = 45; BossAttacks.boulder(l, this, hand, t, 14 * p, 1.8f); com.maxi.magic.Scheduler.after(8, () -> { if (isAlive() && t.isAlive()) BossAttacks.boulder(l, this, hand, t, 10 * p, 1.2f); }); }
				else if (b <= 0) { play(SLAM); b = 120; BossAttacks.tremor(l, this, t.position(), 8, 12 * p); }
				else if (c <= 0) { play(CAST); c = 110; BossAttacks.spikeLine(l, this, t.position().add(t.getLookAngle().scale(-8)), t.position(), 12 * p); }
			}
			case 1 -> {
				if (a <= 0) { play(CAST); a = 40; BossAttacks.lances(l, this, hand, t, 5, 0.15, 8 * p); }
				else if (b <= 0) { play(CAST); b = 80; for (int i = 0; i < 4; i++) BossAttacks.geyser(l, this, t.position().add(random.nextGaussian() * 4, 0, random.nextGaussian() * 4), 10 * p); }
				else if (c <= 0) {
					play(SLAM); c = 150;
					t.addEffect(new MobEffectInstance(ModEffects.BOUND, 40, 0));
					Blood.bleed(t, this, 3, 200);
					com.maxi.fx.TetherEntity.link(l, this, t, 40);
					heal(30);
				}
			}
			default -> {
				BossAttacks.soulAura(l, this, 7, 4 * p, tickCount);
				if (a <= 0) { play(CAST); a = 45; BossAttacks.bolts(l, this, hand, t, 7, 7 * p); }
				else if (b <= 0) {
					play(SUMMON); b = 220;
					for (int i = 0; i < 3; i++) {
						Mob v = EntityType.VEX.create(l);
						if (v == null) continue;
						v.moveTo(getX() + random.nextGaussian() * 2, getY() + 1, getZ() + random.nextGaussian() * 2, 0, 0);
						v.finalizeSpawn(l, l.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null);
						v.setTarget(t);
						l.addFreshEntity(v);
						Fx.souls(l, v.position(), 10, 0.4);
					}
					l.playSound(null, blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 2f, 0.4f);
				} else if (c <= 0) { play(CAST); c = 160; NecroSkills.cageAt(l, this, t, 50); NecroSkills.applyCurse(t, 160); }
			}
		}
	}

	@Override
	protected List<ItemStack> loot(ServerLevel l, boolean ritual) {
		List<ItemStack> out = new ArrayList<>();
		out.add(new ItemStack(ModItems.OBLIVION_MIRROR));
		// the primordial boss always leaves a grimoire, every path with the same chance
		out.add(new ItemStack(ModItems.randomGrimoire(l.random)));
		out.add(randomScroll(l));
		out.add(randomScroll(l));
		if (l.random.nextFloat() < (ritual ? 0.4f : 0.25f)) out.add(new ItemStack(ModItems.SECOND_HEART));
		return out;
	}

	@Override protected SoundEvent getAmbientSound() { return SoundEvents.WARDEN_AMBIENT; }
	@Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.WARDEN_HURT; }
	@Override protected SoundEvent getDeathSound() { return SoundEvents.WITHER_DEATH; }
	@Override public float getVoicePitch() { return 0.5f; }
	@Override protected float getSoundVolume() { return 3f; }
	@Override public boolean causeFallDamage(float x, float y, DamageSource s) { return false; }
	@Override protected void checkFallDamage(double y, boolean g, net.minecraft.world.level.block.state.BlockState s, net.minecraft.core.BlockPos p) {}
}
