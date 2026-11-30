package com.maxi.client.render;

import com.maxi.magic.PathType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

/** The Time path's charge aura: a clock face with turning hands, a ring of numerals and an hourglass. The skill effects are GeckoLib models (TimeRenderer). */
public final class TimeVisuals {
	static final int GOLD = PathType.TIME.color, PALE = 0xFFF4C0, CYAN = 0x7AE8FF, VIOLET = 0x6A60D0;
	private static final BlockState SAND = Blocks.SAND.defaultBlockState(), GOLD_BLOCK = Blocks.GOLD_BLOCK.defaultBlockState();

	private TimeVisuals() {}

	/** A clock face lying on the ground: rim, 12 hour ticks, roman-ish markers and two hands. */
	static void clockFace(VertexConsumer vc, Matrix4f m, float r, float y, float age, float k, float handSpeed) {
		ChargeAura.ring(vc, m, r, 0.05f, y, 0, GOLD, (int) (220 * k), 64);
		ChargeAura.ring(vc, m, r * 0.88f, 0.02f, y, 0, PALE, (int) (150 * k), 64);
		for (int i = 0; i < 12; i++) {
			float a = i * Mth.TWO_PI / 12;
			float inner = i % 3 == 0 ? r * 0.7f : r * 0.78f;
			ChargeAura.groundLine(vc, m, Mth.cos(a) * inner, Mth.sin(a) * inner, Mth.cos(a) * r * 0.86f, Mth.sin(a) * r * 0.86f, i % 3 == 0 ? 0.05f : 0.025f, y, PALE, (int) (220 * k), (int) (220 * k));
		}
		for (int i = 0; i < 60; i++) {
			if (i % 5 == 0) continue;
			float a = i * Mth.TWO_PI / 60;
			ChargeAura.groundLine(vc, m, Mth.cos(a) * r * 0.82f, Mth.sin(a) * r * 0.82f, Mth.cos(a) * r * 0.86f, Mth.sin(a) * r * 0.86f, 0.012f, y, GOLD, (int) (160 * k), (int) (160 * k));
		}
		float minute = age * 0.05f * handSpeed, hour = minute / 12f;
		ChargeAura.groundLine(vc, m, 0, 0, Mth.cos(minute) * r * 0.8f, Mth.sin(minute) * r * 0.8f, 0.045f, y + 0.002f, PALE, (int) (240 * k), (int) (200 * k));
		ChargeAura.groundLine(vc, m, 0, 0, Mth.cos(hour) * r * 0.5f, Mth.sin(hour) * r * 0.5f, 0.07f, y + 0.003f, GOLD, (int) (240 * k), (int) (220 * k));
		ChargeAura.disc(vc, m, r * 0.12f, y + 0.004f, PALE, (int) (240 * k));
		ChargeAura.disc(vc, m, r, y - 0.002f, 0x6A5020, (int) (60 * k));
	}

	/** Charge stance aura for the Time path. */
	static void aura(PoseStack ps, MultiBufferSource buf, BlockRenderDispatcher br, Entity e, float age, float k, boolean self) {
		VertexConsumer vc = ChargeAura.glow(buf);
		clockFace(vc, ps.last().pose(), 2.0f * k, 0.03f, age, k, 4f);
		// a second, counter-turning ring of numerals hovering at the waist
		ps.pushPose();
		ps.translate(0, e.getBbHeight() * 0.45, 0);
		ChargeAura.ring(vc, ps.last().pose(), 1.45f * k, 0.03f, 0, -age * 0.02f, CYAN, (int) (150 * k), 48);
		for (int i = 0; i < 12; i++) {
			float a = -age * 0.02f + i * Mth.TWO_PI / 12;
			FluidRenderers.voxelState(br, ps, buf, i % 3 == 0 ? GOLD_BLOCK : Blocks.QUARTZ_BLOCK.defaultBlockState(), 0xF000F0, Mth.cos(a) * 1.45 * k, 0, Mth.sin(a) * 1.45 * k, (i % 3 == 0 ? 0.13f : 0.08f) * k, age * 2, i);
		}
		ps.popPose();
		// an hourglass over the head: sand trickling from the upper bulb into the lower, then flipping
		if (!self) {
			float cyc = (age % 200f) / 200f;
			float flip = cyc > 0.92f ? (cyc - 0.92f) / 0.08f : 0;
			ps.pushPose();
			ps.translate(0, e.getBbHeight() + 0.75, 0);
			ps.mulPose(Axis.ZP.rotationDegrees(flip * 180));
			ps.mulPose(Axis.YP.rotationDegrees(age * 1.2f));
			float s = 0.28f * k;
			for (int side = -1; side <= 1; side += 2) {
				FluidRenderers.voxelState(br, ps, buf, GOLD_BLOCK, 0xF000F0, 0, side * s * 1.25, 0, s * 0.95f, 0, 0);
			}
			float up = 1 - Math.min(1, cyc / 0.92f);
			for (int side = -1; side <= 1; side += 2) {
				float fill = side > 0 ? up : 1 - up;
				if (fill > 0.05f) FluidRenderers.voxelState(br, ps, buf, Blocks.GLASS.defaultBlockState(), 0xF000F0, 0, side * s * 0.6, 0, s * 0.9f, 0, 0);
				if (fill > 0.05f) FluidRenderers.voxelState(br, ps, buf, SAND, 0xF000F0, 0, side * s * (0.3 + 0.3 * (1 - fill)), 0, s * 0.7f * fill, 0, 0);
			}
			ps.popPose();
		}
		// golden sparks ticking round the rim like a second hand
		float sec = (float) Math.floor(age / 2) * (Mth.TWO_PI / 60);
		ChargeAura.groundLine(vc, ps.last().pose(), Mth.cos(-sec) * 2.0f * k, Mth.sin(-sec) * 2.0f * k, Mth.cos(-sec) * 2.35f * k, Mth.sin(-sec) * 2.35f * k, 0.05f, 0.035f, PALE, (int) (255 * k), 0);
	}
}
