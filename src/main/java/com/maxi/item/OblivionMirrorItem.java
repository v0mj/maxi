package com.maxi.item;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.MagicServer;
import com.maxi.paths.necro.Minions;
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

/** Wipes paths, levels, points and the skill bar. The Second Heart and learned scrolls stay. */
public class OblivionMirrorItem extends Item {
	public OblivionMirrorItem(Properties p) { super(p); }

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player instanceof ServerPlayer sp) {
			MagicData d = MagicState.get(sp);
			if (d.paths.isEmpty()) { MagicServer.tell(sp, "msg.maxi.mirror.nothing"); return InteractionResultHolder.fail(stack); }
			if (!sp.isShiftKeyDown()) { MagicServer.tell(sp, "msg.maxi.mirror.confirm"); return InteractionResultHolder.fail(stack); }
			Minions.releaseAll(sp);
			d.resetPaths();
			if (!sp.getAbilities().instabuild) stack.shrink(1);
			Fx.burst(sp.serverLevel(), sp.position().add(0, 1, 0), 0xB0C8FF, 60, 0.5, 0.4f);
			sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1f, 0.5f);
			sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1f, 0.7f);
			sp.sendSystemMessage(Component.translatable("msg.maxi.mirror.done").withStyle(ChatFormatting.AQUA));
			MagicState.sync(sp);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public boolean isFoil(ItemStack stack) { return true; }

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.maxi.oblivion_mirror.tip").withStyle(ChatFormatting.GRAY));
	}
}
