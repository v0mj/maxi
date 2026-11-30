package com.maxi.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.maxi.client.WeaponShow;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** First person: a path weapon that is out (WeaponShow) is drawn in the empty main hand instead of the bare arm. */
@Mixin(ItemInHandRenderer.class)
public abstract class WeaponFirstPersonMixin {
	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true)
	private ItemStack maxi$weapon(ItemStack stack, @Local(argsOnly = true) AbstractClientPlayer player, @Local(argsOnly = true) InteractionHand hand) {
		return hand == InteractionHand.MAIN_HAND ? WeaponShow.stack(player, stack) : stack;
	}
}
