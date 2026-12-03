package com.maxi.paths.time;

/**
 * Per-entity time bookkeeping, mixed into {@link net.minecraft.world.entity.Entity} (mixin EntityTimeMixin). Nothing here is saved:
 * a zone never leaves a flag on an entity, only these transient counters.
 * <ul>
 *   <li>acc: the accumulator of a slow zone (adds the rate each tick, the entity ticks when it reaches 1);</li>
 *   <li>since: ticks skipped since its last real tick; interval: how many ticks the current stretch between two real ticks lasts
 *       (the client stretches the partial tick over it so slow motion is smooth).</li>
 * </ul>
 */
public interface TimeAccess {
	float maxi$acc();
	void maxi$acc(float v);
	int maxi$since();
	void maxi$since(int v);
	int maxi$interval();
	void maxi$interval(int v);
}
