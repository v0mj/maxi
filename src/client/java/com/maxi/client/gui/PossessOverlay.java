package com.maxi.client.gui;

import com.maxi.client.fate.PossessClient;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.hud.Hud;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * Fate, spirit mode: a thin gold vignette round the screen while you fly the spirit. An owo-lib HUD layer that fills the
 * screen and draws nothing otherwise (like RipOverlay).
 */
public final class PossessOverlay {
	private PossessOverlay() {}

	public static void init() {
		Hud.add(com.maxi.Maxi.id("possess_overlay"), () -> {
			var root = Containers.stack(Sizing.fill(100), Sizing.fill(100));
			root.child(new Vignette());
			root.positioning(Positioning.absolute(0, 0));
			return root;
		});
	}

	static final class Vignette extends BaseComponent {
		Vignette() { sizing(Sizing.fill(100), Sizing.fill(100)); }

		@Override
		public void draw(OwoUIDrawContext g, int mouseX, int mouseY, float partialTicks, float delta) {
			if (!PossessClient.controlling()) return;
			var mc = Minecraft.getInstance();
			float t = PossessClient.age(mc) + partialTicks;
			float k = Mth.clamp(t / 8f, 0, 1); // fades in
			float breath = 0.8f + 0.2f * Mth.sin(t * 0.08f);
			int a = (int) (110 * k * breath);
			int w = width, h = height, edge = Math.max(10, Math.min(w, h) / 14);
			int gold = 0xD9B45A, edgeCol = (a << 24) | gold, clear = gold;
			g.fillGradient(x, y, x + w, y + edge, edgeCol, clear);
			g.fillGradient(x, y + h - edge, x + w, y + h, clear, edgeCol);
			for (int i = 0; i < edge; i += 2) {
				int al = (int) (a * (1 - i / (float) edge));
				g.fill(x + i, y, x + i + 2, y + h, (al << 24) | gold);
				g.fill(x + w - i - 2, y, x + w - i, y + h, (al << 24) | gold);
			}
		}
	}
}
