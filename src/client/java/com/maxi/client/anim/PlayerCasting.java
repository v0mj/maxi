package com.maxi.client.anim;

import com.maxi.client.ClientMagic;
import com.maxi.magic.PathType;
import com.maxi.magic.Pose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Plays the casting poses and the charge stances (Blockbench clips on the player rig, PlayerRig: tools/gen_poses.js and
 * tools/gen_time_poses.js) on every player. The server sends PoseS2C / ChargeFxS2C; this only decides which clip each
 * player should show and blends between them. A skill can have its own clip (named after the skill id), else the generic
 * pose plays. Pose clips are 1 s long, stretched to the skill's pose ticks, shown to 78 % and then blended back out.
 * Weapon blows (WeaponSwing) have the rig while they run.
 */
public final class PlayerCasting {
	private PlayerCasting() {}

	/** What each player is currently showing: "pose:<name>", "charge:<path>" or "out" (blending back to rest). */
	private static final Map<Integer, String> SHOWING = new HashMap<>();

	public static void init() {}

	/** Whether this player shows a skill pose or a charge right now. */
	public static boolean posing(int entityId) {
		String s = SHOWING.get(entityId);
		return s != null && !s.equals("out");
	}

	public static void tick() {
		var level = Minecraft.getInstance().level;
		if (level == null) { SHOWING.clear(); return; }
		for (AbstractClientPlayer p : level.players()) update(p);
		SHOWING.keySet().removeIf(id -> level.getEntity(id) == null);
		PlayerRig.tick();
	}

	private static void update(AbstractClientPlayer p) {
		int id = p.getId(), age = p.tickCount;
		if (WeaponSwing.owns(id)) { SHOWING.remove(id); return; }
		String want = null, prev = SHOWING.get(id), clip = null;
		// abilities that run the body on their own clock: skeleton rip, caster and victim (RipClient)
		Object[] shadow = com.maxi.client.fx.RipClient.rig(p);
		// skeletal overgrowth: the overgrown body on the overgrowth's clock (OvergrowthClient)
		if (shadow == null) shadow = com.maxi.client.fx.OvergrowthClient.rig(p);
		// Atemraub's victim: flailing in a loop while the air is pulled out (WindVictimClient)
		if (shadow == null) shadow = com.maxi.client.fx.WindVictimClient.rig(p);
		if (shadow != null) {
			want = "shadow:" + shadow[0];
			if (!want.equals(prev)) {
				SHOWING.put(id, want);
				boolean loop = shadow.length > 2 && (Boolean) shadow[2];
				int fade = shadow.length > 3 ? (Integer) shadow[3] : 0;
				PlayerRig.play(p, (String) shadow[0], fade, (Double) shadow[1], loop);
			}
			return;
		}
		int fadeIn = 10;
		float speed = 1f;
		boolean loop = false;

		ClientMagic.Charge ch = ClientMagic.CHARGERS.get(id);
		if (ch != null && ch.end < 0) {
			PathType[] ps = ch.paths();
			String path = (ps.length == 0 ? PathType.EARTH : ps[0]).name().toLowerCase(Locale.ROOT);
			want = "charge:" + path;
			clip = "charge_" + path;
			loop = true;
		} else {
			ClientMagic.PoseState s = ClientMagic.POSES.get(id);
			if (s != null && s.pose() != Pose.NONE && !WeaponSwing.handles(s.anim())) {
				float prog = (age - s.startAge()) / (float) Math.max(1, s.ticks());
				String name = !s.anim().isEmpty() && PlayerRig.has(s.anim()) ? s.anim() : s.pose().name().toLowerCase(Locale.ROOT);
				if (prog >= 0 && prog < 0.78f) {
					// channels resend the pose every 10 ticks: the same name keeps playing instead of restarting
					want = "pose:" + name;
					clip = name;
					// the air leap snaps in: its kick must meet the lift-off
					fadeIn = s.anim().equals("wind_air_jump") ? 0 : Math.max(2, Math.round(s.ticks() * 0.12f));
					speed = 20f / Math.max(1, s.ticks());
				} else if (prev != null && prev.equals("pose:" + name)) {
					// blend the pose back out over its last 22 %
					SHOWING.put(id, "out");
					PlayerRig.stop(p, Math.max(3, Math.round(s.ticks() * 0.22f)));
					return;
				}
			}
		}

		if (want == null) {
			if (prev != null && !prev.equals("out")) PlayerRig.stop(p, 10);
			SHOWING.remove(id);
			return;
		}
		if (want.equals(prev) || !PlayerRig.has(clip)) return;
		SHOWING.put(id, want);
		PlayerRig.play(p, clip, fadeIn, speed, loop);
	}
}
