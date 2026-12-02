package com.maxi.client.fx;

import com.maxi.net.Net;
import com.maxi.paths.bone.Ragdoll;
import com.maxi.paths.bone.SkeletonRipEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Client side of skeleton rip. Everything follows the SkeletonRipEntity's clock and the joints the server sends, so the
 * caster, the victim and everyone near see the same thing at the same time:
 * - the bodies: rig clips for caster (rip_*) and victim (ripv_*), from blockbench/skeleton_rip.bbmodel;
 * - the ragdoll: joint positions per entity (RipS2C), drawn between the last two ticks (SkeletonRipRenderer);
 * - the cutscene, for caster and victim only: a camera on a path of shots in the frame of the two of them (from the caster
 *   towards the victim), following the skeleton once it is torn out; input and turning are locked meanwhile.
 */
public final class RipClient {
	private RipClient() {}

	/** The two last joint sets of a skeleton (absolute positions). */
	private static final class Joints { double[] prev, cur; boolean asleep; }
	private static final Map<Integer, Joints> JOINTS = new HashMap<>();
	/** The rip each player takes part in (as caster or victim). */
	private static final Map<Integer, SkeletonRipEntity> BY_PLAYER = new HashMap<>();

	public static void onJoints(Net.RipS2C p) {
		Joints j = JOINTS.computeIfAbsent(p.entity(), k -> new Joints());
		double[] now = new double[p.joints().length];
		for (int i = 0; i < now.length; i += 3) {
			now[i] = p.x() + p.joints()[i]; now[i + 1] = p.y() + p.joints()[i + 1]; now[i + 2] = p.z() + p.joints()[i + 2];
		}
		j.prev = j.cur == null || (p.asleep() && j.asleep) ? now : j.cur;
		j.cur = now;
		j.asleep = p.asleep();
	}

	/** Whether the skeleton of this rip has joints to draw yet. */
	public static boolean hasJoints(int entity) { Joints j = JOINTS.get(entity); return j != null && j.cur != null && j.cur.length >= Ragdoll.N * 3; }

	/** Joint i of this rip's skeleton at partial tick pt. */
	public static Vec3 joint(int entity, int i, float pt) {
		Joints j = JOINTS.get(entity);
		int o = i * 3;
		return new Vec3(Mth.lerp(pt, j.prev[o], j.cur[o]), Mth.lerp(pt, j.prev[o + 1], j.cur[o + 1]), Mth.lerp(pt, j.prev[o + 2], j.cur[o + 2]));
	}

	public static void tick() {
		BY_PLAYER.clear();
		var mc = Minecraft.getInstance();
		if (mc.level == null) { JOINTS.clear(); Cam.stop(); return; }
		for (var en : mc.level.entitiesForRendering())
			if (en instanceof SkeletonRipEntity e && !e.isRemoved()) {
				if (e.tickCount < SkeletonRipEntity.CUT) BY_PLAYER.put(e.casterId(), e);
				if (e.tickCount < e.helpless() + 24) BY_PLAYER.putIfAbsent(e.victimId(), e);
			}
		JOINTS.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof SkeletonRipEntity));
		Cam.tick(mc);
	}

	/** The rip the local player takes part in, or null. */
	static SkeletonRipEntity mine() {
		var mc = Minecraft.getInstance();
		return mc.player == null ? null : BY_PLAYER.get(mc.player.getId());
	}

	/** Whether the local player may not move or turn: the caster through the cutscene, the victim while helpless. */
	public static boolean locked() {
		SkeletonRipEntity e = mine();
		if (e == null) return false;
		int me = Minecraft.getInstance().player.getId();
		return me == e.casterId() ? e.tickCount < SkeletonRipEntity.CUT : e.tickCount < e.helpless();
	}

	/** {clip, speed, loop, fade} for this player's rig now, or null. */
	public static Object[] rig(AbstractClientPlayer p) {
		SkeletonRipEntity e = BY_PLAYER.get(p.getId());
		if (e == null) return null;
		int t = e.tickCount, torn = e.tornAt();
		String c;
		if (p.getId() == e.casterId()) {
			if (t < SkeletonRipEntity.GRAB) c = "rip_grab";
			else if (torn < 0) c = "rip_pull";
			else if (t < SkeletonRipEntity.FINISH) c = "rip_tear";
			else if (t < SkeletonRipEntity.CUT) c = "rip_finish";
			else return null;
		} else {
			if (t < SkeletonRipEntity.GRAB) c = "ripv_grab";
			else if (torn < 0) c = "ripv_arch";
			else if (t < torn + 22) c = "ripv_collapse";
			else if (t < e.helpless()) c = "ripv_down";
			else if (t < e.helpless() + 24) c = "ripv_rise";
			else return null;
		}
		return new Object[]{c, 1.0, c.equals("ripv_down"), c.equals("rip_grab") || c.equals("ripv_grab") ? 2 : 3};
	}

	// ---------------------------------------------------------------- the cutscene camera

	/**
	 * Shots in the frame of the scene: a = along the way from the caster to the victim (the caster stands at 0, the victim
	 * at dist), s = to the caster's right, h = up from the caster's feet. Each key holds a camera place, what it looks at
	 * and how much it looks at the skeleton instead (0..1). The path runs smoothly through the keys (Catmull-Rom).
	 */
	public static final class Cam {
		private static int entity = -1;
		private static CameraType prevCamera;
		private static boolean prevHideGui, hudBack;
		private static Vec3 smoothFocus;

		/**
		 * {t, a, s, h (camera), a, s, h (focus), follow, hero}; the victim's first shot is over their own shoulder. hero
		 * blends into the final shot, which is set by where the bones came to lie: low behind the skeleton, looking up
		 * past it at the caster.
		 */
		private static double[][] keys(boolean victim, double d) {
			double[] first = victim ? new double[]{0, d + 1.7, -0.9, 1.9, d * 0.15, 0, 1.4, 0, 0} : new double[]{0, -1.7, 0.9, 1.9, d * 0.8, 0, 1.35, 0, 0};
			return new double[][]{
					first,
					{SkeletonRipEntity.GRAB, d * 0.45, 3.4, 1.7, d * 0.55, 0, 1.3, 0, 0},
					// pushing in on the chest as the tugs come, then a held close-up: the camera stops dead for the last wrench
					{SkeletonRipEntity.TEAR - 9, d * 0.6, 1.95, 1.3, d * 0.7, 0, 1.3, 0, 0},
					{SkeletonRipEntity.TEAR - 1, d * 0.62, 1.85, 1.28, d * 0.72, 0, 1.32, 0, 0},
					{SkeletonRipEntity.TEAR + 6, d * 0.5, 3.5, 2.0, d * 0.45, 0, 1.2, 0.6, 0},
					{SkeletonRipEntity.TEAR + 18, d * 0.35, 3.6, 2.3, d * 0.3, 0, 0.6, 1, 0},
					// glides down over a second into the final shot
					{SkeletonRipEntity.FINISH + 16, d * 0.3, 3.4, 1.6, 0, 0, 1.3, 0.5, 1},
					{SkeletonRipEntity.CUT, d * 0.3, 3.4, 1.6, 0, 0, 1.3, 0.5, 1},
			};
		}

		public static boolean active() { return entity >= 0; }

		/** The cutscene's own field of view (degrees), the same for everyone whatever their setting. */
		public static final double FOV = 60;

		/**
		 * Field of view along the clock: wide while the victim is dragged in, narrowing as the skeleton is pulled (tension),
		 * held tight before the tear, a punch out at the tear, settling back while the bones fly.
		 */
		public static double fov(float pt) {
			var mc = Minecraft.getInstance();
			if (entity < 0 || mc.level == null || !(mc.level.getEntity(entity) instanceof SkeletonRipEntity e)) return FOV;
			float t = e.tickCount + pt, torn = e.tornAt() >= 0 ? e.tornAt() : SkeletonRipEntity.TEAR;
			if (t < SkeletonRipEntity.GRAB) return FOV;
			if (t < torn - 3) { double u = (t - SkeletonRipEntity.GRAB) / (torn - 3 - SkeletonRipEntity.GRAB); u = u * u * (3 - 2 * u); return Mth.lerp(u, FOV, 45); }
			if (t < torn) return Mth.lerp((t - (torn - 3)) / 3, 45, 42);
			if (t < torn + 3) { double u = (t - torn) / 3; return Mth.lerp(1 - (1 - u) * (1 - u), 42, 74); }
			if (t < torn + 22) { double u = (t - torn - 3) / 19; u = u * u * (3 - 2 * u); return Mth.lerp(u, 74, FOV); }
			return FOV;
		}

		static void tick(Minecraft mc) {
			SkeletonRipEntity e = mine();
			boolean want = e != null && (mc.player.getId() == e.casterId() ? e.tickCount < SkeletonRipEntity.CUT : e.tickCount < e.helpless());
			if (want && entity != e.getId()) {
				if (entity < 0) { prevCamera = mc.options.getCameraType(); prevHideGui = mc.options.hideGui; }
				entity = e.getId();
				smoothFocus = null;
				hudBack = false;
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				mc.options.hideGui = true;
			} else if (!want) stop();
			// the victim gets the screen back (red edges, "Skeleton removed") once the scene is over but keeps the view
			if (want && e.tickCount >= SkeletonRipEntity.CUT && !hudBack) { hudBack = true; mc.options.hideGui = prevHideGui; }
		}

		static void stop() {
			if (entity < 0) return;
			entity = -1;
			var mc = Minecraft.getInstance();
			if (prevCamera != null) mc.options.setCameraType(prevCamera);
			mc.options.hideGui = prevHideGui;
		}

		/** {camera, focus} for this frame, or null. */
		public static Vec3[] shot(float pt) {
			var mc = Minecraft.getInstance();
			if (entity < 0 || mc.level == null || !(mc.level.getEntity(entity) instanceof SkeletonRipEntity e)) return null;
			var caster = e.caster();
			Vec3 base = caster != null ? caster.getPosition(pt) : e.position();
			Vec3 f = e.fwd(), r = f.cross(new Vec3(0, 1, 0));
			double[][] k = keys(mc.player.getId() == e.victimId(), e.dist());
			float t = Math.min(e.tickCount + pt, SkeletonRipEntity.CUT);
			int i = 0;
			while (i < k.length - 2 && t > k[i + 1][0]) i++;
			double u = Mth.clamp((t - k[i][0]) / (k[i + 1][0] - k[i][0]), 0, 1);
			if (i == 0) u = u * u * (3 - 2 * u); // ease out of the first shot
			double[] a = k[Math.max(0, i - 1)], b = k[i], c = k[i + 1], d = k[Math.min(k.length - 1, i + 2)];
			double[] v = new double[9];
			for (int n = 1; n < 9; n++) v[n] = n >= 7 ? Mth.lerp(u, b[n], c[n]) : catmull(a[n], b[n], c[n], d[n], u);
			Vec3 cam = base.add(f.scale(v[1])).add(r.scale(v[2])).add(0, v[3] * Math.max(1, e.size() * 0.8), 0);
			Vec3 focus = base.add(f.scale(v[4])).add(r.scale(v[5])).add(0, v[6], 0);
			// while the victim is still being dragged in, look between the two of them as they really stand
			var victim = e.victim();
			if (victim != null && t < SkeletonRipEntity.GRAB + 8) {
				Vec3 between = base.add(victim.getPosition(pt)).scale(0.5).add(0, 1.3, 0);
				focus = focus.lerp(between, Mth.clamp(1 - (t - SkeletonRipEntity.GRAB) / 8f, 0, 1) * 0.8);
			}
			if (v[7] > 0 && hasJoints(e.getId())) focus = focus.lerp(joint(e.getId(), Ragdoll.STERNUM, pt), v[7]);
			if (v[8] > 0 && hasJoints(e.getId())) {
				// the final shot: low behind the bones, a little to the side, the caster standing over them
				Vec3 bones = joint(e.getId(), Ragdoll.PELVIS, pt), away = new Vec3(bones.x - base.x, 0, bones.z - base.z);
				away = away.lengthSqr() < 0.04 ? f.scale(-1) : away.normalize();
				Vec3 side = away.cross(new Vec3(0, 1, 0));
				double back = 1.9 * Math.max(1, e.size());
				Vec3 heroCam = new Vec3(bones.x, base.y, bones.z).add(away.scale(back)).add(side.scale(1.1)).add(0, 0.95, 0);
				Vec3 heroFocus = base.add(0, 1.2, 0).lerp(bones, 0.25);
				double hk = v[8] * v[8] * (3 - 2 * v[8]);
				cam = cam.lerp(heroCam, hk);
				focus = focus.lerp(heroFocus, hk);
			}
			// the look follows the skeleton softly, never in jerks
			smoothFocus = smoothFocus == null ? focus : smoothFocus.lerp(focus, 0.25);
			return new Vec3[]{cam, smoothFocus};
		}

		private static double catmull(double p0, double p1, double p2, double p3, double u) {
			double u2 = u * u, u3 = u2 * u;
			return 0.5 * (2 * p1 + (-p0 + p2) * u + (2 * p0 - 5 * p1 + 4 * p2 - p3) * u2 + (-p0 + 3 * p1 - 3 * p2 + p3) * u3);
		}
	}
}
