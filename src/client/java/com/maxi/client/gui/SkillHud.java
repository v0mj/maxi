package com.maxi.client.gui;

import com.maxi.client.ClientMagic;
import com.maxi.magic.MagicData;
import com.maxi.magic.PathType;
import com.maxi.magic.Skill;
import com.maxi.magic.Skills;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import io.wispforest.owo.ui.hud.Hud;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import java.util.ArrayList;
import java.util.List;

/**
 * The 5-slot skill bar right of the hotbar with one resource bar per path above it, as an owo-lib
 * HUD layout: owo stacks and aligns the slots and rows; each component only draws itself.
 */
public final class SkillHud {
	private SkillHud() {}

	public static int argb(int rgb, int a) { return (a << 24) | (rgb & 0xFFFFFF); }

	public static void init() {
		Hud.add(com.maxi.Maxi.id("skill_hud"), SkillHud::build);
	}

	static Component build() {
		FlowLayout root = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
		root.verticalAlignment(VerticalAlignment.BOTTOM);
		root.positioning(Positioning.relative(0, 100));

		FlowLayout column = Containers.verticalFlow(Sizing.content(), Sizing.content());
		column.gap(3);
		FlowLayout bars = Containers.verticalFlow(Sizing.content(), Sizing.content());
		bars.gap(1);
		FlowLayout slots = Containers.horizontalFlow(Sizing.content(), Sizing.content());
		slots.gap(1);
		slots.padding(Insets.of(1));
		slots.surface(Surface.flat(Ui.INK));
		for (int i = 0; i < 5; i++) slots.child(new Slot(i));
		column.child(bars).child(slots);
		root.child(new Watcher(root, column, bars));
		return root;
	}

	/** Keeps the layout in step with the game: anchors it beside the hotbar, rebuilds the rows when paths change. */
	static final class Watcher extends BaseComponent {
		final FlowLayout root, column, bars;
		final List<LabelComponent> labels = new ArrayList<>();
		int anchor = -1;
		String paths = "";
		boolean shown;

		Watcher(FlowLayout root, FlowLayout column, FlowLayout bars) {
			this.root = root; this.column = column; this.bars = bars;
			sizing(Sizing.fixed(0), Sizing.fixed(0));
		}

		@Override
		public void update(float delta, int mouseX, int mouseY) {
			super.update(delta, mouseX, mouseY);
			Minecraft mc = Minecraft.getInstance();
			boolean show = mc.player != null && ClientMagic.hasMagic() && !mc.player.isSpectator();
			if (show != shown) {
				shown = show;
				if (show) root.child(column); else root.removeChild(column);
			}
			if (!show) return;
			// the hotbar is vanilla: 182 wide and centred, plus an offhand slot on the right for left-handers
			int a = mc.getWindow().getGuiScaledWidth() / 2 + 91 + 6
					+ (!mc.player.getOffhandItem().isEmpty() && mc.player.getMainArm() == HumanoidArm.LEFT ? 29 : 0);
			if (a != anchor) { anchor = a; root.padding(Insets.of(0, 1, a, 0)); }
			MagicData d = ClientMagic.DATA;
			String key = d.paths.toString();
			if (!key.equals(paths)) {
				paths = key;
				bars.clearChildren();
				labels.clear();
				for (PathType p : d.paths) {
					FlowLayout row = Containers.horizontalFlow(Sizing.content(), Sizing.content());
					row.verticalAlignment(VerticalAlignment.CENTER);
					row.gap(4);
					LabelComponent l = Components.label(net.minecraft.network.chat.Component.empty());
					l.color(Color.ofRgb(Ui.lighten(p.color, 0.3f)));
					labels.add(l);
					row.child(new Bar(p)).child(l);
					bars.child(row);
				}
			}
			for (int i = 0; i < d.paths.size() && i < labels.size(); i++) {
				String s = label(d, d.paths.get(i));
				if (!s.equals(labels.get(i).text().getString())) labels.get(i).text(net.minecraft.network.chat.Component.literal(s));
			}
		}

		@Override
		public void draw(OwoUIDrawContext g, int mouseX, int mouseY, float partialTicks, float delta) {}
	}

	/** One slot of the skill bar: icon, cooldown sweep and seconds, "can't pay" tint, selection glow. */
	static final class Slot extends BaseComponent {
		final int i;
		Slot(int i) { this.i = i; sizing(Sizing.fixed(20), Sizing.fixed(20)); }

		@Override
		public void draw(OwoUIDrawContext g, int mouseX, int mouseY, float partialTicks, float delta) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null || mc.level == null) return;
			MagicData d = ClientMagic.DATA;
			Skill s = Skills.get(d.bar[i]);
			boolean sel = ClientMagic.skillMode && i == ClientMagic.selected;
			int fc = s != null ? s.path().color : 0x3A3540;
			Ui.inset(g, x, y, width, height, Ui.argb(sel ? Ui.lighten(fc, 0.3f) : Ui.darken(fc, 0.5f), 0xFF));
			int c = s != null ? fc : d.paths.isEmpty() ? 0xB08CFF : d.paths.get(0).color;
			if (ClientMagic.skillMode && i == 0) Ui.rivet(g, x - 3, y - 3, c);
			if (ClientMagic.skillMode && i == 4) Ui.rivet(g, x + width - 1, y - 3, c);
			if (sel) {
				Ui.outline(g, x - 1, y - 1, width + 2, height + 2, Ui.argb(Ui.lighten(c, 0.6f), 0xFF));
				g.fillGradient(x, y - 5, x + width, y - 1, Ui.argb(c, 0), Ui.argb(c, 0x80));
			}
			if (s == null) return;
			int ix = x + 2, iy = y + 2;
			SkillIcons.draw(g, s.id(), ix, iy);
			long now = mc.level.getGameTime();
			Long until = d.cooldowns.get(s.id());
			int cdT = com.maxi.Config.cooldown(s);
			if (until != null && until > now && cdT > 0) {
				float left = Mth.clamp((until - now - partialTicks) / cdT, 0, 1);
				int h = Mth.ceil(16 * left);
				g.fill(net.minecraft.client.renderer.RenderType.guiOverlay(), ix, iy + 16 - h, ix + 16, iy + 16, 0xA0000000);
				String secs = String.valueOf((int) Math.ceil((until - now) / 20.0));
				g.pose().pushPose();
				g.pose().translate(0, 0, 300);
				g.drawString(mc.font, secs, ix + 17 - mc.font.width(secs), iy + 9, 0xFFFFFFFF, true);
				g.pose().popPose();
			} else if (!affordable(d, s, mc.player.getHealth())) {
				g.fill(net.minecraft.client.renderer.RenderType.guiOverlay(), ix, iy, ix + 16, iy + 16, 0x90400000);
			}
		}
	}

	/** A path's resource bar; it fills to the current fraction. */
	static final class Bar extends BaseComponent {
		final PathType p;
		Bar(PathType p) { this.p = p; sizing(Sizing.fixed(5 * 21 + 1), Sizing.fixed(3)); }

		@Override
		public void draw(OwoUIDrawContext g, int mouseX, int mouseY, float partialTicks, float delta) {
			Ui.bar(g, x, y, width, fraction(ClientMagic.DATA, p), p.color);
		}
	}

	static float fraction(MagicData d, PathType p) {
		return switch (p) {
			case EARTH -> d.stamina / d.maxStamina();
			case BLOOD -> d.blood / d.maxBlood();
			case WATER -> d.water / d.maxWater();
			case NATURE -> d.sap / d.maxSap();
			case TIME -> d.chronos / d.maxChronos();
			case LIGHT -> d.light / d.maxLight();
			case BONE -> d.essence / d.maxEssence();
			case DECAY -> d.entropy / d.maxEntropy();
			case SOUND -> d.resonance / d.maxResonance();
			case NECRO -> d.souls / (float) d.maxSouls();
		};
	}

	static String label(MagicData d, PathType p) {
		return switch (p) {
			case EARTH -> (int) d.stamina + (d.orbitCount > 0 ? "  ◆" + d.orbitCount : "");
			case BLOOD -> String.valueOf((int) d.blood);
			case WATER -> String.valueOf((int) d.water);
			case NATURE -> String.valueOf((int) d.sap);
			case TIME -> String.valueOf((int) d.chronos);
			case LIGHT -> String.valueOf((int) d.light);
			case BONE -> String.valueOf((int) d.essence);
			case DECAY -> String.valueOf((int) d.entropy);
			case SOUND -> String.valueOf((int) d.resonance);
			case NECRO -> d.souls + "  ☠" + d.minionCount + "/" + d.minionCap();
		};
	}

	static boolean affordable(MagicData d, Skill s, float hp) {
		return switch (s.path()) {
			case EARTH -> d.stamina >= com.maxi.Config.cost(s);
			case NECRO -> d.souls >= com.maxi.Config.cost(s);
			case WATER -> d.water >= com.maxi.Config.cost(s);
			case NATURE -> d.sap >= com.maxi.Config.cost(s);
			case TIME -> d.chronos >= com.maxi.Config.cost(s);
			case LIGHT -> d.light >= com.maxi.Config.cost(s);
			case BONE -> d.essence >= com.maxi.Config.cost(s);
			case DECAY -> d.entropy >= com.maxi.Config.cost(s);
			case SOUND -> d.resonance >= com.maxi.Config.cost(s);
			case BLOOD -> d.blood + (hp - 1) * 5 >= com.maxi.Config.cost(s);
		};
	}
}
