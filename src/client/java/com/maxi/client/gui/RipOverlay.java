package com.maxi.client.gui;

import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.core.*;
import io.wispforest.owo.ui.hud.Hud;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Your skeleton was ripped out (bone path, skeleton rip): while you are helpless the edges of the screen glow a deep,
 * pulsing red, strongest in the corners, and "Skeleton removed" stands in the middle. An owo-lib HUD layer that fills the
 * screen; it draws nothing when it is not needed.
 */
public final class RipOverlay {
	private RipOverlay() {}

	private static long until, start;

	public static void init() {
		Hud.add(com.maxi.Maxi.id("rip_overlay"), () -> {
			var root = Containers.stack(Sizing.fill(100), Sizing.fill(100));
			root.child(new Glow());
			root.positioning(Positioning.absolute(0, 0));
			return root;
		});
	}

	public static void start(int ticks) {
		var level = Minecraft.getInstance().level;
		if (level == null) return;
		start = level.getGameTime();
		until = start + ticks;
	}

	static final class Glow extends BaseComponent {
		Glow() { sizing(Sizing.fill(100), Sizing.fill(100)); }

		@Override
		public void draw(OwoUIDrawContext g, int mouseX, int mouseY, float partialTicks, float delta) {
			var mc = Minecraft.getInstance();
			if (mc.level == null || mc.player == null) return;
			float now = mc.level.getGameTime() + partialTicks;
			if (now >= until) return;
			// fades in fast, out over the last second, and pulses like a heartbeat
			float k = Math.min(Mth.clamp((now - start) / 6f, 0, 1), Mth.clamp((until - now) / 20f, 0, 1));
			float pulse = 0.75f + 0.25f * Mth.sin(now * 0.35f);
			int a = (int) (200 * k * pulse);
			int w = width, h = height, edge = Math.max(24, Math.min(w, h) / 5);
			int red = 0x9A0008, edgeCol = (a << 24) | red, clear = red;
			g.fillGradient(x, y, x + w, y + edge, edgeCol, clear);
			g.fillGradient(x, y + h - edge, x + w, y + h, clear, edgeCol);
			// left and right edges: a horizontal fade, drawn in thin columns (the corners, where both overlap, glow most)
			for (int i = 0; i < edge; i += 2) {
				int al = (int) (a * (1 - i / (float) edge));
				g.fill(x + i, y, x + i + 2, y + h, (al << 24) | red);
				g.fill(x + w - i - 2, y, x + w - i, y + h, (al << 24) | red);
			}
			var pose = g.pose();
			pose.pushPose();
			pose.translate(x + w / 2f, y + h / 2f - 30, 0);
			pose.scale(2.5f, 2.5f, 1);
			Component text = Component.translatable("msg.maxi.bone.ripped");
			int tw = mc.font.width(text);
			g.drawString(mc.font, text, -tw / 2, -4, ((int) (255 * k) << 24) | 0xFF3A30, true);
			pose.popPose();
		}
	}
}
