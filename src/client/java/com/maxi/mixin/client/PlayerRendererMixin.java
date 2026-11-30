package com.maxi.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A vampire that has burst into bats or wrapped itself in its cloak is not drawn at all (held scythe included); a player
 * in a Maxi animation is drawn on the player rig (PlayerRigRenderer) instead of the vanilla model.
 */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {

	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
	private void maxi$hide(AbstractClientPlayer p, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
		if (com.maxi.client.fx.BloodFxClient.HIDDEN.contains(p.getId())) { ci.cancel(); return; }
		// a Maxi animation runs: the player is drawn on the player rig (knees, elbows) instead of the vanilla model
		if (com.maxi.client.render.PlayerRigRenderer.handles(p)) {
			com.maxi.client.render.PlayerRigRenderer.render(p, pt, ps, buf, light, false);
			ci.cancel();
		}
	}
}
