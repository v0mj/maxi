package com.maxi.item;

import com.maxi.registry.ModEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Elixir of Wisdom: drink it for double (or, the great one, triple) magic XP for an hour.
 * A weaker elixir never replaces a stronger one that is still running; the same strength restarts the hour.
 */
public class WisdomElixirItem extends Item {
	public final int multiplier;

	public WisdomElixirItem(Properties props, int multiplier) {
		super(props.stacksTo(16));
		this.multiplier = multiplier;
	}

	static int ticks() { return (int) com.maxi.Config.dmg("xp_booster_ticks"); }

	@Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
	@Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 32; }
	@Override public boolean isFoil(ItemStack stack) { return multiplier >= 3; }

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		var active = player.getEffect(ModEffects.MAGIC_BOOST);
		if (active != null && active.getAmplifier() + 2 > multiplier) {
			if (!level.isClientSide) player.displayClientMessage(Component.translatable("msg.maxi.elixir.stronger"), true);
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		return ItemUtils.startUsingInstantly(level, player, hand);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		if (user instanceof ServerPlayer p && level instanceof ServerLevel l) {
			p.addEffect(new MobEffectInstance(ModEffects.MAGIC_BOOST, ticks(), multiplier - 2, false, true, true));
			p.displayClientMessage(Component.translatable("msg.maxi.elixir.drunk", multiplier, ticks() / 1200), true);
			l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.6, 0.4, 0.35);
			l.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.2, p.getZ(), 60, 0.6, 0.8, 0.6, 0.6);
			l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, multiplier >= 3 ? 1.4f : 1.1f);
			l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.2f);
		}
		if (user instanceof Player pl && !pl.getAbilities().instabuild) stack.shrink(1);
		return stack;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.maxi.wisdom_elixir.tooltip", multiplier, ticks() / 1200).withStyle(net.minecraft.ChatFormatting.AQUA));
	}
}
