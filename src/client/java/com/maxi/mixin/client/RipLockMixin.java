package com.maxi.mixin.client;

import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skeleton rip: no walking, jumping or sneaking while the scene holds you (RipClient.locked); the same while you fly the Fate spirit (PossessClient.locked). */
@Mixin(KeyboardInput.class)
public abstract class RipLockMixin extends net.minecraft.client.player.Input {
	@Inject(method = "tick", at = @At("TAIL"))
	private void maxi$lock(boolean slow, float slowFactor, CallbackInfo ci) {
		if (!com.maxi.client.fx.RipClient.locked() && !com.maxi.client.fate.PossessClient.locked()) return;
		up = down = left = right = jumping = shiftKeyDown = false;
		leftImpulse = forwardImpulse = 0;
	}
}
