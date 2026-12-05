package com.maxi.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Pulverherz (powder_heart): a warm, sulphur-smelling heart found only in treasure (buried treasure, ancient cities, bastion
 * treasure; LootInjector). Food that can always be eaten: it fills a little, burns a moment in the throat (flames, lava pops, a
 * fire-charge crackle) and gives fire resistance. A walker of the Zuendung path who eats it awakens the hidden secret Pulverherz
 * (fate_heart: their Grossbombe heals them; paths/fate/BombSecrets).
 */
public class PowderHeartItem extends Item {
	public PowderHeartItem(Properties p) { super(p); }

	/** Rare, 16 to a stack, food that can always be eaten. */
	public static Properties props() {
		return new Properties().rarity(Rarity.RARE).stacksTo(16)
				.food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.8f).alwaysEdible().build());
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		ItemStack out = super.finishUsingItem(stack, level, user);
		if (user instanceof ServerPlayer p && level instanceof ServerLevel l) {
			Vec3 mouth = p.getEyePosition().add(p.getLookAngle().scale(0.4)).add(0, -0.2, 0);
			l.sendParticles(ParticleTypes.FLAME, mouth.x, mouth.y, mouth.z, 10, 0.15, 0.1, 0.15, 0.03);
			l.sendParticles(ParticleTypes.SMOKE, mouth.x, mouth.y, mouth.z, 8, 0.15, 0.1, 0.15, 0.02);
			l.sendParticles(ParticleTypes.LAVA, p.getX(), p.getY() + 1, p.getZ(), 4, 0.3, 0.3, 0.3, 0);
			l.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.7f, 1.3f);
			l.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.4f, 0.8f);
			p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600, 0));
			com.maxi.paths.fate.BombSecrets.awaken(p, "fate_heart");
		}
		return out;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.maxi.powder_heart.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}
}
