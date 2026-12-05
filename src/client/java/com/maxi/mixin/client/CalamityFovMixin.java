package com.maxi.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Scripted camera scenes (CalamityCutscene): the scene's own lens (shot lens plus kicks), the game's own when none runs (CalamityCutscene.fov). */
@Mixin(GameRenderer.class)
public abstract class CalamityFovMixin {
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void maxi$calamityFov(Camera camera, float pt, boolean useSetting, CallbackInfoReturnable<Double> cir) {
		if (!useSetting || com.maxi.client.fx.RipClient.Cam.active()) return;
		double v = cir.getReturnValue();
		double f = com.maxi.client.fate.CalamityCutscene.fov(v, pt);
		if (f != v) cir.setReturnValue(f);
	}
}
