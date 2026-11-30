package com.maxi.client.anim;

import com.maxi.client.ClientMagic;
import com.maxi.client.fx.BloodFxClient;
import com.maxi.client.render.ScytheTrail;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.SpeedModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * The blood scythe's three blows: Blockbench clips scythe_0..2 (assets/maxi/player_animations/scythe.json, made
 * with tools/gen_scythe_anim.js in blockbench/blood_scythe_swing.bbmodel) played on their own Player Animation
 * Library layer. Both hands stay on the shaft and the right_item bone turns the scythe in the hand. In first person
 * the same body model is shown (FirstPersonMode.THIRD_PERSON_MODEL), so the blow looks the same from every view.
 * A hit reported by the server freezes the clip for two ticks (hitstop).
 */
public final class ScytheSwing {
	private ScytheSwing() {}

	public static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath("maxi", "scythe_swing");

	/** Per blow, in ticks of the clip: length, the moment the blade crosses the front, and the trail window. */
	static final float[] LENGTH = {14, 14, 18}, IMPACT = {4.9f, 4.9f, 6f}, TRAIL_FROM = {2.6f, 2.6f, 4.6f}, TRAIL_TO = {8.8f, 8.8f, 9.2f};
	static final float HITSTOP_TICKS = 2f, FADE_IN = 2, FADE_OUT = 4;

	static final class Swing {
		int step;
		float start, hitAt = -1, speed = 1, stillAt = -1, until;
		boolean fxDone, out;
		SpeedModifier mod;
	}

	private static final Map<Integer, Swing> SWINGS = new HashMap<>();

	/** Poses this class plays instead of a casting animation: the three blows, and sx_<step>_<percent> stills for checks. */
	public static boolean handles(String anim) { return anim.startsWith("blood_m1_") || anim.startsWith("sx_"); }

	public static boolean active(int entityId) { return SWINGS.containsKey(entityId); }

	public static void init() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 2000, player -> {
			PlayerAnimationController c = new PlayerAnimationController(player, (ctl, state, set) -> PlayState.STOP);
			// the id is read each time: the local player gets its real id only after this layer is made
			c.setFirstPersonModeHandler(ctl -> SWINGS.containsKey(player.getId()) ? FirstPersonMode.THIRD_PERSON_MODEL : FirstPersonMode.NONE);
			c.setFirstPersonConfiguration(new FirstPersonConfiguration(true, true, true, false));
			return c;
		});
	}

	public static void onPose(Entity e, String anim, int ticks) {
		if (!handles(anim) || !(e instanceof AbstractClientPlayer p)) return;
		PlayerAnimationController c = controller(p);
		if (c == null) return;
		Swing sw = new Swing();
		sw.start = e.tickCount;
		if (anim.startsWith("sx_")) {
			// a still: run to <percent> of the blow at a speed that lands exactly on a tick, then hold
			String[] a = anim.split("_");
			sw.step = Mth.clamp(Integer.parseInt(a[1]), 0, 2);
			float target = Mth.clamp(Integer.parseInt(a[2]), 0, 100) / 100f * LENGTH[sw.step];
			int n = Math.max(1, Mth.ceil(target));
			sw.speed = target / n;
			sw.stillAt = n;
			sw.until = ticks;
		} else {
			sw.step = Mth.clamp(anim.charAt(anim.length() - 1) - '0', 0, 2);
			sw.speed = LENGTH[sw.step] / Math.max(4, ticks);
		}
		Animation clip = get("scythe_" + sw.step);
		if (clip == null) return;
		c.removeModifierIf(m -> m instanceof SpeedModifier);
		sw.mod = new SpeedModifier(sw.speed);
		c.addModifierLast(sw.mod);
		c.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn((int) FADE_IN, EasingType.EASE_OUT_SINE), clip);
		SWINGS.put(e.getId(), sw);
	}

	/** The server says this player's blow connected: freeze for two ticks, with a small kick of the camera for the attacker. */
	public static void onHit(int entityId) {
		var mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Entity e = mc.level.getEntity(entityId);
		Swing sw = SWINGS.get(entityId);
		if (e == null || sw == null || sw.hitAt >= 0 || sw.stillAt >= 0) return;
		sw.hitAt = e.tickCount;
		sw.mod.speed = 0;
		if (e == mc.player && ClientMagic.shakeTicks <= 0) {
			ClientMagic.shake = 0.45f;
			ClientMagic.shakeTicks = ClientMagic.shakeMax = 3;
		}
	}

	/** Clip time in ticks (the hitstop taken out). */
	static float clipTime(Swing sw, float now) {
		float t = now - sw.start;
		if (sw.hitAt >= 0) t -= Mth.clamp(now - sw.hitAt, 0, HITSTOP_TICKS);
		if (sw.stillAt >= 0) t = Math.min(t, sw.stillAt);
		return t * sw.speed;
	}

	/** Whether the blade's path should be recorded for the ribbon trail right now. */
	public static boolean recording(Entity holder, float pt) {
		Swing sw = SWINGS.get(holder.getId());
		if (sw == null || sw.stillAt >= 0) return false;
		float t = clipTime(sw, holder.tickCount + pt);
		return t >= TRAIL_FROM[sw.step] && t <= TRAIL_TO[sw.step];
	}

	/** Every client tick: hitstop ends, blood flies off the blade as it cuts, finished blows fade back to vanilla. */
	public static void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level == null) { SWINGS.clear(); return; }
		SWINGS.entrySet().removeIf(en -> {
			Entity e = mc.level.getEntity(en.getKey());
			Swing sw = en.getValue();
			if (!(e instanceof AbstractClientPlayer p)) return true;
			float now = e.tickCount;
			if (sw.stillAt >= 0) {
				if (now - sw.start >= sw.stillAt) sw.mod.speed = 0;
				if (now - sw.start <= sw.until) return false;
				fadeOut(p);
				return true;
			}
			if (sw.hitAt >= 0 && now - sw.hitAt >= HITSTOP_TICKS) sw.mod.speed = sw.speed;
			float t = clipTime(sw, now);
			if (!sw.fxDone && t >= IMPACT[sw.step]) {
				sw.fxDone = true;
				Vec3 at = ScytheTrail.lastTip(e.getId());
				if (at == null) at = e.position().add(Vec3.directionFromRotation(0, e.getYRot()).scale(1.6)).add(0, 0.9, 0);
				BloodFxClient.keyframe(mc.level, "blood", at);
				if (sw.step == 2) BloodFxClient.keyframe(mc.level, "drops", at);
			}
			if (!sw.out && t >= LENGTH[sw.step] - FADE_OUT * sw.speed) {
				sw.out = true;
				fadeOut(p);
			}
			return t >= LENGTH[sw.step];
		});
	}

	/** PAL cannot fade into nothing, so fade into the empty clip "rest" (every axis vanilla). */
	private static void fadeOut(AbstractClientPlayer p) {
		PlayerAnimationController c = controller(p);
		Animation rest = get("rest");
		if (c == null) return;
		c.removeModifierIf(m -> m instanceof SpeedModifier);
		if (rest == null) c.stopTriggeredAnimation();
		else c.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn((int) FADE_OUT, EasingType.EASE_IN_OUT_SINE), rest);
	}

	private static Animation get(String name) {
		return PlayerAnimResources.getAnimation(ResourceLocation.fromNamespaceAndPath("maxi", name));
	}

	private static PlayerAnimationController controller(AbstractClientPlayer p) {
		try {
			return PlayerAnimationAccess.getPlayerAnimationLayer(p, LAYER) instanceof PlayerAnimationController c ? c : null;
		} catch (IllegalArgumentException e) {
			return null;
		}
	}
}
