package com.maxi.mixin;

import com.maxi.paths.wind.WindForm;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Wind, Sturmgestalt: a shot that reaches a body of wind flies through it. The hit is not handled at all (no damage, no bounce,
 * nothing stuck in the body), the projectile just goes on; the puff of air it leaves is WindForm.passThrough.
 */
@Mixin(Projectile.class)
public abstract class WindProjectileMixin {
	@Inject(method = "hitTargetOrDeflectSelf", at = @At("HEAD"), cancellable = true)
	private void maxi$windPassThrough(HitResult hit, CallbackInfoReturnable<ProjectileDeflection> cir) {
		if (hit instanceof EntityHitResult eh && WindForm.passThrough(eh.getEntity(), (Projectile) (Object) this, eh)) cir.setReturnValue(ProjectileDeflection.NONE);
	}
}
