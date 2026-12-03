package com.maxi.mixin;

import com.maxi.paths.mirror.MirrorParry;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mirror: a small fireball in the walker's chrome (tagged) does not set the block it hits alight. */
@Mixin(SmallFireball.class)
public abstract class MirrorFireballMixin {
	@Inject(method = "onHitBlock", at = @At("HEAD"), cancellable = true)
	private void maxi$chromeFireball(BlockHitResult hit, CallbackInfo ci) {
		if (((SmallFireball) (Object) this).getTags().contains(MirrorParry.TAG)) ci.cancel();
	}
}
