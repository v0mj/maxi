package com.maxi.mixin;

import com.maxi.perf.Perf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dev profiler (/maxi perf): counts every packet the server sends (particles, custom payloads, the rest). */
@Mixin(ServerCommonPacketListenerImpl.class)
public class ServerCommonPacketListenerPerfMixin {
	@Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V", at = @At("HEAD"), require = 0)
	private void maxi$perfPacket(Packet<?> packet, PacketSendListener listener, CallbackInfo ci) {
		if (Perf.active) Perf.onPacket(packet);
	}
}
