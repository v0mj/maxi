package com.maxi.mixin;

import com.maxi.paths.fate.BombMarks;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zuendung item bombs: a player picking one up (BombMarks.pickup: anyone but the owner explodes, the pickup is cancelled). */
@Mixin(ItemEntity.class)
public class BombItemPickupMixin {
	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void maxi$bombPickup(Player player, CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		if (self.level().isClientSide || self.hasPickUpDelay() || player.isSpectator()) return;
		if (BombMarks.pickup(self, player)) ci.cancel();
	}
}
