package com.maxi.boss;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** Ritual focus: used on the centre block of a correctly built ritual circle. */
public class RitualItem extends Item {
	public enum Kind { EARTH, BLOOD, NECRO, URGRUND }

	public final Kind kind;

	public RitualItem(Properties p, Kind kind) {
		super(p);
		this.kind = kind;
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		if (!(ctx.getLevel() instanceof ServerLevel l) || !(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
		String problem = Rituals.check(l, ctx.getClickedPos(), kind, p);
		if (problem != null) {
			p.displayClientMessage(Component.translatable(problem).withStyle(ChatFormatting.RED), true);
			return InteractionResult.FAIL;
		}
		if (!p.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
		Rituals.begin(l, ctx.getClickedPos(), kind, p);
		return InteractionResult.CONSUME;
	}

	@Override
	public boolean isFoil(ItemStack stack) { return true; }

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		String k = "ritual.maxi." + kind.name().toLowerCase();
		lines.add(Component.translatable(k + ".tip1").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable(k + ".tip2").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable(k + ".tip3").withStyle(ChatFormatting.DARK_GRAY));
	}
}
