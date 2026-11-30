package com.maxi.mixin.client;

import com.maxi.client.ClientMagic;
import com.maxi.magic.Skill;
import com.maxi.magic.Skills;
import com.maxi.net.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In skill mode, right-click casts the selected skill (or starts holding a channelled one). */
@Mixin(Minecraft.class)
public class MinecraftMixin {
	@Shadow public LocalPlayer player;
	@Shadow private int rightClickDelay;

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void maxi$cast(CallbackInfo ci) {
		if (!ClientMagic.skillMode || player == null || !ClientMagic.hasMagic()) return;
		ci.cancel();
		rightClickDelay = 4;
		Skill s = Skills.get(ClientMagic.DATA.bar[ClientMagic.selected]);
		if (s != null && s.channelled()) {
			if (ClientMagic.channelSlot < 0) {
				ClientMagic.channelSlot = ClientMagic.selected;
				ClientPlayNetworking.send(new Net.ChannelC2S(ClientMagic.selected, true));
			}
			return;
		}
		long now = player.level().getGameTime();
		if (now - ClientMagic.lastCast < 4) return;
		ClientMagic.lastCast = now;
		ClientPlayNetworking.send(new Net.CastC2S(ClientMagic.selected));
	}
}
