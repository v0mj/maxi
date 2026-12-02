package com.maxi.mixin;

import com.maxi.perf.Perf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dev profiler (/maxi perf): times every entity tick per entity type. Costs one static boolean read while the profiler is off. */
@Mixin(ServerLevel.class)
public class ServerLevelPerfMixin {
	@Inject(method = "tickNonPassenger", at = @At("HEAD"), require = 0)
	private void maxi$perfStart(Entity entity, CallbackInfo ci) {
		if (Perf.active) Perf.entityStart();
	}

	@Inject(method = "tickNonPassenger", at = @At("RETURN"), require = 0)
	private void maxi$perfEnd(Entity entity, CallbackInfo ci) {
		if (Perf.active) Perf.entityEnd(entity);
	}
}
