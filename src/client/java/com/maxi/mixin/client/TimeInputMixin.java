package com.maxi.mixin.client;

import com.maxi.client.fx.TimeZonesClient;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Time zones: held in stopped time you cannot walk, jump or sneak (the camera still turns); in a slow zone your own walking is scaled by the rate. */
@Mixin(KeyboardInput.class)
public abstract class TimeInputMixin extends net.minecraft.client.player.Input {
	@Inject(method = "tick", at = @At("TAIL"))
	private void maxi$time(boolean slow, float slowFactor, CallbackInfo ci) {
		float r = TimeZonesClient.localRate();
		if (r >= 1f) return;
		if (r <= 0f) {
			up = down = left = right = jumping = shiftKeyDown = false;
			leftImpulse = forwardImpulse = 0;
			return;
		}
		leftImpulse *= r;
		forwardImpulse *= r;
	}
}
