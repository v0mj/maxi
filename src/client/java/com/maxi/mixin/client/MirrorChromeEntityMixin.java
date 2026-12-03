package com.maxi.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.maxi.client.fx.MirrorChromeClient;
import com.maxi.client.render.ChromeBuffers;
import com.maxi.client.render.ChromeState;
import com.maxi.client.render.MirrorBlob;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Mirror: what a copy fires (arrows, fireballs, fangs, skulls, wind charges, shulker bullets, potions) and the statues of Quecksilberblüte are
 * drawn in chrome. The renderer of the entity gets the chrome buffer in place of the real one; a flat sprite shot also gets a blob of liquid
 * metal (MirrorBlob). Not inside a chrome scope that is already open (the cabinet's reflections draw through one).
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class MirrorChromeEntityMixin {
	@WrapOperation(method = "render",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
	private void maxi$chromeShot(EntityRenderer<Entity> renderer, Entity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light, Operation<Void> original) {
		if (buf instanceof ChromeBuffers || !MirrorChromeClient.has(e)) {
			original.call(renderer, e, yaw, pt, ps, buf, light);
			return;
		}
		try (ChromeBuffers cb = ChromeBuffers.open(new ChromeState().liquid(MirrorChromeClient.liquid(e, pt)))) {
			// a flat sprite shot (fireball, potion) is only its blob of liquid metal: the sprite is not drawn
			if (MirrorBlob.wants(e)) MirrorBlob.draw(e, ps, cb, pt, light);
			else original.call(renderer, e, yaw, pt, ps, cb, light);
		}
	}
}
