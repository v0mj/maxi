package com.maxi.mixin.client;

import com.maxi.client.DevHook;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dev only: the finished frame, just before it is shown, for the in-game recorder (DevHook "rec", tools/film.ps1). */
@Mixin(Minecraft.class)
public class DevRecordMixin {
	@Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;updateDisplay()V"))
	private void maxi$recordFrame(boolean tick, CallbackInfo ci) {
		DevHook.frame((Minecraft) (Object) this);
	}
}
