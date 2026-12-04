package com.maxi.mixin.client;

import com.maxi.client.fx.WindBodyClient;
import com.maxi.client.render.ChromeBuffers;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wind, Sturmgestalt: a body that is whole wind wears no armour (it would hang in the air round nothing). */
@Mixin(HumanoidArmorLayer.class)
public abstract class WindArmorMixin {
	@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"), cancellable = true)
	private void maxi$windNoArmour(PoseStack ps, MultiBufferSource buf, int light, LivingEntity e, float a, float b, float c, float d, float f, float g, CallbackInfo ci) {
		if (e instanceof AbstractClientPlayer p && !(buf instanceof ChromeBuffers) && WindBodyClient.skinHidden(p)) ci.cancel();
	}
}
