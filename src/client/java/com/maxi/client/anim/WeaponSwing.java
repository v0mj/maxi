package com.maxi.client.anim;

import com.maxi.client.ClientMagic;
import com.maxi.client.WeaponShow;
import com.maxi.client.fx.BloodFxClient;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.client.render.ScytheTrail;
import com.maxi.registry.ModItems;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The path weapons' blows, as Blockbench clips on their own Player Animation Library layer:
 * the blood scythe (scythe_0..2, tools/gen_scythe_anim.js) and the light blade (blade_0..2, tools/gen_blade_anim.js).
 * Both hands stay on the shaft and the right_item bone turns the weapon in the hand. In first person the same body
 * model is shown (FirstPersonMode.THIRD_PERSON_MODEL). A hit reported by the server freezes the clip for two ticks
 * (hitstop). Both leave a ribbon of light behind the blade (ScytheTrail): red for the scythe, gold for the light blade.
 */
public final class WeaponSwing {
	private WeaponSwing() {}

	public static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath("maxi", "weapon_swing");

	/** One weapon: pose prefix from the server, still prefix (dev checks), clip prefix; per blow in clip ticks: length, impact, trail window. */
	enum Kind {
		SCYTHE("blood_m1_", "sx_", "scythe_", new float[]{14, 14, 18}, new float[]{4.9f, 4.9f, 6f}, new float[]{2.6f, 2.6f, 4.6f}, new float[]{8.8f, 8.8f, 9.2f}),
		BLADE("light_m1_", "bx_", "blade_", new float[]{12, 12, 15}, new float[]{3.9f, 4f, 5.2f}, new float[]{2f, 2f, 3f}, new float[]{8f, 8f, 8.4f}),
		// spine glaive (glaive_0..2, tools/gen_glaive_anim.js): thrust, sweep, lunge
		GLAIVE("bone_m1_", "gx_", "glaive_", new float[]{11, 12, 14.4f}, new float[]{4.8f, 6f, 6f}, new float[]{3.4f, 2.8f, 3.6f}, new float[]{7f, 7.6f, 8.5f});

		final String pose, still, clip;
		final float[] length, impact, trailFrom, trailTo;

		Kind(String pose, String still, String clip, float[] length, float[] impact, float[] trailFrom, float[] trailTo) {
			this.pose = pose; this.still = still; this.clip = clip; this.length = length; this.impact = impact; this.trailFrom = trailFrom; this.trailTo = trailTo;
		}

		static Kind of(String anim) {
			for (Kind k : values()) if (anim.startsWith(k.pose) || anim.startsWith(k.still)) return k;
			return null;
		}
	}

	static final float HITSTOP_TICKS = 2f, FADE_IN = 2, FADE_OUT = 4;

	static final class Swing {
		Kind kind;
		int step;
		float start, hitAt = -1, speed = 1, stillAt = -1, until;
		boolean fxDone, out;
		SpeedModifier mod;
	}

	private static final Map<Integer, Swing> SWINGS = new HashMap<>();

	/** Poses this class plays instead of a casting animation: the weapon blows, and <still>_<step>_<percent> stills for checks. */
	public static boolean handles(String anim) { return Kind.of(anim) != null; }

	public static boolean active(int entityId) { return SWINGS.containsKey(entityId); }

	public static void init() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 2000, player -> {
			PlayerAnimationController c = new PlayerAnimationController(player, (ctl, state, set) -> PlayState.STOP);
			// the id is read each time: the local player gets its real id only after this layer is made
			c.setFirstPersonModeHandler(ctl -> SWINGS.containsKey(player.getId()) ? FirstPersonMode.THIRD_PERSON_MODEL : FirstPersonMode.NONE);
			// first person: only the weapon is shown during a blow, never the arms
			c.setFirstPersonConfiguration(new FirstPersonConfiguration(false, false, true, false));
			return c;
		});
	}

	public static void onPose(Entity e, String anim, int ticks) {
		Kind kind = Kind.of(anim);
		if (!(e instanceof AbstractClientPlayer p)) return;
		if (kind == null) {
			// a skill pose takes over: a blow still running (or a held still) gives way so the pose shows
			if (!anim.isEmpty() && (SWINGS.remove(e.getId()) != null | HOLDING.remove(e.getId()))) fadeOut(p);
			return;
		}
		PlayerAnimationController c = controller(p);
		if (c == null) return;
		Swing sw = new Swing();
		sw.kind = kind;
		sw.start = e.tickCount;
		if (anim.startsWith(kind.still)) {
			// a still: run to <percent> of the blow at a speed that lands exactly on a tick, then hold
			String[] a = anim.substring(kind.still.length()).split("_");
			sw.step = Mth.clamp(Integer.parseInt(a[0]), 0, 2);
			float target = Mth.clamp(Integer.parseInt(a[1]), 0, 100) / 100f * kind.length[sw.step];
			int n = Math.max(1, Mth.ceil(target));
			sw.speed = target / n;
			sw.stillAt = n;
			sw.until = Math.max(ticks, 200); // held long enough for a screenshot, whatever the delay
		} else {
			sw.step = Mth.clamp(anim.charAt(anim.length() - 1) - '0', 0, 2);
			sw.speed = kind.length[sw.step] / Math.max(4, ticks);
		}
		Animation clip = get(kind.clip + sw.step);
		if (clip == null) return;
		c.removeModifierIf(m -> m instanceof SpeedModifier);
		sw.mod = new SpeedModifier(sw.speed);
		c.addModifierLast(sw.mod);
		c.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn((int) FADE_IN, EasingType.EASE_OUT_SINE), clip);
		SWINGS.put(e.getId(), sw);
		HOLDING.remove(e.getId());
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

	/** Whether the weapon's path should be recorded for the ribbon trail right now. */
	public static boolean recording(Entity holder, float pt) {
		Swing sw = SWINGS.get(holder.getId());
		if (sw == null || sw.stillAt >= 0) return false;
		float t = clipTime(sw, holder.tickCount + pt);
		return t >= sw.kind.trailFrom[sw.step] && t <= sw.kind.trailTo[sw.step];
	}

	/** Every client tick: hitstops end, blows throw their effects and fade out. */
	public static void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level == null) { SWINGS.clear(); HOLDING.clear(); return; }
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
			if (!sw.fxDone && t >= sw.kind.impact[sw.step]) {
				sw.fxDone = true;
				if (sw.kind == Kind.SCYTHE) {
					Vec3 at = ScytheTrail.lastTip(e.getId());
					if (at == null) at = e.position().add(Vec3.directionFromRotation(0, e.getYRot()).scale(1.6)).add(0, 0.9, 0);
					BloodFxClient.keyframe(mc.level, "blood", at);
					if (sw.step == 2) BloodFxClient.keyframe(mc.level, "drops", at);
				} else if (sw.kind == Kind.GLAIVE) {
					Vec3 at = ScytheTrail.lastTip(e.getId());
					if (at != null) com.maxi.client.fx.BoneFxClient.keyframe(mc.level, "bone_red", at);
				}
			}
			// the clip ends in the weapon's resting pose and holds it (never back to the vanilla arm, where the weapon
			// would stand up through the body) until the weapon vanishes
			if (t >= sw.kind.length[sw.step]) { HOLDING.add(e.getId()); return true; }
			return false;
		});
		HOLDING.removeIf(id -> {
			Entity e = mc.level.getEntity(id);
			if (!(e instanceof AbstractClientPlayer p)) return true;
			if (WeaponShow.anyShowing(p) && !PlayerCasting.posing(id)) return false;
			fadeOut(p);
			return true;
		});
	}

	/** Players whose last blow is over and who still hold its end pose while the weapon is out. */
	private static final java.util.Set<Integer> HOLDING = new java.util.HashSet<>();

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
