package com.maxi.mixin.client;

import com.maxi.client.render.DecayBody;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A rotting body (a player, a zombie, a husk) is drawn carved: once the model is posed, its own parts are hidden for this
 * draw and DecayLayer draws the carved body on them (DecayBody); after the draw the parts are shown again (the model is
 * shared by every creature of its kind). The first-person hand never comes through here.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingRendererDecayMixin<T extends LivingEntity, M extends EntityModel<T>> {
	@Shadow protected M model;

	@Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER))
	private void maxi$carve(T e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
		if (model instanceof HumanoidModel<?> h && DecayBody.carvable(e) && DecayBody.tier(e) > 0) {
			h.setAllVisible(false);
			DecayBody.hidden = e.getId();
		}
	}

	@Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("RETURN"))
	private void maxi$uncarve(T e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
		if (DecayBody.hidden == e.getId()) {
			if (model instanceof HumanoidModel<?> h) h.setAllVisible(true);
			DecayBody.hidden = -1;
		}
	}
}
