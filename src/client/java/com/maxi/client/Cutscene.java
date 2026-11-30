package com.maxi.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A short in-game cutscene: the camera leaves the player and circles a point (the rebirth cocoon),
 * pushing slowly in while it pulses, then pulling back and rising as it blooms. HUD hidden meanwhile;
 * camera mode and HUD are restored afterwards. Driven by CameraMixin.
 */
public final class Cutscene {
	private Cutscene() {}

	private static Vec3 focus;
	private static long start, end;
	private static CameraType prevCamera;
	private static boolean prevHideGui;
	private static float startYaw;

	public static void start(Vec3 at, int ticks) {
		var mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		if (focus == null) {
			prevCamera = mc.options.getCameraType();
			prevHideGui = mc.options.hideGui;
		}
		focus = at.add(0, 1.1, 0);
		start = mc.level.getGameTime();
		end = start + ticks;
		startYaw = mc.player.getYRot() + 140;
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		mc.options.hideGui = true;
	}

	public static boolean active() { return focus != null; }

	/** Every client tick: end the cutscene on time (or when the world goes away). */
	public static void tick() {
		if (focus == null) return;
		var mc = Minecraft.getInstance();
		if (mc.level == null || mc.level.getGameTime() >= end) {
			focus = null;
			if (prevCamera != null) mc.options.setCameraType(prevCamera);
			mc.options.hideGui = prevHideGui;
		}
	}

	/** Camera position for this frame: a slow arc around the focus, closing in, then rising away at the bloom. */
	public static Vec3 cameraAt(float pt) {
		var mc = Minecraft.getInstance();
		float t = (mc.level.getGameTime() - start) + pt, len = Math.max(1, end - start), p = Mth.clamp(t / len, 0, 1);
		float bloom = Mth.clamp((p - 0.6f) / 0.4f, 0, 1);
		float in = p * p * (3 - 2 * p);
		double yaw = Math.toRadians(startYaw + p * 150);
		double radius = Mth.lerp(in, 6.0, 3.6) + bloom * bloom * 4.0;
		double height = Mth.lerp(in, 2.8, 0.8) + bloom * 3.0;
		return focus.add(-Math.sin(yaw) * radius, height, Math.cos(yaw) * radius);
	}

	public static Vec3 focus() { return focus; }
}
