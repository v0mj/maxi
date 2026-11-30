package com.maxi.client.anim;

import com.maxi.client.ClientMagic;
import com.maxi.client.fx.BloodFxClient;
import com.maxi.client.render.ScytheTrail;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.IAnimation;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * The blood scythe's three blows, computed every frame from the swing's progress (frame-rate independent:
 * time = entity ticks + partialTick). Every channel runs the same three phases:
 * <ol>
 *   <li>anticipation, 0..22 %: guard to wind-up, easeInBack (a small counter-move, then gathering speed);</li>
 *   <li>slash, 22..50 %: wind-up to end of the cut, easeOutExpo (a snap that brakes hard);</li>
 *   <li>follow-through, 50..100 %: from the end of the cut back to the guard (smoothstep), plus a damped
 *       spring overshoot e^(-4.5t)·sin(3πt) scaled so its first peak equals the channel's overshoot.</li>
 * </ol>
 * Body, hips, head and legs run a little ahead of the blade (overlapping action). A hit reported by the server
 * freezes the swing for two ticks with a fading micro-shake (hitstop). Third person: a Player Animation Library
 * layer drives the body; the scythe's own pitch/bank/yaw are applied by BloodScytheRenderer. First person: the
 * view-model is moved by FirstPersonScytheMixin.
 */
public final class ScytheSwing {
	private ScytheSwing() {}

	public static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath("maxi", "scythe_swing");

	static final float WIND_END = 0.22f, SLASH_END = 0.50f;
	static final float HITSTOP_TICKS = 2f, CHAIN_BLEND = 3f, FADE_IN = 2.5f, FADE_OUT_FROM = 0.86f, STRIKE_FX = 0.30f;
	/** First peak of e^(-4.5t)·sin(3πt) (at t ≈ 0.119): divides the spring so the overshoot reaches exactly its value. */
	static final float SPRING_PEAK = 0.527f;
	/** Item progress in which the blade's path is recorded for the ribbon trail. */
	static final float TRAIL_FROM = 0.20f, TRAIL_TO = 0.64f;

	static final int BODY_YAW = 0, BODY_Y = 1, TORSO_PITCH = 2, TORSO_YAW = 3, HEAD_PITCH = 4, HEAD_YAW = 5,
			RA_X = 6, RA_Y = 7, RA_Z = 8, LA_X = 9, LA_Y = 10, LA_Z = 11, LEAD_X = 12, LEAD_Z = 13, BACK_X = 14,
			IT_PITCH = 15, IT_BANK = 16, IT_YAW = 17, IT_FLIP = 18,
			FP_TX = 19, FP_TY = 20, FP_TZ = 21, FP_PITCH = 22, FP_YAW = 23, FP_ROLL = 24, N = 25;

	/** One channel: guard (rest), wind (end of phase 1), end (end of phase 2), overshoot peak, lead in ticks ahead of the blade. */
	record Curve(float guard, float wind, float end, float over, float lead) {}

	/** Angles in degrees, body height in pixels, first-person offsets in blocks. s = +1 reaps right to left, -1 back. */
	static Curve[] table(int step) {
		Curve[] c = new Curve[N];
		if (step < 2) {
			float s = step == 0 ? 1 : -1;
			// where the blade points seen from above (right positive) = body yaw + right-arm yaw + 37° (the grip's own
			// angle); the guard (-43° arm) holds it straight ahead. Blow 1 winds it to 150° (behind the right shoulder)
			// and cuts through to -100° (-128° at the overshoot); blow 2 winds to -140° and cuts to +110° (+130°).
			c[BODY_YAW] = s > 0 ? new Curve(0, 70, -80, -16, 1.5f) : new Curve(0, -80, 22, 8, 1.5f);
			c[BODY_Y] = new Curve(0, 0.6f, -2.2f, -0.6f, 1.5f);
			c[TORSO_PITCH] = new Curve(0, -10, 18, 6, 1f);
			c[TORSO_YAW] = new Curve(0, 14 * s, -16 * s, -6 * s, 1f);
			c[HEAD_PITCH] = new Curve(0, -6, 8, 3, 2f);
			c[HEAD_YAW] = s > 0 ? new Curve(0, -38, 44, 9, 2f) : new Curve(0, 44, -22, -7, 2f);
			c[RA_X] = new Curve(-34, -62, -30, 8, 0.5f);
			c[RA_Y] = s > 0 ? new Curve(-43, 43, -60, -12, 0.5f) : new Curve(-43, -97, 35, 8, 0.5f);
			c[RA_Z] = new Curve(6, 14, 2, 0, 0.5f);
			c[LA_X] = new Curve(-40, -66, -38, 8, 0.5f);
			c[LA_Y] = s > 0 ? new Curve(-9, 77, -26, -12, 0.5f) : new Curve(-9, -63, 69, 8, 0.5f);
			c[LA_Z] = new Curve(0, -6, 0, 0, 0.5f);
			c[LEAD_X] = new Curve(0, 10, -32, -4, 1f);
			c[LEAD_Z] = new Curve(0, 0, -6 * s, 0, 1f);
			c[BACK_X] = new Curve(0, -12, 24, 4, 1f);
			c[IT_PITCH] = new Curve(0, 25, -15, -8, 0);
			c[IT_BANK] = new Curve(0, -10 * s, 40 * s, 6 * s, 0);
			c[IT_YAW] = new Curve(0, 12 * s, -18 * s, -8 * s, 0);
			c[FP_TX] = new Curve(0, 0.10f * s, -0.28f * s, -0.07f * s, 1.5f);
			c[FP_TY] = new Curve(0, 0.08f, -0.14f, -0.04f, 1.5f);
			c[FP_TZ] = new Curve(0, -0.06f, -0.30f, -0.05f, 1.5f);
			c[FP_PITCH] = new Curve(0, -10, 32, 10, 0);
			c[FP_YAW] = new Curve(0, -20 * s, 65 * s, 15 * s, 0);
			c[FP_ROLL] = new Curve(0, -8 * s, 40 * s, 8 * s, 0);
		} else {
			c[BODY_YAW] = new Curve(0, 18, -6, -4, 1.5f);
			c[BODY_Y] = new Curve(0, 1.4f, -3.2f, -0.8f, 1.5f);
			c[TORSO_PITCH] = new Curve(0, -16, 32, 6, 1f);
			c[TORSO_YAW] = new Curve(0, 6, -4, 0, 1f);
			c[HEAD_PITCH] = new Curve(0, -20, 12, 4, 2f);
			c[HEAD_YAW] = new Curve(0, -10, 4, 0, 2f);
			c[RA_X] = new Curve(-34, -195, -40, 14, 0.5f);
			c[RA_Y] = new Curve(-43, -37, -37, 0, 0.5f);
			c[RA_Z] = new Curve(6, 10, 4, 0, 0.5f);
			c[LA_X] = new Curve(-40, -190, -44, 12, 0.5f);
			c[LA_Y] = new Curve(-9, -3, -3, 0, 0.5f);
			c[LA_Z] = new Curve(0, -8, -2, 0, 0.5f);
			c[LEAD_X] = new Curve(0, 6, -36, -4, 1f);
			c[LEAD_Z] = new Curve(0, 0, 0, 0, 1f);
			c[BACK_X] = new Curve(0, -6, 28, 4, 1f);
			c[IT_PITCH] = new Curve(0, 30, -20, -10, 0);
			c[IT_BANK] = new Curve(0, 0, 0, 0, 0);
			c[IT_YAW] = new Curve(0, 0, 0, 0, 0);
			c[FP_TX] = new Curve(0, 0, -0.05f, 0, 1.5f);
			c[FP_TY] = new Curve(0, 0.20f, -0.15f, -0.04f, 1.5f);
			c[FP_TZ] = new Curve(0, -0.05f, -0.35f, -0.05f, 1.5f);
			c[FP_PITCH] = new Curve(0, -55, 40, 10, 0);
			c[FP_YAW] = new Curve(0, 0, 0, 0, 0);
			c[FP_ROLL] = new Curve(0, 0, 10, 4, 0);
		}
		c[IT_FLIP] = new Curve(0, 0, 0, 0, 0);
		return c;
	}

	// ---------------------------------------------------------------- easing

	static float easeInBack(float u) {
		final float c1 = 1.70158f, c3 = c1 + 1f;
		return c3 * u * u * u - c1 * u * u;
	}

	static float easeOutExpo(float u) { return u >= 1f ? 1f : 1f - (float) Math.pow(2, -10 * u); }

	static float spring(float t) { return (float) (Math.exp(-4.5 * t) * Math.sin(3 * Math.PI * t)); }

	static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3 - 2 * x);
	}

	/** The three-phase curve of one channel at progress p (0..1). */
	static float shape(Curve c, float p) {
		if (p <= WIND_END) return Mth.lerp(easeInBack(p / WIND_END), c.guard(), c.wind());
		if (p <= SLASH_END) return Mth.lerp(easeOutExpo((p - WIND_END) / (SLASH_END - WIND_END)), c.wind(), c.end());
		float t = (p - SLASH_END) / (1f - SLASH_END);
		return Mth.lerp(smooth((t - 0.1f) / 0.9f), c.end(), c.guard()) + c.over() * spring(t) / SPRING_PEAK;
	}

	// ---------------------------------------------------------------- swings

	static final class Swing {
		int step, ticks;
		float start, hitAt = -1, frozen = -1, until, fromWeight;
		float[] from;
		Curve[] table;
		boolean fxDone;
	}

	private static final Map<Integer, Swing> SWINGS = new HashMap<>();

	/** Poses this class plays instead of a casting animation: the three blows, and sx_<step>_<percent> stills for checks. */
	public static boolean handles(String anim) { return anim.startsWith("blood_m1_") || anim.startsWith("sx_"); }

	public static boolean active(int entityId) { return SWINGS.containsKey(entityId); }

	public static void onPose(Entity e, String anim, int ticks) {
		if (!handles(anim)) return;
		Swing sw = new Swing();
		sw.start = e.tickCount;
		if (anim.startsWith("sx_")) {
			String[] a = anim.split("_");
			sw.step = Mth.clamp(Integer.parseInt(a[1]), 0, 2);
			sw.ticks = sw.step == 2 ? 18 : 14;
			sw.frozen = Mth.clamp(Integer.parseInt(a[2]), 0, 100) / 100f * sw.ticks;
			sw.until = ticks;
		} else {
			sw.step = Mth.clamp(anim.charAt(anim.length() - 1) - '0', 0, 2);
			sw.ticks = Math.max(4, ticks);
		}
		sw.table = table(sw.step);
		Swing old = SWINGS.get(e.getId());
		if (old != null && old.frozen < 0) {
			// a blow chained onto the last one starts from wherever the last one is right now
			float raw = e.tickCount - old.start;
			sw.from = new float[N];
			evaluate(old, raw, sw.from);
			sw.fromWeight = weight(old, raw);
		}
		SWINGS.put(e.getId(), sw);
	}

	/** The server says this player's blow connected: freeze for two ticks, with a small kick of the camera for the attacker. */
	public static void onHit(int entityId) {
		var mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Entity e = mc.level.getEntity(entityId);
		Swing sw = SWINGS.get(entityId);
		if (e == null || sw == null || sw.hitAt >= 0 || sw.frozen >= 0) return;
		sw.hitAt = e.tickCount - sw.start;
		if (e == mc.player && ClientMagic.shakeTicks <= 0) {
			ClientMagic.shake = 0.45f;
			ClientMagic.shakeTicks = ClientMagic.shakeMax = 3;
		}
	}

	/** Swing time with the hitstop taken out: it stands still for HITSTOP_TICKS from the hit on. */
	static float effective(Swing sw, float raw) {
		if (sw.frozen >= 0) return sw.frozen;
		if (sw.hitAt < 0 || raw < sw.hitAt) return raw;
		return raw < sw.hitAt + HITSTOP_TICKS ? sw.hitAt : raw - HITSTOP_TICKS;
	}

	/** -1..1 micro-shake during the hitstop (and one tick after), fading out. */
	static float jitter(Swing sw, float raw) {
		if (sw.hitAt < 0 || raw < sw.hitAt || raw > sw.hitAt + HITSTOP_TICKS + 1) return 0;
		float k = 1 - (raw - sw.hitAt) / (HITSTOP_TICKS + 1);
		return k * k * Mth.sin(raw * 23f);
	}

	static void evaluate(Swing sw, float raw, float[] out) {
		float eff = effective(sw, raw);
		for (int i = 0; i < N; i++) {
			Curve c = sw.table[i];
			out[i] = shape(c, Mth.clamp((eff + c.lead()) / sw.ticks, 0f, 1f));
		}
		float pi = Mth.clamp(eff / sw.ticks, 0f, 1f);
		// the back swing cuts with the blade turned round: half a turn about the shaft while winding up, back at the end
		out[IT_FLIP] = sw.step == 1 ? 180f * smooth(pi / WIND_END) * (1f - smooth((pi - 0.75f) / 0.25f)) : 0f;
		float j = jitter(sw, raw);
		out[BODY_YAW] += 1.2f * j;
		out[IT_BANK] += 2.5f * j;
		out[FP_TX] += 0.012f * j;
		out[FP_ROLL] += 1.8f * j;
		if (sw.from != null && eff < CHAIN_BLEND) {
			float k = smooth(eff / CHAIN_BLEND);
			for (int i = 0; i < N; i++) out[i] = Mth.lerp(k, sw.from[i], out[i]);
		}
	}

	/** How much of the swing replaces the vanilla pose: fades in at the start (or carries on from the last blow), out at the end. */
	static float weight(Swing sw, float raw) {
		if (sw.frozen >= 0) return 1f;
		float eff = effective(sw, raw);
		float in = sw.from != null ? Mth.lerp(smooth(eff / CHAIN_BLEND), sw.fromWeight, 1f) : smooth(eff / FADE_IN);
		float out = 1f - smooth((eff / sw.ticks - FADE_OUT_FROM) / (1f - FADE_OUT_FROM));
		return Math.min(in, out);
	}

	static float raw(Entity e, Swing sw, float pt) { return e.tickCount - sw.start + pt; }

	/** The scythe's own turn in the hands (degrees): pitch about its X, bank about the shaft (flip included), yaw about its Z. */
	public static float[] item(Entity holder, float pt, boolean firstPerson) {
		Swing sw = SWINGS.get(holder.getId());
		if (sw == null) return null;
		float r = raw(holder, sw, pt);
		float[] v = new float[N];
		evaluate(sw, r, v);
		float w = weight(sw, r);
		// in first person the view-model already pitches and rolls; the blade only turns round for the back swing
		if (firstPerson) return new float[]{0, v[IT_FLIP], 0};
		return new float[]{v[IT_PITCH] * w, v[IT_BANK] * w + v[IT_FLIP], v[IT_YAW] * w};
	}

	/** Whether the blade's path should be recorded for the ribbon trail right now (slash and early follow-through). */
	public static boolean recording(Entity holder, float pt) {
		Swing sw = SWINGS.get(holder.getId());
		if (sw == null || sw.frozen >= 0) return false;
		float p = effective(sw, raw(holder, sw, pt)) / sw.ticks;
		return p >= TRAIL_FROM && p <= TRAIL_TO;
	}

	/** First person: moves the held scythe (view space, pivot at the hand) for the local player's swing. */
	public static void firstPerson(PoseStack ps, AbstractClientPlayer p, float pt) {
		Swing sw = SWINGS.get(p.getId());
		if (sw == null) return;
		float r = raw(p, sw, pt);
		float[] v = new float[N], a = new float[N], b = new float[N];
		evaluate(sw, r, v);
		evaluate(sw, r - 0.25f, a);
		evaluate(sw, r + 0.25f, b);
		float w = weight(sw, r);
		// micro-roll: the faster the blade sweeps, the more the view-model banks into it
		float micro = Mth.clamp((b[FP_YAW] - a[FP_YAW]) * 2f * 0.08f, -9f, 9f);
		ps.translate(v[FP_TX] * w, v[FP_TY] * w, v[FP_TZ] * w);
		ps.mulPose(Axis.YP.rotationDegrees(v[FP_YAW] * w));
		ps.mulPose(Axis.XP.rotationDegrees(v[FP_PITCH] * w));
		ps.mulPose(Axis.ZP.rotationDegrees((v[FP_ROLL] + micro) * w));
	}

	/** Every client tick: blood flies off the blade as it cuts; finished swings are dropped. */
	public static void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level == null) { SWINGS.clear(); return; }
		SWINGS.entrySet().removeIf(en -> {
			Entity e = mc.level.getEntity(en.getKey());
			Swing sw = en.getValue();
			if (e == null) return true;
			float r = e.tickCount - sw.start;
			if (sw.frozen >= 0) return r > sw.until;
			float eff = effective(sw, r);
			if (!sw.fxDone && eff >= STRIKE_FX * sw.ticks) {
				sw.fxDone = true;
				Vec3 at = ScytheTrail.lastTip(e.getId());
				if (at == null) at = e.position().add(Vec3.directionFromRotation(0, e.getYRot()).scale(1.6)).add(0, 0.9, 0);
				BloodFxClient.keyframe(mc.level, "blood", at);
				if (sw.step == 2) BloodFxClient.keyframe(mc.level, "drops", at);
			}
			return eff > sw.ticks + 1;
		});
	}

	public static void init() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 2000, Layer::new);
	}

	static float rad(float deg) { return deg * Mth.DEG_TO_RAD; }

	/** The swing as a Player Animation Library layer: it blends the vanilla pose of each part toward the swing's. */
	static final class Layer implements IAnimation {
		private final AbstractClientPlayer player;
		private final float[] v = new float[N];
		private float w;
		private int step;
		private boolean on;

		Layer(AbstractClientPlayer player) { this.player = player; }

		@Override public boolean isActive() { return SWINGS.containsKey(player.getId()); }

		@Override
		public void setupAnim(AnimationData state) {
			Swing sw = SWINGS.get(player.getId());
			on = sw != null;
			if (!on) return;
			float r = raw(player, sw, state.getPartialTick());
			evaluate(sw, r, v);
			w = weight(sw, r);
			step = sw.step;
		}

		private float mix(float vanilla, float deg) { return Mth.lerp(w, vanilla, rad(deg)); }

		@Override
		public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone b) {
			if (!on || w <= 0) return b;
			switch (b.getName()) {
				case "body" -> {
					b.setRotY(mix(b.getRotY(), v[BODY_YAW]));
					b.setPosY(Mth.lerp(w, b.getPosY(), v[BODY_Y]));
				}
				case "torso" -> {
					b.setRotX(mix(b.getRotX(), v[TORSO_PITCH]));
					b.setRotY(mix(b.getRotY(), v[TORSO_YAW]));
				}
				case "head" -> {
					// the head keeps the player's look and adds the swing's turn on top
					b.setRotX(b.getRotX() + w * rad(v[HEAD_PITCH]));
					b.setRotY(b.getRotY() + w * rad(v[HEAD_YAW]));
				}
				case "right_arm" -> {
					b.setRotX(mix(b.getRotX(), v[RA_X]));
					b.setRotY(mix(b.getRotY(), v[RA_Y]));
					b.setRotZ(mix(b.getRotZ(), v[RA_Z]));
				}
				case "left_arm" -> {
					b.setRotX(mix(b.getRotX(), v[LA_X]));
					b.setRotY(mix(b.getRotY(), v[LA_Y]));
					b.setRotZ(mix(b.getRotZ(), v[LA_Z]));
				}
				case "left_leg", "right_leg" -> {
					// blow 2 steps in with the right leg, blows 1 and 3 with the left
					boolean lead = b.getName().equals("left_leg") == (step != 1);
					b.setRotX(mix(b.getRotX(), lead ? v[LEAD_X] : v[BACK_X]));
					if (lead) b.setRotZ(mix(b.getRotZ(), v[LEAD_Z]));
				}
				default -> {}
			}
			return b;
		}
	}
}
