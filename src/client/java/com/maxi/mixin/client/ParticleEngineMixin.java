package com.maxi.mixin.client;

import com.maxi.client.fx.MaxiParticle;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/** Vanilla only draws a fixed list of particle sheets; add the additive glow sheet at the end. */
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {
	private static List<ParticleRenderType> maxi$order;

	@Redirect(method = "render", at = @At(value = "FIELD", target = "Lnet/minecraft/client/particle/ParticleEngine;RENDER_ORDER:Ljava/util/List;", opcode = Opcodes.GETSTATIC))
	private List<ParticleRenderType> maxi$order() {
		return maxi$orderList();
	}

	private static List<ParticleRenderType> maxi$orderList() {
		if (maxi$order == null) {
			List<ParticleRenderType> l = new ArrayList<>(ParticleEngine.RENDER_ORDER);
			l.add(MaxiParticle.ADDITIVE);
			// opaque chrome (the mirror path's beads and crowns) goes in with the other opaque sheets, so translucent ones are drawn over it
			l.add(Math.max(0, l.indexOf(ParticleRenderType.PARTICLE_SHEET_OPAQUE)) + 1, com.maxi.client.fx.MercuryParticle.CHROME);
			maxi$order = List.copyOf(l);
		}
		return maxi$order;
	}

	/** Time zones: a particle in stopped time hangs still, in slow time crawls (the Time path's own particles are timeless). */
	@Inject(method = "tickParticle", at = @At("HEAD"), cancellable = true)
	private void maxi$time(Particle particle, CallbackInfo ci) {
		if (com.maxi.client.fx.TimeZonesClient.skipParticle(particle)) ci.cancel();
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void maxi$resetBlend(CallbackInfo ci) {
		RenderSystem.defaultBlendFunc();
		com.maxi.client.fx.MercuryParticle.after();
	}
}
