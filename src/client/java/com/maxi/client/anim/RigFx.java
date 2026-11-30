package com.maxi.client.anim;

import com.maxi.client.fx.HolyFxClient;
import com.maxi.client.render.PlayerRigRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * Particle keyframes of the player rig's clips ("particle_effects", locator = where): hands, a hand, a foot or the
 * chest, taken from the bones as they were last drawn, played through the paths' keyframe effects (HolyFxClient.keyframe).
 */
public final class RigFx {
	private RigFx() {}

	static void keyframe(int entityId, String effect, String locator) {
		var level = Minecraft.getInstance().level;
		if (level == null || effect == null) return;
		String where = locator == null ? "" : locator;
		switch (where) {
			case "hands" -> { at(level, effect, entityId, "right_forearm", -6); at(level, effect, entityId, "left_forearm", -6); }
			case "right_arm" -> at(level, effect, entityId, "right_forearm", -6);
			case "left_arm" -> at(level, effect, entityId, "left_forearm", -6);
			case "right_leg" -> at(level, effect, entityId, "right_shin", -6);
			case "left_leg" -> at(level, effect, entityId, "left_shin", -6);
			default -> at(level, effect, entityId, "torso", -6);
		}
	}

	private static void at(net.minecraft.world.level.Level level, String effect, int entityId, String bone, float dy) {
		Vec3 p = PlayerRigRenderer.point(entityId, bone, dy);
		if (p != null) HolyFxClient.keyframe(level, effect, p);
	}
}
