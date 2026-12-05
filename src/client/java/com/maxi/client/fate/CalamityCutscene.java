package com.maxi.client.fate;

import com.maxi.client.Cutscene;
import com.maxi.client.fx.RipClient;
import com.maxi.net.Net;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * A camera director for short scripted shots round the local player. It began as the director of Fate's calamities (gone with the
 * bomb path); the one plan left is the Mirror mastery's ("mirror_liquid", started by MirrorBodyClient with a Net.CalamityCutsceneS2C
 * it builds itself: that record is only data now, the server never sends it). build() turns the message into a Plan: a hand-made list
 * of shots, each a function of the clock that follows the live player and falls back to the sent points. The camera is driven from
 * CalamityCameraMixin (the pose), CalamityFovMixin (lens) and CalamityHudMixin (flashes), the same way as RipClient.Cam. Shots blend
 * into one another with an ease (a short blend is a whip pan, none is a cut); shake, FOV kicks, flashes and sound accents are events
 * on the same clock. After the last shot the camera glides back to the player's own view (OUTRO ticks). HUD and camera type are
 * restored at the end, also when the world changes, the player dies or the connection drops.
 *
 * Plan clock: ticks since the scene started (float, with the partial tick).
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

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(CalamityCutscene::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> stop());
		ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> stop());
	}

	/** Whether a scripted scene holds the camera now. */
	public static boolean active() { return scene != null; }

	/** For RipTurnMixin: the mouse does not turn the player while the camera is the director's. */
	public static boolean locked() { return scene != null; }

	// ---------------------------------------------------------------- start, tick, stop

	/** Starts a scene from a message a client class builds itself (the Mirror mastery's, plan "mirror_liquid"). */
	public static void start(Net.CalamityCutsceneS2C m) {
		var mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || scene != null || mc.player.isDeadOrDying()) return;
		if (RipClient.Cam.active() || RipClient.locked() || Cutscene.active()) return;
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
	}

	private static void tick(Minecraft mc) {
		if (scene == null) return;
		// the scene ends at once when the player dies, respawns (a new player), changes world, leaves, or the clock does not fit
		// (it never outlives its own length by more than a moment, whatever happens to the world meanwhile)
		if (mc.level == null || mc.player == null || mc.level != scene.level || mc.player != scenePlayer || mc.player.isDeadOrDying()
				|| RipClient.Cam.active()) { stop(); return; }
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

	/** The field of view (degrees) for this frame: the shot's own lens plus the kicks, or the game's own when no scene runs. */
	public static double fov(double vanilla, float pt) {
		var mc = Minecraft.getInstance();
		if (mc.level == null || scene == null || plan == null) return vanilla;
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
	private static double L(double a, double b, double u) { return a + (b - a) * u; }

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

		/** Every tick: remembers where the main pieces are. */
		void tick() {
			for (int i = 0; i < ents.length; i++) {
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

	// ---------------------------------------------------------------- the plans

	private static Plan build(Scene s) {
		return switch (s.id) {
			case "mirror_liquid" -> mirrorLiquid(s); // Mirror path, Fluessiges Metall
			default -> null;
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
}
