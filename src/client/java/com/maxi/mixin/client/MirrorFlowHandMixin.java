package com.maxi.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mirror, Spiegelsprung: as a puddle you have no hands in first person (MirrorFlowClient.handsHidden). */
@Mixin(ItemInHandRenderer.class)
public abstract class MirrorFlowHandMixin {
	@Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void maxi$flowHands(float pt, PoseStack ps, MultiBufferSource.BufferSource buf, LocalPlayer player, int light, CallbackInfo ci) {
		if (com.maxi.client.fx.MirrorFlowClient.handsHidden()) ci.cancel();
	}
}
