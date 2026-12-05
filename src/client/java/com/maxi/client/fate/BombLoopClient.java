package com.maxi.client.fate;

import com.maxi.Maxi;
import com.maxi.paths.fate.BombLoop;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.hud.Hud;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * The screen of Zeitschleife (paths/fate/BombLoop, BombLoop.LoopFxS2C), an owo HUD layer:
 * <ul>
 *   <li>START: a faint clock face blinks up for half a second, its hands still.</li>
 *   <li>REWIND (the walker): a grey, colour-draining wash over the world and a dark vignette, a brass and ember clock face in the
 *   middle whose hands race backwards, and a reverse whoosh (a mirror move and a riptide, low).</li>
 *   <li>CAUGHT (anyone else the loop threw back): the grey wash only, lighter.</li>
 * </ul>
 * A real desaturation needs a post pass; the grey wash stands in (like MirrorParryClient's flash). The wash and vignette follow the
 * vanilla "Screen Effect Scale" option; the clock face does not (it is information: the loop closed).
 */
public final class BombLoopClient {
	private BombLoopClient() {}

	private static long start = -1, len = 1;
	private static int op;

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(BombLoop.LoopFxS2C.TYPE, (m, c) -> onFx(m));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> start = -1);
		Hud.add(Maxi.id("bomb_loop"), () -> {
			var root = Containers.stack(Sizing.fill(100), Sizing.fill(100));
			root.child(new Face());
			root.positioning(Positioning.absolute(0, 0));
			return root;
		});
	}

	private static void onFx(BombLoop.LoopFxS2C m) {
		start = Util.getMillis();
		op = m.op();
		len = Math.max(1, m.ticks()) * 50L;
		var mc = Minecraft.getInstance();
		if (op == BombLoop.OP_REWIND) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.5f, 0.9f));
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.6f, 0.7f));
		} else if (op == BombLoop.OP_CAUGHT) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.6f, 0.5f));
		}
	}

	private static int argb(float a, int rgb) { return (Mth.clamp((int) (a * 255), 0, 255) << 24) | (rgb & 0xFFFFFF); }

	static final class Face extends BaseComponent {
		Face() { sizing(Sizing.fill(100), Sizing.fill(100)); }

		@Override
		public void draw(OwoUIDrawContext g, int mouseX, int mouseY, float partialTicks, float delta) {
			if (start < 0) return;
			float t = (Util.getMillis() - start) / (float) len;
			if (t >= 1f) { start = -1; return; }
			var mc = Minecraft.getInstance();
			int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
			float fx = mc.options.screenEffectScale().get().floatValue();
			// quick in, slow out
			float a = t < 0.12f ? t / 0.12f : 1f - (t - 0.12f) / 0.88f;
			a = Mth.clamp(a, 0f, 1f);
			a = a * a * (3f - 2f * a);
			switch (op) {
				case BombLoop.OP_START -> face(g, w / 2, h / 2, h * 0.13f, a * 0.45f, 0f);
				case BombLoop.OP_REWIND -> {
					wash(g, w, h, a * 0.42f * fx, a * 0.55f * fx);
					face(g, w / 2, h / 2, h * 0.21f, a, t);
				}
				default -> wash(g, w, h, a * 0.26f * fx, a * 0.3f * fx);
			}
		}

		/** The grey over everything and a darker grey creeping in from the edges. */
		private static void wash(OwoUIDrawContext g, int w, int h, float grey, float edge) {
			if (grey > 0.01f) g.fill(0, 0, w, h, argb(grey, 0x8C9099));
			if (edge <= 0.01f) return;
			int e = Math.max(18, h / 5);
			for (int i = 0; i < e; i += 2) {
				float f = 1f - i / (float) e;
				int col = argb(edge * f * f, 0x2A2D33);
				g.fill(i, 0, i + 2, h, col);
				g.fill(w - i - 2, 0, w - i, h, col);
				g.fill(0, i, w, i + 2, col);
				g.fill(0, h - i - 2, w, h - i, col);
			}
		}

		/**
		 * A clock face round (cx, cy) of radius r: sixty pale ticks (every fifth a long brass one), an ember rim, a long ember minute hand
		 * and a short brass hour hand. t (0..1): how far the rewind is; the hands run backwards, fastest at the start.
		 */
		private static void face(OwoUIDrawContext g, int cx, int cy, float r, float alpha, float t) {
			if (alpha <= 0.01f) return;
			PoseStack ps = g.pose();
			int pale = argb(alpha * 0.75f, 0xE6E8EE), brass = argb(alpha, 0xF4D68A), ember = argb(alpha, 0xFF8A3A), rim = argb(alpha * 0.8f, 0xFF6A22);
			int ri = Math.round(r);
			for (int i = 0; i < 60; i++) {
				boolean hour = i % 5 == 0;
				ps.pushPose();
				ps.translate(cx, cy, 0);
				ps.mulPose(Axis.ZP.rotation(i * Mth.TWO_PI / 60f));
				if (hour) g.fill(-1, -ri, 1, -ri + Math.max(4, ri / 8), brass);
				else g.fill(0, -ri, 1, -ri + 2, pale);
				g.fill(0, -ri - 4, 1, -ri - 2, rim);
				ps.popPose();
			}
			// the hands: the minute hand turns back three times, the hour hand a quarter, both slowing as the loop closes
			float ease = 1f - (1f - t) * (1f - t);
			float minute = -ease * Mth.TWO_PI * 3f, hourA = -ease * Mth.HALF_PI;
			hand(g, cx, cy, minute, Math.round(r * 0.86f), 1, ember);
			hand(g, cx, cy, hourA, Math.round(r * 0.55f), 2, brass);
			g.fill(cx - 2, cy - 2, cx + 2, cy + 2, brass);
		}

		private static void hand(OwoUIDrawContext g, int cx, int cy, float angle, int length, int half, int color) {
			PoseStack ps = g.pose();
			ps.pushPose();
			ps.translate(cx, cy, 0);
			ps.mulPose(Axis.ZP.rotation(angle));
			g.fill(-half, -length, half, 2, color);
			ps.popPose();
		}
	}
}
