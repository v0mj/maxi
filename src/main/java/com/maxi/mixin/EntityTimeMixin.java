package com.maxi.mixin;

import com.maxi.paths.time.TimeAccess;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Time zones: the transient counters of a slowed entity (see {@link TimeAccess}). */
@Mixin(Entity.class)
public abstract class EntityTimeMixin implements TimeAccess {
	@Unique private float maxi$acc;
	@Unique private int maxi$since, maxi$interval;

	@Override public float maxi$acc() { return maxi$acc; }
	@Override public void maxi$acc(float v) { maxi$acc = v; }
	@Override public int maxi$since() { return maxi$since; }
	@Override public void maxi$since(int v) { maxi$since = v; }
	@Override public int maxi$interval() { return maxi$interval; }
	@Override public void maxi$interval(int v) { maxi$interval = v; }
}
