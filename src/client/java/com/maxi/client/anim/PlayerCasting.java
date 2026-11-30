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
import net.minecraft.client.Minecraft;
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
			c.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
			return c;
		});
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
			if (s != null && s.pose() != Pose.NONE) {
				float prog = (age - s.startAge()) / (float) Math.max(1, s.ticks());
				if (prog >= 0 && prog < 0.78f) {
					want = "pose:" + s.pose().name() + ":" + s.startAge();
					anim = get(s.pose().name().toLowerCase(Locale.ROOT));
					fadeIn = Math.max(2, Math.round(s.ticks() * 0.12f));
					speed = 20f / Math.max(1, s.ticks());
				} else if (prev != null && prev.equals("pose:" + s.pose().name() + ":" + s.startAge())) {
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
