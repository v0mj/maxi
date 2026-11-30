package com.maxi.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the blood scythe's renderer who is holding it (it records the blade's path for the slash trail). */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
	@Inject(method = "renderArmWithItem", at = @At("HEAD"))
	private void maxi$holder(LivingEntity e, ItemStack stack, ItemDisplayContext ctx, HumanoidArm arm, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
		com.maxi.client.render.BloodScytheRenderer.holder = e;
	}

	@Inject(method = "renderArmWithItem", at = @At("RETURN"))
	private void maxi$holderEnd(LivingEntity e, ItemStack stack, ItemDisplayContext ctx, HumanoidArm arm, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
		com.maxi.client.render.BloodScytheRenderer.holder = null;
	}
}
