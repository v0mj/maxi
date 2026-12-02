package com.maxi.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skeleton rip: the cutscene is framed for its own field of view, not the player's (RipClient.Cam.fov: tension zoom, punch at the tear). */
@Mixin(GameRenderer.class)
public abstract class RipFovMixin {
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void maxi$ripFov(Camera camera, float pt, boolean useSetting, CallbackInfoReturnable<Double> cir) {
		if (useSetting && com.maxi.client.fx.RipClient.Cam.active()) cir.setReturnValue(com.maxi.client.fx.RipClient.Cam.fov(pt));
	}
}
