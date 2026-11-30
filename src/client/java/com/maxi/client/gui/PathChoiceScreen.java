package com.maxi.client.gui;

import com.maxi.client.ClientMagic;
import com.maxi.magic.PathType;
import com.maxi.net.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.List;

/** Opened by the Grimoire: three path cards on a vanilla panel, each with its own block banner. */
public class PathChoiceScreen extends Screen {
	private static final ResourceLocation PANEL = ResourceLocation.withDefaultNamespace("popup/background");
	private static final int CW = 70, GAP = 4, BANNER = 40;
	private static final int N = PathType.values().length, PW = N * CW + (N - 1) * GAP + 24;
	private int PH = 236;
	private int px, py;
	private final float[] lift = new float[N];

	public PathChoiceScreen() { super(Component.translatable("gui.maxi.choose.title")); }

	@Override
	public boolean isPauseScreen() { return false; }

	private int cx(int i) { return px + 12 + i * (CW + GAP); }
	private int cy() { return py + 30; }
	private int ch() { return PH - 30 - 34; }

	@Override
	protected void init() {
		// size the cards to the longest description + resource text so nothing overlaps
		int desc = 0, res = 0;
		for (PathType p : PathType.values()) {
			desc = Math.max(desc, font.split(Component.translatable("gui.maxi.choose." + p.id), CW - 10).size());
			res = Math.max(res, font.split(Component.translatable("gui.maxi.choose.res." + p.id), CW - 10).size());
		}
		PH = 30 + BANNER + 22 + desc * 10 + 8 + res * 10 + 30 + 34;
		px = (width - PW) / 2;
		py = Math.max(4, (height - PH) / 2 - 6);
		PathType[] ps = PathType.values();
		for (int i = 0; i < N; i++) {
			PathType p = ps[i];
			boolean taken = ClientMagic.DATA.has(p);
			Button b = addRenderableWidget(Button.builder(Component.translatable(taken ? "gui.maxi.choose.taken" : "gui.maxi.choose.pick"), btn -> choose(p))
					.bounds(cx(i) + 8, cy() + ch() - 26, CW - 16, 20).build());
			b.active = !taken;
		}
	}

	private void choose(PathType p) {
		if (ClientMagic.DATA.paths.size() == 1) {
			minecraft.setScreen(new ConfirmScreen(ok -> {
				if (ok) ClientPlayNetworking.send(new Net.ChoosePathC2S(p.id));
				minecraft.setScreen(null);
			}, Component.translatable("gui.maxi.choose.hybrid_title").withStyle(ChatFormatting.RED),
					Component.translatable("gui.maxi.choose.hybrid_warn", Component.translatable(p.nameKey()).withColor(p.color))));
		} else {
			ClientPlayNetworking.send(new Net.ChoosePathC2S(p.id));
			onClose();
		}
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
		super.renderBackground(g, mx, my, pt);
		Ui.panel(g, px, py, PW, PH, 0xB08CFF);
		PathType[] ps = PathType.values();
		for (int i = 0; i < N; i++) card(g, ps[i], i, mx, my, pt);
	}

	private void card(GuiGraphics g, PathType p, int i, int mx, int my, float pt) {
		boolean taken = ClientMagic.DATA.has(p);
		int x = cx(i), y = cy(), w = CW, h = ch();
		boolean hover = !taken && mx >= x && my >= y && mx < x + w && my < y + h;
		lift[i] = Mth.lerp(0.25f, lift[i], hover ? 1f : 0f);
		float k = lift[i];
		int col = p.color;

		Ui.inset(g, x, y, w, h, Ui.argb(k > 0.05f ? Ui.darken(col, 0.3f * (1 - k)) : 0x3A3540, 0xFF));
		// banner: the path's own ground, with the icon floating over it
		Ui.tiled(g, Ui.tile(p), x + 2, y + 2, w - 4, BANNER - 1, Ui.argb(0x000000, (int) (150 - 60 * k)));
		g.fillGradient(x + 1, y + 1, x + w - 1, y + BANNER + 1, Ui.argb(col, (int) (20 + 60 * k)), Ui.argb(col, 0));
		g.fill(x + 2, y + BANNER + 1, x + w - 2, y + BANNER + 3, Ui.argb(col, 0xFF));
		g.fill(x + 2, y + BANNER + 1, x + w - 2, y + BANNER + 2, Ui.argb(Ui.lighten(col, 0.5f), 0xFF));
		g.fillGradient(x + 2, y + BANNER + 3, x + w - 2, y + BANNER + 8, Ui.argb(col, (int) (40 + 50 * k)), Ui.argb(col, 0));
		float bob = Mth.sin((minecraft.player == null ? 0 : minecraft.player.tickCount + pt) * 0.12f + i) * 1.5f * k;
		g.pose().pushPose();
		g.pose().translate(x + w / 2f - 16, y + 7 - 3 * k + bob, 0);
		g.pose().scale(2, 2, 1);
		g.renderFakeItem(SkillIcons.path(p), 0, 0);
		g.pose().popPose();

		Component name = Component.translatable(p.nameKey());
		g.drawString(font, name, x + w / 2 - font.width(name) / 2, y + BANNER + 8, Ui.argb(Ui.lighten(col, 0.25f), 0xFF), true);
		int ty = y + BANNER + 22;
		for (FormattedCharSequence s : font.split(Component.translatable("gui.maxi.choose." + p.id), w - 10)) {
			g.drawString(font, s, x + w / 2 - font.width(s) / 2, ty, Ui.TEXT, true);
			ty += 10;
		}
		List<FormattedCharSequence> res = font.split(Component.translatable("gui.maxi.choose.res." + p.id), w - 10);
		int ry = y + h - 32 - res.size() * 10;
		g.fill(x + 6, ry - 4, x + w - 6, ry - 3, 0x40FFFFFF);
		for (FormattedCharSequence s : res) {
			g.drawString(font, s, x + w / 2 - font.width(s) / 2, ry, Ui.argb(Ui.lighten(col, 0.5f), 0xFF), true);
			ry += 10;
		}
		if (hover) {
			Ui.outline(g, x - 1, y - 1, w + 2, h + 2, Ui.argb(col, 0x90));
			Ui.outline(g, x - 2, y - 2, w + 4, h + 4, Ui.argb(col, 0x40));
		}
		Ui.rivet(g, x - 1, y - 1, col);
		Ui.rivet(g, x + w - 3, y - 1, col);
		if (taken) {
			g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x90000000);
			Ui.outline(g, x, y, w, h, Ui.argb(col, 0xA0));
		}
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		g.pose().pushPose();
		g.pose().translate(width / 2f, py + 9, 0);
		g.pose().scale(1.5f, 1.5f, 1);
		g.drawString(font, title, -font.width(title) / 2, 0, 0xFFFFFFFF, true);
		g.pose().popPose();
		boolean second = ClientMagic.DATA.paths.size() == 1;
		Component foot = Component.translatable(second ? "gui.maxi.choose.second" : "gui.maxi.choose.first");
		int fy = py + PH - 26;
		for (FormattedCharSequence s : font.split(foot, PW - 24)) {
			g.drawCenteredString(font, s, width / 2, fy, second ? 0xFFFF7070 : Ui.TEXT_DIM);
			fy += 10;
		}
	}
}
