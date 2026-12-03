package com.maxi.mixin.client;

import com.maxi.client.fx.MirrorParryClient;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Mirror, perfect parry: the clock the game ticks by (not the UI's) is read through MirrorParryClient.warp, which runs slower
 * for a moment. The server keeps its own time; this only makes the client's world interpolate and tick in slow motion.
 */
@Mixin(DeltaTracker.Timer.class)
public abstract class MirrorTimerMixin {
	@ModifyVariable(method = "advanceGameTime", at = @At("HEAD"), argsOnly = true)
	private long maxi$warp(long real) {
		return MirrorParryClient.warp(real);
	}
}
