package com.maxi.client.gui;

import com.maxi.client.ClientMagic;
import com.maxi.magic.MagicData;
import com.maxi.magic.PathType;
import com.maxi.magic.SkillNode;
import com.maxi.magic.Skills;
import com.maxi.registry.ModItems;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.BoxComponent;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The Handbook of the Paths, an owo-ui screen: chapters in a list on the left, the page on the right in a scroll view.
 * owo stacks and wraps everything; the only custom component is the skill icon. All text is lang keys (handbook.maxi.*).
 */
public class HandbookScreen extends BaseOwoScreen<FlowLayout> {
	/** The chapter that was open last: the book opens where you left it. */
	private static int selected = 0;

	private record Chapter(String id, PathType path, int paragraphs, Item icon) {}

	private static final List<Chapter> CHAPTERS = new ArrayList<>();
	static {
		CHAPTERS.add(new Chapter("grimoires", null, 6, ModItems.GRIMOIRE));
		CHAPTERS.add(new Chapter("cast", null, 6, Items.BLAZE_ROD));
		for (PathType p : PathType.values()) CHAPTERS.add(new Chapter(p.id, p, 0, ModItems.grimoire(p)));
		CHAPTERS.add(new Chapter("rituals", null, 3, ModItems.EARTH_HEART));
	}

	private record Boss(String id, String entity, Item ritualItem, Item trophy, Block center, Block ring, int color) {}

	private static final List<Boss> BOSSES = List.of(
			new Boss("colossus", "entity.maxi.stone_colossus", ModItems.EARTH_HEART, ModItems.STONE_CORE, Blocks.LODESTONE, Blocks.MOSSY_COBBLESTONE, PathType.EARTH.color),
			new Boss("countess", "entity.maxi.blood_countess", ModItems.BLOOD_CHALICE, ModItems.BLOOD_ROSE, Blocks.CRYING_OBSIDIAN, Blocks.REDSTONE_BLOCK, PathType.BLOOD.color),
			new Boss("king", "entity.maxi.bone_king", ModItems.DEATH_BELL, ModItems.BONE_CROWN, Blocks.SOUL_SOIL, Blocks.BONE_BLOCK, PathType.NECRO.color),
			new Boss("urgrund", "entity.maxi.urgrund", ModItems.PRIMORDIAL_STONE, ModItems.PRIMORDIAL_STONE, Blocks.NETHERITE_BLOCK, Blocks.CRYING_OBSIDIAN, 0xC070FF));

	private FlowLayout page;
	private ScrollContainer<FlowLayout> pageScroll;
	private final List<ButtonComponent> tabs = new ArrayList<>();

	public HandbookScreen() { super(Component.translatable("handbook.maxi.title")); }

	/** What MaxiClient hands to HandbookItem.clientOpen. */
	public static void open() { Minecraft.getInstance().setScreen(new HandbookScreen()); }

	@Override
	protected @NotNull OwoUIAdapter<FlowLayout> createAdapter() { return OwoUIAdapter.create(this, Containers::verticalFlow); }

	@Override
	public boolean isPauseScreen() { return false; }

	@Override
	protected void build(FlowLayout root) {
		root.surface(Surface.VANILLA_TRANSLUCENT);
		root.horizontalAlignment(HorizontalAlignment.CENTER);
		root.verticalAlignment(VerticalAlignment.CENTER);

		FlowLayout panel = Containers.verticalFlow(Sizing.fill(84), Sizing.fill(88));
		panel.surface((g, c) -> Ui.panel(g, c.x(), c.y(), c.width(), c.height(), 0xA880FF));
		panel.padding(Insets.of(9));
		panel.gap(4);

		LabelComponent heading = Components.label(Component.translatable("handbook.maxi.title"));
		heading.color(Color.ofRgb(Ui.TEXT));
		heading.shadow(true);
		panel.child(heading);

		FlowLayout body = Containers.horizontalFlow(Sizing.fill(100), Sizing.fill(92));
		body.gap(4);

		FlowLayout list = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
		list.gap(2);
		for (int i = 0; i < CHAPTERS.size(); i++) {
			final int idx = i;
			Chapter c = CHAPTERS.get(i);
			Component label = c.path != null ? Component.translatable(c.path.nameKey()) : Component.translatable("handbook.maxi.chapter." + c.id);
			ButtonComponent b = Components.button(label, btn -> select(idx, true));
			b.horizontalSizing(Sizing.fill(100));
			b.verticalSizing(Sizing.fixed(15));
			tabs.add(b);
			list.child(b);
		}
		ScrollContainer<FlowLayout> side = Containers.verticalScroll(Sizing.fill(25), Sizing.fill(100), list);
		side.scrollbar(ScrollContainer.Scrollbar.flat(Color.ofArgb(0x80FFFFFF)));
		side.scrollbarThiccness(2);
		side.surface(Surface.flat(0x66000000));

		page = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
		page.padding(Insets.of(5, 5, 6, 8));
		pageScroll = Containers.verticalScroll(Sizing.fill(73), Sizing.fill(100), page);
		pageScroll.scrollbar(ScrollContainer.Scrollbar.flat(Color.ofArgb(0xA0FFFFFF)));
		pageScroll.scrollbarThiccness(3);
		pageScroll.surface(Surface.flat(0x66000000));

		body.child(side).child(pageScroll);
		panel.child(body);
		root.child(panel);
		select(Math.min(selected, CHAPTERS.size() - 1), false);
	}

	private void select(int idx, boolean sound) {
		selected = idx;
		for (int i = 0; i < tabs.size(); i++) {
			Chapter c = CHAPTERS.get(i);
			int col = c.path != null ? c.path.color : 0xA880FF;
			ButtonComponent b = tabs.get(i);
			b.renderer(ButtonComponent.Renderer.flat(Ui.argb(Ui.darken(col, 0.75f), 0xB0), Ui.argb(Ui.darken(col, 0.45f), 0xD0), Ui.argb(Ui.darken(col, 0.25f), 0xFF)));
			b.active(i != idx);
		}
		page.clearChildren();
		fill(CHAPTERS.get(idx));
		pageScroll.scrollTo(0.0);
		if (sound) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f));
	}

	// ---------------------------------------------------------------- pages

	private void fill(Chapter c) {
		int accent = c.path != null ? c.path.color : 0xA880FF;
		Component title = c.path != null ? Component.translatable(c.path.nameKey()) : Component.translatable("handbook.maxi.page." + c.id);
		page.child(header(new ItemStack(c.icon), title, accent));
		if (c.path != null) { pathPage(c.path); return; }
		if (c.id.equals("rituals")) { ritualPage(); return; }
		for (int i = 1; i <= c.paragraphs; i++) page.child(para(Component.translatable("handbook.maxi." + c.id + ".p" + i), Ui.TEXT));
	}

	private void pathPage(PathType p) {
		MagicData d = ClientMagic.DATA;
		page.child(para(Component.translatable("handbook.maxi.path." + p.id + ".intro"), Ui.TEXT));
		String unit = Component.translatable("gui.maxi.unit." + p.id).getString();
		unit = unit.isEmpty() ? unit : unit.substring(0, 1).toUpperCase(Locale.ROOT) + unit.substring(1);
		page.child(para(Component.translatable("handbook.maxi.path.resource", unit), Ui.lighten(p.color, 0.3f)));
		if (d.has(p)) page.child(para(Component.translatable("handbook.maxi.path.level", d.level(p), Skills.MASTERY_LEVEL), Ui.lighten(p.color, 0.3f)));
		page.child(rule(p.color));
		page.child(subheader(Component.translatable("handbook.maxi.path.skills"), p.color));

		List<SkillNode> nodes = new ArrayList<>(Skills.of(p));
		nodes.sort(Comparator.comparingInt(n -> rank(n.kind())));
		for (SkillNode n : nodes) {
			boolean known = d.unlocked.contains(n.id());
			boolean secret = Skills.hidden(n.id()) && !known;
			Component name = secret ? Component.translatable("handbook.maxi.hidden.name") : Component.translatable(n.nameKey());
			Component desc = secret ? Component.translatable("handbook.maxi.hidden.desc") : Component.translatable(n.descKey());
			page.child(skill(n, name, desc, known, p.color, secret));
		}
	}

	private static int rank(SkillNode.Kind k) {
		return switch (k) { case ACTIVE -> 0; case MASTERY -> 1; case PASSIVE -> 2; case SECRET -> 3; };
	}

	private void ritualPage() {
		page.child(para(Component.translatable("handbook.maxi.rituals.p1"), Ui.TEXT));
		page.child(para(Component.translatable("handbook.maxi.rituals.p2"), Ui.TEXT));
		page.child(para(Component.translatable("handbook.maxi.rituals.p3"), Ui.TEXT));
		for (Boss b : BOSSES) {
			page.child(rule(b.color));
			page.child(header(new ItemStack(b.ritualItem), Component.translatable(b.entity), b.color));
			page.child(para(Component.translatable("handbook.maxi.recipe", Component.translatable(b.ritualItem.getDescriptionId()), b.center.getName(), b.ring.getName()), Ui.TEXT));
			page.child(para(Component.translatable("handbook.maxi.boss." + b.id + ".cond"), Ui.lighten(b.color, 0.3f)));
			page.child(para(Component.translatable("handbook.maxi.boss." + b.id + ".loot"), Ui.TEXT_DIM));
		}
	}

	// ---------------------------------------------------------------- building blocks

	private static FlowLayout header(ItemStack icon, Component title, int accent) {
		FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.gap(5);
		row.margins(Insets.bottom(5));
		row.child(Components.item(icon));
		LabelComponent l = Components.label(title.copy().withStyle(net.minecraft.ChatFormatting.BOLD));
		l.color(Color.ofRgb(Ui.lighten(accent, 0.25f)));
		l.shadow(true);
		row.child(l);
		return row;
	}

	private static LabelComponent subheader(Component text, int accent) {
		LabelComponent l = Components.label(text.copy().withStyle(net.minecraft.ChatFormatting.BOLD));
		l.color(Color.ofRgb(Ui.lighten(accent, 0.25f)));
		l.margins(Insets.of(2, 4, 0, 0));
		return l;
	}

	private static LabelComponent para(Component text, int rgb) {
		LabelComponent l = Components.label(text);
		l.color(Color.ofRgb(rgb));
		l.horizontalSizing(Sizing.fill(90));
		l.margins(Insets.bottom(5));
		return l;
	}

	private static BoxComponent rule(int rgb) {
		BoxComponent box = Components.box(Sizing.fill(100), Sizing.fixed(1));
		box.color(Color.ofArgb(Ui.argb(rgb, 0x90)));
		box.fill(true);
		box.margins(Insets.of(3, 6, 0, 0));
		return box;
	}

	/** One skill: icon, name and kind on a row, description below. Learned skills are lit in the path colour. */
	private static FlowLayout skill(SkillNode n, Component name, Component desc, boolean known, int accent, boolean secret) {
		FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
		card.surface(Surface.flat(known ? Ui.argb(Ui.darken(accent, 0.7f), 0x70) : 0x40000000));
		card.padding(Insets.of(4));
		card.margins(Insets.bottom(4));
		card.gap(2);

		FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.gap(5);
		row.child(new SkillIcon(secret ? null : n.id()));
		LabelComponent nm = Components.label(name);
		nm.color(Color.ofRgb(known ? Ui.lighten(accent, 0.35f) : Ui.TEXT));
		nm.shadow(true);
		row.child(nm);
		if (!secret) {
			LabelComponent kind = Components.label(Component.translatable("handbook.maxi.kind." + n.kind().name().toLowerCase(Locale.ROOT) + (known ? ".known" : "")));
			kind.color(Color.ofRgb(known ? Ui.lighten(accent, 0.5f) : Ui.TEXT_DIM));
			row.child(kind);
		}
		card.child(row);

		LabelComponent ds = Components.label(desc);
		ds.color(Color.ofRgb(Ui.TEXT_DIM));
		ds.horizontalSizing(Sizing.fill(90));
		card.child(ds);
		return card;
	}

	/** A skill's 16x16 icon through SkillIcons (own pixel icon, vanilla stand-in otherwise); a hidden secret gets an eye. */
	private static final class SkillIcon extends BaseComponent {
		private final String id;
		private final ItemStack eye = new ItemStack(Items.ENDER_EYE);

		SkillIcon(String id) {
			this.id = id;
			sizing(Sizing.fixed(16), Sizing.fixed(16));
		}

		@Override
		public void draw(OwoUIDrawContext g, int mouseX, int mouseY, float partialTicks, float delta) {
			if (id == null) g.renderItem(eye, x(), y());
			else SkillIcons.draw(g, id, x(), y());
		}
	}
}
