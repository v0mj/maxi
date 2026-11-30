package com.maxi.registry;

import com.maxi.Maxi;
import com.maxi.fx.Fx;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.registry.ModParticles;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

public final class ModEffects {
	public static final Holder<MobEffect> BLEEDING = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Maxi.id("bleeding"), new Bleeding());
	public static final Holder<MobEffect> BOUND = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Maxi.id("bound"), new Bound());
	public static final Holder<MobEffect> CURSE = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Maxi.id("curse"), new Curse());
	/** Elixir of Wisdom: more magic XP while it lasts (amplifier 0 = x2, 1 = x3; MagicServer.addXp). */
	public static final Holder<MobEffect> MAGIC_BOOST = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Maxi.id("magic_boost"), new MobEffect(MobEffectCategory.BENEFICIAL, 0x7FE0FF) {});

	private ModEffects() {}

	public static void init() {}

	/** Undead, golems and other bloodless things never bleed. */
	public static boolean canBleed(LivingEntity e) {
		EntityType<?> t = e.getType();
		if (t.is(EntityTypeTags.UNDEAD)) return false;
		return t != EntityType.IRON_GOLEM && t != EntityType.SNOW_GOLEM && t != EntityType.BLAZE && t != EntityType.BREEZE
				&& t != EntityType.VEX && t != EntityType.ALLAY && t != EntityType.SLIME && t != EntityType.MAGMA_CUBE
				&& t != EntityType.SHULKER && t != EntityType.ARMOR_STAND && t != ModEntities.STONE_COLOSSUS && t != ModEntities.BONE_KING;
	}

	static class Bleeding extends MobEffect {
		Bleeding() { super(MobEffectCategory.HARMFUL, 0x8A0010); }

		@Override
		public boolean shouldApplyEffectTickThisTick(int duration, int amp) { return duration % 20 == 0; }

		@Override
		public boolean applyEffectTick(LivingEntity e, int amp) {
			if (e.level() instanceof ServerLevel l) {
				SpellDamage.hurt(e, null, null, PathType.BLOOD, (float) com.maxi.Config.dmg("blood_bleed_tick_base") + amp * (float) com.maxi.Config.dmg("blood_bleed_tick_per_stack"));
				Fx.bloodSplash(l, e.position().add(0, e.getBbHeight() * 0.6, 0), 4 + amp * 2, 0.12);
			}
			return true;
		}
	}

	static class Bound extends MobEffect {
		Bound() { super(MobEffectCategory.HARMFUL, 0x550000); }

		@Override
		public boolean shouldApplyEffectTickThisTick(int duration, int amp) { return true; }

		@Override
		public boolean applyEffectTick(LivingEntity e, int amp) {
			Vec3 v = e.getDeltaMovement();
			e.setDeltaMovement(0, Math.min(0, v.y), 0);
			e.hurtMarked = true;
			if (e instanceof Mob m) m.getNavigation().stop();
			if (e.level() instanceof ServerLevel l && e.tickCount % 3 == 0) {
				double a = e.tickCount * 0.5;
				int c = amp == 0 ? 0xC0102A : 0xD8D0B0;
				for (int i = 0; i < 3; i++) {
					double ang = a + i * 2.09;
					Fx.send(l, Fx.opt(amp == 0 ? ModParticles.GLOW : ModParticles.SPARK, c, 0.25f, 10, 0),
							e.position().add(Math.cos(ang) * 0.7, (e.tickCount % 20) / 20.0 * e.getBbHeight(), Math.sin(ang) * 0.7), 1, 0, 0);
				}
			}
			return true;
		}
	}

	static class Curse extends MobEffect {
		Curse() { super(MobEffectCategory.HARMFUL, 0x203820); }

		@Override
		public boolean shouldApplyEffectTickThisTick(int duration, int amp) { return duration % 10 == 0; }

		@Override
		public boolean applyEffectTick(LivingEntity e, int amp) {
			if (e.level() instanceof ServerLevel l) Fx.souls(l, e.position().add(0, e.getBbHeight() * 0.5, 0), 2, 0.4);
			return true;
		}
	}
}
