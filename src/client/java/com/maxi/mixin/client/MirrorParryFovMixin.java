package com.maxi.mixin.client;

import com.maxi.client.fx.MirrorParryClient;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mirror, perfect parry: the lens pulls in while time slows (MirrorParryClient.fov). */
@Mixin(GameRenderer.class)
public abstract class MirrorParryFovMixin {
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void maxi$mirrorFov(Camera camera, float pt, boolean useSetting, CallbackInfoReturnable<Double> cir) {
		if (!useSetting) return;
		double v = cir.getReturnValue();
		double f = MirrorParryClient.fov(v);
		if (f != v) cir.setReturnValue(f);
	}
}
