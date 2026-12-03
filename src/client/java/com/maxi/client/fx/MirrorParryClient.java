package com.maxi.client.fx;

import com.maxi.net.Net;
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
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * The client half of the Mirror parry (paths/mirror/MirrorParry, Net.MirrorS2C):
 * <ul>
 *   <li>op 0: the stored copies and how long they last, for the HUD chips next to the skill bar ({@link #chips});</li>
 *   <li>op 1: a parry worked. A perfect one slows the client's own clock for a moment (the server world keeps running, so it feels
 *       like time held its breath: {@link #warp} is read by DeltaTrackerMixin), pulls the FOV in ({@link #fov}) and flashes the screen
 *       pale silver with a steel vignette ({@link Flash}); an ordinary one only pulses the flash a little.</li>
 * </ul>
 * The flash is a bright, desaturated-looking wash drawn over the world (a real desaturation needs a post pass; this stands in).
 */
public final class MirrorParryClient {
	private MirrorParryClient() {}

	/** One stored copy: its kind ("skeleton", "spell:fate_x", ...) and the real time (ms) it runs out. */
	public record Chip(String kind, long expireMs, long totalMs) {}

	private static final List<Chip> CHIPS = new ArrayList<>();
	private static long slowStart = -1, slowLen;
	private static long flashStart = -1;
	private static boolean flashPerfect;
	/** The warped game clock (see {@link #warp}). */
	private static long lastReal = -1, virtual;

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(Net.MirrorS2C.TYPE, (p, c) -> onPacket(p));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> reset());
		Hud.add(com.maxi.Maxi.id("mirror_flash"), () -> {
			var root = Containers.stack(Sizing.fill(100), Sizing.fill(100));
			root.child(new Flash());
			root.positioning(Positioning.absolute(0, 0));
			return root;
		});
	}

	private static void reset() {
		CHIPS.clear();
		slowStart = -1;
		flashStart = -1;
	}

	private static void onPacket(Net.MirrorS2C p) {
		long now = Util.getMillis();
		if (p.op() == 0) {
			CHIPS.clear();
			for (int i = 0; i < p.kinds().length; i++) CHIPS.add(new Chip(p.kinds()[i], now + p.ticks()[i] * 50L, 1200 * 50L));
			return;
		}
		boolean perfect = (p.arg() & 1) != 0;
		flashStart = now;
		flashPerfect = perfect;
		int ticks = p.ticks().length > 0 ? p.ticks()[0] : 0;
		if (perfect && ticks > 0) {
			slowStart = now;
			slowLen = ticks * 110L; // 6 ticks of the plan, stretched by the slowing itself
		}
	}

	/** The stored copies, oldest first (the newest is the one mirror_copy fires). */
	public static List<Chip> chips() {
		long now = Util.getMillis();
		CHIPS.removeIf(c -> c.expireMs() <= now);
		return CHIPS;
	}

	// ---------------------------------------------------------------- slow motion

	/** 0..1: how deep into the slow-motion we are (eases in fast, holds, eases out). */
	public static float env() {
		if (slowStart < 0) return 0;
		float p = (Util.getMillis() - slowStart) / (float) slowLen;
		if (p >= 1f) { slowStart = -1; return 0; }
		float e = p < 0.12f ? p / 0.12f : p > 0.55f ? (1f - p) / 0.45f : 1f;
		return Mth.clamp(e * e * (3f - 2f * e), 0f, 1f);
	}

	/**
	 * DeltaTrackerMixin: the clock the game ticks by. Normally the real one; during the slow-motion it runs at a quarter of the speed
	 * at the deepest point. The difference is never paid back (the world simply had less client time).
	 */
	public static long warp(long real) {
		if (lastReal < 0) { lastReal = real; virtual = real; }
		long dr = real - lastReal;
		lastReal = real;
		float e = env();
		virtual += e <= 0f ? dr : Math.max(0L, Math.round(dr * (1.0 - 0.78 * e)));
		return virtual;
	}

	/** GameRenderer.getFov: the lens pulls in while time slows. */
	public static double fov(double base) {
		float e = env();
		return e <= 0f ? base : base * (1.0 - 0.16 * e);
	}

	// ---------------------------------------------------------------- the flash

	static final class Flash extends BaseComponent {
		Flash() { sizing(Sizing.fill(100), Sizing.fill(100)); }

		@Override
		public void draw(OwoUIDrawContext g, int mouseX, int mouseY, float partialTicks, float delta) {
			if (flashStart < 0) return;
			float t = (Util.getMillis() - flashStart) / (flashPerfect ? 520f : 220f);
			if (t >= 1f) { flashStart = -1; return; }
			float a = (1f - t) * (1f - t);
			int w = Minecraft.getInstance().getWindow().getGuiScaledWidth(), h = Minecraft.getInstance().getWindow().getGuiScaledHeight();
			// the pale wash, strongest at once; a steel vignette stays a little longer
			int wash = (int) (a * (flashPerfect ? 0.16f : 0.04f) * 255);
			if (wash > 0) g.fill(0, 0, w, h, (wash << 24) | 0xE6ECF4);
			int edge = (int) ((1f - t * 0.6f) * (flashPerfect ? 0.38f : 0.14f) * a * 255 * 1.2f);
			edge = Mth.clamp(edge, 0, 255);
			int e = Math.max(18, h / 6);
			for (int i = 0; i < e; i += 2) {
				float f = 1f - i / (float) e;
				int col = ((int) (edge * f * f) << 24) | 0x9AA6B4;
				g.fill(i, 0, i + 2, h, col);
				g.fill(w - i - 2, 0, w - i, h, col);
				g.fill(0, i, w, i + 2, col);
				g.fill(0, h - i - 2, w, h - i, col);
			}
		}
	}
}
