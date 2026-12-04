package com.maxi.client.gui;

import com.maxi.client.ClientMagic;
import com.maxi.client.MaxiClient;
import com.maxi.magic.MagicData;
import com.maxi.magic.PathType;
import com.maxi.magic.Skill;
import com.maxi.magic.SkillNode;
import com.maxi.magic.Skills;
import com.maxi.net.Net;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.BoxComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Easing;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIAdapter;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.ParentComponent;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Per-path skill tree as an owo-ui screen: a dark glass panel with a thin border in the path colour,
 * path tabs, level / points / XP header, the node grid in a scroll view (framed icon cells, glowing
 * connection lines), a hover card on the side and the five-slot skill bar below.
 * Custom components only draw; owo does all the layout. All text is lang keys (gui.maxi.tree.*).
 */
public class SkillTreeScreen extends BaseOwoScreen<FlowLayout> {
	private static final int CELL = 30, AW = 9 * CELL + 8, AH = 6 * CELL + 8;

	private PathType tab;
	private String picked;
	private boolean acted, closing, animatedIn;
	private SkillNode hoverNode;
	private int hoverSlot = -1;
	private String cardSig = "";

	private FlowLayout panel, canvas, tabsRow, infoRow, cardBody;
	private BoxComponent dim;
	private ScrollContainer<?> viewport;
	private ScrollContainer<FlowLayout> cardScroll;
	private LabelComponent pathName, levelLabel, pointsLabel, xpLabel, kindLabel, hintLabel;
	private XpBar xpBar;
	private final List<TabCell> tabCells = new ArrayList<>();

	public SkillTreeScreen() {
		super(Component.translatable("gui.maxi.tree.title"));
		tab = ClientMagic.DATA.paths.isEmpty() ? PathType.EARTH : ClientMagic.DATA.paths.get(0);
	}

	@Override
	protected @NotNull OwoUIAdapter<FlowLayout> createAdapter() { return OwoUIAdapter.create(this, Containers::verticalFlow); }

	@Override
	public boolean isPauseScreen() { return false; }

	/** Sizes depend on the window, so a resize rebuilds the whole layout (tab and picked skill live in fields and survive). */
	@Override
	protected void init() {
		if (uiAdapter != null) { uiAdapter.dispose(); uiAdapter = null; }
		tabCells.clear();
		super.init();
	}

	private MagicData d() { return ClientMagic.DATA; }

	// ---------------------------------------------------------------- build

	@Override
	protected void build(FlowLayout root) {
		dim = Components.box(Sizing.fill(100), Sizing.fill(100));
		dim.fill(true);
		dim.color(Color.ofArgb(animatedIn ? 0xB0000000 : 0x00000000));
		dim.positioning(Positioning.absolute(0, 0));
		root.child(dim);

		int availW = Math.max(180, width - 10), availH = Math.max(130, height - 10);
		int cardW = availW >= 460 ? 136 : availW >= 380 ? 112 : 92;
		int pw = Math.min(availW, 16 + (AW + 8) + 5 + cardW);
		int ph = Math.min(availH, 318);

		panel = Containers.verticalFlow(Sizing.fixed(pw), Sizing.fixed(ph));
		panel.padding(Insets.of(8));
		panel.gap(4);
		panel.surface(this::drawPanel);
		panel.positioning(Positioning.relative(50, 50));
		root.child(panel);

		MagicData d = d();
		if (d.paths.isEmpty()) {
			LabelComponent none = Components.label(Component.translatable("gui.maxi.tree.no_magic"));
			none.color(Color.ofRgb(Ui.TEXT));
			none.margins(Insets.of(20));
			panel.child(none);
			animateIn();
			return;
		}

		// tab row: one cell per owned path, the path name on the right
		tabsRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
		tabsRow.verticalAlignment(VerticalAlignment.CENTER);
		tabsRow.gap(3);
		for (PathType p : d.paths) {
			TabCell cell = new TabCell(p);
			tabCells.add(cell);
			tabsRow.child(cell);
		}
		FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1));
		tabsRow.child(spacer);
		pathName = Components.label(Component.empty());
		pathName.shadow(true);
		tabsRow.child(pathName);
		panel.child(tabsRow);

		infoRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
		infoRow.verticalAlignment(VerticalAlignment.CENTER);
		infoRow.gap(3);
		panel.child(infoRow);

		xpBar = new XpBar();
		panel.child(xpBar);

		// body: node grid on the left (scrolls both ways when the window is small), hover card on the right
		FlowLayout body = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
		body.gap(5);
		canvas = Containers.verticalFlow(Sizing.fixed(AW), Sizing.fixed(AH));
		ScrollContainer<FlowLayout> vScroll = Containers.verticalScroll(Sizing.content(), Sizing.fill(100), canvas);
		vScroll.scrollbarThiccness(2);
		vScroll.scrollbar(ScrollContainer.Scrollbar.flat(Color.ofArgb(0xA0FFFFFF)));
		ScrollContainer<ScrollContainer<FlowLayout>> hScroll = Containers.horizontalScroll(Sizing.expand(), Sizing.fill(100), vScroll);
		hScroll.scrollbarThiccness(2);
		hScroll.scrollbar(ScrollContainer.Scrollbar.flat(Color.ofArgb(0xA0FFFFFF)));
		hScroll.surface(this::drawTreeBg);
		viewport = vScroll;
		body.child(hScroll);

		cardBody = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
		cardBody.padding(Insets.of(5, 5, 6, 6));
		cardBody.gap(1);
		cardScroll = Containers.verticalScroll(Sizing.fixed(cardW), Sizing.fill(100), cardBody);
		cardScroll.scrollbarThiccness(2);
		cardScroll.scrollbar(ScrollContainer.Scrollbar.flat(Color.ofArgb(0x80FFFFFF)));
		cardScroll.surface(this::drawCardBg);
		body.child(cardScroll);
		panel.child(body);

		// footer: the five-slot skill bar and a hint while a skill is picked up
		FlowLayout foot = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
		foot.verticalAlignment(VerticalAlignment.CENTER);
		foot.gap(3);
		LabelComponent barLabel = Components.label(Component.translatable("gui.maxi.tree.bar"));
		barLabel.color(Color.ofRgb(Ui.TEXT_DIM));
		barLabel.margins(Insets.right(3));
		foot.child(barLabel);
		for (int i = 0; i < 5; i++) foot.child(new BarSlot(i));
		hintLabel = Components.label(Component.empty());
		hintLabel.horizontalSizing(Sizing.expand());
		hintLabel.margins(Insets.left(5));
		foot.child(hintLabel);
		panel.child(foot);

		selectTab(tab, false);
		animateIn();
	}

	private void animateIn() {
		if (animatedIn) return;
		animatedIn = true;
		panel.positioning(Positioning.relative(50, 62));
		panel.positioning().animate(260, Easing.CUBIC, Positioning.relative(50, 50)).forwards();
		dim.startColor().animate(220, Easing.SINE, Color.ofArgb(0xB0000000)).forwards();
		dim.endColor().animate(220, Easing.SINE, Color.ofArgb(0xB0000000)).forwards();
	}

	@Override
	public void onClose() {
		if (closing || panel == null) { super.onClose(); return; }
		closing = true;
		ui(SoundEvents.UI_BUTTON_CLICK.value(), 0.7f, 0.5f);
		panel.positioning().animate(160, Easing.CUBIC, Positioning.relative(50, 60)).forwards()
				.finished().subscribe((dir, looping) -> Minecraft.getInstance().setScreen(null));
		dim.startColor().animate(160, Easing.SINE, Color.ofArgb(0x00000000)).forwards();
		dim.endColor().animate(160, Easing.SINE, Color.ofArgb(0x00000000)).forwards();
	}

	private void selectTab(PathType p, boolean sound) {
		tab = p;
		picked = null;
		hoverNode = null;
		hoverSlot = -1;
		MagicData d = d();
		int col = p.color;

		pathName.text(Component.translatable(p.nameKey()).withStyle(ChatFormatting.BOLD));
		pathName.color(Color.ofRgb(Ui.lighten(col, 0.2f)));

		infoRow.clearChildren();
		levelLabel = Components.label(Component.translatable("gui.maxi.tree.lvl", d.level(p)));
		pointsLabel = Components.label(Component.translatable("gui.maxi.tree.points", d.points(p)));
		infoRow.child(pill(levelLabel, col));
		infoRow.child(pill(pointsLabel, col));
		if (p == PathType.BLOOD && d.secondHeart) {
			LabelComponent heart = Components.label(Component.translatable("gui.maxi.tree.second_heart"));
			infoRow.child(pill(heart, 0xFF2236));
		}
		xpLabel = Components.label(Component.empty());
		xpLabel.color(Color.ofRgb(Ui.TEXT_DIM));
		xpLabel.margins(Insets.left(3));
		infoRow.child(xpLabel);
		FlowLayout sp = Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1));
		infoRow.child(sp);
		kindLabel = Components.label(Component.translatable(d.hybrid() ? "gui.maxi.tree.hybrid_tag" : "gui.maxi.tree.pure_tag"));
		kindLabel.color(Color.ofRgb(d.hybrid() ? 0xFF7070 : Ui.TEXT_DIM));
		infoRow.child(kindLabel);

		canvas.clearChildren();
		TreeLines lines = new TreeLines();
		lines.positioning(Positioning.absolute(0, 0));
		canvas.child(lines);
		for (SkillNode n : Skills.of(p)) {
			NodeCell cell = new NodeCell(n);
			cell.positioning(Positioning.absolute(4 + n.col() * CELL + CELL / 2 - cell.size / 2, 4 + n.row() * CELL + CELL / 2 - cell.size / 2));
			canvas.child(cell);
		}
		if (viewport != null) viewport.scrollTo(0.0);

		cardSig = "";
		tick();
		if (sound) ui(SoundEvents.UI_BUTTON_CLICK.value(), 1.1f, 1f);
	}

	// ---------------------------------------------------------------- per-tick refresh

	@Override
	public void tick() {
		super.tick();
		if (panel == null || xpBar == null || levelLabel == null) return;
		MagicData d = d();
		setText(levelLabel, Component.translatable("gui.maxi.tree.lvl", d.level(tab)));
		setText(pointsLabel, Component.translatable("gui.maxi.tree.points", d.points(tab)));
		setText(xpLabel, Component.translatable("gui.maxi.tree.xp", d.xp(tab), MagicData.xpNeeded(d.level(tab))));
		setText(hintLabel, picked != null ? Component.translatable("gui.maxi.tree.hint_place") : Component.empty());
		hintLabel.color(Color.ofRgb(Ui.lighten(tab.color, 0.4f)));
		refreshCard();
	}

	private static void setText(LabelComponent l, Component c) {
		if (!l.text().getString().equals(c.getString())) l.text(c);
	}

	private SkillNode shownNode() {
		if (hoverNode != null) return hoverNode;
		if (hoverSlot >= 0) return Skills.node(d().bar[hoverSlot]);
		return null;
	}

	private void refreshCard() {
		MagicData d = d();
		SkillNode n = shownNode();
		String sig = n == null
				? "idle|" + tab + "|" + (picked != null) + "|" + d.hybrid()
				: n.id() + "|" + d.unlocked.contains(n.id()) + "|" + Skills.blocker(d, n) + "|" + d.points(n.path()) + "|" + d.level(n.path());
		if (sig.equals(cardSig)) return;
		cardSig = sig;
		cardBody.clearChildren();
		if (n == null) idleCard(); else nodeCard(n);
		cardScroll.scrollTo(0.0);
	}

	private void idleCard() {
		int col = tab.color;
		cardBody.child(cardText(Component.translatable("gui.maxi.tree.title").withStyle(ChatFormatting.BOLD), Ui.lighten(col, 0.25f), 3));
		cardBody.child(rule(col));
		cardBody.child(cardText(Component.translatable(picked != null ? "gui.maxi.tree.hint_place" : "gui.maxi.tree.hint"),
				picked != null ? Ui.lighten(col, 0.4f) : Ui.TEXT_DIM, 4));
	}

	private void nodeCard(SkillNode n) {
		MagicData d = d();
		int col = n.path().color;
		boolean owned = d.unlocked.contains(n.id());
		if (n.kind() == SkillNode.Kind.SECRET && !owned) {
			boolean deed = Skills.hidden(n.id());
			cardBody.child(cardText(Component.translatable(deed ? "gui.maxi.tree.hidden_name" : "gui.maxi.tree.unknown").withStyle(ChatFormatting.BOLD), Ui.lighten(col, 0.2f), 2));
			cardBody.child(rule(col));
			cardBody.child(cardText(Component.translatable(deed ? "gui.maxi.tree.hidden" : "gui.maxi.tree.secret"), Ui.TEXT_DIM, 0));
			return;
		}
		cardBody.child(cardText(Component.translatable(n.nameKey()).withStyle(ChatFormatting.BOLD), Ui.lighten(col, 0.25f), 1));
		cardBody.child(cardText(Component.translatable("gui.maxi.kind." + n.kind().name().toLowerCase(Locale.ROOT)), Ui.darken(Ui.lighten(col, 0.3f), 0.35f), 3));
		cardBody.child(rule(col));
		cardBody.child(cardText(Component.translatable(n.descKey()), 0xB4B0BC, 4));
		Skill s = Skills.get(n.id());
		if (s != null) {
			if (com.maxi.Config.cost(s) > 0)
				cardBody.child(cardText(Component.translatable("gui.maxi.tree.cost", (int) com.maxi.Config.cost(s), Component.translatable("gui.maxi.unit." + s.path().id)).withStyle(ChatFormatting.AQUA), Ui.TEXT, 1));
			if (s.channelled())
				cardBody.child(cardText(Component.translatable("gui.maxi.tree.hold").withStyle(ChatFormatting.GOLD), Ui.TEXT, 1));
			if (com.maxi.Config.cooldown(s) > 0)
				cardBody.child(cardText(Component.translatable("gui.maxi.tree.cooldown", String.format(Locale.ROOT, "%.1f", com.maxi.Config.cooldown(s) / 20f)).withStyle(ChatFormatting.AQUA), Ui.TEXT, 1));
		}
		cardBody.child(rule(col));
		String why = Skills.blocker(d, n);
		Component status;
		if (owned) status = Component.translatable(n.castable() ? "gui.maxi.tree.owned_drag" : "gui.maxi.tree.owned").withStyle(ChatFormatting.GREEN);
		else if (why == null) status = Component.translatable("gui.maxi.tree.click", com.maxi.Config.points(n)).withStyle(ChatFormatting.YELLOW);
		else if (why.equals("gui.maxi.tree.level")) status = Component.translatable(why, com.maxi.Config.minLevel(n)).withStyle(ChatFormatting.RED);
		else status = Component.translatable(why, com.maxi.Config.points(n)).withStyle(ChatFormatting.RED);
		cardBody.child(cardText(status, Ui.TEXT, 0));
	}

	private static LabelComponent cardText(Component text, int rgb, int bottom) {
		LabelComponent l = Components.label(text);
		l.color(Color.ofRgb(rgb));
		l.horizontalSizing(Sizing.fill(100));
		l.margins(Insets.bottom(bottom));
		return l;
	}

	private static BoxComponent rule(int rgb) {
		BoxComponent box = Components.box(Sizing.fill(100), Sizing.fixed(1));
		box.color(Color.ofArgb(Ui.argb(rgb, 0x70)));
		box.fill(true);
		box.margins(Insets.of(2, 3, 0, 0));
		return box;
	}

	private FlowLayout pill(LabelComponent label, int accent) {
		FlowLayout f = Containers.horizontalFlow(Sizing.content(), Sizing.content());
		f.padding(Insets.of(3, 3, 11, 5));
		f.surface((g, c) -> {
			Ui.inset(g, c.x(), c.y(), c.width(), c.height(), Ui.METAL_LO);
			Ui.gem(g, c.x() + 5, c.y() + c.height() / 2, accent);
		});
		label.shadow(true);
		label.color(Color.ofRgb(Ui.TEXT));
		f.child(label);
		return f;
	}

	// ---------------------------------------------------------------- surfaces

	private void drawPanel(OwoUIDrawContext g, ParentComponent c) {
		int x = c.x(), y = c.y(), w = c.width(), h = c.height(), col = tab.color;
		for (int i = 3; i >= 1; i--) g.fill(x - i, y - i, x + w + i, y + h + i, Ui.argb(0x000000, 0x16));
		g.fill(x, y, x + w, y + h, 0xEA0D0A11);
		g.fillGradient(x + 1, y + 1, x + w - 1, y + 30, Ui.argb(col, 0x34), Ui.argb(col, 0x00));
		g.fillGradient(x + 1, y + h - 24, x + w - 1, y + h - 1, Ui.argb(col, 0x00), Ui.argb(col, 0x16));
		Ui.outline(g, x, y, w, h, Ui.argb(col, 0xC8));
		Ui.outline(g, x + 1, y + 1, w - 2, h - 2, 0x50000000);
		int tick = Ui.argb(Ui.lighten(col, 0.55f), 0xFF);
		for (int sx : new int[]{x, x + w - 6}) for (int sy : new int[]{y, y + h - 1}) g.fill(sx, sy, sx + 6, sy + 1, tick);
		for (int sx : new int[]{x, x + w - 1}) for (int sy : new int[]{y, y + h - 6}) g.fill(sx, sy, sx + 1, sy + 6, tick);
	}

	private void drawTreeBg(OwoUIDrawContext g, ParentComponent c) {
		Ui.tiled(g, Ui.tile(tab), c.x(), c.y(), c.width(), c.height(), 0xEA0F0C12);
		Ui.outline(g, c.x(), c.y(), c.width(), c.height(), Ui.argb(Ui.darken(tab.color, 0.55f), 0xA0));
		g.fillGradient(c.x() + 1, c.y() + 1, c.x() + c.width() - 1, c.y() + 12, 0x66000000, 0x00000000);
	}

	private void drawCardBg(OwoUIDrawContext g, ParentComponent c) {
		g.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0xA0100D14);
		Ui.outline(g, c.x(), c.y(), c.width(), c.height(), Ui.argb(Ui.darken(tab.color, 0.5f), 0xA0));
		g.fill(c.x() + 1, c.y() + 1, c.x() + 2, c.y() + c.height() - 1, Ui.argb(tab.color, 0xC0));
	}

	// ---------------------------------------------------------------- input and cursor

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (closing) return true;
		acted = false;
		boolean r = super.mouseClicked(mx, my, button);
		if (!acted) picked = null;
		return r;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (MaxiClient.TREE != null && MaxiClient.TREE.matches(keyCode, scanCode)) { onClose(); return true; }
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		if (picked != null && !closing) {
			g.pose().pushPose();
			g.pose().translate(0, 0, 400);
			Ui.outline(g, mx - 10, my - 10, 20, 20, Ui.argb(Ui.lighten(tab.color, 0.4f), 0xB0));
			SkillIcons.draw(g, picked, mx - 8, my - 8);
			g.pose().popPose();
		}
	}

	// ---------------------------------------------------------------- sound

	private void ui(SoundEvent e, float pitch, float vol) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, vol));
	}

	// ---------------------------------------------------------------- drawing helpers

	private static int mix(int a, int b, float t) {
		int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
		int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
		int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
		return (r << 16) | (g << 8) | bl;
	}

	/** Filled rect with its corners cut by ch pixels. */
	private static void rect(GuiGraphics g, int x, int y, int w, int h, int argb, int ch) {
		if (ch <= 0) { g.fill(x, y, x + w, y + h, argb); return; }
		g.fill(x + ch, y, x + w - ch, y + h, argb);
		g.fill(x, y + ch, x + w, y + h - ch, argb);
		if (ch >= 2) g.fill(x + 1, y + 1, x + w - 1, y + h - 1, argb);
	}

	/** A framed cell: ink outline, 2px bevelled border in the given colour, gradient floor. */
	private static void frame(GuiGraphics g, int x, int y, int w, int h, int ch, int border, int top, int bot) {
		rect(g, x, y, w, h, Ui.INK, ch);
		rect(g, x + 1, y + 1, w - 2, h - 2, 0xFF000000 | border, Math.max(0, ch - 1));
		g.fill(x + 2, y + 1, x + w - 2, y + 2, Ui.argb(Ui.lighten(border, 0.5f), 0xFF));
		g.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, Ui.argb(Ui.darken(border, 0.4f), 0xFF));
		g.fillGradient(x + 3, y + 3, x + w - 3, y + h - 3, top, bot);
	}

	/** One row of a pixel circle of radius rad centred at c (box-local), dy rows from the centre. */
	private static void span(GuiGraphics g, int x, int y, float c, float rad, float dy, int argb) {
		float q = rad * rad - dy * dy;
		if (q <= 0) return;
		float h = (float) Math.sqrt(q);
		int a = Math.round(c - h), b = Math.round(c + h);
		if (b > a) g.fill(x + a, y, x + b, y + 1, argb);
	}

	/** A filled pixel circle in the s x s box at x, y. */
	private static void disc(GuiGraphics g, int x, int y, int s, int argb) {
		float r = s / 2f;
		for (int j = 0; j < s; j++) span(g, x, y + j, r, r, j + 0.5f - r, argb);
	}

	/** The passive cell: a round frame (ink rim, 2px border lit on top and shaded below, gradient floor). */
	private static void roundFrame(GuiGraphics g, int x, int y, int s, int border, int top, int bot) {
		float r = s / 2f;
		int mid = 0xFF000000 | border, light = Ui.argb(Ui.lighten(border, 0.5f), 0xFF), dark = Ui.argb(Ui.darken(border, 0.4f), 0xFF);
		for (int j = 0; j < s; j++) {
			float dy = j + 0.5f - r;
			span(g, x, y + j, r, r, dy, Ui.INK);
			span(g, x, y + j, r, r - 1, dy, dy < -r * 0.6f ? light : dy > r * 0.6f ? dark : mid);
			span(g, x, y + j, r, r - 3, dy, 0xFF000000 | mix(top, bot, j / (float) (s - 1)));
		}
	}

	private static void roundGlow(GuiGraphics g, int x, int y, int s, int rgb, int alpha) {
		for (int i = 4; i >= 1; i--) disc(g, x - i, y - i, s + 2 * i, Ui.argb(rgb, Math.max(1, alpha * (5 - i) / 8)));
	}

	private static void glow(GuiGraphics g, int x, int y, int w, int h, int rgb, int alpha) {
		for (int i = 4; i >= 1; i--) g.fill(x - i, y - i, x + w + i, y + h + i, Ui.argb(rgb, Math.max(1, alpha * (5 - i) / 8)));
	}

	private static void dimIcon(GuiGraphics g, int x, int y, int s, int alpha) {
		g.pose().pushPose();
		g.pose().translate(0, 0, 200);
		g.fill(x, y, x + s, y + s, Ui.argb(0x0E0B10, alpha));
		g.pose().popPose();
	}

	// ---------------------------------------------------------------- components

	/** One path tab: framed cell with the path icon; the selected one is bright with a coloured underline. */
	private final class TabCell extends BaseComponent {
		private final PathType p;

		TabCell(PathType p) {
			this.p = p;
			sizing(Sizing.fixed(22), Sizing.fixed(22));
			tooltip(Component.translatable(p.nameKey()));
			cursorStyle(CursorStyle.HAND);
			mouseDown().subscribe((mx, my, b) -> {
				acted = true;
				if (closing) return true;
				if (p != tab) selectTab(p, true);
				return true;
			});
		}

		@Override
		public void draw(OwoUIDrawContext g, int mx, int my, float pt, float dt) {
			boolean sel = p == tab;
			int col = p.color;
			int border = sel ? col : hovered ? Ui.lighten(0x3E3946, 0.3f) : 0x3E3946;
			int top = sel ? Ui.argb(Ui.darken(col, 0.7f), 0xFF) : 0xFF18131A;
			int bot = sel ? Ui.argb(Ui.darken(col, 0.88f), 0xFF) : 0xFF100D12;
			if (sel) glow(g, x, y, 22, 22, col, 0x30);
			frame(g, x, y, 22, 22, 1, border, top, bot);
			g.renderFakeItem(SkillIcons.path(p), x + 3, y + 3);
			if (!sel && !hovered) dimIcon(g, x + 3, y + 3, 16, 0x80);
			if (sel) {
				g.fill(x + 3, y + 20, x + 19, y + 21, Ui.argb(Ui.lighten(col, 0.5f), 0xFF));
			}
		}
	}

	/** XP as a slim glowing bar, easing towards the real value. */
	private final class XpBar extends BaseComponent {
		private float shown = -1;

		XpBar() { sizing(Sizing.fill(100), Sizing.fixed(6)); }

		@Override
		public void draw(OwoUIDrawContext g, int mx, int my, float pt, float dt) {
			MagicData d = d();
			int col = tab.color;
			float target = Mth.clamp(d.xp(tab) / (float) Math.max(1, MagicData.xpNeeded(d.level(tab))), 0, 1);
			shown = shown < 0 ? target : shown + (target - shown) * Math.min(1f, dt * 0.35f + 0.02f);
			g.fill(x, y, x + width, y + height, Ui.INK);
			g.fill(x + 1, y + 1, x + width - 1, y + height - 1, Ui.argb(Ui.darken(col, 0.8f), 0xFF));
			int fw = (int) ((width - 2) * shown);
			if (fw > 0) {
				g.fillGradient(x + 1, y + 1, x + 1 + fw, y + height - 1, Ui.argb(Ui.lighten(col, 0.35f), 0xFF), Ui.argb(col, 0xFF));
				float t = (System.currentTimeMillis() % 2400) / 2400f;
				int sx = x + 1 + (int) ((fw + 16) * t) - 8;
				g.enableScissor(x + 1, y + 1, x + 1 + fw, y + height - 1);
				g.fillGradient(sx, y + 1, sx + 8, y + height - 1, Ui.argb(0xFFFFFF, 0x00), Ui.argb(0xFFFFFF, 0x50));
				g.fillGradient(sx + 8, y + 1, sx + 16, y + height - 1, Ui.argb(0xFFFFFF, 0x50), Ui.argb(0xFFFFFF, 0x00));
				g.disableScissor();
				g.fill(x + fw, y, x + fw + 1, y + height, Ui.argb(Ui.lighten(col, 0.7f), 0xFF));
			}
			g.fillGradient(x + 1, y + height, x + 1 + Math.max(fw, 0), y + height + 3, Ui.argb(col, 0x40), Ui.argb(col, 0));
		}
	}

	/** The connection lines between the nodes; own draw() only. Lit in the path colour when the parent is learned. */
	private final class TreeLines extends BaseComponent {
		TreeLines() { sizing(Sizing.fixed(AW), Sizing.fixed(AH)); }

		private int cx(SkillNode n) { return x + 4 + n.col() * CELL + CELL / 2; }
		private int cy(SkillNode n) { return y + 4 + n.row() * CELL + CELL / 2; }

		@Override
		public void draw(OwoUIDrawContext g, int mx, int my, float pt, float dt) {
			MagicData d = d();
			int col = tab.color;
			long now = System.currentTimeMillis();
			List<SkillNode> nodes = Skills.of(tab);
			for (int pass = 0; pass < 2; pass++) for (SkillNode n : nodes) for (String pre : n.prereqs()) {
				SkillNode p = Skills.node(pre);
				if (p == null) continue;
				boolean pOwn = d.unlocked.contains(p.id()), cOwn = d.unlocked.contains(n.id());
				if ((pass == 1) != pOwn) continue;
				int level = pOwn && cOwn ? 2 : pOwn ? 1 : 0;
				int x1 = cx(p), y1 = cy(p), x2 = cx(n), y2 = cy(n), mid = (y1 + y2) / 2;
				seg(g, x1, y1, x1, mid, col, level);
				seg(g, x1, mid, x2, mid, col, level);
				seg(g, x2, mid, x2, y2, col, level);
				if (level == 1) spark(g, x1, y1, x2, y2, mid, col, now, n.col() * 7 + n.row() * 3);
			}
			Component secret = Component.translatable("gui.maxi.tree.secret_col");
			var font = Minecraft.getInstance().font;
			g.drawString(font, secret, x + 4 + 8 * CELL + CELL / 2 - font.width(secret) / 2, y + 4, Ui.TEXT_DIM, false);
		}

		private void seg(GuiGraphics g, int x1, int y1, int x2, int y2, int col, int level) {
			int ax = Math.min(x1, x2) - 1, bx = Math.max(x1, x2) + 1, ay = Math.min(y1, y2) - 1, by = Math.max(y1, y2) + 1;
			boolean vert = x1 == x2;
			if (level == 0) {
				int c = Ui.argb(Ui.darken(col, 0.72f), 0xB0);
				if (vert) g.fill(x1 - 1, ay, x1 + 1, by, c); else g.fill(ax, y1 - 1, bx, y1 + 1, c);
				return;
			}
			int haloA = level == 2 ? 0x40 : 0x24;
			int coreA = level == 2 ? 0xFF : 0xB8;
			if (vert) {
				g.fill(x1 - 3, ay, x1 + 3, by, Ui.argb(col, haloA / 2));
				g.fill(x1 - 2, ay, x1 + 2, by, Ui.argb(col, haloA));
				g.fill(x1 - 1, ay, x1 + 1, by, Ui.argb(col, coreA));
				if (level == 2) g.fill(x1, ay, x1 + 1, by, Ui.argb(Ui.lighten(col, 0.55f), 0xD0));
			} else {
				g.fill(ax, y1 - 3, bx, y1 + 3, Ui.argb(col, haloA / 2));
				g.fill(ax, y1 - 2, bx, y1 + 2, Ui.argb(col, haloA));
				g.fill(ax, y1 - 1, bx, y1 + 1, Ui.argb(col, coreA));
				if (level == 2) g.fill(ax, y1, bx, y1 + 1, Ui.argb(Ui.lighten(col, 0.55f), 0xD0));
			}
		}

		/** A small bright mote that travels from the learned parent towards the node it unlocks. */
		private void spark(GuiGraphics g, int x1, int y1, int x2, int y2, int mid, int col, long now, int phase) {
			int l1 = Math.abs(mid - y1), l2 = Math.abs(x2 - x1), l3 = Math.abs(y2 - mid);
			int total = l1 + l2 + l3;
			if (total <= 0) return;
			float f = ((now + phase * 137L) % 1700L) / 1700f * total;
			int px, py;
			if (f < l1) { px = x1; py = y1 + (int) Math.signum(mid - y1) * (int) f; }
			else if (f < l1 + l2) { px = x1 + (int) Math.signum(x2 - x1) * (int) (f - l1); py = mid; }
			else { px = x2; py = mid + (int) Math.signum(y2 - mid) * (int) (f - l1 - l2); }
			g.fill(px - 2, py - 2, px + 2, py + 2, Ui.argb(col, 0x40));
			g.fill(px - 1, py - 1, px + 1, py + 1, Ui.argb(Ui.lighten(col, 0.8f), 0xF0));
		}
	}

	/** One skill node as a framed icon cell: locked, learnable (pulsing), learned (bright, glowing), mastery (double frame). */
	private final class NodeCell extends BaseComponent {
		private final SkillNode n;
		private final int size, ch;
		private boolean wasOwned;
		private long flash = -100000L;

		NodeCell(SkillNode n) {
			this.n = n;
			// passives are round (26 wide, so the icon fits the floor), the rest square
			this.size = switch (n.kind()) { case ACTIVE -> 26; case PASSIVE -> 26; case MASTERY -> 28; case SECRET -> 26; };
			this.ch = 1;
			this.wasOwned = d().unlocked.contains(n.id());
			sizing(Sizing.fixed(size), Sizing.fixed(size));
			cursorStyle(CursorStyle.HAND);
			mouseEnter().subscribe(() -> hoverNode = n);
			mouseLeave().subscribe(() -> { if (hoverNode == n) hoverNode = null; });
			mouseDown().subscribe(this::click);
		}

		private boolean click(double mx, double my, int button) {
			acted = true;
			if (closing) return true;
			MagicData d = d();
			if (d.unlocked.contains(n.id())) {
				if (n.castable()) { picked = n.id(); ui(SoundEvents.UI_BUTTON_CLICK.value(), 1.3f, 1f); }
			} else if (Skills.blocker(d, n) == null) {
				ClientPlayNetworking.send(new Net.UnlockC2S(n.id()));
				flash = System.currentTimeMillis();
				ui(SoundEvents.AMETHYST_BLOCK_CHIME, 1.25f, 0.9f);
			} else if (n.kind() != SkillNode.Kind.SECRET) {
				ui(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.7f);
			}
			return true;
		}

		@Override
		public void draw(OwoUIDrawContext g, int mx, int my, float pt, float dt) {
			MagicData d = d();
			int col = n.path().color;
			long now = System.currentTimeMillis();
			boolean owned = d.unlocked.contains(n.id());
			if (owned && !wasOwned) {
				flash = now;
				ui(SoundEvents.ENCHANTMENT_TABLE_USE, 1.3f, 0.6f);
				ui(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4f, 0.8f);
			}
			wasOwned = owned;
			boolean avail = !owned && Skills.blocker(d, n) == null;
			boolean secretHidden = n.kind() == SkillNode.Kind.SECRET && !owned;
			float pulse = 0.5f + 0.5f * (float) Math.sin(now / 330.0 + n.col() * 0.8 + n.row() * 0.5);

			int border, top, bot, glowA;
			if (owned) {
				border = col;
				top = Ui.argb(Ui.darken(col, 0.7f), 0xFF);
				bot = Ui.argb(Ui.darken(col, 0.9f), 0xFF);
				glowA = 0x44;
			} else if (avail) {
				border = mix(Ui.darken(col, 0.35f), Ui.lighten(col, 0.5f), pulse);
				top = 0xFF1C161E;
				bot = 0xFF120E14;
				glowA = (int) (0x14 + 0x40 * pulse);
			} else {
				border = 0x3E3946;
				top = 0xFF18131A;
				bot = 0xFF100D12;
				glowA = 0;
			}
			if (hovered) border = Ui.lighten(border, 0.35f);
			boolean round = n.kind() == SkillNode.Kind.PASSIVE;
			if (glowA > 0) { if (round) roundGlow(g, x, y, size, col, glowA); else glow(g, x, y, size, size, col, glowA); }
			if (round && hovered) disc(g, x - 1, y - 1, size + 2, Ui.argb(0xFFFFFF, 0x60));

			if (n.kind() == SkillNode.Kind.MASTERY) {
				int ring = owned ? col : avail ? mix(Ui.darken(col, 0.4f), col, pulse) : 0x3E3946;
				Ui.outline(g, x - 3, y - 3, size + 6, size + 6, Ui.INK);
				Ui.outline(g, x - 2, y - 2, size + 4, size + 4, Ui.argb(ring, owned ? 0xFF : 0xA0));
				int gem = Ui.argb(Ui.lighten(ring, 0.5f), owned ? 0xFF : 0x80);
				for (int sx : new int[]{x - 3, x + size + 1}) for (int sy : new int[]{y - 3, y + size + 1}) g.fill(sx, sy, sx + 2, sy + 2, gem);
			}
			if (round) roundFrame(g, x, y, size, border, top, bot);
			else frame(g, x, y, size, size, ch, border, top, bot);

			var font = Minecraft.getInstance().font;
			if (secretHidden) {
				if (Skills.hidden(n.id())) g.drawCenteredString(font, "???", x + size / 2, y + size / 2 - 4, Ui.argb(Ui.lighten(col, 0.2f + 0.25f * pulse), 0xFF));
				else g.drawCenteredString(font, "?", x + size / 2, y + size / 2 - 4, Ui.TEXT_DIM);
			} else {
				SkillIcons.draw(g, n.id(), x + (size - 16) / 2, y + (size - 16) / 2);
				if (!owned && !avail) {
					if (round) {
						g.pose().pushPose();
						g.pose().translate(0, 0, 200);
						disc(g, x + 3, y + 3, size - 6, Ui.argb(0x0E0B10, 0xB0));
						g.pose().popPose();
					} else dimIcon(g, x + (size - 16) / 2, y + (size - 16) / 2, 16, 0xB0);
				}
			}

			float f = Mth.clamp(1f - (now - flash) / 520f, 0f, 1f);
			if (f > 0) {
				g.pose().pushPose();
				g.pose().translate(0, 0, 250);
				if (round) {
					disc(g, x, y, size, Ui.argb(Ui.lighten(col, 0.7f), (int) (0xC0 * f * f)));
					roundGlow(g, x, y, size, Ui.lighten(col, 0.5f), (int) (0x70 * f));
				} else {
					g.fill(x, y, x + size, y + size, Ui.argb(Ui.lighten(col, 0.7f), (int) (0xC0 * f * f)));
					glow(g, x, y, size, size, Ui.lighten(col, 0.5f), (int) (0x70 * f));
				}
				g.pose().popPose();
			}
			if (hovered && !round) Ui.outline(g, x - 1, y - 1, size + 2, size + 2, Ui.argb(0xFFFFFF, 0x60));
		}
	}

	/** One of the five skill-bar slots: click a picked skill in, right-click empties, click a filled slot to pick it up. */
	private final class BarSlot extends BaseComponent {
		private final int i;

		BarSlot(int i) {
			this.i = i;
			sizing(Sizing.fixed(22), Sizing.fixed(22));
			cursorStyle(CursorStyle.HAND);
			mouseEnter().subscribe(() -> hoverSlot = i);
			mouseLeave().subscribe(() -> { if (hoverSlot == i) hoverSlot = -1; });
			mouseDown().subscribe((mx, my, button) -> {
				acted = true;
				if (closing) return true;
				MagicData d = d();
				if (picked != null) {
					ClientPlayNetworking.send(new Net.SetBarC2S(i, picked));
					picked = null;
					ui(SoundEvents.ITEM_FRAME_ADD_ITEM, 1.1f, 0.9f);
				} else if (button == 1) {
					ClientPlayNetworking.send(new Net.SetBarC2S(i, ""));
					ui(SoundEvents.UI_BUTTON_CLICK.value(), 0.8f, 1f);
				} else if (d.bar[i] != null) {
					picked = d.bar[i];
					ui(SoundEvents.UI_BUTTON_CLICK.value(), 1.3f, 1f);
				}
				return true;
			});
		}

		@Override
		public void draw(OwoUIDrawContext g, int mx, int my, float pt, float dt) {
			MagicData d = d();
			Skill s = Skills.get(d.bar[i]);
			int col = tab.color;
			float pulse = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 260.0);
			int border = s != null ? Ui.darken(s.path().color, hovered ? 0.05f : 0.4f) : hovered ? 0x6A6070 : 0x3E3946;
			if (picked != null) border = mix(Ui.darken(col, 0.4f), Ui.lighten(col, 0.5f), pulse);
			frame(g, x, y, 22, 22, 1, border, 0xFF1A151C, 0xFF100D12);
			if (s != null) SkillIcons.draw(g, s.id(), x + 3, y + 3);
			if (s == null) g.drawString(Minecraft.getInstance().font, String.valueOf(i + 1), x + 9, y + 7, Ui.argb(Ui.TEXT_DIM, 0x90), false);
		}
	}
}
