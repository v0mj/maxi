package com.maxi.mixin;

import com.maxi.magic.MagicState;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Raised minions do not burn in daylight. */
@Mixin(Mob.class)
public class MobMixin {
	@Inject(method = "isSunBurnTick", at = @At("HEAD"), cancellable = true)
	private void maxi$noSunForMinions(CallbackInfoReturnable<Boolean> cir) {
		if (MagicState.minionOwner((Mob) (Object) this) != null) cir.setReturnValue(false);
	}
}
