package com.maxi.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.maxi.paths.time.TimeZones;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Time zones: block entities (furnaces, hoppers, brewing stands, spawners, campfires, bells, chests) run at the rate of the zone they
 * stand in, on both sides. Level.tickBlockEntities drives them all; fluids, fire spread and random ticks are not touched.
 */
@Mixin(Level.class)
public abstract class LevelTimeMixin {
	@WrapOperation(method = "tickBlockEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/TickingBlockEntity;tick()V"))
	private void maxi$time(TickingBlockEntity ticker, Operation<Void> original) {
		Level self = (Level) (Object) this;
		if (!(self.isClientSide ? TimeZones.CLIENT : TimeZones.SERVER).isEmpty() && TimeZones.skipBlock(self, ticker.getPos())) return;
		original.call(ticker);
	}
}
