package com.maxi.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First person: while a weapon blow runs on the player rig, no vanilla hands (the rig draws the swung weapon instead). A spell pose has no first-person view of its own, so the hands stay. */
@Mixin(ItemInHandRenderer.class)
public abstract class RigHandsMixin {
	@Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void maxi$noHands(float pt, PoseStack ps, MultiBufferSource.BufferSource buf, LocalPlayer p, int light, CallbackInfo ci) {
		if (p != null && com.maxi.client.anim.WeaponSwing.owns(p.getId()) && com.maxi.client.anim.PlayerRig.active(p.getId()) && Minecraft.getInstance().options.getCameraType().isFirstPerson()) ci.cancel();
	}
}
