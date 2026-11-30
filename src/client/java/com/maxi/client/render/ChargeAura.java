package com.maxi.client.render;

import com.maxi.client.ClientMagic;
import com.maxi.magic.PathType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Map;

/**
 * The charge stance aura. Every path has its own look:
 * Earth – glowing cracks, a wave running round a ring of stones, orbiting boulders.
 * Blood – a beating pool, tendrils of blood rising into the chest, leeches circling.
 * Necromancy – a turning sigil star, soul pillars at its points, skulls orbiting the head.
 * Water – ripples rolling outward and a waving band of water round the waist.
 * Nature – flowers growing up around you and a slow cyclone of leaves.
 */
public final class ChargeAura {
	private ChargeAura() {}

	private static final BlockState[] FLOWERS = {Blocks.POPPY.defaultBlockState(), Blocks.DANDELION.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(),
			Blocks.OXEYE_DAISY.defaultBlockState(), Blocks.ALLIUM.defaultBlockState(), Blocks.PINK_TULIP.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.FERN.defaultBlockState()};
	private static final BlockState[] LEAVES = {Blocks.AZALEA_LEAVES.defaultBlockState(), Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState(), Blocks.CHERRY_LEAVES.defaultBlockState(), Blocks.OAK_LEAVES.defaultBlockState()};

	public static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ClientMagic.CHARGERS.isEmpty()) return;
		PoseStack ps = ctx.matrixStack();
		MultiBufferSource buf = ctx.consumers();
		if (ps == null || buf == null) return;
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.camera().getPosition();
		BlockRenderDispatcher br = mc.getBlockRenderer();
		for (Map.Entry<Integer, ClientMagic.Charge> en : ClientMagic.CHARGERS.entrySet()) {
			Entity e = mc.level.getEntity(en.getKey());
			if (e == null) continue;
			ClientMagic.Charge c = en.getValue();
			float age = e.tickCount + pt;
			float k = c.intensity(age);
			if (k <= 0.001f) continue;
			boolean self = e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
			Vec3 pos = e.getPosition(pt).subtract(cam);
			PathType[] paths = c.paths();
			for (int i = 0; i < paths.length; i++) {
				ps.pushPose();
				ps.translate(pos.x, pos.y, pos.z);
				float kk = paths.length > 1 ? k * 0.8f : k;
				switch (paths[i]) {
					case EARTH -> earth(ps, buf, br, e, age, kk, self);
					case BLOOD -> blood(ps, buf, br, e, age, kk, self);
					case NECRO -> necro(ps, buf, e, age, kk, self);
					case WATER -> water(ps, buf, br, e, age, kk, self);
					case NATURE -> nature(ps, buf, br, e, age, kk, self);
					case TIME -> TimeVisuals.aura(ps, buf, br, e, age, kk, self);
					case LIGHT -> {} // the paladin gathers light through the charge stance motes (ChargeStance)
					case BONE -> bone(ps, buf, br, e, age, kk, self);
				}
				ps.popPose();
			}
		}
	}

	// ------------------------------------------------------------------ helpers

	static VertexConsumer glow(MultiBufferSource buf) { return buf.getBuffer(RenderType.lightning()); }

	static void quad(VertexConsumer vc, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4, int col, int a1, int a2) {
		int r = (col >> 16) & 255, g = (col >> 8) & 255, b = col & 255;
		a1 = Mth.clamp(a1, 0, 255);
		a2 = Mth.clamp(a2, 0, 255);
		vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a1);
		vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a1);
		vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a2);
		vc.addVertex(m, x4, y4, z4).setColor(r, g, b, a2);
		vc.addVertex(m, x4, y4, z4).setColor(r, g, b, a2);
		vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a2);
		vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a1);
		vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a1);
	}

	/** A flat glowing line on the ground from (x1,z1) to (x2,z2). */
	static void groundLine(VertexConsumer vc, Matrix4f m, float x1, float z1, float x2, float z2, float w, float y, int col, int a1, int a2) {
		float dx = x2 - x1, dz = z2 - z1, len = Mth.sqrt(dx * dx + dz * dz);
		if (len < 1e-4f) return;
		float nx = -dz / len * w, nz = dx / len * w;
		quad(vc, m, x1 - nx, y, z1 - nz, x1 + nx, y, z1 + nz, x2 + nx, y, z2 + nz, x2 - nx, y, z2 - nz, col, a1, a2);
	}

	static void ring(VertexConsumer vc, Matrix4f m, float r, float w, float y, float rot, int col, int alpha, int seg) {
		for (int i = 0; i < seg; i++) {
			float a0 = rot + i * Mth.TWO_PI / seg, a1 = rot + (i + 1) * Mth.TWO_PI / seg;
			float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
			quad(vc, m, c0 * (r - w), y, s0 * (r - w), c1 * (r - w), y, s1 * (r - w), c1 * (r + w), y, s1 * (r + w), c0 * (r + w), y, s0 * (r + w), col, alpha, alpha);
		}
	}

	static void disc(VertexConsumer vc, Matrix4f m, float r, float y, int col, int alpha) {
		int n = 28;
		for (int i = 0; i < n; i++) {
			float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
			quad(vc, m, 0, y, 0, 0, y, 0, Mth.cos(a1) * r, y, Mth.sin(a1) * r, Mth.cos(a0) * r, y, Mth.sin(a0) * r, col, alpha, 0);
		}
	}

	static BlockState groundOf(Entity e) {
		BlockPos b = BlockPos.containing(e.position()).below();
		BlockState s = e.level().getBlockState(b);
		if (!s.isSolidRender(e.level(), b)) return Blocks.STONE.defaultBlockState();
		if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.MYCELIUM)) return Blocks.DIRT.defaultBlockState();
		return s;
	}

	static Vec3 bezier(Vec3 a, Vec3 c, Vec3 b, double t) {
		double u = 1 - t;
		return a.scale(u * u).add(c.scale(2 * u * t)).add(b.scale(t * t));
	}

	// ------------------------------------------------------------------ Earth

	static void earth(PoseStack ps, MultiBufferSource buf, BlockRenderDispatcher br, Entity e, float age, float k, boolean self) {
		BlockState g = groundOf(e);
		Matrix4f m = ps.last().pose();
		VertexConsumer vc = glow(buf);
		float pulse = 0.55f + 0.45f * Mth.sin(age * 0.18f);
		// glowing cracks radiating out, each with a kink
		for (int i = 0; i < 9; i++) {
			float a = i * Mth.TWO_PI / 9 + (i % 2) * 0.2f;
			float r1 = 0.55f, r2 = 1.3f + (i % 3) * 0.15f, r3 = (2.1f + (i % 2) * 0.35f) * k;
			float kink = a + ((i * 37) % 7 - 3) * 0.06f;
			int al = (int) (190 * k * pulse);
			groundLine(vc, m, Mth.cos(a) * r1, Mth.sin(a) * r1, Mth.cos(kink) * r2, Mth.sin(kink) * r2, 0.035f, 0.03f, 0xFFB040, al, al);
			groundLine(vc, m, Mth.cos(kink) * r2, Mth.sin(kink) * r2, Mth.cos(a + 0.1f) * r3, Mth.sin(a + 0.1f) * r3, 0.025f, 0.03f, 0xFF7A20, al, 0);
		}
		disc(vc, m, 0.9f, 0.025f, 0xFF9030, (int) (80 * k * pulse));
		// a ring of stones with a wave running round it
		int n = 14;
		for (int i = 0; i < n; i++) {
			float a = i * Mth.TWO_PI / n;
			float wave = Math.max(0, Mth.sin(age * 0.16f - i * 0.75f));
			float y = -0.25f + (0.25f + wave * 0.55f) * k;
			FluidRenderers.voxelState(br, ps, buf, g, 0xC000C0, Mth.cos(a) * 2.1, y, Mth.sin(a) * 2.1, 0.42f + (i % 3) * 0.06f, wave * 40 + i * 30, i);
		}
		// boulders slowly orbiting at waist height
		for (int i = 0; i < 3; i++) {
			float a = age * 0.025f + i * Mth.TWO_PI / 3;
			float y = 0.9f + Mth.sin(age * 0.07f + i * 2) * 0.18f;
			FluidRenderers.voxelState(br, ps, buf, i == 1 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : g, 0xC000C0, Mth.cos(a) * 1.35, y * k, Mth.sin(a) * 1.35, 0.5f * k, age * 1.5f, i + 3);
		}
	}

	// ------------------------------------------------------------------ Bone

	/**
	 * Bone: dark fissures with crimson in them, a ring of bone pushing up out of the ground in a slow wave like ribs
	 * breathing, and splinters of bone drawn up out of the earth in a spiral to the hands.
	 */
	static void bone(PoseStack ps, MultiBufferSource buf, BlockRenderDispatcher br, Entity e, float age, float k, boolean self) {
		Matrix4f m = ps.last().pose();
		VertexConsumer vc = glow(buf);
		float pulse = 0.6f + 0.4f * Mth.sin(age * 0.12f);
		for (int i = 0; i < 8; i++) {
			float a = i * Mth.TWO_PI / 8 + 0.2f, r1 = 0.5f, r2 = 1.25f + (i % 3) * 0.12f, r3 = (2.2f + (i % 2) * 0.3f) * k;
			float kink = a + ((i * 29) % 7 - 3) * 0.07f;
			int al = (int) (170 * k * pulse);
			groundLine(vc, m, Mth.cos(a) * r1, Mth.sin(a) * r1, Mth.cos(kink) * r2, Mth.sin(kink) * r2, 0.04f, 0.03f, 0xB81C22, al, al);
			groundLine(vc, m, Mth.cos(kink) * r2, Mth.sin(kink) * r2, Mth.cos(a - 0.08f) * r3, Mth.sin(a - 0.08f) * r3, 0.028f, 0.03f, 0x7A0A10, al, 0);
		}
		disc(vc, m, 0.8f, 0.025f, 0x6A0A0E, (int) (90 * k * pulse));
		ring(vc, m, 1.9f * k, 0.03f, 0.03f, 0, 0xE8DCC4, (int) (90 * k * pulse), 40);
		BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
		// the ring of ribs: bone pushing up out of the ground and sinking back, a wave running round
		int n = 12;
		for (int i = 0; i < n; i++) {
			float a = i * Mth.TWO_PI / n;
			float wave = Math.max(0, Mth.sin(age * 0.12f - i * 0.6f));
			float y = -0.3f + (0.2f + wave * 0.5f) * k;
			FluidRenderers.voxelState(br, ps, buf, bone, 0xC000C0, Mth.cos(a) * 1.9, y, Mth.sin(a) * 1.9, 0.26f + (i % 2) * 0.08f, wave * 30 + i * 40, i);
		}
		// splinters drawn up from the ground, spiralling in to the hands
		if (!self) for (int i = 0; i < 5; i++) {
			float u = ((age * 0.02f) + i / 5f) % 1f;
			float a = age * 0.05f + i * Mth.TWO_PI / 5 + u * 3f, r = Mth.lerp(u, 1.8f, 0.45f);
			FluidRenderers.voxelState(br, ps, buf, bone, 0xC000C0, Mth.cos(a) * r, (0.1f + u * 1.1f) * k, Mth.sin(a) * r, 0.16f * k * (1 - u * 0.5f), age * 4 + i * 70, i + 20);
		}
	}

	// ------------------------------------------------------------------ Blood

	static void blood(PoseStack ps, MultiBufferSource buf, BlockRenderDispatcher br, Entity e, float age, float k, boolean self) {
		Matrix4f m = ps.last().pose();
		VertexConsumer vc = glow(buf);
		// heartbeat: two quick beats then a rest, every 24 ticks
		float ph = (age % 24f) / 24f;
		float beat = (float) (Math.exp(-Math.pow((ph - 0.08) * 14, 2)) + 0.7 * Math.exp(-Math.pow((ph - 0.28) * 14, 2)));
		disc(vc, m, (1.6f + beat * 0.15f) * k, 0.025f, 0x8A0010, (int) ((120 + beat * 90) * k));
		ring(vc, m, (1.6f + beat * 0.15f) * k, 0.04f, 0.03f, 0, 0xFF2236, (int) ((140 + beat * 100) * k), 40);
		float wave = ph * 2.6f;
		ring(vc, m, 0.4f + wave, 0.05f, 0.035f, 0, 0xFF3048, (int) (200 * (1 - ph) * k), 40);
		// tendrils of blood rising from the pool into the chest
		Vec3 chest = new Vec3(0, e.getBbHeight() * 0.6, 0);
		FluidRenderers.palette = 2;
		for (int t = 0; t < 4; t++) {
			float a = t * Mth.HALF_PI + age * 0.012f;
			Vec3 foot = new Vec3(Mth.cos(a) * 1.45, 0.05, Mth.sin(a) * 1.45);
			Vec3 ctrl = new Vec3(Mth.cos(a + 0.9f) * 1.1, e.getBbHeight() * 0.9, Mth.sin(a + 0.9f) * 1.1);
			int seg = 11;
			for (int i = 0; i < seg; i++) {
				float f = ((i + age * 0.25f) % seg) / seg;
				if (f > k) continue;
				Vec3 p = bezier(foot, ctrl, chest, f);
				p = p.add(Math.sin(age * 0.2 + i + t) * 0.05, 0, Math.cos(age * 0.2 + i + t) * 0.05);
				if (self && f > 0.6f) continue;
				FluidRenderers.voxel(br, ps, buf, 0xF000F0, p.x, p.y, p.z, 0.15f - f * 0.05f, age * 4, i + t * 11);
			}
		}
		// leeches crawling round the pool
		for (int i = 0; i < 3; i++) {
			float a = age * 0.03f + i * Mth.TWO_PI / 3;
			ps.pushPose();
			ps.translate(Mth.cos(a) * 1.15, 0.02, Mth.sin(a) * 1.15);
			ps.mulPose(Axis.YP.rotationDegrees(-a * Mth.RAD_TO_DEG + 180));
			FxModels.render(FxModels.Kind.LEECH, ps, buf, 0xF000F0, 1.2f * k, 200);
			ps.popPose();
		}
		// a beating heart of blood at the chest
		if (!self) {
			float s = (0.16f + beat * 0.08f) * k;
			for (int i = 0; i < 5; i++) {
				Vec3 d = FluidRenderers.fib(i, 5).scale(s * 0.7);
				FluidRenderers.voxel(br, ps, buf, 0xF000F0, d.x, chest.y + d.y, d.z, s, age * 2, i);
			}
		}
	}

	// ------------------------------------------------------------------ Necromancy

	static void necro(PoseStack ps, MultiBufferSource buf, Entity e, float age, float k, boolean self) {
		Matrix4f m = ps.last().pose();
		VertexConsumer vc = glow(buf);
		int green = 0x5CFFB4, pale = 0xB8FFE0;
		float rot = age * 0.01f;
		float r = 1.9f * k;
		ring(vc, m, r, 0.035f, 0.03f, rot, green, (int) (200 * k), 48);
		ring(vc, m, r * 0.82f, 0.02f, 0.03f, -rot, pale, (int) (140 * k), 48);
		// five-point star
		for (int i = 0; i < 5; i++) {
			float a1 = rot + i * Mth.TWO_PI / 5, a2 = rot + ((i + 2) % 5) * Mth.TWO_PI / 5;
			groundLine(vc, m, Mth.cos(a1) * r * 0.82f, Mth.sin(a1) * r * 0.82f, Mth.cos(a2) * r * 0.82f, Mth.sin(a2) * r * 0.82f, 0.03f, 0.032f, green, (int) (190 * k), (int) (190 * k));
		}
		disc(vc, m, r, 0.02f, 0x0E3020, (int) (90 * k));
		// soul pillars rising at the star points, flickering
		for (int i = 0; i < 5; i++) {
			float a = rot + i * Mth.TWO_PI / 5;
			float x = Mth.cos(a) * r * 0.82f, z = Mth.sin(a) * r * 0.82f;
			float fl = 0.6f + 0.4f * Mth.sin(age * 0.5f + i * 1.7f);
			float h = (1.3f + 0.4f * Mth.sin(age * 0.13f + i)) * k;
			quad(vc, m, x - 0.12f, 0, z, x + 0.12f, 0, z, x + 0.03f, h, z, x - 0.03f, h, z, green, (int) (170 * k * fl), 0);
			quad(vc, m, x, 0, z - 0.12f, x, 0, z + 0.12f, x, h, z + 0.03f, x, h, z - 0.03f, green, (int) (170 * k * fl), 0);
		}
		// skulls slowly circling the head, facing outward
		if (!self) for (int i = 0; i < 4; i++) {
			float a = -age * 0.03f + i * Mth.HALF_PI;
			ps.pushPose();
			ps.translate(Mth.cos(a) * 1.05, e.getBbHeight() + 0.25 + Mth.sin(age * 0.09f + i) * 0.12, Mth.sin(a) * 1.05);
			ps.mulPose(Axis.YP.rotationDegrees(-a * Mth.RAD_TO_DEG - 90));
			FxModels.render(FxModels.Kind.SKULL, ps, buf, 0xF000F0, 0.55f * k, 255);
			ps.popPose();
		}
	}

	// ------------------------------------------------------------------ Water

	static void water(PoseStack ps, MultiBufferSource buf, BlockRenderDispatcher br, Entity e, float age, float k, boolean self) {
		Matrix4f m = ps.last().pose();
		VertexConsumer vc = glow(buf);
		// ripples rolling outward, looping
		for (int i = 0; i < 4; i++) {
			float f = ((age * 0.015f) + i / 4f) % 1f;
			ring(vc, m, 0.3f + f * 2.6f, 0.03f + f * 0.03f, 0.03f, 0, 0x6FB8FF, (int) (210 * (1 - f) * k), 44);
		}
		disc(vc, m, 1.4f, 0.025f, 0x2E6FD8, (int) (70 * k));
		// a waving band of water round the waist, turning
		FluidRenderers.palette = 0;
		int n = 26;
		float y0 = e.getBbHeight() * 0.5f;
		for (int i = 0; i < n; i++) {
			float a = age * 0.04f + i * Mth.TWO_PI / n;
			float y = y0 + Mth.sin(a * 3 + age * 0.12f) * 0.18f;
			float r = 1.25f + Mth.sin(a * 2 - age * 0.08f) * 0.08f;
			FluidRenderers.voxel(br, ps, buf, 0xE000E0, Mth.cos(a) * r * k, y, Mth.sin(a) * r * k, 0.2f * k, age * 2, i);
		}
		// droplets lifting off the ground and falling back
		for (int i = 0; i < 8; i++) {
			float f = ((age * 0.03f) + i / 8f) % 1f;
			float a = i * 2.4f;
			float y = (float) Math.sin(f * Math.PI) * 1.4f;
			FluidRenderers.voxel(br, ps, buf, 0xE000E0, Mth.cos(a) * 1.8, y, Mth.sin(a) * 1.8, 0.1f * k, age * 5, i + 40);
		}
	}

	// ------------------------------------------------------------------ Nature

	static void nature(PoseStack ps, MultiBufferSource buf, BlockRenderDispatcher br, Entity e, float age, float k, boolean self) {
		Matrix4f m = ps.last().pose();
		disc(glow(buf), m, 1.8f, 0.025f, 0x4F9A2A, (int) (90 * k));
		// flowers grow up around you and sway
		for (int i = 0; i < 16; i++) {
			float a = i * 2.39996f;
			float r = 0.9f + (i % 4) * 0.35f;
			float grow = Mth.clamp(k * 1.4f - (i % 5) * 0.08f, 0, 1);
			if (grow <= 0) continue;
			ps.pushPose();
			ps.translate(Mth.cos(a) * r, 0, Mth.sin(a) * r);
			ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 0.08f + i) * 8));
			ps.mulPose(Axis.YP.rotationDegrees(i * 47));
			ps.scale(0.7f * grow, 0.8f * grow, 0.7f * grow);
			ps.translate(-0.5, 0, -0.5);
			br.renderSingleBlock(FLOWERS[i % FLOWERS.length], ps, buf, 0xC000C0, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
			ps.popPose();
		}
		// a slow cyclone of leaves rising round you and looping
		for (int i = 0; i < 18; i++) {
			float f = ((age * 0.012f) + i / 18f) % 1f;
			float a = i * 1.3f + age * 0.05f + f * 6;
			float r = 1.5f - f * 0.6f;
			float y = f * (e.getBbHeight() + 0.8f);
			if (self && r < 1.0f && y > 1.2f) continue;
			FluidRenderers.voxelState(br, ps, buf, LEAVES[i % LEAVES.length], 0xC000C0, Mth.cos(a) * r, y, Mth.sin(a) * r, 0.18f * k * (1 - f * 0.4f), age * 3, i);
		}
	}
}
