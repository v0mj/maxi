package com.maxi.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.maxi.paths.fate.BombMarks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Zuendung item bombs: an item dropped with Q (the selected slot) while sneaking becomes a bomb (BombMarks.dropped). */
@Mixin(ServerPlayer.class)
public class BombDropMixin {
	@ModifyExpressionValue(method = "drop(Z)Z", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;"))
	private ItemEntity maxi$itemBomb(ItemEntity e) {
		if (e != null) BombMarks.dropped((ServerPlayer) (Object) this, e);
		return e;
	}
}
