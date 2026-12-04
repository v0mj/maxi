package com.maxi.mixin.client;

import com.maxi.client.fx.TimeZonesClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Time zones for the local player (their movement is computed on the client).
 * <ul>
 * <li>Stopped time: no falling, gliding or drifting; they hang where time caught them.</li>
 * <li>Slow time at rate r: real slow motion. A tick's change of velocity (gravity, drag, walking) is scaled by r² and a jump's push by
 * r, so a jump reaches the same height but takes 1/r as long, and a fall builds speed r² as fast. Walking reaches r × its normal speed
 * (TimeInputMixin scales the input by r).</li>
 * </ul>
 */
@Mixin(Player.class)
public abstract class TimePlayerMixin {
	@Unique private Vec3 maxi$v0;
	@Unique private float maxi$rate = 1f;

	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void maxi$time(Vec3 travel, CallbackInfo ci) {
		maxi$rate = 1f;
		if (!((Object) this instanceof LocalPlayer lp)) return;
		float r = TimeZonesClient.localRate();
		if (r <= 0f) {
			lp.setDeltaMovement(Vec3.ZERO);
			ci.cancel();
		} else if (r < 1f) {
			maxi$rate = r;
			maxi$v0 = lp.getDeltaMovement();
		}
	}

	@Inject(method = "travel", at = @At("TAIL"))
	private void maxi$timeAfter(Vec3 travel, CallbackInfo ci) {
		float r = maxi$rate;
		if (r >= 1f || maxi$v0 == null) return;
		Player p = (Player) (Object) this;
		p.setDeltaMovement(maxi$v0.add(p.getDeltaMovement().subtract(maxi$v0).scale(r * r)));
		maxi$v0 = null;
	}

	@Unique private Vec3 maxi$jump0;

	@Inject(method = "jumpFromGround", at = @At("HEAD"))
	private void maxi$jump(CallbackInfo ci) {
		maxi$jump0 = (Object) this instanceof LocalPlayer ? ((Player) (Object) this).getDeltaMovement() : null;
	}

	@Inject(method = "jumpFromGround", at = @At("TAIL"))
	private void maxi$jumpAfter(CallbackInfo ci) {
		if (maxi$jump0 == null) return;
		float r = TimeZonesClient.localRate();
		Player p = (Player) (Object) this;
		if (r > 0f && r < 1f) p.setDeltaMovement(maxi$jump0.add(p.getDeltaMovement().subtract(maxi$jump0).scale(r)));
		maxi$jump0 = null;
	}
}
