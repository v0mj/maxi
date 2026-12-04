package com.maxi.boss;

import com.maxi.fx.Fx;
import com.maxi.magic.PathType;
import com.maxi.paths.necro.NecroSkills;
import com.maxi.registry.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Necromancy boss: a crowned skeleton lord that raises guards and hurls souls. */
public class BoneKing extends BossBase {
	public static final int CAST = 1, SUMMON = 2, CAGE = 3;

	@Override
	protected String clip(int a) { return switch (a) { case CAST -> "cast"; case SUMMON -> "summon"; case CAGE -> "cage"; default -> null; }; }
	private int boltCd = 40, summonCd = 80, cageCd = 140;
	private final List<Mob> guards = new ArrayList<>();

	public BoneKing(EntityType<? extends Monster> type, Level level) {
		super(type, level, BossEvent.BossBarColor.GREEN);
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 380).add(Attributes.ARMOR, 10).add(Attributes.ATTACK_DAMAGE, 12)
				.add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(Attributes.SCALE, 1.5);
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor l, DifficultyInstance diff, MobSpawnType type, SpawnGroupData data) {
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
		setDropChance(EquipmentSlot.MAINHAND, 0);
		return super.finalizeSpawn(l, diff, type, data);
	}

	@Override
	protected void bossTick(ServerLevel l, LivingEntity t) {
		float sp = phase2() ? 0.6f : 1f;
		boltCd--; summonCd--; cageCd--;
		guards.removeIf(g -> !g.isAlive());
		if (phase2() && !isMinion()) BossAttacks.soulAura(l, this, 6, 3 * power(), tickCount);
		Vec3 hand = position().add(0, getBbHeight() * 0.8, 0);
		if (boltCd <= 0) {
			play(CAST);
			boltCd = (int) (60 * sp);
			BossAttacks.bolts(l, this, hand, t, phase2() ? 7 : 5, 6 * power());
		} else if (summonCd <= 0 && guards.size() < (phase2() ? 6 : 4) && !isMinion()) {
			play(SUMMON);
			summonCd = (int) (260 * sp);
			for (int i = 0; i < 2; i++) {
				Mob g = (random.nextBoolean() ? EntityType.WITHER_SKELETON : EntityType.SKELETON).create(l);
				if (g == null) continue;
				Vec3 at = position().add(random.nextGaussian() * 3, 0, random.nextGaussian() * 3);
				g.moveTo(at.x, getY(), at.z, getYRot(), 0);
				g.finalizeSpawn(l, l.getCurrentDifficultyAt(g.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
				g.setTarget(t);
				if (g instanceof WitherSkeleton) g.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
				l.addFreshEntity(g);
				guards.add(g);
				Fx.souls(l, at, 16, 0.6);
				Fx.flash(l, at.add(0, 1, 0), 0x5CFFB4, 3f);
			}
			l.playSound(null, blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 2f, 0.5f);
		} else if (cageCd <= 0 && hasLineOfSight(t)) {
			play(CAGE);
			cageCd = (int) (200 * sp);
			NecroSkills.cageAt(l, this, t, 50);
			NecroSkills.applyCurse(t, 100);
		}
	}

	@Override
	protected List<ItemStack> loot(ServerLevel l, boolean ritual) {
		List<ItemStack> out = new ArrayList<>();
		out.add(new ItemStack(ModItems.BONE_CROWN));
		out.add(pick(l, ModItems.scrolls(PathType.NECRO)));
		if (l.random.nextFloat() < (ritual ? 0.7f : 0.35f)) out.add(new ItemStack(ModItems.randomGrimoire(l.random)));
		if (ritual && l.random.nextFloat() < 0.5f) out.add(randomScroll(l));
		return out;
	}

	@Override
	public void die(DamageSource src) {
		super.die(src);
		for (Mob g : guards) if (g.isAlive()) g.kill();
	}

	@Override protected SoundEvent getAmbientSound() { return SoundEvents.WITHER_SKELETON_AMBIENT; }
	@Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.WITHER_SKELETON_HURT; }
	@Override protected SoundEvent getDeathSound() { return SoundEvents.WITHER_DEATH; }
	@Override public float getVoicePitch() { return 0.5f; }
	@Override protected float getSoundVolume() { return 2f; }
}
