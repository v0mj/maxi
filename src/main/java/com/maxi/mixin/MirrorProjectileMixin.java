package com.maxi.mixin;

import com.maxi.paths.mirror.MirrorLiquid;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mirror, Flüssiges Metall: a shot that reaches a body of liquid metal flies through it. The hit is not handled at all (no damage, no
 * bounce, nothing stuck in the body), the projectile just goes on; the hole it leaves is MirrorLiquid.passThrough.
 */
@Mixin(Projectile.class)
public abstract class MirrorProjectileMixin {
	@Inject(method = "hitTargetOrDeflectSelf", at = @At("HEAD"), cancellable = true)
	private void maxi$passThrough(HitResult hit, CallbackInfoReturnable<ProjectileDeflection> cir) {
		if (hit instanceof EntityHitResult eh && MirrorLiquid.passThrough(eh.getEntity(), (Projectile) (Object) this, eh)) cir.setReturnValue(ProjectileDeflection.NONE);
	}
}
