package com.maxi.client.anim;

import com.maxi.client.ClientMagic;
import com.maxi.magic.PathType;
import com.maxi.magic.Pose;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.SpeedModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import com.maxi.client.fx.HolyFxClient;
import com.zigythebird.playeranimcore.event.EventResult;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Plays the casting poses (assets/maxi/player_animations/casting.json, Blockbench/GeckoLib format)
 * on every player through Player Animation Library. Server sends PoseS2C / ChargeFxS2C as before;
 * this only decides which animation each player should show and fades between them.
 */
public final class PlayerCasting {
	private PlayerCasting() {}

	static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath("maxi", "casting");
	/** What each player is currently showing: "pose:<name>:<startAge>" or "charge:<path>". */
	private static final Map<Integer, String> SHOWING = new HashMap<>();

	public static void init() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 1500, player -> {
			PlayerAnimationController c = new PlayerAnimationController(player, (ctl, state, set) -> PlayState.STOP);
			// first person: while a pose or a charge plays, no hands at all (the user does not want them); once it fades
			// out (and during the empty "rest" clip after it) your own hand is back at once
			c.setFirstPersonModeHandler(ctl -> {
				String s = SHOWING.get(player.getId());
				return s != null && !s.equals("out") ? FirstPersonMode.THIRD_PERSON_MODEL : FirstPersonMode.NONE;
			});
			c.setFirstPersonConfiguration(new com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration(false, false, false, false));
			// "particle_effects" keyframes in the animation json fire glow effects from a hand / foot
			c.setParticleKeyframeHandler((tick, ctl, data, animData) -> {
				if (data.getLocator().equals("hands")) {
					keyframeFx(player, c, data.getEffect(), "right_arm");
					keyframeFx(player, c, data.getEffect(), "left_arm");
				} else keyframeFx(player, c, data.getEffect(), data.getLocator());
				return EventResult.PASS;
			});
			return c;
		});
	}

	/** Model-space pivot (pixels, y down) and reach to the tip of each limb. */
	private static final Map<String, float[]> LIMBS = Map.of(
			"right_arm", new float[]{-5, 2, 0, 10.5f},
			"left_arm", new float[]{5, 2, 0, 10.5f},
			"right_leg", new float[]{-1.9f, 12, 0, 11.5f},
			"left_leg", new float[]{1.9f, 12, 0, 11.5f},
			"torso", new float[]{0, 0, 0, 6});

	/** World position of a limb tip from the bone's current rotation, the same maths the player renderer uses. */
	private static void keyframeFx(AbstractClientPlayer p, PlayerAnimationController c, String effect, String limb) {
		float[] l = LIMBS.get(limb);
		var bone = c.getBone(limb);
		if (l == null || bone == null) return;
		Vector3f tip = new Quaternionf().rotationZYX(bone.getRotZ(), bone.getRotY(), bone.getRotX()).transform(new Vector3f(0, l[3], 0));
		tip.add(l[0], l[1], l[2]);
		// LivingEntityRenderer: scale(-1,-1,1), scale(0.9375), translate(0,-1.501,0), then turn by 180 - body yaw
		Vector3f local = new Vector3f(-tip.x / 16f, 1.501f - tip.y / 16f, tip.z / 16f).mul(0.9375f);
		new Quaternionf().rotationY((float) Math.toRadians(180 - p.yBodyRot)).transform(local);
		Vec3 at = p.position().add(local.x, local.y, local.z);
		HolyFxClient.keyframe(p.level(), effect, at);
	}

	/** Whether this player shows a skill pose or a charge right now (the hammer is not dragged then). */
	public static boolean posing(int entityId) {
		String s = SHOWING.get(entityId);
		return s != null && !s.equals("out");
	}

	public static void tick() {
		var level = Minecraft.getInstance().level;
		if (level == null) { SHOWING.clear(); return; }
		for (AbstractClientPlayer p : level.players()) update(p);
		SHOWING.keySet().removeIf(id -> level.getEntity(id) == null);
	}

	private static void update(AbstractClientPlayer p) {
		PlayerAnimationController c = controller(p);
		if (c == null) return;
		int id = p.getId(), age = p.tickCount;
		String want = null, prev = SHOWING.get(id);
		Animation anim = null;
		int fadeIn = 10;
		float speed = 1f;

		ClientMagic.Charge ch = ClientMagic.CHARGERS.get(id);
		if (ch != null && ch.end < 0) {
			PathType[] ps = ch.paths();
			String path = (ps.length == 0 ? PathType.EARTH : ps[0]).name().toLowerCase(Locale.ROOT);
			want = "charge:" + path;
			anim = get("charge_" + path);
		} else {
			ClientMagic.PoseState s = ClientMagic.POSES.get(id);
			// weapon blows (scythe, hammer) are played by WeaponSwing's own layer
			if (s != null && s.pose() != Pose.NONE && !WeaponSwing.handles(s.anim())) {
				float prog = (age - s.startAge()) / (float) Math.max(1, s.ticks());
				// a skill can have its own animation (named after the skill id), else the generic pose
				Animation own = s.anim().isEmpty() ? null : get(s.anim());
				String name = own != null ? s.anim() : s.pose().name().toLowerCase(Locale.ROOT);
				if (prog >= 0 && prog < 0.78f) {
					// channels resend the pose every 10 ticks: same name keeps playing instead of restarting
					want = "pose:" + name;
					anim = own != null ? own : get(name);
					fadeIn = Math.max(2, Math.round(s.ticks() * 0.12f));
					speed = 20f / Math.max(1, s.ticks());
				} else if (prev != null && prev.equals("pose:" + name)) {
					// let the pose ease back out over its last 22 %
					SHOWING.put(id, "out");
					fadeOut(c, Math.max(3, Math.round(s.ticks() * 0.22f)));
					return;
				}
			}
		}

		if (want == null) {
			if (prev != null && !prev.equals("out")) {
				fadeOut(c, 10);
			}
			SHOWING.remove(id);
			return;
		}
		if (want.equals(prev) || anim == null) return;
		SHOWING.put(id, want);
		c.removeModifierIf(m -> m instanceof SpeedModifier);
		if (speed != 1f) c.addModifierLast(new SpeedModifier(speed));
		c.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fadeIn, EasingType.EASE_IN_OUT_SINE), anim);
	}

	/** PAL cannot fade into nothing, so fade into an empty clip (every axis vanilla) that then ends by itself. */
	private static void fadeOut(PlayerAnimationController c, int ticks) {
		Animation rest = get("rest");
		if (rest == null) { c.stopTriggeredAnimation(); return; }
		c.removeModifierIf(m -> m instanceof SpeedModifier);
		c.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(ticks, EasingType.EASE_IN_OUT_SINE), rest);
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
