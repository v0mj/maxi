package com.maxi.item;

import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** The Handbook of the Paths: right-click opens the guide (an owo-ui screen, client side). Every player gets one once, on first join. */
public class HandbookItem extends Item {
	/** Set by MaxiClient: opens the handbook screen. Nothing on a dedicated server. */
	public static Runnable clientOpen = () -> {};

	public HandbookItem(Properties p) { super(p); }

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide) clientOpen.run();
		else level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1f);
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.maxi.handbook.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		lines.add(Component.translatable("item.maxi.handbook.tip").withStyle(ChatFormatting.DARK_GRAY));
	}

	/** First join of a player: one handbook into the inventory (on the floor when it is full). Never again, not even after death. */
	public static void giveOnce(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (d.handbookGiven) return;
		d.handbookGiven = true;
		d.dirty = true;
		ItemStack book = new ItemStack(ModItems.HANDBOOK);
		if (!p.getInventory().add(book)) p.drop(book, false);
	}
}
