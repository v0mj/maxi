package com.maxi.client.fx;

import com.maxi.client.fate.CalamityCutscene;
import com.maxi.net.Net;
import com.maxi.paths.mirror.Mirror;
import com.maxi.paths.mirror.MirrorLiquid;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The Mirror walker's chrome body on the client (Net.MirrorBodyS2C, Net.MirrorHoleS2C; drawn by render/MirrorBodyLayer):
 * <ul>
 *   <li>the passive tier (0..4, by path level) that the skin has turned to chrome;</li>
 *   <li>the mastery's liquid body: how far it has formed (the form front climbs from the feet), whole, melting at the end;</li>
 *   <li>its holes: where each hit landed, when, how big; they open, flow shut and are gone (the layer binds each to a bone the
 *       first frame it can, so it follows the body as it moves);</li>
 *   <li>the arm blades, which run out of the hands for each swing.</li>
 * </ul>
 */
public final class MirrorBodyClient {
	private MirrorBodyClient() {}

	/** Ticks a hole takes from opening to closed (Config mirror_liquid_hole_ticks) and to open fully. */
	public static final float OPEN_TICKS = 2.5f;

	public static final class Hole {
		public final Vec3 world;
		public final float radius;
		public final long t0;
		/** The bone it is bound to and the point in that bone's rest space (blocks), once the layer has bound it. */
		public String bone;
		public float ax, ay, az;
		Hole(Vec3 world, float radius, long t0) { this.world = world; this.radius = radius; this.t0 = t0; }
	}

	public static final class Body {
		public int tier;
		public boolean liquid, standing;
		/** Game time the liquid body began (forming) or began to melt; the form amount when the melt began. */
		public long since, seen;
		public float meltFrom;
		public boolean melting;
		public final List<Hole> holes = new ArrayList<>();
	}

	private static final Map<Integer, Body> BODIES = new HashMap<>();

	/** An arm that a Mirror skill has turned to chrome: the game time it began and the game time it is over (MirrorArm). */
	private static final class Pulse { long start, end; Pulse(long s, long e) { start = s; end = e; } }
	/** Key: the entity id times two, plus one for the left arm. */
	private static final Map<Long, Pulse> PULSES = new HashMap<>();
	/** Ticks the chrome takes to run from the hand to the shoulder, and back at the end. */
	public static final float ARM_IN = 3f, ARM_OUT = 5f;
	/** The local player and world the bodies belong to: a respawn gives a new player (same id), a dimension change a new world. */
	private static Object watchedPlayer, watchedLevel;

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(Net.MirrorBodyS2C.TYPE, (m, c) -> onBody(m));
		ClientPlayNetworking.registerGlobalReceiver(Net.MirrorHoleS2C.TYPE, (m, c) -> onHole(m));
		ClientPlayNetworking.registerGlobalReceiver(Net.MirrorArmS2C.TYPE, (m, c) -> onArm(m));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> tick(mc));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> { BODIES.clear(); PULSES.clear(); watchedPlayer = null; watchedLevel = null; });
		ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> { BODIES.clear(); PULSES.clear(); watchedPlayer = null; watchedLevel = null; });
		// shots fly through a liquid body on the client too, so no arrow bounces off while the server lets it pass
		MirrorLiquid.clientLiquid = id -> { Body b = BODIES.get(id); return b != null && b.liquid; };
	}

	// ---------------------------------------------------------------- what the server says

	private static void onBody(Net.MirrorBodyS2C m) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		watch(mc);
		long now = mc.level.getGameTime();
		boolean on = (m.mode() & MirrorLiquid.LIQUID) != 0;
		Body b = BODIES.get(m.entity());
		if (b == null) {
			if (m.tier() <= 0 && !on) return;
			b = new Body();
			BODIES.put(m.entity(), b);
		}
		b.tier = m.tier();
		b.seen = now;
		if (on && !b.liquid) {
			b.liquid = true;
			b.melting = false;
			b.since = now;
			b.standing = (m.mode() & MirrorLiquid.STANDING) != 0;
		} else if (!on && b.liquid) {
			b.meltFrom = form(b, 0f);
			b.liquid = false;
			b.melting = b.meltFrom > 0.001f;
			b.since = now;
		}
		if ((m.mode() & MirrorLiquid.CUTSCENE) != 0 && mc.player != null && m.entity() == mc.player.getId()) {
			// camera only: forming at the feet, the face closing over, the pull-back (CalamityCutscene plan "mirror_liquid")
			CalamityCutscene.start(new Net.CalamityCutsceneS2C("mirror_liquid", -1, mc.player.getId(), new int[0],
					new double[]{mc.player.getX(), mc.player.getY(), mc.player.getZ()}, new int[0], MirrorLiquid.FORM_TICKS + 16));
		}
		if (b.tier <= 0 && !b.liquid && !b.melting) BODIES.remove(m.entity());
	}

	private static void onArm(Net.MirrorArmS2C m) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		watch(mc);
		long now = mc.level.getGameTime();
		long k = m.entity() * 2L + (m.left() ? 1 : 0);
		Pulse u = PULSES.get(k);
		// an arm that is still chrome: only its end moves (the lance keeps it out, then lets it go)
		if (u != null && u.end > now) u.end = now + m.ticks();
		else PULSES.put(k, new Pulse(now, now + m.ticks()));
	}

	private static void onHole(Net.MirrorHoleS2C m) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		watch(mc);
		Body b = BODIES.get(m.entity());
		Entity e = mc.level.getEntity(m.entity());
		if (b == null || e == null) return;
		b.holes.add(new Hole(e.position().add(m.rx(), m.ry(), m.rz()), m.radius(), mc.level.getGameTime()));
		int max = Math.min(16, Math.max(1, Mirror.ti("mirror_liquid_holes_max")));
		while (b.holes.size() > max) b.holes.remove(0);
	}

	/**
	 * Drops what belongs to a world or a life that is over: a new world (dimension change) takes every body of the old one (the server shows
	 * the ones in sight again, START_TRACKING); a new player in the same world (respawn) takes its own body only (the server sends the new
	 * one, MirrorLiquid.resend). Called before every message is taken and every tick, so a body that arrives with the new world is kept.
	 */
	private static void watch(Minecraft mc) {
		if (mc.level != watchedLevel) { BODIES.clear(); PULSES.clear(); watchedLevel = mc.level; watchedPlayer = mc.player; }
		else if (mc.player != watchedPlayer) { if (mc.player != null) BODIES.remove(mc.player.getId()); watchedPlayer = mc.player; }
	}

	private static void tick(Minecraft mc) {
		watch(mc);
		// a dead walker keeps no body (no chrome on the corpse, no metal that waits for the next life)
		if (mc.player != null && mc.player.isDeadOrDying()) BODIES.remove(mc.player.getId());
		if (mc.level != null && !PULSES.isEmpty()) { long t = mc.level.getGameTime(); PULSES.values().removeIf(u -> u.end < t - 2); }
		if (BODIES.isEmpty() || mc.level == null) return;
		long now = mc.level.getGameTime();
		float life = holeTicks() + 2;
		for (Iterator<Map.Entry<Integer, Body>> it = BODIES.entrySet().iterator(); it.hasNext(); ) {
			var en = it.next();
			Body b = en.getValue();
			b.holes.removeIf(h -> now - h.t0 > life);
			if (b.melting && form(b, 0f) <= 0.001f) b.melting = false;
			// a walker that is gone (out of range, left, died) keeps nothing, once it has had time to show up
			if (mc.level.getEntity(en.getKey()) == null && now - b.seen > 100) it.remove();
		}
	}

	// ---------------------------------------------------------------- what the renderers ask

	public static Body body(int id) { return BODIES.get(id); }

	public static float holeTicks() { return Math.max(8, Mirror.ti("mirror_liquid_hole_ticks")); }

	/** How far the liquid body has formed, 0 (none) .. 1 (whole): rising while it forms, falling while it melts. */
	public static float form(Body b, float pt) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return 0;
		float age = (float) (mc.level.getGameTime() - b.since) + pt;
		if (b.liquid) return b.standing ? 1f : ease(age / MirrorLiquid.FORM_TICKS);
		if (b.melting) return b.meltFrom * (1f - ease(age / MirrorLiquid.MELT_TICKS));
		return 0f;
	}

	/** The whole body is liquid chrome: the skin is not drawn (nor the armour); the chrome body stands in its place. */
	public static boolean skinHidden(AbstractClientPlayer p) {
		if (BODIES.isEmpty()) return false;
		Body b = BODIES.get(p.getId());
		return b != null && b.liquid && form(b, 0f) >= 0.999f;
	}

	/**
	 * How far the arm blade of one side is out, 0..1: out for the flourish when the body has just formed, and for each swing of that
	 * arm (it runs out quickly, holds, runs back into the hand).
	 */
	public static float blade(AbstractClientPlayer p, boolean left, float pt) {
		Body b = BODIES.get(p.getId());
		Minecraft mc = Minecraft.getInstance();
		if (b == null || !b.liquid || mc.level == null) return 0f;
		float best = 0f;
		float age = (float) (mc.level.getGameTime() - b.since) + pt;
		if (!b.standing) {
			float f = (age - (MirrorLiquid.FORM_TICKS - 6)) / 22f;
			if (f > 0 && f < 1) best = Mth.sin(f * Mth.PI) ;
		}
		if (p.swinging) {
			HumanoidArm arm = p.swingingArm == net.minecraft.world.InteractionHand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
			if ((arm == HumanoidArm.LEFT) == left) {
				float u = p.getAttackAnim(pt);
				float grow = smooth(u / 0.18f), back = smooth((u - 0.62f) / 0.38f);
				best = Math.max(best, grow * (1f - back));
			}
		}
		return best;
	}

	/**
	 * How far one arm of this player is liquid chrome, 0..1 (a Mirror skill's MirrorArm pulse): the form front runs from the hand to the
	 * shoulder in {@link #ARM_IN} ticks, holds, and runs back from the shoulder to the hand in the last {@link #ARM_OUT} ticks.
	 */
	public static float armChrome(AbstractClientPlayer p, boolean left, float pt) {
		if (PULSES.isEmpty()) return 0f;
		Pulse u = PULSES.get(p.getId() * 2L + (left ? 1 : 0));
		Minecraft mc = Minecraft.getInstance();
		if (u == null || mc.level == null) return 0f;
		long now = mc.level.getGameTime();
		float t = (float) (now - u.start) + pt, rem = (float) (u.end - now) - pt;
		if (rem <= 0f) return 0f;
		return Math.min(smooth(t / ARM_IN), smooth(rem / ARM_OUT));
	}

	/** Any arm of this player is chrome right now (a cheap test before the layer works anything out). */
	public static boolean armsActive(AbstractClientPlayer p) {
		return !PULSES.isEmpty() && (PULSES.containsKey(p.getId() * 2L) || PULSES.containsKey(p.getId() * 2L + 1));
	}

	private static float smooth(float x) { x = Mth.clamp(x, 0f, 1f); return x * x * (3f - 2f * x); }
	private static float ease(float x) { return smooth(x); }
}
