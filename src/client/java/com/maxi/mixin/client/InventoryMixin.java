package com.maxi.mixin.client;

import com.maxi.client.ClientMagic;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The mouse wheel scrolls the skill bar while skill mode is on. */
@Mixin(Inventory.class)
public class InventoryMixin {
	@Inject(method = "swapPaint", at = @At("HEAD"), cancellable = true)
	private void maxi$scrollSkills(double dir, CallbackInfo ci) {
		if (ClientMagic.handHolding()) {
			net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.maxi.net.Net.HandReachC2S((int) Math.signum(dir)));
			ci.cancel();
			return;
		}
		if (!ClientMagic.skillMode) return;
		int d = (int) Math.signum(dir);
		ClientMagic.selected = Math.floorMod(ClientMagic.selected - d, 5);
		ci.cancel();
	}
}
