package com.maxi.client.gui;

import com.maxi.magic.PathType;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The Maxi look: dark arcane panels in a riveted metal frame, path-coloured glowing lines and
 * frames, pixel-crisp so it still sits next to vanilla. Everything is drawn with fills.
 */
public final class Ui {
	public static final int INK = 0xFF0A080C, BG = 0xFF141118, BG2 = 0xFF1C1820;
	public static final int METAL_HI = 0xFF6E6876, METAL = 0xFF48444E, METAL_LO = 0xFF2A2730;
	public static final int TEXT = 0xFFE8E4EC, TEXT_DIM = 0xFF8C8694;

	private Ui() {}

	public static int argb(int rgb, int a) { return (a << 24) | (rgb & 0xFFFFFF); }

	public static int lighten(int rgb, float t) {
		int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
		return ((int) (r + (255 - r) * t) << 16) | ((int) (g + (255 - g) * t) << 8) | (int) (b + (255 - b) * t);
	}

	public static int darken(int rgb, float t) {
		int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
		return ((int) (r * (1 - t)) << 16) | ((int) (g * (1 - t)) << 8) | (int) (b * (1 - t));
	}

	public static void outline(GuiGraphics g, int x, int y, int w, int h, int col) {
		g.fill(x, y, x + w, y + 1, col);
		g.fill(x, y + h - 1, x + w, y + h, col);
		g.fill(x, y + 1, x + 1, y + h - 1, col);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, col);
	}

	/** Dark panel in a 3px bevelled metal frame with path-coloured rivets in the corners. */
	public static void panel(GuiGraphics g, int x, int y, int w, int h, int accent) {
		g.fill(x, y, x + w, y + h, INK);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, METAL);
		g.fill(x + 1, y + 1, x + w - 1, y + 2, METAL_HI);
		g.fill(x + 1, y + 1, x + 2, y + h - 1, METAL_HI);
		g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, METAL_LO);
		g.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, METAL_LO);
		g.fill(x + 4, y + 4, x + w - 4, y + h - 4, INK);
		g.fillGradient(x + 5, y + 5, x + w - 5, y + h - 5, BG2, BG);
		for (int cx : new int[]{x + 1, x + w - 5}) for (int cy : new int[]{y + 1, y + h - 5}) rivet(g, cx, cy, accent);
	}

	public static void rivet(GuiGraphics g, int x, int y, int accent) {
		g.fill(x, y, x + 4, y + 4, INK);
		g.fill(x + 1, y + 1, x + 3, y + 3, argb(darken(accent, 0.2f), 0xFF));
		g.fill(x + 1, y + 1, x + 2, y + 2, argb(lighten(accent, 0.6f), 0xFF));
	}

	/** Small sunken box used for header pills and slots. */
	public static void inset(GuiGraphics g, int x, int y, int w, int h, int border) {
		g.fill(x, y, x + w, y + h, INK);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, border);
		g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF100D12);
		g.fill(x + 2, y + 2, x + w - 2, y + 3, 0x50000000);
	}

	/** A header pill: little path-coloured gem, then text. */
	public static int pill(GuiGraphics g, Font f, int x, int y, Component text, int accent) {
		int w = f.width(text) + 16;
		inset(g, x, y, w, 13, METAL_LO);
		gem(g, x + 5, y + 6, accent);
		g.drawString(f, text, x + 11, y + 3, TEXT, true);
		return w;
	}

	public static void gem(GuiGraphics g, int cx, int cy, int accent) {
		g.fill(cx - 1, cy - 2, cx + 1, cy + 2, argb(accent, 0xFF));
		g.fill(cx - 2, cy - 1, cx + 2, cy + 1, argb(accent, 0xFF));
		g.fill(cx - 1, cy - 2, cx, cy - 1, argb(lighten(accent, 0.7f), 0xFF));
	}

	/** Rounded-square node frame with a soft outer glow when lit. */
	public static void roundFrame(GuiGraphics g, int x, int y, int s, int border, int fill, int glowA) {
		if (glowA > 0) {
			for (int i = 3; i >= 1; i--) {
				int a = glowA * (4 - i) / 6;
				g.fill(x - i + 1, y - i, x + s + i - 1, y + s + i, argb(border, a));
				g.fill(x - i, y - i + 1, x + s + i, y + s + i - 1, argb(border, a));
			}
		}
		g.fill(x + 1, y, x + s - 1, y + s, INK);
		g.fill(x, y + 1, x + s, y + s - 1, INK);
		g.fill(x + 2, y + 1, x + s - 2, y + s - 1, argb(border, 0xFF));
		g.fill(x + 1, y + 2, x + s - 1, y + s - 2, argb(border, 0xFF));
		g.fill(x + 2, y + 2, x + s - 2, y + 3, argb(lighten(border, 0.45f), 0xFF));
		g.fill(x + 3, y + 3, x + s - 3, y + s - 3, fill);
	}

	/** Diamond frame (passives) and spiky star frame (mastery / secrets), centred on cx,cy. */
	public static void diamond(GuiGraphics g, int cx, int cy, int r, int border, int fill, int glowA, boolean star) {
		g.pose().pushPose();
		g.pose().rotateAround(Axis.ZP.rotationDegrees(45), cx, cy, 0);
		if (glowA > 0) for (int i = 3; i >= 1; i--) g.fill(cx - r - i, cy - r - i, cx + r + i, cy + r + i, argb(border, glowA * (4 - i) / 7));
		g.fill(cx - r - 1, cy - r - 1, cx + r + 1, cy + r + 1, INK);
		g.fill(cx - r, cy - r, cx + r, cy + r, argb(border, 0xFF));
		g.fill(cx - r + 2, cy - r + 2, cx + r - 2, cy + r - 2, fill);
		g.pose().popPose();
		if (star) {
			int s = r - 1;
			g.fill(cx - s - 1, cy - s - 1, cx + s + 1, cy + s + 1, INK);
			g.fill(cx - s, cy - s, cx + s, cy + s, argb(border, 0xFF));
			g.fill(cx - s + 2, cy - s + 2, cx + s - 2, cy + s - 2, fill);
		}
	}

	/** Glowing 3px connection with a bright core; dim when not yet reached. */
	public static void hLink(GuiGraphics g, int x1, int x2, int y, int rgb, boolean lit) {
		int a = Math.min(x1, x2), b = Math.max(x1, x2);
		g.fill(a - 1, y - 2, b + 2, y + 3, INK);
		g.fill(a, y - 1, b + 1, y + 2, argb(lit ? rgb : darken(rgb, 0.65f), 0xFF));
		g.fill(a, y, b + 1, y + 1, argb(lit ? lighten(rgb, 0.6f) : darken(rgb, 0.4f), 0xFF));
	}

	public static void vLink(GuiGraphics g, int x, int y1, int y2, int rgb, boolean lit) {
		int a = Math.min(y1, y2), b = Math.max(y1, y2);
		g.fill(x - 2, a - 1, x + 3, b + 2, INK);
		g.fill(x - 1, a, x + 2, b + 1, argb(lit ? rgb : darken(rgb, 0.65f), 0xFF));
		g.fill(x, a, x + 1, b + 1, argb(lit ? lighten(rgb, 0.6f) : darken(rgb, 0.4f), 0xFF));
	}

	public static ResourceLocation tile(PathType p) {
		return ResourceLocation.withDefaultNamespace(switch (p) {
			case EARTH -> "textures/block/rooted_dirt.png";
			case BLOOD -> "textures/block/crimson_nylium_side.png";
			case NECRO -> "textures/block/soul_soil.png";
			case ALCHEMY -> "textures/block/polished_blackstone_bricks.png";
			case NATURE -> "textures/block/moss_block.png";
			case TIME -> "textures/block/chiseled_quartz_block.png";
			case LIGHT -> "textures/block/glowstone.png";
			case BONE -> "textures/block/bone_block_side.png";
			case FATE -> "textures/block/gilded_blackstone.png";
			case MIRROR -> "textures/block/iron_block.png";
			case WIND -> "textures/block/calcite.png";
		});
	}

	/** Tiles a 16x16 vanilla block texture over an area and darkens it. */
	public static void tiled(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h, int shade) {
		g.enableScissor(x, y, x + w, y + h);
		for (int tx = 0; tx < w; tx += 16) for (int ty = 0; ty < h; ty += 16) g.blit(tex, x + tx, y + ty, 0, 0, 16, 16, 16, 16);
		g.disableScissor();
		g.fill(x, y, x + w, y + h, shade);
	}

	/** Thin path-coloured bar with a dim track (XP, resources). */
	public static void bar(GuiGraphics g, int x, int y, int w, float frac, int rgb) {
		g.fill(x - 1, y - 1, x + w + 1, y + 3, INK);
		g.fill(x, y, x + w, y + 2, argb(darken(rgb, 0.75f), 0xFF));
		int fw = (int) (w * Math.max(0, Math.min(1, frac)));
		if (fw > 0) {
			g.fill(x, y, x + fw, y + 2, argb(rgb, 0xFF));
			g.fill(x, y, x + fw, y + 1, argb(lighten(rgb, 0.4f), 0xFF));
		}
	}
}
