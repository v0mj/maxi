package com.maxi.boss;

import com.maxi.registry.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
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

/** Earth boss: a walking mountain built from the blocks around it. */
public class StoneColossus extends BossBase {
	public static final int SLAM = 1, THROW = 2, SPIKES = 3;

	@Override
	protected String clip(int a) { return switch (a) { case SLAM -> "slam"; case THROW -> "throw"; case SPIKES -> "spikes"; default -> null; }; }
	private int slamCd = 60, throwCd = 40, spikeCd = 90;

	public StoneColossus(EntityType<? extends Monster> type, Level level) {
		super(type, level, BossEvent.BossBarColor.YELLOW);
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 420).add(Attributes.ARMOR, 12).add(Attributes.ATTACK_DAMAGE, 14)
				.add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 40)
				.add(Attributes.STEP_HEIGHT, 1.5).add(Attributes.SCALE, 1.0);
	}

	@Override
	protected void bossTick(ServerLevel l, LivingEntity t) {
		float sp = phase2() ? 0.65f : 1f;
		double d = distanceTo(t);
		slamCd--; throwCd--; spikeCd--;
		if (slamCd <= 0 && d < 8) {
			play(SLAM);
			slamCd = (int) (110 * sp);
			com.maxi.magic.Scheduler.after(12, () -> { if (isAlive()) BossAttacks.tremor(l, this, position(), phase2() ? 9 : 7, 10 * power()); });
		} else if (throwCd <= 0 && d > 5) {
			play(THROW);
			throwCd = (int) (70 * sp);
			com.maxi.magic.Scheduler.after(10, () -> {
				if (!isAlive() || !t.isAlive()) return;
				Vec3 hand = position().add(getLookAngle().scale(1.2)).add(0, getBbHeight() * 0.95, 0);
				BossAttacks.boulder(l, this, hand, t, 13 * power(), 1.6f);
				if (phase2()) BossAttacks.boulder(l, this, hand.add(0, 0.8, 0), t, 9 * power(), 1.1f);
			});
		} else if (spikeCd <= 0) {
			play(SPIKES);
			spikeCd = (int) (130 * sp);
			com.maxi.magic.Scheduler.after(8, () -> { if (isAlive()) BossAttacks.spikeLine(l, this, position(), t.position(), 11 * power()); });
		}
	}

	@Override
	public boolean doHurtTarget(net.minecraft.world.entity.Entity e) {
		play(SLAM);
		boolean r = super.doHurtTarget(e);
		if (r && e instanceof LivingEntity le) com.maxi.magic.SpellDamage.knock(le, position(), 1.2, 0.6);
		return r;
	}

	@Override
	protected List<ItemStack> loot(ServerLevel l, boolean ritual) {
		List<ItemStack> out = new ArrayList<>();
		out.add(new ItemStack(ModItems.STONE_CORE));
		out.add(pick(l, ModItems.scrolls(com.maxi.magic.PathType.EARTH)));
		// Earth or (the colossus guards the high peaks) Wind, like the Bone King's Bone or Necromancy
		if (l.random.nextFloat() < (ritual ? 0.7f : 0.35f)) out.add(new ItemStack(ModItems.randomGrimoire(l.random)));
		if (ritual && l.random.nextFloat() < 0.5f) out.add(randomScroll(l));
		return out;
	}

	@Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
	@Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.IRON_GOLEM_HURT; }
	@Override protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }
	@Override public float getVoicePitch() { return 0.4f; }
	@Override protected float getSoundVolume() { return 2.5f; }
	@Override public boolean causeFallDamage(float a, float b, DamageSource s) { return false; }

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide && walkAnimation.speed() > 0.3f && tickCount % 14 == 0)
			level().playSound(null, blockPosition(), SoundEvents.IRON_GOLEM_STEP, SoundSource.HOSTILE, 2f, 0.4f);
	}
}
