package com.maxi.client.gui;

import com.maxi.client.ClientMagic;
import com.maxi.magic.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.maxi.net.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/** Per-path skill tree: riveted arcane panel, glowing path lines, vanilla item icons. */
public class SkillTreeScreen extends Screen {
	private static final int CELL = 30, AW = 9 * CELL + 8, AH = 6 * CELL + 8;
	private PathType tab;
	private String picked;
	private int px, py, pw, ph, ax, ay;

	public SkillTreeScreen() {
		super(Component.translatable("gui.maxi.tree.title"));
		tab = ClientMagic.DATA.paths.isEmpty() ? PathType.EARTH : ClientMagic.DATA.paths.get(0);
	}

	@Override
	protected void init() {
		pw = AW + 20;
		ph = 34 + AH + 46;
		px = (width - pw) / 2;
		py = Math.max(24, (height - ph) / 2 + 8);
		ax = px + 10;
		ay = py + 32;
	}

	@Override
	public boolean isPauseScreen() { return false; }

	private MagicData d() { return ClientMagic.DATA; }

	private int cxOf(SkillNode n) { return ax + 4 + n.col() * CELL + CELL / 2; }
	private int cyOf(SkillNode n) { return ay + 4 + n.row() * CELL + CELL / 2; }
	private int barX(int i) { return px + pw / 2 - 52 + i * 22; }
	private int barY() { return ay + AH + 8; }
	private int tabX(int i) { return px + 8 + i * 30; }

	private float time(float pt) { return (minecraft.player == null ? 0 : minecraft.player.tickCount) + pt; }

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		MagicData d = d();
		int col = tab.color;
		float t = time(pt);

		// tabs behind the panel, the selected one in front
		for (int pass = 0; pass < 2; pass++) for (int i = 0; i < d.paths.size(); i++) {
			PathType p = d.paths.get(i);
			if ((p == tab) != (pass == 1)) continue;
			int x = tabX(i), y = py - (p == tab ? 22 : 19);
			Ui.panel(g, x, y, 26, 26, p.color);
			g.renderFakeItem(SkillIcons.path(p), x + 5, y + 5);
		}
		if (d.paths.isEmpty()) Ui.panel(g, px, py, pw, ph, col);
		else {
			g.pose().pushPose();
			g.pose().translate(0, 0, 0);
			Ui.panel(g, px, py, pw, ph, col);
			g.pose().popPose();
		}
		// re-draw the selected tab's bottom into the panel so it looks attached
		for (int i = 0; i < d.paths.size(); i++) if (d.paths.get(i) == tab) {
			g.fillGradient(tabX(i) + 4, py + 1, tabX(i) + 22, py + 5, Ui.argb(col, 0x90), Ui.argb(col, 0));
		}
		if (!d.has(tab)) {
			g.drawCenteredString(font, Component.translatable("gui.maxi.tree.no_magic"), px + pw / 2, py + ph / 2, Ui.TEXT);
			return;
		}

		// header: pills on the left, path name on the right, XP as a glowing underline
		int hx = px + 9;
		hx += Ui.pill(g, font, hx, py + 8, Component.translatable("gui.maxi.tree.points", d.points(tab)), col) + 4;
		hx += Ui.pill(g, font, hx, py + 8, Component.translatable("gui.maxi.tree.lvl", d.level(tab)), col) + 4;
		if (tab == PathType.BLOOD && d.secondHeart) Ui.pill(g, font, hx, py + 8, Component.translatable("gui.maxi.tree.second_heart"), 0xFF2236);
		Component name = Component.translatable(tab.nameKey()).withStyle(ChatFormatting.BOLD);
		g.drawString(font, name, px + pw - 10 - font.width(name), py + 10, Ui.argb(Ui.lighten(col, 0.15f), 0xFF), true);
		Component kind = Component.translatable(d.hybrid() ? "gui.maxi.tree.hybrid_tag" : "gui.maxi.tree.pure_tag");
		float xf = d.xp(tab) / (float) MagicData.xpNeeded(d.level(tab));
		g.fill(px + 9, py + 25, px + pw - 9, py + 26, Ui.argb(Ui.darken(col, 0.7f), 0xFF));
		int xw = (int) ((pw - 18) * Mth.clamp(xf, 0, 1));
		g.fill(px + 9, py + 24, px + 9 + xw, py + 26, Ui.argb(col, 0xFF));
		g.fillGradient(px + 9, py + 26, px + 9 + xw, py + 29, Ui.argb(col, 0x50), Ui.argb(col, 0));

		// tree area
		Ui.inset(g, ax - 2, ay - 2, AW + 4, AH + 4, Ui.METAL_LO);
		Ui.tiled(g, Ui.tile(tab), ax, ay, AW, AH, 0xE6100D12);
		g.drawString(font, Component.translatable("gui.maxi.tree.secret_col"), ax + 4 + 8 * CELL + CELL / 2 - font.width(Component.translatable("gui.maxi.tree.secret_col")) / 2, ay + 4, Ui.TEXT_DIM, false);
		g.drawString(font, kind, ax + 4, ay + AH - 12, d.hybrid() ? 0xFFFF7070 : Ui.TEXT_DIM, false);

		List<SkillNode> nodes = Skills.of(tab);
		for (SkillNode n : nodes) for (String pre : n.prereqs()) {
			SkillNode p = Skills.node(pre);
			if (p == null) continue;
			boolean lit = d.unlocked.contains(p.id());
			int x1 = cxOf(p), y1 = cyOf(p), x2 = cxOf(n), y2 = cyOf(n), mid = (y1 + y2) / 2;
			Ui.vLink(g, x1, y1, mid, col, lit);
			Ui.hLink(g, x1, x2, mid, col, lit);
			Ui.vLink(g, x2, mid, y2, col, lit);
		}
		SkillNode hover = null;
		float pulse = 0.5f + 0.5f * Mth.sin(t * 0.25f);
		for (SkillNode n : nodes) {
			int cx = cxOf(n), cy = cyOf(n);
			boolean owned = d.unlocked.contains(n.id());
			boolean avail = !owned && Skills.blocker(d, n) == null;
			boolean hidden = n.kind() == SkillNode.Kind.SECRET && !owned;
			int border = owned ? col : avail ? Ui.lighten(col, 0.35f) : 0x3A3540;
			int glow = owned ? 0x90 : avail ? (int) (40 + 60 * pulse) : 0;
			int fill = owned ? Ui.argb(Ui.darken(col, 0.82f), 0xFF) : 0xFF141016;
			switch (n.kind()) {
				case ACTIVE -> Ui.roundFrame(g, cx - 12, cy - 12, 24, border, fill, glow);
				case PASSIVE -> Ui.diamond(g, cx, cy, 9, border, fill, glow, false);
				default -> {
					if (n.kind() == SkillNode.Kind.MASTERY && owned) border = 0xFFD050;
					Ui.diamond(g, cx, cy, 11, border, fill, glow + (owned ? 40 : 0), true);
				}
			}
			if (hidden) g.drawCenteredString(font, "?", cx, cy - 4, Ui.TEXT_DIM);
			else {
				SkillIcons.draw(g, n.id(), cx - 8, cy - 8);
				if (!owned && !avail) {
					g.pose().pushPose();
					g.pose().translate(0, 0, 200);
					g.fill(cx - 8, cy - 8, cx + 8, cy + 8, 0xA0100D12);
					g.pose().popPose();
				}
			}
			if (Math.abs(mx - cx) <= 12 && Math.abs(my - cy) <= 12) hover = n;
		}

		// skill bar
		Component bl = Component.translatable("gui.maxi.tree.bar");
		g.drawString(font, bl, px + 12, barY() + 6, Ui.TEXT_DIM, false);
		int hoverSlot = -1;
		for (int i = 0; i < 5; i++) {
			int x = barX(i), y = barY();
			boolean h = mx >= x && my >= y && mx < x + 20 && my < y + 20;
			Skill s = Skills.get(d.bar[i]);
			int b = s != null ? Ui.darken(s.path().color, h ? 0.1f : 0.45f) : (h ? 0x6A6070 : 0x3A3540);
			Ui.inset(g, x, y, 20, 20, Ui.argb(b, 0xFF));
			if (s != null) SkillIcons.draw(g, s.id(), x + 2, y + 2);
			if (h) hoverSlot = i;
		}
		Component hint = Component.translatable(picked != null ? "gui.maxi.tree.hint_place" : "gui.maxi.tree.hint");
		g.drawString(font, hint, px + pw / 2 - font.width(hint) / 2, barY() + 25, picked != null ? Ui.argb(Ui.lighten(col, 0.4f), 0xFF) : 0xFF5E5866, false);

		if (picked != null) {
			g.pose().pushPose();
			g.pose().translate(0, 0, 300);
			SkillIcons.draw(g, picked, mx - 8, my - 8);
			g.pose().popPose();
		}
		if (hover != null) tooltip(g, hover, mx, my);
		else if (hoverSlot >= 0 && Skills.get(d.bar[hoverSlot]) != null) tooltip(g, Skills.node(d.bar[hoverSlot]), mx, my);
	}

	private void tooltip(GuiGraphics g, SkillNode n, int mx, int my) {
		MagicData d = d();
		List<FormattedCharSequence> lines = new ArrayList<>();
		if (n.kind() == SkillNode.Kind.SECRET && !d.unlocked.contains(n.id())) {
			lines.add(Component.translatable("gui.maxi.tree.unknown").withColor(n.path().color).getVisualOrderText());
			lines.addAll(font.split(Component.translatable("gui.maxi.tree.secret").withStyle(ChatFormatting.GRAY), 200));
			g.renderTooltip(font, lines, mx, my);
			return;
		}
		lines.add(Component.translatable(n.nameKey()).withColor(Ui.lighten(n.path().color, 0.2f)).withStyle(ChatFormatting.BOLD).getVisualOrderText());
		lines.add(Component.translatable("gui.maxi.kind." + n.kind().name().toLowerCase()).withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
		lines.addAll(font.split(Component.translatable(n.descKey()).withStyle(ChatFormatting.GRAY), 200));
		Skill s = Skills.get(n.id());
		if (s != null) {
			if (com.maxi.Config.cost(s) > 0) lines.add(Component.translatable("gui.maxi.tree.cost", (int) com.maxi.Config.cost(s), Component.translatable("gui.maxi.unit." + s.path().id)).withStyle(ChatFormatting.AQUA).getVisualOrderText());
			if (s.channelled()) lines.add(Component.translatable("gui.maxi.tree.hold").withStyle(ChatFormatting.GOLD).getVisualOrderText());
			if (com.maxi.Config.cooldown(s) > 0) lines.add(Component.translatable("gui.maxi.tree.cooldown", String.format("%.1f", com.maxi.Config.cooldown(s) / 20f)).withStyle(ChatFormatting.AQUA).getVisualOrderText());
		}
		String why = Skills.blocker(d, n);
		Component status;
		if (d.unlocked.contains(n.id())) status = Component.translatable(n.castable() ? "gui.maxi.tree.owned_drag" : "gui.maxi.tree.owned").withStyle(ChatFormatting.GREEN);
		else if (why == null) status = Component.translatable("gui.maxi.tree.click", com.maxi.Config.points(n)).withStyle(ChatFormatting.YELLOW);
		else if (why.equals("gui.maxi.tree.level")) status = Component.translatable(why, com.maxi.Config.minLevel(n)).withStyle(ChatFormatting.RED);
		else status = Component.translatable(why, com.maxi.Config.points(n)).withStyle(ChatFormatting.RED);
		lines.addAll(font.split(status, 200));
		g.renderTooltip(font, lines, mx, my);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		MagicData d = d();
		for (int i = 0; i < d.paths.size(); i++) {
			int x = tabX(i), y = py - 22;
			if (mx >= x && mx < x + 26 && my >= y && my < py) { tab = d.paths.get(i); picked = null; click(); return true; }
		}
		for (int i = 0; i < 5; i++) {
			int x = barX(i), y = barY();
			if (mx >= x && my >= y && mx < x + 20 && my < y + 20) {
				if (picked != null) { ClientPlayNetworking.send(new Net.SetBarC2S(i, picked)); picked = null; }
				else if (button == 1) ClientPlayNetworking.send(new Net.SetBarC2S(i, ""));
				else if (d.bar[i] != null) picked = d.bar[i];
				click();
				return true;
			}
		}
		if (d.has(tab)) for (SkillNode n : Skills.of(tab)) {
			if (Math.abs(mx - cxOf(n)) <= 12 && Math.abs(my - cyOf(n)) <= 12) {
				if (d.unlocked.contains(n.id())) { if (n.castable()) { picked = n.id(); click(); } }
				else if (Skills.blocker(d, n) == null) ClientPlayNetworking.send(new Net.UnlockC2S(n.id()));
				return true;
			}
		}
		picked = null;
		return super.mouseClicked(mx, my, button);
	}

	private void click() {
		minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
	}
}
