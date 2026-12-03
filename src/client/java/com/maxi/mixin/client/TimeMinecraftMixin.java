package com.maxi.mixin.client;

import com.maxi.client.fx.TimeZonesClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Time zones: held in stopped time you cannot strike or use anything (the server refuses it too). */
@Mixin(Minecraft.class)
public class TimeMinecraftMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void maxi$timeAttack(CallbackInfoReturnable<Boolean> cir) {
		if (TimeZonesClient.localStopped()) cir.setReturnValue(false);
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void maxi$timeContinue(boolean leftClick, CallbackInfo ci) {
		if (TimeZonesClient.localStopped()) ci.cancel();
	}

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void maxi$timeUse(CallbackInfo ci) {
		if (TimeZonesClient.localStopped()) ci.cancel();
	}
}
