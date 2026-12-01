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

	/**
	 * The rig clip and its speed for this player now, or null when they are not stepping. The body keeps its rest pose: it
	 * is not shrunk part by part but cut by the rising ring (cut()).
	 */
	public static Object[] rig(AbstractClientPlayer p) {
		ShadowStepEntity e = BY_OWNER.get(p.getId());
		if (e == null) return null;
		float t = e.tickCount / 20f;
		if (t < e.arrive() + ShadowStepEntity.IN_LEN / e.inSpeed()) return new Object[]{"rest", 1.0};
		return null;
	}

	/** Dissolve: the ring climbs from the feet over the head (px of the rig, by clip time of shadow_step_out). */
	public static float outCut(float clipT) {
		float x = Math.max(0, Math.min(1, (clipT - 0.15f) / 1.6f));
		return 33f * x * x * (3 - 2 * x);
	}

	/** Re-form: the ring rides with the rising galaxy disc of shadow_step_in (its fx_cloud keys), feet to head. */
	private static final float[][] IN_CUT = {{0.42f, 0}, {0.45f, 2}, {0.85f, 10}, {1.1f, 18}, {1.32f, 28}, {1.42f, 33}};
	public static float inCut(float clipT) {
		if (clipT <= IN_CUT[0][0]) return 0;
		for (int i = 1; i < IN_CUT.length; i++)
			if (clipT <= IN_CUT[i][0]) return IN_CUT[i - 1][1] + (IN_CUT[i][1] - IN_CUT[i - 1][1]) * (clipT - IN_CUT[i - 1][0]) / (IN_CUT[i][0] - IN_CUT[i - 1][0]);
		return 33;
	}

	/**
	 * The level cut through this player's body now, or null: {height in rig px, 1 = keep what is below (re-forming),
	 * 0 = keep what is above (dissolving)}.
	 */
	public static float[] cut(AbstractClientPlayer p, float pt) {
		ShadowStepEntity e = BY_OWNER.get(p.getId());
		if (e == null) return null;
		float t = (e.tickCount + pt) / 20f;
		if (t < e.outEnd()) return new float[]{outCut(t * e.outSpeed()), 0};
		if (t >= e.arrive() && t < e.arrive() + ShadowStepEntity.IN_LEN / e.inSpeed()) return new float[]{inCut((t - e.arrive()) * e.inSpeed()), 1};
		return t < e.arrive() ? new float[]{40, 0} : null;
	}
}
