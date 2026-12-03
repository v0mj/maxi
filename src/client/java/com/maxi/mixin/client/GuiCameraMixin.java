package com.maxi.mixin.client;

import com.maxi.client.fate.PossessClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla draws the hotbar, health and food only when the camera entity is a player. While the camera sits in the Fate spirit
 * (PossessClient), it is still your hotbar: hand the HUD the local player.
 */
@Mixin(Gui.class)
public abstract class GuiCameraMixin {
	@Inject(method = "getCameraPlayer", at = @At("RETURN"), cancellable = true)
	private void maxi$spiritHud(CallbackInfoReturnable<Player> cir) {
		if (cir.getReturnValue() == null && PossessClient.controlling()) cir.setReturnValue(Minecraft.getInstance().player);
	}
}
