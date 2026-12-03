package com.maxi.mixin.client;

import com.maxi.client.fate.CalamityCutscene;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fate calamity cutscenes: the white / red / water flashes over the whole screen. The game calls Gui.render even with the HUD hidden. */
@Mixin(Gui.class)
public abstract class CalamityHudMixin {
	@Inject(method = "render", at = @At("TAIL"))
	private void maxi$calamityFlash(GuiGraphics g, DeltaTracker dt, CallbackInfo ci) {
		CalamityCutscene.drawFlash(g, dt.getGameTimeDeltaPartialTick(false));
	}
}
