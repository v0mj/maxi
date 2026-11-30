package com.maxi.item;

import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.MagicServer;
import com.maxi.net.Net;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class GrimoireItem extends Item {
	public GrimoireItem(Properties p) { super(p); }

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer sp) {
			MagicData d = MagicState.get(sp);
			if (d.paths.size() >= 2) MagicServer.tell(sp, "msg.maxi.path.max");
			else if (d.mastered()) MagicServer.tell(sp, "msg.maxi.path.mastered");
			else {
				MagicState.sync(sp);
				ServerPlayNetworking.send(sp, new Net.OpenChoiceS2C(0));
			}
		}
		return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
	}

	@Override
	public boolean isFoil(ItemStack stack) { return true; }

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.maxi.grimoire.tip").withStyle(ChatFormatting.GRAY));
	}
}
