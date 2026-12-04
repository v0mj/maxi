package com.maxi.item;

import com.maxi.fx.Fx;
import com.maxi.magic.*;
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

/** Teaches a secret ability; only usable by players on the scroll's path. */
public class SecretScrollItem extends Item {
	public final PathType path;
	public final String skill;

	public SecretScrollItem(Properties p, PathType path, String skill) {
		super(p);
		this.path = path;
		this.skill = skill;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player instanceof ServerPlayer sp) {
			MagicData d = MagicState.get(sp);
			if (!d.has(path)) { MagicServer.tell(sp, "msg.maxi.scroll.wrong_path", Component.translatable(path.nameKey())); return InteractionResultHolder.fail(stack); }
			if (d.unlocked.contains(skill)) { MagicServer.tell(sp, "msg.maxi.scroll.known"); return InteractionResultHolder.fail(stack); }
			d.unlocked.add(skill);
			if (Skills.get(skill) != null) for (int i = 0; i < 5; i++) if (d.bar[i] == null) { d.bar[i] = skill; break; }
			d.dirty = true;
			if (!sp.getAbilities().instabuild) stack.shrink(1);
			Fx.pathAwaken(sp.serverLevel(), sp, path);
			sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.6f);
			sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 0.6f);
			sp.sendSystemMessage(Component.translatable("msg.maxi.scroll.learned", Component.translatable("skill.maxi." + skill)).withColor(path.color));
			MagicState.sync(sp);
			MaxiAdvancements.award(sp, "scroll");
			if (com.maxi.registry.ModItems.scrolls(path).stream().allMatch(i -> d.unlocked.contains(((SecretScrollItem) i).skill))) MaxiAdvancements.award(sp, "scroll_all");
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public boolean isFoil(ItemStack stack) { return true; }

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("skill.maxi." + skill).withColor(path.color));
		lines.add(Component.translatable("skill.maxi." + skill + ".desc").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("item.maxi.scroll.path", Component.translatable(path.nameKey())).withStyle(ChatFormatting.DARK_GRAY));
	}
}
