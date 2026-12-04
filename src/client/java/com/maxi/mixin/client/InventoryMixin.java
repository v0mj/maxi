package com.maxi.mixin.client;

import com.maxi.client.ClientMagic;
import com.maxi.client.MaxiClient;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The mouse wheel with Alt held (key.maxi.pick) scrolls through the skill bar (R casts the one picked); without Alt, the hotbar. */
@Mixin(Inventory.class)
public class InventoryMixin {
	@Inject(method = "swapPaint", at = @At("HEAD"), cancellable = true)
	private void maxi$scrollSkills(double dir, CallbackInfo ci) {
		if (MaxiClient.PICK == null || !MaxiClient.PICK.isDown() || !ClientMagic.hasMagic()) return;
		ClientMagic.selected = Math.floorMod(ClientMagic.selected - (int) Math.signum(dir), 5);
		ci.cancel();
	}
}
