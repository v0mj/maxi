package com.maxi.mixin.client;

import com.maxi.client.anim.ScytheSwing;
import com.maxi.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * First person with the blood scythe: vanilla's attack swing and the re-equip dip are switched off, and the
 * scythe swing (ScytheSwing.firstPerson) moves the view-model instead, pivoting at the hand.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class FirstPersonScytheMixin {
	private static boolean maxi$scythe() {
		var p = Minecraft.getInstance().player;
		return p != null && p.getMainHandItem().is(ModItems.BLOOD_SCYTHE);
	}

	/** float arguments of renderArmWithItem: partialTicks (0), pitch (1), swingProgress (2), equippedProgress (3). */
	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private float maxi$noVanillaSwing(float swing) {
		return maxi$scythe() ? 0f : swing;
	}

	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private float maxi$noEquipDip(float equipped) {
		var p = Minecraft.getInstance().player;
		return maxi$scythe() && p != null && ScytheSwing.active(p.getId()) ? 0f : equipped;
	}

	@Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
	private void maxi$scytheSwing(AbstractClientPlayer player, float partialTicks, float pitch, InteractionHand hand, float swingProgress, ItemStack stack,
	                              float equippedProgress, PoseStack ps, MultiBufferSource buffer, int light, CallbackInfo ci) {
		if (hand == InteractionHand.MAIN_HAND && stack.is(ModItems.BLOOD_SCYTHE)) ScytheSwing.firstPerson(ps, player, partialTicks);
	}
}
