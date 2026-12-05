package com.maxi.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.maxi.paths.fate.BombMarks;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Zuendung item bombs: a mob picking one up explodes instead (BombMarks.pickup). */
@Mixin(Mob.class)
public class BombMobPickupMixin {
	@WrapWithCondition(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Mob;pickUpItem(Lnet/minecraft/world/entity/item/ItemEntity;)V"))
	private boolean maxi$bombPickup(Mob self, ItemEntity item) {
		return !BombMarks.pickup(item, self);
	}
}
