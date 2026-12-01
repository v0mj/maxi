package com.maxi.item;

import com.maxi.magic.MagicData;
import com.maxi.magic.MagicServer;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Supplier;

/** The grimoire of one path: held to read it (2 s), it awakens that path and is consumed. */
public class PathGrimoireItem extends Item {
	public static final int READ_TICKS = 40;
	/** The client's copy of the player's magic, for the tooltip (set by the client entrypoint; null on a server). */
	public static Supplier<MagicData> clientData = () -> null;

	public final PathType path;
	public final GrimoireTier tier;

	public PathGrimoireItem(Properties p, PathType path) {
		super(p);
		this.path = path;
		this.tier = GrimoireTier.of(path);
	}

	@Override
	public Component getName(ItemStack stack) { return Component.translatable(getDescriptionId(stack)).withColor(tier.color); }

	@Override
	public boolean isFoil(ItemStack stack) { return tier == GrimoireTier.LEGENDARY; }

	@Override
	public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BLOCK; }

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity e) { return READ_TICKS; }

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		MagicData d = player instanceof ServerPlayer sp ? MagicState.get(sp) : clientData.get();
		String why = d == null ? null : MagicServer.pathBlocker(d, path);
		if (why != null) {
			if (player instanceof ServerPlayer sp) MagicServer.tell(sp, why);
			return InteractionResultHolder.fail(stack);
		}
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public void onUseTick(Level level, LivingEntity e, ItemStack stack, int remaining) {
		Grimoires.readingTick(level, e, path.color, READ_TICKS - remaining, READ_TICKS);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity e) {
		if (e instanceof ServerPlayer sp && MagicServer.unlockPath(sp, path) && !sp.getAbilities().instabuild) stack.shrink(1);
		return stack;
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity e, int slot, boolean selected) {
		if (!level.isClientSide && e instanceof ServerPlayer sp) Grimoires.discover(sp, stack, tier, path);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("tip.maxi.grimoire.path", Component.translatable(path.nameKey()).withColor(path.color)).withStyle(ChatFormatting.GRAY));
		lines.add(Component.literal("✦ ").append(Component.translatable(tier.key())).withColor(tier.color));
		lines.add(Component.translatable(getDescriptionId() + ".lore").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
		lines.add(Component.empty());
		MagicData d = clientData.get();
		String why = d == null ? null : MagicServer.pathBlocker(d, path);
		if (why != null) {
			lines.add(Component.translatable(why).withStyle(ChatFormatting.RED));
			return;
		}
		lines.add(Component.translatable("tip.maxi.grimoire.use").withStyle(ChatFormatting.GRAY));
		if (d != null && d.paths.size() == 1) lines.add(Component.translatable("tip.maxi.grimoire.hybrid").withStyle(ChatFormatting.GOLD));
		else lines.add(Component.translatable("tip.maxi.grimoire.new", Component.translatable(path.nameKey())).withStyle(ChatFormatting.GREEN));
	}
}
