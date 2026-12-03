package com.maxi.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mirror, Spiegelsprung: a walker who has melted into a puddle is not drawn as the player (MirrorFlowClient.hidden). */
@Mixin(PlayerRenderer.class)
public abstract class MirrorFlowRenderMixin {
	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
	private void maxi$flowHide(AbstractClientPlayer p, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
		if (com.maxi.client.fx.MirrorFlowClient.hidden(p)) ci.cancel();
	}
}
