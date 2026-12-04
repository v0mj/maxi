package com.maxi.boss;

import com.maxi.fx.Fx;
import com.maxi.magic.PathType;
import com.maxi.net.Net;
import com.maxi.paths.blood.Blood;
import com.maxi.registry.ModEffects;
import com.maxi.registry.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Blood boss: hovers, binds, bleeds you dry and drinks it back. */
public class BloodCountess extends BossBase {
	public static final int CAST = 1, BIND = 2, DRINK = 3, BLINK = 4;

	@Override
	protected String clip(int a) { return switch (a) { case CAST -> "cast"; case BIND -> "bind"; case DRINK -> "drink"; case BLINK -> "blink"; default -> null; }; }

	@Override
	protected int clipTicks(int a) { return a == BLINK ? 40 : 22; }
	private int lanceCd = 40, bindCd = 120, drinkCd = 100, geyserCd = 70, blinkCd = 160;
	private double orbit;

	public BloodCountess(EntityType<? extends Monster> type, Level level) {
		super(type, level, BossEvent.BossBarColor.RED);
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 320).add(Attributes.ARMOR, 6).add(Attributes.ATTACK_DAMAGE, 9)
				.add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
				.add(Attributes.SCALE, 1.25);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(7, new net.minecraft.world.entity.ai.goal.LookAtPlayerGoal(this, net.minecraft.world.entity.player.Player.class, 32f));
		targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal(this));
		targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.player.Player.class, false));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity t = getTarget();
		Vec3 v = getDeltaMovement().scale(0.85);
		if (t != null && t.isAlive()) {
			orbit += 0.025;
			Vec3 want = t.position().add(Math.cos(orbit) * 7, 3.5 + Math.sin(tickCount * 0.05), Math.sin(orbit) * 7);
			Vec3 to = want.subtract(position());
			if (to.length() > 0.4) v = v.add(to.normalize().scale(0.045));
			getLookControl().setLookAt(t, 30, 30);
		} else v = v.add(0, Math.sin(tickCount * 0.1) * 0.005, 0);
		setDeltaMovement(v);
		if (level().isClientSide && random.nextInt(2) == 0)
			level().addParticle(new com.maxi.fx.GlowOptions(com.maxi.registry.ModParticles.BLOOD, 0x8A0010, 0.12f, 24, 0.8f), getX() + random.nextGaussian() * 0.3, getY() + 0.2, getZ() + random.nextGaussian() * 0.3, 0, 0, 0);
	}

	@Override
	protected void bossTick(ServerLevel l, LivingEntity t) {
		float sp = phase2() ? 0.6f : 1f;
		lanceCd--; bindCd--; drinkCd--; geyserCd--; blinkCd--;
		Vec3 hand = position().add(0, getBbHeight() * 0.75, 0);
		if (lanceCd <= 0) {
			play(CAST);
			lanceCd = (int) (55 * sp);
			BossAttacks.lances(l, this, hand, t, phase2() ? 5 : 3, 0.18, 7 * power());
		} else if (bindCd <= 0 && hasLineOfSight(t)) {
			play(BIND);
			bindCd = (int) (180 * sp);
			t.addEffect(new MobEffectInstance(ModEffects.BOUND, 40, 0));
			Blood.bleed(t, this, 2, 160);
			com.maxi.fx.TetherEntity.link(l, this, t, 40);
			l.playSound(null, t.blockPosition(), SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 2f, 0.5f);
		} else if (drinkCd <= 0 && t.hasEffect(ModEffects.BLEEDING)) {
			play(DRINK);
			drinkCd = (int) (120 * sp);
			heal(25 * power());
			com.maxi.magic.SpellDamage.hurt(t, this, this, PathType.BLOOD, 4 * power());
			Net.beam(l, t.position().add(0, t.getBbHeight() * 0.6, 0), hand, Blood.BLOOD, 1);
			l.playSound(null, blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2f, 1.2f);
		} else if (geyserCd <= 0) {
			play(CAST);
			geyserCd = (int) (90 * sp);
			BossAttacks.geyser(l, this, t.position(), 10 * power());
			if (phase2()) for (int i = 0; i < 2; i++) BossAttacks.geyser(l, this, t.position().add(random.nextGaussian() * 4, 0, random.nextGaussian() * 4), 8 * power());
		} else if (blinkCd <= 0 && phase2()) {
			play(BLINK);
			blinkCd = 140;
			Fx.bloodSplash(l, center(), 30, 0.4);
			Vec3 to = t.position().add(random.nextGaussian() * 5, 3, random.nextGaussian() * 5);
			teleportTo(to.x, to.y, to.z);
			Fx.bloodSplash(l, center(), 30, 0.4);
			Fx.flash(l, center(), Blood.BLOOD, 5f);
			l.playSound(null, blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 2f, 0.5f);
		}
	}

	@Override
	protected List<ItemStack> loot(ServerLevel l, boolean ritual) {
		List<ItemStack> out = new ArrayList<>();
		out.add(new ItemStack(ModItems.BLOOD_ROSE));
		out.add(pick(l, ModItems.scrolls(PathType.BLOOD)));
		if (l.random.nextFloat() < (ritual ? 0.7f : 0.35f)) out.add(new ItemStack(ModItems.randomGrimoire(l.random)));
		if (l.random.nextFloat() < (ritual ? 0.25f : 0.1f)) out.add(new ItemStack(ModItems.SECOND_HEART));
		if (ritual && l.random.nextFloat() < 0.5f) out.add(randomScroll(l));
		return out;
	}

	@Override protected SoundEvent getAmbientSound() { return SoundEvents.WITCH_AMBIENT; }
	@Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.WITCH_HURT; }
	@Override protected SoundEvent getDeathSound() { return SoundEvents.WITCH_DEATH; }
	@Override public float getVoicePitch() { return 0.6f; }
	@Override public boolean causeFallDamage(float a, float b, DamageSource s) { return false; }
	@Override protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState s, net.minecraft.core.BlockPos p) {}
}
