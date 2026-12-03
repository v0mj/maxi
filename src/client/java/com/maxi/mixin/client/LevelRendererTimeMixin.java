package com.maxi.mixin.client;

import com.maxi.paths.time.TimeZones;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Time zones: an entity whose tick is skipped still has old != new values from its last real tick. A stopped one is drawn with
 * partial tick 1 (body, limbs, position hold exactly where that tick left them); a slow one with the partial tick stretched over its
 * tick interval, so slow motion is smooth instead of stepped. The partial tick is changed here, before the position is interpolated,
 * by drawing the entity again with the new value (the guard keeps the second call from changing it once more).
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererTimeMixin {
	@Unique private boolean maxi$timeDrawing;

	@Shadow
	private void renderEntity(Entity entity, double camX, double camY, double camZ, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource) {
		throw new AssertionError();
	}

	@Inject(method = "renderEntity", at = @At("HEAD"), cancellable = true)
	private void maxi$time(Entity entity, double camX, double camY, double camZ, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, CallbackInfo ci) {
		if (maxi$timeDrawing || TimeZones.CLIENT.isEmpty()) return;
		float pt = TimeZones.renderPartial(entity, partialTick);
		if (pt == partialTick) return;
		maxi$timeDrawing = true;
		try {
			renderEntity(entity, camX, camY, camZ, pt, poseStack, bufferSource);
		} finally {
			maxi$timeDrawing = false;
		}
		ci.cancel();
	}
}
