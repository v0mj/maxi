package com.maxi.item;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.MagicServer;
import com.maxi.magic.PathType;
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

/** Implants a second heart: triple blood reserve. Invisible: it only shows in the skill tree. */
public class SecondHeartItem extends Item {
	public SecondHeartItem(Properties p) { super(p); }

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player instanceof ServerPlayer sp) {
			MagicData d = MagicState.get(sp);
			if (!d.has(PathType.BLOOD)) { MagicServer.tell(sp, "msg.maxi.heart.not_blood"); return InteractionResultHolder.fail(stack); }
			if (d.secondHeart) { MagicServer.tell(sp, "msg.maxi.heart.already"); return InteractionResultHolder.fail(stack); }
			d.secondHeart = true;
			d.dirty = true;
			if (!sp.getAbilities().instabuild) stack.shrink(1);
			sp.hurt(sp.damageSources().magic(), 4f);
			Fx.bloodSplash(sp.serverLevel(), sp.position().add(0, 1.2, 0), 40, 0.35);
			Fx.flash(sp.serverLevel(), sp.position().add(0, 1.2, 0), PathType.BLOOD.color, 3f);
			sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 2f, 0.8f);
			sp.sendSystemMessage(Component.translatable("msg.maxi.heart.done").withStyle(ChatFormatting.DARK_RED));
			MagicState.sync(sp);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.maxi.second_heart.tip").withStyle(ChatFormatting.DARK_RED));
	}
}
