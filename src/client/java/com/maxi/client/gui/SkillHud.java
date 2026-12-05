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
		slots.child(new CopyChips()); // mirror: stored copies (Abbild), right of the slots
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
					row.child(new Bar(p));
					if (p == PathType.WIND) row.child(new MomentumRing()); // Schwung beside the breath bar
					if (p == PathType.FATE) row.child(new HeatRing()); // Hitze beside the powder bar
					row.child(l);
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
			boolean sel = ClientMagic.hasMagic() && i == ClientMagic.selected;
			int fc = s != null ? s.path().color : 0x3A3540;
			Ui.inset(g, x, y, width, height, Ui.argb(sel ? Ui.lighten(fc, 0.3f) : Ui.darken(fc, 0.5f), 0xFF));
			int c = s != null ? fc : d.paths.isEmpty() ? 0xB08CFF : d.paths.get(0).color;
			if (ClientMagic.hasMagic() && i == 0) Ui.rivet(g, x - 3, y - 3, c);
			if (ClientMagic.hasMagic() && i == 4) Ui.rivet(g, x + width - 1, y - 3, c);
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
			case ALCHEMY -> d.reagents / d.maxReagents();
			case NATURE -> d.sap / d.maxSap();
			case TIME -> d.chronos / d.maxChronos();
			case LIGHT -> d.light / d.maxLight();
			case BONE -> d.essence / d.maxEssence();
			case FATE -> d.powder / d.maxPowder();
			case MIRROR -> d.mercury / d.maxMercury();
			case WIND -> d.breath / d.maxBreath();
			case NECRO -> d.souls / (float) d.maxSouls();
		};
	}

	static String label(MagicData d, PathType p) {
		return switch (p) {
			case EARTH -> (int) d.stamina + (d.orbitCount > 0 ? "  ◆" + d.orbitCount : "");
			case BLOOD -> String.valueOf((int) d.blood);
			case ALCHEMY -> (int) d.reagents + "  " + net.minecraft.client.resources.language.I18n.get("alchemy.maxi.element." + d.element);
			case NATURE -> String.valueOf((int) d.sap);
			case TIME -> String.valueOf((int) d.chronos);
			case LIGHT -> String.valueOf((int) d.light);
			case BONE -> String.valueOf((int) d.essence);
			case FATE -> String.valueOf((int) d.powder);
			case MIRROR -> String.valueOf((int) d.mercury);
			case WIND -> String.valueOf((int) d.breath);
			case NECRO -> d.souls + "  ☠" + d.minionCount + "/" + d.minionCap();
		};
	}

	static boolean affordable(MagicData d, Skill s, float hp) {
		return switch (s.path()) {
			case EARTH -> d.stamina >= com.maxi.Config.cost(s);
			case NECRO -> d.souls >= com.maxi.Config.cost(s);
			case ALCHEMY -> d.reagents >= com.maxi.Config.cost(s);
			case NATURE -> d.sap >= com.maxi.Config.cost(s);
			case TIME -> d.chronos >= com.maxi.Config.cost(s);
			case LIGHT -> d.light >= com.maxi.Config.cost(s);
			case BONE -> d.essence >= com.maxi.Config.cost(s);
			case FATE -> d.powder >= com.maxi.Config.cost(s);
			case MIRROR -> d.mercury >= com.maxi.Config.cost(s);
			case WIND -> d.breath >= com.maxi.Config.cost(s);
			case BLOOD -> d.blood + (hp - 1) * 5 >= com.maxi.Config.cost(s);
		};
	}

	// ---------------------------------------------------------------- wind: momentum (Schwung), added by the Wind path

	/**
	 * Schwung as a thin ring of 16 dots right of the breath bar: it fills clockwise from the top in jade, its share of 100. At 100
	 * (storm-ready) the whole ring flashes air white, so the next skill is its storm version.
	 */
	static final class MomentumRing extends BaseComponent {
		static final int SEGMENTS = 16;
		static final double R = 3.4;

		MomentumRing() { sizing(Sizing.fixed(9), Sizing.fixed(9)); }

		@Override
		public void draw(OwoUIDrawContext g, int mouseX, int mouseY, float partialTicks, float delta) {
			MagicData d = ClientMagic.DATA;
			float f = Mth.clamp(d.momentum / Math.max(1f, d.maxMomentum()), 0f, 1f);
			boolean storm = d.stormReady;
			boolean flash = storm && (net.minecraft.Util.getMillis() / 150) % 2 == 0;
			int lit = Math.round(f * SEGMENTS);
			double cx = x + 4.5, cy = y + 4.5;
			for (int i = 0; i < SEGMENTS; i++) {
				double a = -Math.PI / 2 + i * Mth.TWO_PI / SEGMENTS;
				int px = (int) Math.floor(cx + Math.cos(a) * R), py = (int) Math.floor(cy + Math.sin(a) * R);
				int c = storm ? (flash ? 0xFFF2FFFA : 0xFF3FCFA0) : i < lit ? 0xFF3FCFA0 : 0xFF1F3A33;
				g.fill(px, py, px + 1, py + 1, c);
			}
			if (storm) g.fill(x + 4, y + 4, x + 5, y + 5, flash ? 0xFFF2FFFA : 0xFFA8F0D8);
		}
	}

	// ---------------------------------------------------------------- zuendung: heat (Hitze), added by the bomb path

	/**
	 * Hitze as a thin ring of 16 dots right of the powder bar: it fills clockwise from the top in ember, its share of 100. At 100
	 * (big-ready) the whole ring flashes white with an ember core: the next skill blast is a Grossbombe.
	 */
	static final class HeatRing extends BaseComponent {
		static final int SEGMENTS = 16;
		static final double R = 3.4;

		HeatRing() { sizing(Sizing.fixed(9), Sizing.fixed(9)); }

		@Override
		public void draw(OwoUIDrawContext g, int mouseX, int mouseY, float partialTicks, float delta) {
			MagicData d = ClientMagic.DATA;
			float f = Mth.clamp(d.heat / Math.max(1f, d.maxHeat()), 0f, 1f);
			boolean big = d.bigReady;
			boolean flash = big && (net.minecraft.Util.getMillis() / 150) % 2 == 0;
			int lit = Math.round(f * SEGMENTS);
			double cx = x + 4.5, cy = y + 4.5;
			for (int i = 0; i < SEGMENTS; i++) {
				double a = -Math.PI / 2 + i * Mth.TWO_PI / SEGMENTS;
				int px = (int) Math.floor(cx + Math.cos(a) * R), py = (int) Math.floor(cy + Math.sin(a) * R);
				// the lit part glows hotter toward its end: deep ember first, bright ember at the tip
				int c = big ? (flash ? 0xFFFFFFFF : 0xFFFF6A22) : i < lit ? (i >= lit - 3 ? 0xFFFFB45A : 0xFFFF6A22) : 0xFF3A1A10;
				g.fill(px, py, px + 1, py + 1, c);
			}
			if (big) g.fill(x + 4, y + 4, x + 5, y + 5, flash ? 0xFFFFFFFF : 0xFFFFB45A);
		}
	}

	// ---------------------------------------------------------------- mirror: stored copies (Abbild), added by the Mirror path

	/**
	 * The copies a Mirror walker has stored, as small chrome-framed chips right of the skill slots: a mob's head item or the
	 * spell's icon, tinted silver, with a thin bar for the time it has left (it blinks in the last ten seconds). Zero width
	 * when nothing is stored. The newest chip (the right one) is the one mirror_copy fires.
	 */
	static final class CopyChips extends BaseComponent {
		static final int CHIP = 20;
		int shown = -1;

		CopyChips() { sizing(Sizing.fixed(0), Sizing.fixed(20)); }

		@Override
		public void update(float delta, int mouseX, int mouseY) {
			super.update(delta, mouseX, mouseY);
			int n = com.maxi.client.fx.MirrorParryClient.chips().size();
			if (n != shown) { shown = n; horizontalSizing(Sizing.fixed(n == 0 ? 0 : n * (CHIP + 1) + 2)); }
		}

		@Override
		public void draw(OwoUIDrawContext g, int mouseX, int mouseY, float partialTicks, float delta) {
			var chips = com.maxi.client.fx.MirrorParryClient.chips();
			if (chips.isEmpty()) return;
			long now = net.minecraft.Util.getMillis();
			int cx = x + 2;
			for (var c : chips) {
				long left = c.expireMs() - now;
				boolean blink = left < 10000 && (now / 250) % 2 == 0;
				Ui.inset(g, cx, y, CHIP, CHIP, blink ? 0xFF6A7380 : 0xFFC9CED6);
				g.fill(cx + 2, y + 2, cx + CHIP - 2, y + CHIP - 2, 0xFF1A1E24);
				g.fillGradient(cx + 2, y + 2, cx + CHIP - 2, y + CHIP / 2, 0x40F4F7FB, 0x00F4F7FB);
				com.mojang.blaze3d.systems.RenderSystem.setShaderColor(0.78f, 0.86f, 1f, 1f);
				if (c.kind().startsWith("spell:")) SkillIcons.draw(g, c.kind().substring(6), cx + 2, y + 2);
				else g.renderItem(new net.minecraft.world.item.ItemStack(itemOf(c.kind())), cx + 2, y + 2);
				com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
				float f = Mth.clamp(left / (float) c.totalMs(), 0f, 1f);
				g.fill(cx + 2, y + CHIP - 3, cx + 2 + Math.round((CHIP - 4) * f), y + CHIP - 2, 0xFFF4F7FB);
				cx += CHIP + 1;
			}
		}

		static net.minecraft.world.item.Item itemOf(String kind) {
			return switch (kind) {
				case "skeleton", "stray" -> net.minecraft.world.item.Items.SKELETON_SKULL;
				case "bogged" -> net.minecraft.world.item.Items.BROWN_MUSHROOM;
				case "creeper" -> net.minecraft.world.item.Items.CREEPER_HEAD;
				case "blaze" -> net.minecraft.world.item.Items.BLAZE_ROD;
				case "ghast" -> net.minecraft.world.item.Items.GHAST_TEAR;
				case "evoker" -> net.minecraft.world.item.Items.TOTEM_OF_UNDYING;
				case "warden" -> net.minecraft.world.item.Items.ECHO_SHARD;
				case "guardian" -> net.minecraft.world.item.Items.PRISMARINE_SHARD;
				case "shulker" -> net.minecraft.world.item.Items.SHULKER_SHELL;
				case "breeze" -> net.minecraft.world.item.Items.BREEZE_ROD;
				case "witch" -> net.minecraft.world.item.Items.SPLASH_POTION;
				case "wither" -> net.minecraft.world.item.Items.WITHER_SKELETON_SKULL;
				case "spider" -> net.minecraft.world.item.Items.SPIDER_EYE;
				default -> net.minecraft.world.item.Items.IRON_INGOT;
			};
		}
	}
	// ---------------------------------------------------------------- end of the mirror addition
}
