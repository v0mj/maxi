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
 * the blood scythe (scythe_0..2, tools/gen_scythe_anim.js) and the light hammer (hammer_0..2, tools/gen_hammer_anim.js).
 * Both hands stay on the shaft and the right_item bone turns the weapon in the hand. In first person the same body
 * model is shown (FirstPersonMode.THIRD_PERSON_MODEL). A hit reported by the server freezes the clip for two ticks
 * (hitstop). While the light hammer is out between blows it is dragged behind you (hammer_drag, looping), scraping sparks.
 */
public final class WeaponSwing {
	private WeaponSwing() {}

	public static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath("maxi", "weapon_swing");

	/** One weapon: pose prefix from the server, still prefix (dev checks), clip prefix; per blow in clip ticks: length, impact, trail window. */
	enum Kind {
		SCYTHE("blood_m1_", "sx_", "scythe_", new float[]{14, 14, 18}, new float[]{4.9f, 4.9f, 6f}, new float[]{2.6f, 2.6f, 4.6f}, new float[]{8.8f, 8.8f, 9.2f}),
		HAMMER("light_m1_", "hx_", "hammer_", new float[]{16, 16, 22}, new float[]{6f, 6.2f, 10f}, new float[]{0, 0, 0}, new float[]{0, 0, 0});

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
	/** Where the dragged hammer's head scrapes the ground, from the body (blocks): right, back. */
	static final double DRAG_RIGHT = 0.3, DRAG_BACK = 1.9;

	static final class Swing {
		Kind kind;
		int step;
		float start, hitAt = -1, speed = 1, stillAt = -1, until;
		boolean fxDone, out;
		SpeedModifier mod;
	}

	private static final Map<Integer, Swing> SWINGS = new HashMap<>();
	/** Players dragging the light hammer behind them right now. */
	private static final Set<Integer> DRAGGING = new HashSet<>();

	/** Poses this class plays instead of a casting animation: the weapon blows, and <still>_<step>_<percent> stills for checks. */
	public static boolean handles(String anim) { return Kind.of(anim) != null; }

	public static boolean active(int entityId) { return SWINGS.containsKey(entityId); }

	public static void init() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 2000, player -> {
			PlayerAnimationController c = new PlayerAnimationController(player, (ctl, state, set) -> PlayState.STOP);
			// the id is read each time: the local player gets its real id only after this layer is made. Only blows show the
			// body in first person; while the hammer is dragged you keep your own hand (holding it) in view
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
			if (!anim.isEmpty() && SWINGS.remove(e.getId()) != null) fadeOut(p);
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
		DRAGGING.remove(e.getId());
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
			ClientMagic.shake = sw.kind == Kind.HAMMER ? 0.8f : 0.45f;
			ClientMagic.shakeTicks = ClientMagic.shakeMax = sw.kind == Kind.HAMMER ? 5 : 3;
		}
	}

	/** Clip time in ticks (the hitstop taken out). */
	static float clipTime(Swing sw, float now) {
		float t = now - sw.start;
		if (sw.hitAt >= 0) t -= Mth.clamp(now - sw.hitAt, 0, HITSTOP_TICKS);
		if (sw.stillAt >= 0) t = Math.min(t, sw.stillAt);
		return t * sw.speed;
	}

	/** Whether the scythe's path should be recorded for the ribbon trail right now. */
	public static boolean recording(Entity holder, float pt) {
		Swing sw = SWINGS.get(holder.getId());
		if (sw == null || sw.stillAt >= 0 || sw.kind != Kind.SCYTHE) return false;
		float t = clipTime(sw, holder.tickCount + pt);
		return t >= sw.kind.trailFrom[sw.step] && t <= sw.kind.trailTo[sw.step];
	}

	/** Every client tick: hitstops end, blows throw their effects and fade out, the hammer is dragged while it is out. */
	public static void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level == null) { SWINGS.clear(); DRAGGING.clear(); return; }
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
				}
			}
			if (!sw.out && t >= sw.kind.length[sw.step] - FADE_OUT * sw.speed) {
				sw.out = true;
				if (sw.kind == Kind.HAMMER && WeaponShow.showing(p, ModItems.LIGHT_HAMMER) && !PlayerCasting.posing(p.getId())) drag(p);
				else fadeOut(p);
			}
			return t >= sw.kind.length[sw.step];
		});
		for (AbstractClientPlayer p : mc.level.players()) {
			int id = p.getId();
			// a skill pose that wields the hammer (leap, consecration) shows it its own way: no dragging meanwhile
			boolean out = WeaponShow.showing(p, ModItems.LIGHT_HAMMER) && !PlayerCasting.posing(id);
			if (SWINGS.containsKey(id)) continue;
			if (out && !DRAGGING.contains(id)) drag(p);
			else if (!out && DRAGGING.remove(id)) fadeOut(p);
			if (out) scrape(p);
		}
		DRAGGING.removeIf(id -> mc.level.getEntity(id) == null);
	}

	/** Lets the light hammer hang from the right hand, its head dragged along the ground behind. */
	private static void drag(AbstractClientPlayer p) {
		PlayerAnimationController c = controller(p);
		Animation clip = get("hammer_drag");
		if (c == null || clip == null) return;
		c.removeModifierIf(m -> m instanceof SpeedModifier);
		c.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(5, EasingType.EASE_IN_OUT_SINE), clip);
		DRAGGING.add(p.getId());
	}

	/** Sparks and a grinding scrape where the dragged hammer's head meets the ground, while you move. */
	private static void scrape(AbstractClientPlayer p) {
		double moved = Math.hypot(p.getX() - p.xo, p.getZ() - p.zo);
		if (moved < 0.03 || !p.onGround()) return;
		float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
		Vec3 back = new Vec3(Mth.sin(yaw), 0, -Mth.cos(yaw)), right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
		Vec3 at = p.position().add(back.scale(DRAG_BACK)).add(right.scale(DRAG_RIGHT)).add(0, 0.05, 0);
		if (p.tickCount % 3 == 0) HolyFxClient.keyframe(p.level(), "sparks", at);
		if (p.tickCount % 7 == 0)
			p.level().playLocalSound(at.x, at.y, at.z, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.18f, 1.6f + p.getRandom().nextFloat() * 0.3f, false);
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
