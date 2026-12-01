package com.maxi.client.fx;

import com.maxi.paths.bone.BoneOvergrowthEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.HashMap;
import java.util.Map;

/**
 * Client side of skeletal overgrowth: which clip the overgrown body plays, all from the BoneOvergrowthEntity's clock (the
 * same on every client), so the victim, the caster and everyone near see the same phase. The bone itself is drawn on the
 * rig by OvergrowthRenderer, playing the same clip.
 *   transformation (until FORMED)  ovg_mutate
 *   formed                         ovg_idle standing, ovg_walk moving, ovg_attack / ovg_attack2 by turns on each swing
 *   breaking away (SHED)           ovg_shed
 * The victim's own camera turns to face it while the bone grows and while it breaks away, so it sees what the others see.
 */
public final class OvergrowthClient {
	private OvergrowthClient() {}

	private static final Map<Integer, BoneOvergrowthEntity> BY_VICTIM = new HashMap<>();
	/** Per player: whether the arm was swinging last tick, the age a blow's clip runs until, which blow is next, the age it last moved. */
	private static final Map<Integer, int[]> BLOWS = new HashMap<>();
	private static final int BLOW_TICKS = 14;

	public static void tick() {
		BY_VICTIM.clear();
		var mc = Minecraft.getInstance();
		if (mc.level == null) { BLOWS.clear(); return; }
		for (var en : mc.level.entitiesForRendering())
			if (en instanceof BoneOvergrowthEntity e && !e.isRemoved()) BY_VICTIM.put(e.victimId(), e);
		BLOWS.keySet().removeIf(id -> !BY_VICTIM.containsKey(id));
		// the victim watches its own body change: a view from the front while the bone grows and while it breaks away
		BoneOvergrowthEntity mine = mc.player == null ? null : BY_VICTIM.get(mc.player.getId());
		boolean show = mine != null && (mine.tickCount < BoneOvergrowthEntity.FORMED + 10 || mine.shedding()) && com.maxi.client.DevHook.cine == 0; // not under a dev film camera
		if (show && prevCamera == null) { prevCamera = mc.options.getCameraType(); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); }
		else if (!show && prevCamera != null) { mc.options.setCameraType(prevCamera); prevCamera = null; }
	}

	private static CameraType prevCamera;

	/** The overgrowth on this entity, or null. */
	public static BoneOvergrowthEntity of(int entityId) { return BY_VICTIM.get(entityId); }

	/** {clip, speed, loop, fade} for this player's rig now, or null. */
	public static Object[] rig(AbstractClientPlayer p) {
		BoneOvergrowthEntity e = BY_VICTIM.get(p.getId());
		if (e == null) return null;
		int t = e.tickCount;
		if (t < BoneOvergrowthEntity.FORMED) return new Object[]{"ovg_mutate", 1.0, false, 2};
		if (e.shedding()) return new Object[]{"ovg_shed", 1.0, false, 3};
		int[] b = BLOWS.computeIfAbsent(p.getId(), k -> new int[4]);
		boolean swing = p.swinging;
		if (swing && b[0] == 0) { b[1] = p.tickCount + BLOW_TICKS; b[2] ^= 1; } // a new blow, the other arm
		b[0] = swing ? 1 : 0;
		if (p.tickCount < b[1]) return new Object[]{b[2] == 1 ? "ovg_attack" : "ovg_attack2", 1.0, false, 2};
		double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
		if (dx * dx + dz * dz > 0.0009) b[3] = p.tickCount;
		if (p.tickCount - b[3] < 5) return new Object[]{"ovg_walk", 1.0, true, 5}; // kept a moment: no flicker between steps
		return new Object[]{"ovg_idle", 1.0, true, 6};
	}
}
