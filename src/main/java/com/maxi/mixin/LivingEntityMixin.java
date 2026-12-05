package com.maxi.mixin;

import com.maxi.paths.bone.BoneOvergrowthEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skeletal overgrowth: a body grown over with bone takes less damage. Cut here, once per hit, on the server: after
 * armour, resistance and enchantments (getDamageAfterMagicAbsorb is the last step of actuallyHurt for every living
 * entity, players included), before absorption hearts and health. Every kind of damage passes through it.
 */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
	@Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"), cancellable = true)
	private void maxi$overgrowth(DamageSource src, float amount, CallbackInfoReturnable<Float> cir) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (self.level().isClientSide) return;
		float k = BoneOvergrowthEntity.reduction(self, src, cir.getReturnValueF()) * com.maxi.paths.mirror.MirrorParry.damageFactor(self, src)
				// the Alchemist: a frost elixir hardens its drinker; a brittle creature takes more from blows and arrows
				// (alchemy spells already count the brittleness themselves)
				* com.maxi.paths.alchemy.Alchemy.damageTaken(self)
				// Zuendung: Explosionsfest takes the edge off every explosion that is not your own
				* com.maxi.paths.fate.FatePassives.damageFactor(self, src)
				* (src.is(com.maxi.magic.SpellDamage.SPELL) ? 1f : com.maxi.paths.alchemy.Alchemy.damageFactor(self));
		if (k != 1f) cir.setReturnValue(cir.getReturnValueF() * k);
	}
}
