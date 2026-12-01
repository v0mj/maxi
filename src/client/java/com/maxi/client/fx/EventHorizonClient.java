package com.maxi.client.fx;

import com.maxi.paths.shadow.EventHorizonEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.HashMap;
import java.util.Map;

/** Client side of Event Horizon: which rig clip the caster shows (EventHorizonEntity's clock has the timeline). */
public final class EventHorizonClient {
	private EventHorizonClient() {}

	private static final Map<Integer, EventHorizonEntity> BY_OWNER = new HashMap<>();

	public static void tick() {
		BY_OWNER.clear();
		var mc = Minecraft.getInstance();
		if (mc.level == null) return;
		for (var en : mc.level.entitiesForRendering())
			if (en instanceof EventHorizonEntity e && !e.isRemoved() && !e.fizzled()) BY_OWNER.put(e.ownerId(), e);
	}

	/** The clip phase at time t (s) of this cast: charge, summon, raise, hold, end, or null when over. */
	public static String phase(EventHorizonEntity e, float t) {
		if (e.ended()) {
			float end = e.endTick() / 20f;
			if (end < EventHorizonEntity.CHARGE) return null;
			return t < end + EventHorizonEntity.END_LEN ? "eh_end" : null;
		}
		if (t < EventHorizonEntity.CHARGE) return "eh_charge";
		if (t < EventHorizonEntity.CHARGE + EventHorizonEntity.SUMMON) return "eh_summon";
		if (t < EventHorizonEntity.HOLD) return "eh_raise";
		return "eh_hold";
	}

	/** {clip, speed, loop, fade} for the caster's rig now, or null. */
	public static Object[] rig(AbstractClientPlayer p) {
		EventHorizonEntity e = BY_OWNER.get(p.getId());
		if (e == null) return null;
		String c = phase(e, e.tickCount / 20f);
		if (c == null) return null;
		return new Object[]{c, 1.0, c.equals("eh_charge") || c.equals("eh_hold"), c.equals("eh_charge") ? 5 : 3};
	}
}
