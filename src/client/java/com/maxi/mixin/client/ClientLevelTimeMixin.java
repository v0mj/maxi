package com.maxi.mixin.client;

import com.maxi.paths.time.TimeZones;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Time zones on the client: an entity in stopped or slowed time skips its client tick by the same rule as on the server (copy of the
 * zones in client TimeZonesClient), so it does not animate or predict its movement (an arrow in a stopped dome would otherwise keep flying).
 */
@Mixin(ClientLevel.class)
public class ClientLevelTimeMixin {
	@Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
	private void maxi$time(Entity entity, CallbackInfo ci) {
		if (!TimeZones.shouldTick(entity)) ci.cancel();
	}

	@Inject(method = "tickPassenger", at = @At("HEAD"), cancellable = true)
	private void maxi$timePassenger(Entity vehicle, Entity passenger, CallbackInfo ci) {
		if (TimeZones.passengerHeld(passenger)) ci.cancel();
	}
}
