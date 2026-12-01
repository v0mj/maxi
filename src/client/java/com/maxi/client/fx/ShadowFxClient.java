package com.maxi.client.fx;

import com.maxi.paths.shadow.ShadowStepEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.HashMap;
import java.util.Map;

/**
 * Client side of Shadow Step, on the step entity's clock: which rig clip the stepping player shows (the body dissolving,
 * then re-forming) and when they are not drawn at all (in flight, between the two).
 */
public final class ShadowFxClient {
	private ShadowFxClient() {}

	private static final Map<Integer, ShadowStepEntity> BY_OWNER = new HashMap<>();

	/** Every client tick, after BloodFxClient has reset the hidden players. */
	public static void tick() {
		BY_OWNER.clear();
		var mc = Minecraft.getInstance();
		if (mc.level == null) return;
		for (var en : mc.level.entitiesForRendering()) {
			if (!(en instanceof ShadowStepEntity e) || e.isRemoved()) continue;
			BY_OWNER.put(e.ownerId(), e);
			float t = e.tickCount / 20f;
			// in flight: neither the rig nor the vanilla model (the rig holds the empty last frame of the dissolve anyway)
			if (t >= e.outEnd() && t < e.arrive()) BloodFxClient.HIDDEN.add(e.ownerId());
		}
	}

	/** The rig clip and its speed for this player now, or null when they are not stepping. */
	public static Object[] rig(AbstractClientPlayer p) {
		ShadowStepEntity e = BY_OWNER.get(p.getId());
		if (e == null) return null;
		float t = e.tickCount / 20f;
		if (t < e.arrive()) return new Object[]{"shadow_step_out", (double) e.outSpeed()};
		if (t < e.arrive() + ShadowStepEntity.IN_LEN / e.inSpeed()) return new Object[]{"shadow_step_in", (double) e.inSpeed()};
		return null;
	}
}
