package com.maxi.mixin.client;

import com.maxi.client.render.MirrorBodyLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mirror path, first person: the arm you see is chrome. In the mastery (the whole body liquid) it replaces the skin arm; with the passive
 * tier the chrome of the mask is drawn over the skin arm the game has just drawn; a Mirror skill's arm morph is drawn the same way (handPulse).
 */
@Mixin(PlayerRenderer.class)
public abstract class MirrorHandMixin {
	@Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
	private void maxi$chromeHand(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		if (MirrorBodyLayer.hand((PlayerRenderer) (Object) this, ps, light, p, arm)) ci.cancel();
	}

	@Inject(method = "renderHand", at = @At("TAIL"))
	private void maxi$maskHand(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		MirrorBodyLayer.handMask((PlayerRenderer) (Object) this, ps, light, p, arm, sleeve);
	}

	@Inject(method = "renderHand", at = @At("TAIL"))
	private void maxi$pulseHand(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		MirrorBodyLayer.handPulse((PlayerRenderer) (Object) this, ps, light, p, arm, sleeve);
	}
}
