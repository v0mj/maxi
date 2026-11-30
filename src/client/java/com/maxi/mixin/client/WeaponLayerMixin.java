package com.maxi.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.maxi.client.WeaponShow;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Third person: a path weapon that is out (WeaponShow) is drawn in the empty main hand. */
@Mixin(ItemInHandLayer.class)
public abstract class WeaponLayerMixin {
	@ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack maxi$weapon(ItemStack real, @Local(argsOnly = true) LivingEntity e) {
		return WeaponShow.stack(e, real);
	}
}
