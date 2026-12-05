package com.maxi.mixin;

import com.maxi.paths.fate.BombMarks;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zuendung item bombs: any player dropping a carried bomb stack (Q, the inventory screen, death) puts the mark back on the item. */
@Mixin(Player.class)
public class BombCarryDropMixin {
	@Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("RETURN"))
	private void maxi$carriedDrop(ItemStack stack, boolean scatter, boolean thrower, CallbackInfoReturnable<ItemEntity> cir) {
		Player self = (Player) (Object) this;
		if (!self.level().isClientSide) BombMarks.carriedDrop(self, cir.getReturnValue());
	}
}
