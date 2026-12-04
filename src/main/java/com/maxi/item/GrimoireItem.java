package com.maxi.item;

import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The blank grimoire (crafted; old saves' universal grimoires become this). Read for 1.5 s, it chooses a path the reader
 * does not walk yet (every one with the same chance) and turns into that path's grimoire - which can be read or traded.
 */
public class GrimoireItem extends Item {
	public static final int READ_TICKS = 30;
	private static final int BLANK_COLOR = 0xB88AE0;

	public GrimoireItem(Properties p) { super(p); }

	@Override
	public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BLOCK; }

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity e) { return READ_TICKS; }

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(player.getItemInHand(hand));
	}

	@Override
	public void onUseTick(Level level, LivingEntity e, ItemStack stack, int remaining) {
		Grimoires.readingTick(level, e, BLANK_COLOR, READ_TICKS - remaining, READ_TICKS);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity e) {
		if (!(e instanceof ServerPlayer sp)) return stack;
		MagicData d = MagicState.get(sp);
		PathType path = Grimoires.roll(sp.getRandom(), d);
		ItemStack out = new ItemStack(ModItems.grimoire(path));
		level.playSound(null, sp.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.8f, 1.2f);
		level.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 0.8f);
		sp.displayClientMessage(Component.translatable("msg.maxi.grimoire.awakened", out.getHoverName()), true);
		// a held right-click must not read the new book straight away: it is a find to keep, trade or read on purpose
		sp.getCooldowns().addCooldown(out.getItem(), 60);
		if (sp.getAbilities().instabuild) {
			if (!sp.getInventory().add(out)) sp.drop(out, false);
			return stack;
		}
		stack.shrink(1);
		if (stack.isEmpty()) return out;
		if (!sp.getInventory().add(out)) sp.drop(out, false);
		return stack;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.maxi.grimoire.lore").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
		lines.add(Component.empty());
		lines.add(Component.translatable("item.maxi.grimoire.tip").withStyle(ChatFormatting.GRAY));
	}
}
