package com.maxi.client.fx;

import com.maxi.net.Net;
import com.maxi.paths.mirror.MirrorBloomSpikes;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * The entities that are drawn in chrome: what a Mirror copy has fired (arrows, fireballs, fangs, skulls, ...; plan 2026-12-03-mirror-chrome-attacks,
 * Task D) and the statues that Quecksilberblüte makes of the foes it strikes. The server sends their ids (Net.MirrorChromeS2C), the mixin
 * MirrorChromeEntityMixin asks {@link #has} for every entity it draws.
 * <p>
 * A shot (ticks 0 in the message) is chrome until it has been seen and is gone, or until it never came. A statue (ticks above 0) is chrome for
 * exactly that many client ticks, whether or not the entity is in sight meanwhile; a message with ticks below 0 ends it at once.
 */
public final class MirrorChromeClient {
	private MirrorChromeClient() {}

	/** A shot's id waits this long (client ticks) for its entity to arrive before it is forgotten. */
	private static final int WAIT = 100;

	private static final class Mark {
		final long born;
		/** 0: a shot; above 0: a statue for this many ticks. */
		final int hold;
		boolean seen;
		Mark(long born, int hold) { this.born = born; this.hold = hold; }
	}

	private static final Map<Integer, Mark> MARKS = new HashMap<>();
	private static long clock;

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(Net.MirrorChromeS2C.TYPE, (m, c) -> {
			for (int id : m.ids()) {
				if (m.ticks() < 0) MARKS.remove(id);
				else MARKS.put(id, new Mark(clock, m.ticks()));
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> tick(mc));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> MARKS.clear());
		ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> MARKS.clear());
	}

	/** Is this entity drawn in chrome (a copy's shot, a statue)? */
	public static boolean has(Entity e) {
		return !MARKS.isEmpty() && MARKS.containsKey(e.getId());
	}

	/**
	 * How liquid the metal of this entity is (0..1.5): a shot is a little liquid; a statue is thrown up in running metal, settles to a clean
	 * mirror while it hangs, and runs again in its last ticks, before it shatters.
	 */
	public static float liquid(Entity e, float pt) {
		Mark k = MARKS.get(e.getId());
		if (k == null || k.hold <= 0) return 0.6f;
		float age = (float) (clock - k.born) + pt;
		float rise = MirrorBloomSpikes.FREEZE_DELAY;
		float l = Mth.lerp(MirrorBloomSpikes.ease((age - rise) / 8f), 1.25f, 0.28f);
		float end = Mth.clamp((age - (k.hold - 7f)) / 7f, 0f, 1f);
		return Mth.lerp(MirrorBloomSpikes.ease(end), l, 1.3f);
	}

	private static void tick(Minecraft mc) {
		clock++;
		if (MARKS.isEmpty()) return;
		if (mc.level == null) { MARKS.clear(); return; }
		for (Iterator<Map.Entry<Integer, Mark>> it = MARKS.entrySet().iterator(); it.hasNext(); ) {
			var en = it.next();
			Mark k = en.getValue();
			if (k.hold > 0) {
				// a statue ends by the clock (the server also ends it with a message when it shatters)
				if (clock - k.born > k.hold + 4) it.remove();
				continue;
			}
			Entity e = mc.level.getEntity(en.getKey());
			if (e != null && !e.isRemoved()) k.seen = true;
			else if (k.seen || clock - k.born > WAIT) it.remove();
		}
	}
}
