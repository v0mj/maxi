package com.maxi.mixin;

import com.maxi.paths.time.TimeZones;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Time zones (paths/time/TimeZones): an entity in stopped time does not get its tick at all, one in slow time only the ticks its rate
 * allows. tickNonPassenger is the one place every entity (and, through it, its passengers) is ticked from. Costs one list-emptiness
 * check per entity while no zone exists.
 */
@Mixin(ServerLevel.class)
public class ServerLevelTimeMixin {
	@Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
	private void maxi$time(Entity entity, CallbackInfo ci) {
		if (!TimeZones.shouldTick(entity)) ci.cancel();
	}

	/** A rider is ticked with its vehicle; it only misses that when it alone is held (Stasis on the rider). */
	@Inject(method = "tickPassenger", at = @At("HEAD"), cancellable = true)
	private void maxi$timePassenger(Entity vehicle, Entity passenger, CallbackInfo ci) {
		if (TimeZones.passengerHeld(passenger)) ci.cancel();
	}
}
