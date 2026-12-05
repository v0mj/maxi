package com.maxi.mixin.client;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skeleton rip and scripted camera scenes (CalamityCutscene): the mouse does not turn you while the scene holds you; what it moved meanwhile is dropped. */
@Mixin(MouseHandler.class)
public abstract class RipTurnMixin {
	@Shadow private double accumulatedDX;
	@Shadow private double accumulatedDY;

	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void maxi$lock(double time, CallbackInfo ci) {
		if (!com.maxi.client.fx.RipClient.locked() && !com.maxi.client.fate.CalamityCutscene.locked()) return;
		accumulatedDX = 0;
		accumulatedDY = 0;
		ci.cancel();
	}
}
