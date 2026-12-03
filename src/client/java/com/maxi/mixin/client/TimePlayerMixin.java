package com.maxi.mixin.client;

import com.maxi.client.fx.TimeZonesClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Time zones: the local player held in stopped time does not fall, glide or drift either; they hang where time caught them. */
@Mixin(Player.class)
public abstract class TimePlayerMixin {
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void maxi$time(Vec3 travel, CallbackInfo ci) {
		if ((Object) this instanceof LocalPlayer lp && TimeZonesClient.localStopped()) {
			lp.setDeltaMovement(Vec3.ZERO);
			ci.cancel();
		}
	}
}
