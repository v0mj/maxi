package com.maxi.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A vampire that has burst into bats or wrapped itself in its cloak is not drawn at all (held scythe included). */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
	/** The bone charge stance draws its own legs with knees (BoneStanceLegs): the vanilla legs and trousers are hidden. */
	@Inject(method = "setModelProperties", at = @At("TAIL"))
	private void maxi$boneStanceLegs(AbstractClientPlayer p, CallbackInfo ci) {
		if (!com.maxi.client.render.BoneStanceLegs.active(p)) return;
		var model = ((PlayerRenderer) (Object) this).getModel();
		model.leftLeg.visible = false;
		model.rightLeg.visible = false;
		model.leftPants.visible = false;
		model.rightPants.visible = false;
	}

	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
	private void maxi$hide(AbstractClientPlayer p, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
		if (com.maxi.client.fx.BloodFxClient.HIDDEN.contains(p.getId())) ci.cancel();
	}
}
