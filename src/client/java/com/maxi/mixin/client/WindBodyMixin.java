package com.maxi.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.maxi.client.fx.WindBodyClient;
import com.maxi.client.render.ChromeBuffers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Wind, Sturmgestalt: once the whole body is wind the player's own skin is not drawn (WindBodyLayer draws the wind in its place). */
@Mixin(LivingEntityRenderer.class)
public abstract class WindBodyMixin<T extends LivingEntity, M extends EntityModel<T>> {
	@WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
	private void maxi$windSkin(EntityModel<T> model, PoseStack ps, VertexConsumer vc, int light, int overlay, int colour, Operation<Void> original,
	                           @Local(argsOnly = true) LivingEntity e, @Local(argsOnly = true) MultiBufferSource buf) {
		if (e instanceof AbstractClientPlayer p && !(buf instanceof ChromeBuffers) && WindBodyClient.skinHidden(p)) return;
		original.call(model, ps, vc, light, overlay, colour);
	}
}
