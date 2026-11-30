package com.maxi.mixin.client;

import com.maxi.client.anim.ClientPoses;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Layers casting poses over the player model (sleeves and jacket copy the arms afterwards). */
@Mixin(HumanoidModel.class)
public class HumanoidModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void maxi$casting(LivingEntity e, float limb, float limbAmt, float age, float yaw, float pitch, CallbackInfo ci) {
		if (e instanceof Player) ClientPoses.applyPlayer((HumanoidModel<?>) (Object) this, e, age);
	}
}
