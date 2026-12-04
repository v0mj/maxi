package com.maxi.client.fate;

import com.maxi.client.ClientMagic;
import com.maxi.client.Cutscene;
import com.maxi.client.fx.RipClient;
import com.maxi.net.Net;
import com.maxi.paths.fate.CalamityEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The camera director of Fate's calamities (paths/fate/Calamity). For tier III and IV the server sends the walker who caused it a
 * Net.CalamityCutsceneS2C (the manifestation, the victim, the main pieces, the key points, the timings); build() turns it into a
 * Plan: a hand-made list of shots per manifestation, each a function of the clock that follows the live entities (the victim, the
 * plane, the wave ...) and falls back to the sent points when they are gone. The camera is driven from CalamityCameraMixin (the
 * pose), CalamityFovMixin (lens) and CalamityHudMixin (flashes), the same way as RipClient.Cam. Shots blend into one another with
 * an ease (a short blend is a whip pan, none is a cut); shake, FOV kicks, flashes and sound accents are events on the same clock.
 * After the last shot the camera glides back to the player's own view (OUTRO ticks). HUD and camera type are restored at the end,
 * also when the world changes, the player dies, the connection drops or the spirit takes the camera.
 *
 * Tier I and II only get onPunch: a six-tick shake and a 4 degree FOV kick when it lands.
 *
 * Plan clock: ticks since the message arrived (float, with the partial tick). Frames in a plan are built round a Rig (an origin, a
 * forward direction and a right side that is free of blocks): rig.at(forward, right, up) is a world point.
 */
public final class CalamityCutscene {
	private CalamityCutscene() {}

	/** Ticks the camera takes to glide back to the player's own view after the last shot. */
	public static final int OUTRO = 16;

	private static final Vec3 UP = new Vec3(0, 1, 0);

	// ---------------------------------------------------------------- state

	private static Scene scene;
	private static Plan plan;
	/** The local player the scene began with: a respawn makes a new one, and the scene is over. */
	private static Object scenePlayer;
	/** Wall clock at the start: a last guard for a world clock that does not run (a frozen game, a clock that jumps). */
	private static long startWall;
	private static long startTick;
	private static int lastAge;
	private static CameraType prevCamera = CameraType.FIRST_PERSON;
	private static boolean prevHideGui, outroStarted;
	/** Fraction of the way from the victim to the camera that is free of blocks (pulls in at once, lets go slowly). */
	private static double clipK = 1;
	private static int lastSeg = -1;
	private static long memoAge = Long.MIN_VALUE;
	private static float memoPt;
	private static Frame memo;
	private static int memoSeg;

	// the punch of tier I and II
	private static long punchAt = -1, kickFrom = -100;
	private static float punchStr, kickStr;

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(Net.CalamityCutsceneS2C.TYPE, (p, c) -> start(p));
		ClientPlayNetworking.registerGlobalReceiver(Net.CalamityPunchS2C.TYPE, (p, c) -> onPunch(p.strength(), p.delay()));
		ClientTickEvents.END_CLIENT_TICK.register(CalamityCutscene::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> { stop(); punchAt = -1; kickFrom = -100; });
		ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> { stop(); punchAt = -1; kickFrom = -100; });
	}

	/** Whether a calamity cutscene holds the camera now. */
	public static boolean active() { return scene != null; }

	/** For RipTurnMixin: the mouse does not turn the player while the camera is the director's. */
	public static boolean locked() { return scene != null; }

	// ---------------------------------------------------------------- start, tick, stop

	/** Starts a scene from a message (the server's calamity message, or one a client class builds itself: the Mirror mastery's, plan "mirror_liquid"). */
	public static void start(Net.CalamityCutsceneS2C m) {
		var mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || scene != null || mc.player.isDeadOrDying()) return;
		if (PossessClient.controlling() || RipClient.Cam.active() || RipClient.locked() || Cutscene.active()) return;
		Scene s = new Scene(m, mc.level);
		Plan p = build(s);
		if (p == null || p.segs.isEmpty()) return;
		scene = s;
		plan = p;
		scenePlayer = mc.player;
		startWall = System.nanoTime();
		prevCamera = mc.options.getCameraType();
		prevHideGui = mc.options.hideGui;
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		mc.options.hideGui = true;
		startTick = mc.level.getGameTime();
		lastAge = -1;
		outroStarted = false;
		clipK = 1;
		lastSeg = -1;
		memo = null;
		punchAt = -1;
	}

	private static void tick(Minecraft mc) {
		if (punchAt >= 0 && mc.level != null && mc.level.getGameTime() >= punchAt) {
			punchAt = -1;
			if (scene == null) {
				kickFrom = mc.level.getGameTime();
				kickStr = punchStr;
				ClientMagic.onShake(new Net.ShakeS2C(0.5f * punchStr, 6));
			}
		}
		if (scene == null) return;
		// the scene ends at once when the player dies, respawns (a new player), changes world, leaves, or the clock does not fit
		// (it never outlives its own length by more than a moment, whatever happens to the world meanwhile)
		if (mc.level == null || mc.player == null || mc.level != scene.level || mc.player != scenePlayer || mc.player.isDeadOrDying()
				|| PossessClient.controlling() || RipClient.Cam.active()) { stop(); return; }
		int age = (int) (mc.level.getGameTime() - startTick);
		if (age < 0 || age > scene.ticks + OUTRO + 10 || System.nanoTime() - startWall > (scene.ticks + OUTRO) * 100_000_000L + 60_000_000_000L) { stop(); return; }
		try {
			scene.tick();
			for (Ev e : plan.evs) {
				if (e.kind == Ev.SOUND && e.t > lastAge && e.t <= age) mc.getSoundManager().play(SimpleSoundInstance.forUI(e.snd, e.b, e.a));
			}
		} catch (RuntimeException ex) {
			com.maxi.Maxi.LOG.warn("cutscene {} ended by an error", scene.id, ex);
			stop();
			return;
		}
		lastAge = age;
		if (age >= scene.ticks && !outroStarted) {
			outroStarted = true;
			// the way back runs in the player's own camera type, except from first person: that comes at the very end
			if (!prevCamera.isFirstPerson()) mc.options.setCameraType(prevCamera);
		}
		if (age >= scene.ticks + OUTRO - 1) stop();
	}

	/** Gives the camera, the HUD and the camera type back, at once. */
	private static void stop() {
		if (scene == null) return;
		scene = null;
		plan = null;
		scenePlayer = null;
		memo = null;
		var mc = Minecraft.getInstance();
		mc.options.setCameraType(prevCamera);
		mc.options.hideGui = prevHideGui;
	}

	// ---------------------------------------------------------------- the punch (tier I and II)

	private static void onPunch(float strength, int delay) {
		var mc = Minecraft.getInstance();
		if (mc.level == null || scene != null) return;
		punchStr = strength;
		punchAt = mc.level.getGameTime() + Math.max(0, delay);
		if (delay <= 0) tick(mc);
	}

	// ---------------------------------------------------------------- what the mixins ask for

	/**
	 * The camera for this frame, {x, y, z, yaw, pitch}, or null if no cutscene runs. vcam / vdir are the pose the game itself
	 * computed for this frame (the way back ends there when the player is in third person).
	 */
	public static float[] pose(float pt, Vec3 vcam, Vec3 vdir) {
		var mc = Minecraft.getInstance();
		if (scene == null || plan == null || mc.level == null || mc.player == null) return null;
		long age = mc.level.getGameTime() - startTick;
		float t = age + pt;
		Frame f = safeFrame(t, pt, age);
		if (f == null) return null;
		boolean cut = memoSeg != lastSeg;
		lastSeg = memoSeg;
		Vec3 cam = f.cam, look = f.look, anchor = scene.chest(pt);
		float over = Mth.clamp((t - scene.ticks) / OUTRO, 0f, 1f);
		if (over > 0) {
			double k = smoother(over);
			Vec3 rc, rl;
			if (prevCamera.isFirstPerson()) {
				rc = mc.player.getEyePosition(pt);
				rl = rc.add(mc.player.getViewVector(pt).scale(8));
			} else {
				rc = vcam;
				rl = vcam.add(vdir.scale(8));
			}
			cam = cam.lerp(rc, k);
			look = look.lerp(rl, k);
			anchor = anchor.lerp(rc, k);
		}
		cam = clip(mc, anchor, cam, cut);
		Vec3 dv = look.subtract(cam);
		if (dv.lengthSqr() < 1e-4) dv = vdir;
		float yaw = (float) (Mth.atan2(dv.z, dv.x) * Mth.RAD_TO_DEG) - 90f;
		float pitch = (float) -(Mth.atan2(dv.y, Math.sqrt(dv.x * dv.x + dv.z * dv.z)) * Mth.RAD_TO_DEG);
		float amp = shakeAt(t) * (1 - over);
		if (amp > 0) {
			float ts = t * 1.9f;
			yaw += (Mth.sin(ts * 1.3f) + Mth.sin(ts * 2.7f) * 0.5f) * amp * 2.2f;
			pitch += (Mth.cos(ts * 1.7f) + Mth.sin(ts * 3.1f) * 0.5f) * amp * 1.8f;
			Vec3 r = dv.normalize().cross(UP);
			if (r.lengthSqr() > 1e-4) {
				r = r.normalize();
				Vec3 u = r.cross(dv.normalize());
				cam = cam.add(r.scale(Mth.sin(ts * 2.1f) * amp * 0.07)).add(u.scale(Mth.cos(ts * 1.8f) * amp * 0.07));
			}
		}
		return new float[]{(float) cam.x, (float) cam.y, (float) cam.z, yaw, Mth.clamp(pitch, -89f, 89f)};
	}

	/** The field of view (degrees) for this frame: the shot's own lens plus the kicks, or the game's own plus the punch of tier I and II. */
	public static double fov(double vanilla, float pt) {
		var mc = Minecraft.getInstance();
		if (mc.level == null) return vanilla;
		if (scene == null || plan == null) {
			if (kickFrom < 0) return vanilla;
			float a = (mc.level.getGameTime() - kickFrom) + pt;
			if (a < 0 || a >= 6) return vanilla;
			double x = 1 - a / 6;
			return vanilla + 4 * kickStr * x * x;
		}
		long age = mc.level.getGameTime() - startTick;
		float t = age + pt;
		Frame f = safeFrame(t, pt, age);
		if (f == null) return vanilla;
		double fov = f.fov + kickAt(t);
		float over = Mth.clamp((t - scene.ticks) / OUTRO, 0f, 1f);
		return over > 0 ? Mth.lerp(smoother(over), fov, vanilla) : fov;
	}

	/** The flash over the whole screen (drawn after the HUD, which is hidden meanwhile). */
	public static void drawFlash(GuiGraphics g, float pt) {
		var mc = Minecraft.getInstance();
		if (scene == null || plan == null || mc.level == null) return;
		float t = (mc.level.getGameTime() - startTick) + pt;
		float best = 0;
		int rgb = 0xFFFFFF;
		for (Ev e : plan.evs) {
			if (e.kind != Ev.FLASH) continue;
			float a = t - e.t;
			if (a < 0 || a > e.b) continue;
			float x = 1 - a / e.b, al = e.a * x * x;
			if (al > best) { best = al; rgb = e.rgb; }
		}
		if (best < 0.004f) return;
		g.fill(0, 0, g.guiWidth(), g.guiHeight(), ((int) (Mth.clamp(best, 0f, 1f) * 255) << 24) | rgb);
	}

	// ---------------------------------------------------------------- frames, shake, kicks

	/** One frame: where the camera is, what it looks at, the lens (vertical field of view in degrees). */
	private record Frame(Vec3 cam, Vec3 look, double fov) {
		Frame lerp(Frame o, double k) { return new Frame(cam.lerp(o.cam, k), look.lerp(o.look, k), Mth.lerp(k, fov, o.fov)); }
	}

	private static Frame fr(Vec3 cam, Vec3 look, double fov) { return new Frame(cam, look, fov); }

	/** frameAt, but a plan that fails (a target gone, a bad frame) ends the scene at once instead of holding the camera in a bad place. */
	private static Frame safeFrame(float t, float pt, long age) {
		try {
			return frameAt(t, pt, age);
		} catch (RuntimeException ex) {
			com.maxi.Maxi.LOG.warn("cutscene {} ended by an error", scene == null ? "?" : scene.id, ex);
			stop();
			return null;
		}
	}

	private static Frame frameAt(float t, float pt, long age) {
		if (memo != null && memoAge == age && memoPt == pt) return memo;
		float tt = Math.min(t, plan.total);
		List<Seg> sg = plan.segs;
		int i = 0;
		while (i + 1 < sg.size() && tt >= sg.get(i + 1).from) i++;
		Seg cur = sg.get(i);
		float end = i + 1 < sg.size() ? sg.get(i + 1).from : plan.total;
		float u = Mth.clamp((tt - cur.from) / Math.max(1f, end - cur.from), 0f, 1f);
		Frame f = cur.shot.at(scene, tt, u, pt);
		if (i > 0 && cur.blend > 0 && tt - cur.from < cur.blend) {
			// the shot before keeps going (and keeps following its target) while the camera glides over
			f = sg.get(i - 1).shot.at(scene, tt, 1f, pt).lerp(f, smoother((tt - cur.from) / cur.blend));
		}
		memo = f;
		memoAge = age;
		memoPt = pt;
		memoSeg = i;
		return f;
	}

	private static float shakeAt(float t) {
		float amp = 0;
		for (Ev e : plan.evs) {
			float x = t - e.t;
			if (x < 0 || x >= e.b) continue;
			if (e.kind == Ev.SHAKE) { float k = 1 - x / e.b; amp += e.a * k * k; }
			else if (e.kind == Ev.RUMBLE) amp += e.a * (x / e.b);
		}
		return Math.min(amp, 1.6f);
	}

	private static double kickAt(float t) {
		double sum = 0;
		for (Ev e : plan.evs) {
			if (e.kind != Ev.KICK) continue;
			float x = t - e.t;
			if (x < 0) continue;
			if (x < e.b) sum += e.a * (x / e.b);
			else if (x < e.b + e.c) { double k = 1 - (x - e.b) / e.c; sum += e.a * k * k; }
		}
		return sum;
	}

	/** Pulls the camera in toward the anchor until the line to it is clear of blocks (five rays, like the game's own third person). */
	private static Vec3 clip(Minecraft mc, Vec3 anchor, Vec3 cam, boolean snap) {
		Vec3 d = cam.subtract(anchor);
		double len = d.length();
		if (len < 0.6) { clipK = 1; return cam; }
		Vec3 dir = d.scale(1 / len);
		Vec3 r = dir.cross(UP);
		r = r.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : r.normalize();
		Vec3 u = r.cross(dir).normalize();
		double kMin = 1;
		for (int i = 0; i < 5; i++) {
			Vec3 o = switch (i) { case 1 -> r.scale(0.28); case 2 -> r.scale(-0.28); case 3 -> u.scale(0.28); case 4 -> u.scale(-0.28); default -> Vec3.ZERO; };
			Vec3 from = anchor.add(o), to = cam.add(o);
			HitResult h = mc.level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
			if (h.getType() != HitResult.Type.MISS) kMin = Math.min(kMin, Math.max(h.getLocation().distanceTo(from) - 0.32, 0.5) / len);
		}
		// the Mirror scene is filmed among foes: the camera stops in front of any creature on the way (never inside one: that is a brown screen)
		if (scene != null && scene.id.equals("mirror_liquid")) kMin = Math.min(kMin, clearOfCreatures(mc, anchor, cam, len, r, u));
		kMin = Math.min(kMin, 1);
		clipK = snap || kMin < clipK ? kMin : clipK + (kMin - clipK) * 0.12;
		return clipK >= 0.999 ? cam : anchor.add(d.scale(clipK));
	}

	/** Fraction of the way from the anchor to the camera that is free of creatures (the five rays of clip(), against their boxes, a hand wider). */
	private static double clearOfCreatures(Minecraft mc, Vec3 anchor, Vec3 cam, double len, Vec3 r, Vec3 u) {
		double kMin = 1;
		var near = mc.level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(anchor, cam).inflate(1.5),
				e -> e != mc.player && !e.isSpectator() && e.isAlive());
		if (near.isEmpty()) return 1;
		for (LivingEntity e : near) {
			net.minecraft.world.phys.AABB box = e.getBoundingBox().inflate(0.45);
			for (int i = 0; i < 5; i++) {
				Vec3 o = switch (i) { case 1 -> r.scale(0.28); case 2 -> r.scale(-0.28); case 3 -> u.scale(0.28); case 4 -> u.scale(-0.28); default -> Vec3.ZERO; };
				Vec3 from = anchor.add(o), to = cam.add(o);
				if (box.contains(from)) continue; // the creature already stands at the anchor (a foe beside the walker): nothing to pull in from
				var hit = box.clip(from, to);
				if (hit.isPresent()) kMin = Math.min(kMin, Math.max(hit.get().distanceTo(from) - 0.1, 0.5) / len);
			}
		}
		return kMin;
	}

	private static double sm(double u) { u = Mth.clamp(u, 0, 1); return u * u * (3 - 2 * u); }
	private static double smoother(double u) { u = Mth.clamp(u, 0, 1); return u * u * u * (u * (u * 6 - 15) + 10); }
	/** Fast at first, then settling (ease out). */
	private static double out(double u) { u = Mth.clamp(u, 0, 1); return 1 - (1 - u) * (1 - u); }
	private static double L(double a, double b, double u) { return a + (b - a) * u; }

	/** Horizontal unit vector of v, or the fallback if it has no horizontal part. */
	private static Vec3 dirH(Vec3 v, Vec3 fallback) {
		Vec3 h = new Vec3(v.x, 0, v.z);
		return h.lengthSqr() < 1e-6 ? fallback : h.normalize();
	}

	private static final Vec3 NORTH = new Vec3(0, 0, -1);

	// ---------------------------------------------------------------- plans

	@FunctionalInterface
	private interface Shot { Frame at(Scene s, float t, float u, float pt); }

	/** A shot from `from` ticks until the next one starts; blend = ticks it glides over from the previous one (0: a cut). */
	private record Seg(float from, float blend, Shot shot) {}

	/** An event on the plan's clock: shake, rumble (a shake that builds), FOV kick, flash, sound accent. */
	private static final class Ev {
		static final int SHAKE = 0, RUMBLE = 1, KICK = 2, FLASH = 3, SOUND = 4;
		final int kind;
		final float t, a, b, c;
		final int rgb;
		final SoundEvent snd;
		Ev(int kind, float t, float a, float b, float c, int rgb, SoundEvent snd) {
			this.kind = kind; this.t = t; this.a = a; this.b = b; this.c = c; this.rgb = rgb; this.snd = snd;
		}
	}

	private static final class Plan {
		final int total;
		final List<Seg> segs = new ArrayList<>();
		final List<Ev> evs = new ArrayList<>();
		Plan(int total) { this.total = total; }
		Plan shot(float from, float blend, Shot s) { segs.add(new Seg(from, blend, s)); return this; }
		/** A jolt of amplitude amp (1 is a hard hit) that dies away over dur ticks. */
		Plan shake(float t, float amp, float dur) { evs.add(new Ev(Ev.SHAKE, t, amp, dur, 0, 0, null)); return this; }
		/** A tremble that grows from t0 to t1. */
		Plan rumble(float t0, float t1, float amp) { evs.add(new Ev(Ev.RUMBLE, t0, amp, Math.max(1, t1 - t0), 0, 0, null)); return this; }
		/** The lens opens by deg degrees (rise ticks), then settles back (fall ticks). */
		Plan kick(float t, float deg, float rise, float fall) { evs.add(new Ev(Ev.KICK, t, deg, Math.max(0.5f, rise), Math.max(1, fall), 0, null)); return this; }
		/** A flash of the whole screen: peak alpha, fading out over fade ticks. */
		Plan flash(float t, int rgb, float peak, float fade) { evs.add(new Ev(Ev.FLASH, t, peak, Math.max(1, fade), 0, rgb, null)); return this; }
		/** A sound accent (not placed in the world: it is heard from the camera). */
		Plan sound(float t, SoundEvent s, float vol, float pitch) { evs.add(new Ev(Ev.SOUND, t, vol, pitch, 0, 0, s)); return this; }
	}

	// ---------------------------------------------------------------- the scene: what the server sent, and what is still alive

	private static final class Scene {
		final String id;
		final int model, victim, ticks;
		final int[] ents, times;
		final Vec3[] pts;
		final ClientLevel level;
		final Vec3[] last;
		Vec3 feet;
		double height = 1.8, width = 0.6;
		float bodyYaw;

		Scene(Net.CalamityCutsceneS2C m, ClientLevel level) {
			this.id = m.id();
			this.model = m.model();
			this.victim = m.victim();
			this.ents = m.ents();
			this.times = m.times();
			this.ticks = Math.max(20, m.ticks());
			this.level = level;
			int n = Math.max(1, m.pts().length / 3);
			pts = new Vec3[n];
			for (int i = 0; i < n; i++) pts[i] = i * 3 + 2 < m.pts().length ? new Vec3(m.pts()[i * 3], m.pts()[i * 3 + 1], m.pts()[i * 3 + 2]) : Vec3.ZERO;
			last = new Vec3[ents.length];
			feet = pts[0];
			Entity v = level.getEntity(victim);
			if (v != null) { height = v.getBbHeight(); width = v.getBbWidth(); bodyYaw = v instanceof LivingEntity le ? le.yBodyRot : v.getYRot(); }
		}

		/** Key point i (0 is the victim's feet at the start). */
		Vec3 p(int i) { return pts[Math.min(Math.max(i, 0), pts.length - 1)]; }

		int time(int i, int def) { return i < times.length ? times[i] : def; }

		/** The victim's feet now (where it was last seen if it is gone). */
		Vec3 feet(float pt) {
			Entity v = level.getEntity(victim);
			if (v != null && !v.isRemoved()) {
				feet = v.getPosition(pt);
				height = v.getBbHeight();
				width = v.getBbWidth();
				bodyYaw = v instanceof LivingEntity le ? Mth.rotLerp(pt, le.yBodyRotO, le.yBodyRot) : v.getYRot();
			}
			return feet;
		}

		Vec3 chest(float pt) { return feet(pt).add(0, height * 0.6, 0); }

		/** The way the victim faces (horizontal). */
		Vec3 face(float pt) {
			feet(pt);
			float y = bodyYaw * Mth.DEG_TO_RAD;
			return new Vec3(-Mth.sin(y), 0, Mth.cos(y));
		}

		/** Position of main piece i: the entity if it is there, else where it was last seen, else the fallback. */
		Vec3 ent(int i, float pt, Vec3 fallback) {
			if (i < ents.length) {
				Entity e = ents[i] >= 0 ? level.getEntity(ents[i]) : null;
				if (e != null && !e.isRemoved()) { last[i] = e.getPosition(pt); return last[i]; }
				if (last[i] != null) return last[i];
			}
			return fallback;
		}

		/** Where main piece i was last seen (null if never). */
		Vec3 seen(int i) { return i < last.length ? last[i] : null; }

		/** Every tick: remembers where the main pieces are, and finds those that were made after the message was sent (a piece of this model where the manifestation says). */
		void tick() {
			for (int i = 0; i < ents.length; i++) {
				if (ents[i] < 0 && model >= 0) {
					for (Entity e : level.entitiesForRendering()) {
						if (e instanceof CalamityEntity c && c.model() == model && c.kind() != CalamityEntity.SHADOW && c.start().distanceToSqr(p(1)) < 6.25) { ents[i] = e.getId(); break; }
					}
				}
				Entity e = ents[i] >= 0 ? level.getEntity(ents[i]) : null;
				if (e != null && !e.isRemoved()) last[i] = e.position();
			}
		}

		/** +1 or -1: the side of rt (as seen from o, at head height) that has more room before the first block. */
		double side(Vec3 o, Vec3 rt) {
			Vec3 a = o.add(0, 1.3, 0);
			return free(a, a.add(rt.scale(6))) >= free(a, a.subtract(rt.scale(6))) - 0.5 ? 1 : -1;
		}

		private double free(Vec3 a, Vec3 b) {
			HitResult h = level.clip(new ClipContext(a, b, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, Minecraft.getInstance().player));
			return h.getType() == HitResult.Type.MISS ? 6 : h.getLocation().distanceTo(a);
		}
	}

	/** An origin, a forward direction and a right side that is free: at(f, r, up) is a world point in that frame. */
	private static final class Rig {
		final Vec3 o, fw, rt;
		Rig(Scene s, Vec3 o, Vec3 fw) {
			this.o = o;
			this.fw = fw;
			Vec3 r = new Vec3(-fw.z, 0, fw.x);
			this.rt = r.scale(s.side(o, r));
		}
		Vec3 at(double f, double r, double up) { return o.add(fw.x * f + rt.x * r, up, fw.z * f + rt.z * r); }
	}

	// ---------------------------------------------------------------- one plan per manifestation

	private static Plan build(Scene s) {
		return switch (s.id) {
			case "plane_crash" -> plane(s);
			case "meteor" -> meteor(s);
			case "container" -> container(s);
			case "structural_failure" -> structural(s);
			case "falling_timber" -> timber(s);
			case "mechanical_failure" -> mechanical(s);
			case "heart_failure" -> heart(s);
			case "flash_flood" -> flood(s);
			case "tornado" -> tornado(s);
			case "cave_in" -> caveIn(s);
			case "mirror_liquid" -> mirrorLiquid(s); // Mirror path, Fluessiges Metall (Task 5): not a calamity, the camera director is shared
			default -> null;
		};
	}

	/**
	 * Plane: the victim, a long lens on the dot in the sky, tracking the dive over the victim's shoulder, a whip to the victim an
	 * instant before it hits, the blast (white flash, hard shake, lens punch), then up and out over the fire.
	 */
	private static Plan plane(Scene s) {
		int I = s.time(0, 46);
		Vec3 v0 = s.p(0), from = s.p(1), tgt = s.p(2);
		Rig R = new Rig(s, v0, dirH(from.subtract(v0), NORTH));
		Function<Float, Vec3> fb = t -> from.lerp(tgt, Math.pow(Mth.clamp(t / I, 0f, 1f), 1.5));
		Plan p = new Plan(s.ticks);
		p.shot(0, 0, (S, t, u, pt) -> fr(R.at(-1.0, L(3.9, 3.3, u), 1.55), S.feet(pt).add(0, 1.4, 0), L(62, 58, u)));
		// a long lens on the plane: tight while it is far, opening as it dives closer, so it stays big in the frame
		p.shot(10, 6, (S, t, u, pt) -> { Vec3 m = S.ent(0, pt, fb.apply(t)), c = R.at(-1.6, 1.4, 1.7); return fr(c, m, Mth.clamp(m.distanceTo(c) * 0.9, 12, 40)); });
		p.shot(24, 5, (S, t, u, pt) -> { Vec3 m = S.ent(0, pt, fb.apply(t)), c = R.at(-3.4, 0.9, 1.15); return fr(c, m, Mth.clamp(m.distanceTo(c) * 1.4, 24, 60)); });
		p.shot(I - 6, 3, (S, t, u, pt) -> fr(R.at(0, 2.7, 1.4), S.chest(pt), 52));
		p.shot(I, 0, (S, t, u, pt) -> {
			double e = sm(u);
			Vec3 q = S.seen(0) != null ? S.seen(0) : tgt;
			Vec3 g = new Vec3(q.x, S.p(3).y, q.z);
			return fr(R.at(L(0, -3, e), L(2.7, 9, e), L(1.4, 5.5, e)), g.add(0, L(1.1, 1.6, u), 0), L(52, 62, e));
		});
		p.rumble(28, I, 0.18f).sound(I - 6, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.6f);
		p.shake(I, 1.0f, 24).kick(I, 12, 2, 14).flash(I, 0xFFFFFF, 0.85f, 10).sound(I, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 0.55f);
		return p;
	}

	/**
	 * Meteor: over the victim's shoulder at the glowing dot in the sky, a long lens that keeps the rock big as it comes (widening
	 * as it nears), a low side shot as it falls in across the frame, the blast, a rising pull-back over the crater.
	 */
	private static Plan meteor(Scene s) {
		int I = s.time(0, 32);
		Vec3 v0 = s.p(0), from = s.p(1), tgt = s.p(2);
		Rig R = new Rig(s, v0, dirH(from.subtract(v0), NORTH));
		Function<Float, Vec3> fb = t -> from.lerp(tgt, Math.pow(Mth.clamp(t / I, 0f, 1f), 1.7));
		Plan p = new Plan(s.ticks);
		// behind and beside the victim, looking up past them at the rock: the victim low in the frame, the dot glowing above
		p.shot(0, 0, (S, t, u, pt) -> fr(R.at(-3.2, 2.2, 1.3), S.chest(pt).lerp(S.ent(0, pt, fb.apply(t)), L(0.35, 0.45, u)), L(48, 44, u)));
		// a long lens on the rock itself: tight while it is far, opening up as it nears, so it stays big in the frame
		p.shot(9, 5, (S, t, u, pt) -> {
			Vec3 m = S.ent(0, pt, fb.apply(t)), c = R.at(-4.5, 1.6, 1.5);
			double d = m.distanceTo(c);
			return fr(c, m, Mth.clamp(d * 0.55, 14, 60));
		});
		// low and wide from the side: it falls in across the frame onto the victim
		p.shot(I - 7, 3, (S, t, u, pt) -> fr(R.at(-0.8, 7.5, 0.7), S.chest(pt).lerp(S.ent(0, pt, fb.apply(t)), 0.35), 66));
		p.rumble(14, I, 0.3f);
		p.shake(I, 1.2f, 26).kick(I, 16, 2, 16).flash(I, 0xFFE9B0, 0.95f, 12).sound(I, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.5f);
		return p;
	}

	/** Container: straight down on the growing shadow, a swoop to the ground and the sky it will fall out of, the drop followed down, the slam, a rising pull-back. */
	private static Plan container(Scene s) {
		int W = s.time(0, 34), F = s.time(1, 12), I = W + F;
		Vec3 from = s.p(1), ground = s.p(2);
		Rig R = new Rig(s, ground, dirH(s.face(0), NORTH));
		Function<Float, Vec3> fb = t -> from.lerp(ground.add(0, 0.65, 0), Math.pow(Mth.clamp((t - W) / (float) F, 0f, 1f), 2));
		Plan p = new Plan(s.ticks);
		p.shot(0, 0, (S, t, u, pt) -> fr(R.at(-2.0, 0, L(9.0, 7.0, sm(u))), ground.add(0, 0.4, 0), 55));
		p.shot(14, 12, (S, t, u, pt) -> fr(R.at(-1.0, 3.8, L(0.5, 0.6, u)), ground.add(0, L(2.5, 7.0, sm(u)), 0), L(60, 66, u)));
		p.shot(W, 3, (S, t, u, pt) -> fr(R.at(-1.0, 3.8, 0.6), S.ent(0, pt, fb.apply(t)), L(66, 52, u)));
		p.shot(I, 0, (S, t, u, pt) -> {
			double e = sm(u);
			return fr(R.at(L(-1, -3, e), L(3.8, 9.0, e), L(0.6, 4.5, e)), ground.add(0, L(1.0, 1.4, u), 0), L(52, 60, e));
		});
		for (int i = 0; i * 6 + 2 < W; i++) p.shake(i * 6 + 2, 0.07f, 4); // the chains clank
		p.rumble(W - 8, I, 0.2f);
		p.shake(I, 1.1f, 26).kick(I, 10, 2, 14).flash(I, 0xE8E0D0, 0.4f, 8).sound(I, SoundEvents.ANVIL_LAND, 0.8f, 0.45f);
		return p;
	}

	/** Structural failure: high over the shadow ring, then low and looking up at the spot it will come from, the drop followed down, the impact, a rising pull-back. */
	private static Plan structural(Scene s) {
		int W = s.time(0, 20), F = s.time(1, 9), I = W + F;
		Vec3 from = s.p(1), land = s.p(2);
		boolean beam = s.model == CalamityEntity.BEAM;
		Rig R = new Rig(s, land, dirH(s.face(0), NORTH));
		Function<Float, Vec3> fb = t -> from.lerp(land.add(0, 0.5, 0), Math.pow(Mth.clamp((t - W) / (float) F, 0f, 1f), 2));
		int a = Math.max(4, (int) (W * 0.4));
		Plan p = new Plan(s.ticks);
		p.shot(0, 0, (S, t, u, pt) -> fr(R.at(-1.5, L(3.6, 3.2, u), L(2.8, 2.4, u)), land.add(0, 0.8, 0), 62));
		p.shot(a, 6, (S, t, u, pt) -> fr(R.at(-0.8, 2.8, 0.45), S.ent(0, pt, from), L(62, 78, u)));
		p.shot(W, 2, (S, t, u, pt) -> fr(R.at(-0.8, 2.8, 0.45), S.ent(0, pt, fb.apply(t)), L(78, 55, u)));
		p.shot(I, 0, (S, t, u, pt) -> {
			double e = sm(u);
			return fr(R.at(L(-0.8, -3, e), L(2.8, 8.0, e), L(0.45, 3.8, e)), land.add(0, L(0.8, 1.2, u), 0), L(55, 62, e));
		});
		for (int i = 0; i < 3 && 2 + i * 6 < W; i++) p.shake(2 + i * 6, 0.09f, 5); // it works loose
		p.rumble(a, I, 0.15f);
		p.shake(I, 0.9f, 22).kick(I, 7, 2, 12).flash(I, 0xE0D8CC, 0.3f, 8).sound(I, beam ? SoundEvents.ANVIL_LAND : SoundEvents.STONE_BREAK, 0.8f, 0.5f);
		return p;
	}

	/** Timber: the victim with the tree behind, up the creaking trunk from its foot, the fall followed from the side, a low cut at the impact, a rising pull-back. */
	private static Plan timber(Scene s) {
		int W = s.time(0, 24), D = s.time(1, 12), I = W + D;
		Vec3 v0 = s.p(0), base = s.p(1), tip = s.p(2);
		Vec3 fd = dirH(tip.subtract(base), NORTH);
		double len = Math.max(2.5, Math.hypot(tip.x - base.x, tip.z - base.z));
		Rig rb = new Rig(s, base, fd), rv = new Rig(s, v0, fd);
		Plan p = new Plan(s.ticks);
		p.shot(0, 0, (S, t, u, pt) -> fr(rv.at(-2.0, L(3.6, 3.1, u), 1.6), v0.lerp(base, 0.4).add(0, 1.9, 0), L(62, 58, u)));
		p.shot(10, 6, (S, t, u, pt) -> fr(rb.at(-1.5, 0.7, 0.3), base.add(0, L(len * 0.45, len * 0.95, sm(u)), 0), 72));
		p.shot(W, 5, (S, t, u, pt) -> {
			// the trunk turns about its foot, slowly at first (CalamityRenderer: 90 degrees times progress squared)
			double pr = Mth.clamp((t - W) / (double) D, 0, 1), th = Math.toRadians(90 * pr * pr);
			Vec3 top = base.add(fd.scale(len * 0.85 * Math.sin(th))).add(0, len * 0.85 * Math.cos(th), 0);
			return fr(rb.at(len * 0.45, len * 0.75 + 2.2, 1.5), top, 56);
		});
		p.shot(I, 0, (S, t, u, pt) -> {
			double e = sm(u);
			return fr(rv.at(L(0, -2.5, e), L(2.6, 7.5, e), L(0.3, 3.8, e)), v0.add(0, L(0.8, 1.0, u), 0), 62);
		});
		for (int i = 0; i < 4; i++) p.shake(1 + i * 6, 0.12f, 5); // the creaks
		p.rumble(W - 6, W, 0.2f);
		p.shake(I, 0.9f, 22).kick(I, 6, 2, 12).flash(I, 0xCFC3A8, 0.18f, 6).sound(I, SoundEvents.WOOD_FALL, 0.9f, 0.5f);
		return p;
	}

	/** Mechanical failure: the machine up close as it grinds and sparks, the whole line from the side while the gears fly, tight on the victim as they land. */
	private static Plan mechanical(Scene s) {
		int Wd = s.time(0, 14), n = Math.max(1, s.time(1, 4)), gap = s.time(2, 4), fly = s.time(3, 10), I = Wd + (n - 1) * gap + fly;
		Vec3 src = s.p(1), vm = s.p(2);
		Vec3 axis = dirH(vm.subtract(src), NORTH);
		double dist = Math.hypot(vm.x - src.x, vm.z - src.z);
		Rig rm = new Rig(s, src, axis), rv = new Rig(s, vm, axis);
		Vec3 mid = src.lerp(vm, 0.5);
		Plan p = new Plan(s.ticks);
		p.shot(0, 0, (S, t, u, pt) -> fr(rm.at(L(2.4, 1.7, sm(u)), 0.7, 0.6), src.add(0, 0.1, 0), 55));
		p.shot(12, 5, (S, t, u, pt) -> fr(rm.at(dist * 0.5 + L(-1.0, 1.0, u), dist * 0.6 + 2.5, 1.4 + (mid.y - src.y)), mid.add(0, 0.5, 0), 62));
		p.shot(I - 8, 4, (S, t, u, pt) -> fr(rv.at(L(-1.9, -4.0, sm(u)), 1.5, L(0.2, 0.6, u)), S.chest(pt), L(58, 62, u)));
		for (int i = 0; i < 5; i++) p.shake(i * 3, 0.1f, 3); // the sparks
		for (int i = 0; i < n; i++) p.shake(Wd + i * gap + fly, 0.32f, 5); // each gear that lands
		p.shake(I, 0.45f, 10).kick(I, 5, 1, 8).sound(I, SoundEvents.ANVIL_HIT, 0.8f, 0.7f);
		return p;
	}

	/** Heart: the victim from the front with the heart at the chest, a slow push-in as it beats and slows (a pulse of red per beat), the held breath, the burst and a fast pull-back. */
	private static Plan heart(Scene s) {
		int D = s.time(0, 80);
		Vec3 f0 = s.face(0);
		double sg = s.side(s.p(0), new Vec3(-f0.z, 0, f0.x));
		Plan p = new Plan(s.ticks);
		p.shot(0, 0, (S, t, u, pt) -> {
			Vec3 fv = S.face(pt), rv = new Vec3(-fv.z, 0, fv.x).scale(sg);
			return fr(heartAt(S, pt).add(fv.scale(L(3.0, 2.6, u))).add(rv.scale(0.9)).add(0, 0.1, 0), S.chest(pt), L(58, 56, u));
		});
		p.shot(16, 8, (S, t, u, pt) -> {
			double e = smoother(u);
			Vec3 fv = S.face(pt), rv = new Vec3(-fv.z, 0, fv.x).scale(sg), h = heartAt(S, pt);
			return fr(h.add(fv.scale(L(2.6, 1.3, e))).add(rv.scale(L(0.9, 0.3, u))).add(0, L(0.1, 0, u), 0), h, L(56, 36, e));
		});
		p.shot(D, 0, (S, t, u, pt) -> {
			double e = out(u * 2.2);
			Vec3 fv = S.face(pt), rv = new Vec3(-fv.z, 0, fv.x).scale(sg), h = heartAt(S, pt);
			return fr(h.add(fv.scale(L(1.3, 3.4, e) + 0.4 * u)).add(rv.scale(L(0.3, 1.1, e))), h.lerp(S.chest(pt), 0.5), L(36, 58, e));
		});
		int[] beats = {0, 7, 15, 25, 38, 54};
		for (int i = 0; i < beats.length; i++) {
			float bt = Math.max(1, Math.round(beats[i] * D / 80f)), k = 0.8f + 0.12f * i;
			p.kick(bt, 1.5f * k, 1, 5).shake(bt, 0.06f * k, 4).flash(bt, 0x8A0A12, 0.1f + 0.02f * i, 5);
		}
		p.shake(D, 1.0f, 20).kick(D, 16, 2, 14).flash(D, 0xB0101A, 0.9f, 14).sound(D, SoundEvents.WARDEN_HEARTBEAT, 1.0f, 0.45f);
		return p;
	}

	/** The heart: its entity while there is one (and where it burst after), else in front of the chest. */
	private static Vec3 heartAt(Scene S, float pt) {
		return S.ent(0, pt, S.feet(pt).add(0, S.height * 0.68, 0).add(S.face(pt).scale(S.width * 0.5 + 0.35)));
	}

	/** Flash flood: the victim, low and downstream of them looking at the wave top as it comes, the wave rises over the lens, a cut to the victim swept along, a rising pull-back. */
	private static Plan flood(Scene s) {
		int dur = s.time(0, 34), I = s.time(1, 22);
		Vec3 v0 = s.p(0), start = s.p(1), end = s.p(2);
		Vec3 dir = dirH(end.subtract(start), NORTH);
		double sg = s.side(v0, new Vec3(-dir.z, 0, dir.x));
		Vec3 rt = new Vec3(-dir.z, 0, dir.x).scale(sg);
		Function<Float, Vec3> wave = t -> start.lerp(end, Mth.clamp(t / (float) dur, 0f, 1f));
		Plan p = new Plan(s.ticks);
		p.shot(0, 0, (S, t, u, pt) -> fr(v0.add(dir.scale(-1.0)).add(rt.scale(4.2)).add(0, 1.7, 0), v0.add(0, 1.0, 0), L(60, 58, u)));
		p.shot(8, 6, (S, t, u, pt) -> {
			Vec3 cam = v0.add(dir.scale(L(3.2, 2.2, u))).add(rt.scale(0.5)).add(0, L(0.9, 0.5, u), 0);
			Vec3 w = S.ent(0, pt, wave.apply(t)).add(0, L(1.6, 2.6, u), 0);
			// when the wave is on the lens, the look settles on the water streaming past
			Vec3 still = cam.add(dir.scale(-6)).add(0, 1.8, 0);
			return fr(cam, w.lerp(still, sm((t - (I - 2)) / 5.0)), L(62, 80, u * u));
		});
		p.shot(I + 6, 0, (S, t, u, pt) -> {
			Vec3 vl = S.feet(pt);
			return fr(vl.add(dir.scale(-3.0)).add(rt.scale(3.4)).add(0, 1.6, 0), vl.add(0, 1.0, 0), 66);
		});
		p.shot(I + 22, 14, (S, t, u, pt) -> {
			double e = sm(u);
			Vec3 vl = S.feet(pt);
			return fr(vl.add(dir.scale(-3.0 - 2 * e)).add(rt.scale(3.4 + 3 * e)).add(0, L(1.6, 4.5, e), 0), vl.add(0, 1.0, 0), L(66, 62, e));
		});
		p.rumble(6, I, 0.3f);
		p.shake(I, 0.8f, 18).kick(I, 8, 2, 14).flash(I + 2, 0x8FD4FF, 0.55f, 14);
		p.sound(I, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.0f, 0.7f).sound(I + 1, SoundEvents.GENERIC_SPLASH, 0.9f, 0.6f);
		return p;
	}

	/** Tornado: orbit as the funnel forms, closer and rising with the victim as it is lifted, tight as the debris is flung in, then out and up as the victim drops. */
	private static Plan tornado(Scene s) {
		int D = s.time(0, 80), liftTo = s.time(2, D - 22), fling = s.time(3, D - 24);
		Vec3 v0 = s.p(0);
		Rig R = new Rig(s, v0, dirH(s.face(0), NORTH));
		double th0 = Math.atan2(R.rt.z, R.rt.x);
		Function<Float, Double> theta = t -> th0 + Math.toRadians(1.6 * t + 0.012 * t * t);
		Plan p = new Plan(s.ticks);
		p.shot(0, 0, orbit(theta, 8.5, 7.0, 2.2, 3.0, 66, 66, 1.3));
		p.shot(24, 8, orbit(theta, 7.0, 4.8, 3.0, 4.2, 66, 72, 1.5));
		p.shot(Math.max(fling, 26), 6, orbit(theta, 4.8, 4.2, 4.2, 3.0, 72, 62, 1.5));
		p.shot(D, 6, orbit(theta, 4.2, 9.0, 3.0, 6.0, 62, 62, 1.2));
		p.rumble(4, fling, 0.14f);
		for (int i = 0; i < 8; i++) p.shake(fling + 6 + 2 * i, 0.28f, 5); // the debris lands
		p.shake(D, 0.7f, 16).kick(D, 5, 1, 10).flash(D, 0xCFCFC8, 0.3f, 10);
		return p;
	}

	/** One orbiting shot round the live victim: radius, camera height above their feet, lens, look height. */
	private static Shot orbit(Function<Float, Double> theta, double r0, double r1, double h0, double h1, double f0, double f1, double lookUp) {
		return (S, t, u, pt) -> {
			double e = sm(u), th = theta.apply(t), r = L(r0, r1, e);
			Vec3 vl = S.feet(pt);
			return fr(vl.add(Math.cos(th) * r, L(h0, h1, e), Math.sin(th) * r), vl.add(0, lookUp, 0), L(f0, f1, e));
		};
	}

	/**
	 * Mirror, Flüssiges Metall (the walker's own activation, camera only): a front three-quarter shot while the chrome climbs the body from
	 * the feet, a push-in on the face as the metal closes over it, then a pull-back and up as the arms run out into blades and the ring splashes.
	 */
	private static Plan mirrorLiquid(Scene s) {
		Vec3 f0 = s.face(0);
		double sg = s.side(s.p(0), new Vec3(-f0.z, 0, f0.x));
		Plan p = new Plan(s.ticks);
		p.shot(0, 0, (S, t, u, pt) -> {
			Vec3 fv = S.face(pt), rv = new Vec3(-fv.z, 0, fv.x).scale(sg), fe = S.feet(pt);
			return fr(fe.add(fv.scale(L(3.4, 3.0, u))).add(rv.scale(L(1.7, 1.3, u))).add(0, L(1.1, 1.5, u), 0), fe.add(0, L(0.9, 1.2, u), 0), L(62, 56, u));
		});
		p.shot(20, 7, (S, t, u, pt) -> {
			double e = smoother(u);
			Vec3 fv = S.face(pt), rv = new Vec3(-fv.z, 0, fv.x).scale(sg), head = S.feet(pt).add(0, 1.62, 0);
			return fr(head.add(fv.scale(L(1.9, 0.95, e))).add(rv.scale(L(0.45, 0.18, e))).add(0, 0.08, 0), head, L(44, 32, e));
		});
		p.shot(38, 5, (S, t, u, pt) -> {
			double e = sm(u);
			Vec3 fv = S.face(pt), rv = new Vec3(-fv.z, 0, fv.x).scale(sg), fe = S.feet(pt);
			return fr(fe.add(fv.scale(L(1.0, 4.4, e))).add(rv.scale(L(0.2, 2.6, e))).add(0, L(1.6, 2.7, e), 0), fe.add(0, L(1.45, 1.15, e), 0), L(34, 64, e));
		});
		p.rumble(2, 34, 0.14f);
		p.shake(36, 0.5f, 12).kick(36, 10, 2, 14).flash(36, 0xDDF3FF, 0.4f, 8);
		return p;
	}

	/** Cave-in: the victim, low and looking up at the shaking ceiling and the first rock, then at chest height as they rain down (every landing a jolt), then a slow pull-back. */
	private static Plan caveIn(Scene s) {
		int first = s.time(0, 14), gap = s.time(1, 5), n = Math.max(1, s.time(2, 5)), fall = s.time(3, 8);
		int I1 = first + fall, Il = first + (n - 1) * gap + fall;
		Vec3 ceil = s.p(1), ground = s.p(2);
		Rig R = new Rig(s, ground, dirH(s.face(0), NORTH));
		Function<Float, Vec3> fb = t -> ceil.lerp(ground.add(0, 0.5, 0), Math.pow(Mth.clamp((t - first) / (float) fall, 0f, 1f), 2));
		Plan p = new Plan(s.ticks);
		p.shot(0, 0, (S, t, u, pt) -> fr(R.at(-1.5, L(3.6, 3.3, u), 1.5), ground.add(0, 1.6, 0), 62));
		p.shot(10, 5, (S, t, u, pt) -> fr(R.at(-0.3, 0.8, 0.4), t < first ? ceil : S.ent(0, pt, fb.apply(t)), L(66, 80, u)));
		p.shot(I1, 3, (S, t, u, pt) -> fr(R.at(-1.0, 2.9, 1.3).add(Math.sin(t * 0.4) * 0.05, Math.cos(t * 0.33) * 0.04, 0), ground.add(0, 1.1, 0), 64));
		p.shot(Il, 10, (S, t, u, pt) -> {
			double e = sm(u);
			return fr(R.at(L(-1, -3, e), L(2.9, 6, e), L(1.3, 3.0, e)), ground.add(0, 1.0, 0), L(64, 60, e));
		});
		p.rumble(0, I1, 0.22f);
		for (int i = 0; i < n; i++) {
			float l = first + i * gap + fall;
			p.shake(l, 0.55f, 7).kick(l, 3.5f, 1, 5).flash(l, 0x8F8A80, 0.1f, 5);
		}
		p.sound(I1, SoundEvents.STONE_BREAK, 0.6f, 0.55f);
		return p;
	}
}
