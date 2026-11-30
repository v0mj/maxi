package com.maxi.client.render;

import com.maxi.paths.fluid.FluidFxEntity;
import com.maxi.paths.fluid.FluidOrbEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

/** Wobbly blobs, jets, waves, bubbles, geysers and whirlpools drawn with the animated water/lava textures. */
public final class FluidRenderers {
	private FluidRenderers() {}

	static final net.minecraft.world.level.block.state.BlockState[] WATER_BLOCKS = {
			net.minecraft.world.level.block.Blocks.BLUE_STAINED_GLASS.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.CYAN_STAINED_GLASS.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.BLUE_STAINED_GLASS.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.WHITE_STAINED_GLASS.defaultBlockState()};
	static final net.minecraft.world.level.block.state.BlockState[] LAVA_BLOCKS = {
			net.minecraft.world.level.block.Blocks.MAGMA_BLOCK.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.ORANGE_STAINED_GLASS.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.RED_STAINED_GLASS.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.MAGMA_BLOCK.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.ORANGE_STAINED_GLASS.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.YELLOW_STAINED_GLASS.defaultBlockState()};
	static final net.minecraft.world.level.block.state.BlockState[] BLOOD_BLOCKS = {
			net.minecraft.world.level.block.Blocks.RED_STAINED_GLASS.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.NETHER_WART_BLOCK.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.RED_STAINED_GLASS.defaultBlockState(),
			net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState()};
	/** Set per draw call: which palette voxel() uses (0 water, 1 lava, 2 blood). */
	static int palette;

	/** One small tumbling glass cube of "water" at x,y,z. */
	static void voxel(net.minecraft.client.renderer.block.BlockRenderDispatcher br, PoseStack ps, MultiBufferSource buf, int light, double x, double y, double z, float size, float spin, int seed) {
		if (palette == 0) {
			// water: a little clump of translucent micro-cubes instead of a glass block
			ps.pushPose();
			ps.translate(x, y, z);
			ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(seed * 47 + spin * 0.15f));
			LiquidCubes.clump(ps, buf, size * 1.1f, 0, spin * 0.3f + seed * 5, seed, light, LiquidCubes.WATER);
			ps.popPose();
			return;
		}
		ps.pushPose();
		ps.translate(x, y, z);
		ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(spin + seed * 47));
		ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(spin * 0.7f + seed * 31));
		ps.scale(size, size, size);
		ps.translate(-0.5, -0.5, -0.5);
		net.minecraft.world.level.block.state.BlockState[] pal = palette == 1 ? LAVA_BLOCKS : palette == 2 ? BLOOD_BLOCKS : WATER_BLOCKS;
		br.renderSingleBlock(pal[Math.floorMod(seed, pal.length)], ps, buf, palette == 0 ? light : 0xF000F0, OverlayTexture.NO_OVERLAY);
		ps.popPose();
	}

	/** A tumbling cube of any block (used by the charge aura). */
	static void voxelState(net.minecraft.client.renderer.block.BlockRenderDispatcher br, PoseStack ps, MultiBufferSource buf, net.minecraft.world.level.block.state.BlockState s, int light, double x, double y, double z, float size, float spin, int seed) {
		ps.pushPose();
		ps.translate(x, y, z);
		ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(spin + seed * 47));
		ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(spin * 0.7f + seed * 31));
		ps.scale(size, size, size);
		ps.translate(-0.5, -0.5, -0.5);
		br.renderSingleBlock(s, ps, buf, light, OverlayTexture.NO_OVERLAY);
		ps.popPose();
	}

	/** Points spread evenly over a unit sphere. */
	static Vec3 fib(int i, int n) {
		double phi = Math.acos(1 - 2 * (i + 0.5) / n), th = Math.PI * (1 + Math.sqrt(5)) * i;
		return new Vec3(Math.cos(th) * Math.sin(phi), Math.cos(phi), Math.sin(th) * Math.sin(phi));
	}

	static TextureAtlasSprite sprite(boolean lava, boolean flow) {
		String n = (lava ? "block/lava_" : "block/water_") + (flow ? "flow" : "still");
		return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.withDefaultNamespace(n));
	}

	/** Colour as ARGB: biome water tint (translucent) or full-bright lava. */
	static int colour(Entity e, boolean lava) {
		if (lava) return 0xFFFFFFFF;
		int c = BiomeColors.getAverageWaterColor(e.level(), BlockPos.containing(e.position()));
		return 0xC8000000 | (c & 0xFFFFFF);
	}

	static VertexConsumer buffer(MultiBufferSource buf) {
		return buf.getBuffer(RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS));
	}

	static void vert(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, int col, float u, float v, int light, float nx, float ny, float nz) {
		vc.addVertex(pose, x, y, z).setColor(col).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
	}

	/** A jiggling ellipsoid blob centred on the pose origin. */
	public static void blob(PoseStack ps, VertexConsumer vc, TextureAtlasSprite s, int col, int light, float rx, float ry, float rz, float time) {
		PoseStack.Pose pose = ps.last();
		int lat = 7, lon = 12;
		for (int i = 0; i < lat; i++) {
			for (int j = 0; j < lon; j++) {
				float[][] q = new float[4][];
				int[][] idx = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
				for (int k = 0; k < 4; k++) {
					float th = (float) Math.PI * idx[k][0] / lat;
					float ph = Mth.TWO_PI * idx[k][1] / lon;
					float wob = 1 + 0.09f * Mth.sin(3 * th + time * 0.25f) * Mth.cos(2 * ph + time * 0.18f);
					float nx = Mth.sin(th) * Mth.cos(ph), ny = Mth.cos(th), nz = Mth.sin(th) * Mth.sin(ph);
					q[k] = new float[]{nx * rx * wob, ny * ry * wob, nz * rz * wob, nx, ny, nz, s.getU(idx[k][1] / (float) lon), s.getV(idx[k][0] / (float) lat)};
				}
				for (int k = 0; k < 4; k++) vert(vc, pose, q[k][0], q[k][1], q[k][2], col, q[k][6], q[k][7], light, q[k][3], q[k][4], q[k][5]);
			}
		}
	}

	/** Open cylinder from y=0 to y=h (geysers), radius tapering by taper at the top. */
	static void column(PoseStack ps, VertexConsumer vc, TextureAtlasSprite s, int col, int light, float r, float h, float taper, float time) {
		PoseStack.Pose pose = ps.last();
		int seg = 12, rows = 6;
		for (int y = 0; y < rows; y++) {
			for (int i = 0; i < seg; i++) {
				float y0 = h * y / rows, y1 = h * (y + 1) / rows;
				float r0 = r * (1 - taper * y / rows) * (1 + 0.08f * Mth.sin(time * 0.4f + y)), r1 = r * (1 - taper * (y + 1) / rows) * (1 + 0.08f * Mth.sin(time * 0.4f + y + 1));
				float a0 = Mth.TWO_PI * i / seg, a1 = Mth.TWO_PI * (i + 1) / seg;
				float u0 = s.getU(i / (float) seg), u1 = s.getU((i + 1) / (float) seg), v0 = s.getV(y / (float) rows), v1 = s.getV((y + 1) / (float) rows);
				vert(vc, pose, Mth.cos(a0) * r0, y0, Mth.sin(a0) * r0, col, u0, v0, light, Mth.cos(a0), 0, Mth.sin(a0));
				vert(vc, pose, Mth.cos(a0) * r1, y1, Mth.sin(a0) * r1, col, u0, v1, light, Mth.cos(a0), 0, Mth.sin(a0));
				vert(vc, pose, Mth.cos(a1) * r1, y1, Mth.sin(a1) * r1, col, u1, v1, light, Mth.cos(a1), 0, Mth.sin(a1));
				vert(vc, pose, Mth.cos(a1) * r0, y0, Mth.sin(a1) * r0, col, u1, v0, light, Mth.cos(a1), 0, Mth.sin(a1));
			}
		}
	}

	public static class Orb extends EntityRenderer<FluidOrbEntity> {
		private final net.minecraft.client.renderer.block.BlockRenderDispatcher br;
		public Orb(EntityRendererProvider.Context ctx) { super(ctx); br = ctx.getBlockRenderDispatcher(); }

		@Override
		public void render(FluidOrbEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			boolean lava = e.lava();
			float t = e.tickCount + pt;
			palette = lava ? 1 : 0;
			if (e.mode() == FluidOrbEntity.IDLE && e.getOwner() != null) {
				// an arc of the band that circles the owner (five arcs make the full ring)
				Entity o = e.getOwner();
				Vec3 rel = o.getPosition(pt).subtract(e.getPosition(pt));
				double time = e.level().getGameTime() + pt;
				double a0 = FluidOrbEntity.ringAngle(time, e.slot());
				float h = o.getBbHeight();
				int n = 7;
				for (int i = 0; i < n; i++) {
					double a = a0 + (i - (n - 1) / 2.0) * (Math.PI * 2 / 5) / n;
					double ripple = Math.sin(a * 3 + time * 0.2) * 0.1;
					double r = 1.25 + Math.sin(a * 2 + time * 0.13) * 0.06;
					voxel(br, ps, buf, light, rel.x + Math.cos(a) * r, rel.y + h * 0.45 + ripple, rel.z + Math.sin(a) * r, 0.3f, (float) time * 2, i + (int) (e.slot() * 10));
				}
				return;
			}
			ps.pushPose();
			float r = e.size();
			Vec3 v = e.getDeltaMovement();
			float stretch = e.mode() == FluidOrbEntity.FLY ? (float) Math.min(0.6, v.length() * 0.35) : 0;
			ps.translate(0, r * 0.6, 0);
			if (stretch > 0) SpellRenderers.face(ps, v);
			palette = lava ? 1 : 0;
			{
				if (!lava) {
					LiquidCubes.clump(ps, buf, r * 1.6f, stretch, t, e.getId(), light, LiquidCubes.WATER);
					ps.popPose();
					return;
				}
				// a jiggling cluster of glass cubes, trailing out behind when it flies
				int n = 9;
				for (int i = 0; i < n; i++) {
					Vec3 d = fib(i, n);
					double wob = 1 + 0.18 * Math.sin(t * 0.3 + i * 1.7);
					double x = d.x * r * 0.55 * wob, y = d.y * r * 0.55 * wob, z = d.z * r * 0.55 * wob * (1 + stretch * 2);
					if (stretch > 0) z += (i % 3) * stretch * 0.25;
					voxel(br, ps, buf, light, x, y, z, r * (0.42f + 0.12f * (i % 3)), t * (2 + i % 4), i + e.getId());
				}
			}
			ps.popPose();
		}

		@Override
		public ResourceLocation getTextureLocation(FluidOrbEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
	}

	public static class Shape extends EntityRenderer<FluidFxEntity> {
		private final net.minecraft.client.renderer.block.BlockRenderDispatcher br;
		public Shape(EntityRendererProvider.Context ctx) { super(ctx); br = ctx.getBlockRenderDispatcher(); }

		@Override
		public boolean shouldRender(FluidFxEntity e, Frustum f, double x, double y, double z) { return true; }

		@Override
		public void render(FluidFxEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			boolean lava = e.fluid() == FluidOrbEntity.LAVA;
			palette = e.fluid();
			if (true) { water(e, pt, ps, buf, light); return; }
			int col = colour(e, lava);
			int lit = lava ? 0xF000F0 : light;
			VertexConsumer vc = buffer(buf);
			float t = e.tickCount + pt;
			float life = e.life();
			float in = Mth.clamp(t / 4f, 0, 1), out = Mth.clamp((life - t) / 5f, 0, 1);
			float k = Math.min(in, out);
			if (k <= 0) return;
			ps.pushPose();
			switch (e.kind()) {
				case FluidFxEntity.STREAM -> {
					// a jet of blobs flowing from the origin to the end point, sagging and rippling
					Vec3 end = e.vec();
					double len = end.length();
					int n = Math.max(4, (int) (len * 3.2));
					float r = e.size();
					TextureAtlasSprite s = sprite(lava, true);
					for (int i = 0; i < n; i++) {
						float f = ((i + t * 0.35f) % n) / n;
						if (f > in + 0.05f) continue;
						double sag = Math.sin(f * Math.PI) * 0.35 * len / 7;
						Vec3 at = end.scale(f).add(Math.sin(f * 9 + t * 0.5) * 0.08, -sag, Math.cos(f * 7 + t * 0.4) * 0.08);
						float rr = r * (0.75f + 0.35f * Mth.sin(f * 20 + t)) * k;
						ps.pushPose();
						ps.translate(at.x, at.y, at.z);
						blob(ps, vc, s, col, lit, rr, rr, rr * 1.4f, t + i * 3);
						ps.popPose();
					}
				}
				case FluidFxEntity.WAVE -> {
					// a curling wall of water travelling along vec
					Vec3 v = e.vec();
					ps.translate(v.x * t, 0, v.z * t);
					ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-e.getYRot()));
					float w = e.size(), h = e.height() * k;
					TextureAtlasSprite s = sprite(lava, true);
					int cols = (int) Math.max(4, w * 2);
					for (int i = 0; i < cols; i++) {
						float x = -w / 2 + w * (i + 0.5f) / cols;
						float edge = 1 - Math.abs(x) / (w / 2) * 0.55f;
						float hh = h * edge * (0.85f + 0.15f * Mth.sin(t * 0.3f + i));
						ps.pushPose();
						ps.translate(x, 0, 0);
						blob(ps, vc, s, col, lit, w / cols * 0.9f, hh * 0.55f, 0.55f, t + i * 5);
						ps.translate(0, hh * 0.75f, 0.25f);
						blob(ps, vc, s, col, lit, w / cols * 0.8f, hh * 0.3f, 0.45f, t + i * 7);
						ps.popPose();
					}
				}
				case FluidFxEntity.BUBBLE -> {
					Entity target = e.level().getEntity(e.target());
					if (target != null) {
						Vec3 off = target.getPosition(pt).subtract(e.getPosition(pt));
						ps.translate(off.x, off.y, off.z);
					}
					float r = e.size() * k;
					ps.translate(0, e.height() * 0.5f, 0);
					int bubble = lava ? col : (0x80000000 | (col & 0xFFFFFF));
					blob(ps, vc, sprite(lava, false), bubble, lit, r, r, r, t);
				}
				case FluidFxEntity.COLUMN -> {
					float grow = Mth.clamp(t / 5f, 0, 1);
					float h = e.height() * grow * out;
					column(ps, vc, sprite(lava, true), col, lit, e.size() * 0.6f, h, 0.55f, t);
					ps.translate(0, h, 0);
					blob(ps, vc, sprite(lava, false), col, lit, e.size() * 0.55f, e.size() * 0.35f, e.size() * 0.55f, t);
				}
				case FluidFxEntity.VORTEX -> {
					float r = e.size();
					TextureAtlasSprite s = sprite(lava, true);
					for (int i = 0; i < 16; i++) {
						float f = i / 16f;
						float a = t * 0.25f + f * Mth.TWO_PI * 2;
						float rr = r * (1 - f * 0.75f);
						ps.pushPose();
						ps.translate(Mth.cos(a) * rr, 0.3f + f * e.height() * 0.4f, Mth.sin(a) * rr);
						blob(ps, vc, s, col, lit, 0.45f * k * (1 - f * 0.4f), 0.3f * k, 0.45f * k, t + i * 4);
						ps.popPose();
					}
				}
				default -> {}
			}
			ps.popPose();
		}

		/** Water built from glass cubes: jets, rolling walls, shells, fountains and spirals. */
		private void water(FluidFxEntity e, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			float t = e.tickCount + pt;
			float life = e.life();
			if (e.kind() == FluidFxEntity.SPLASH) { splashCubes(e, t, life, ps, buf, light); return; }
			float in = Mth.clamp(t / 4f, 0, 1), out = Mth.clamp((life - t) / 5f, 0, 1);
			float k = Math.min(in, out);
			if (k <= 0) return;
			ps.pushPose();
			switch (e.kind()) {
				case FluidFxEntity.STREAM -> {
					Vec3 end = e.vec();
					double len = end.length();
					int n = Math.max(4, (int) (len * (palette == 0 ? 9 : 3.5)));
					for (int i = 0; i < n; i++) {
						float f = ((i + t * 0.4f) % n) / n;
						if (f > in + 0.05f) continue;
						double sag = Math.sin(f * Math.PI) * 0.35 * len / 7;
						Vec3 at = end.scale(f).add(Math.sin(f * 9 + t * 0.5) * 0.1, -sag, Math.cos(f * 7 + t * 0.4) * 0.1);
						voxel(br, ps, buf, light, at.x, at.y, at.z, e.size() * (palette == 0 ? 0.55f : 1f) * (0.8f + 0.4f * ((i * 7) % 3) / 2f) * k, t * 6, i);
					}
				}
				case FluidFxEntity.WAVE -> {
					Vec3 v = e.vec();
					ps.translate(v.x * t, 0, v.z * t);
					ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-e.getYRot()));
					float w = e.size(), h = e.height() * k;
					float cube = 0.42f;
					int cols = (int) Math.max(3, w / cube), rows = (int) Math.max(2, h / cube);
					for (int c = 0; c < cols; c++) {
						float x = -w / 2 + w * (c + 0.5f) / cols;
						float edge = 1 - Math.abs(x) / (w / 2) * 0.5f;
						int rr = Math.max(1, (int) (rows * edge * (0.85f + 0.15f * Mth.sin(t * 0.3f + c))));
						for (int r = 0; r < rr; r++) {
							float y = r * cube * 0.9f + cube / 2;
							float curl = (float) Math.pow(r / (float) rows, 2) * 0.9f;
							voxel(br, ps, buf, light, x + Mth.sin(t * 0.4f + r + c) * 0.05, y, curl, cube * (r == rr - 1 ? 0.8f : 1f), t * 2 + r * 10, c * 7 + r + (r == rr - 1 ? 5 : 0));
						}
					}
				}
				case FluidFxEntity.BUBBLE -> {
					Entity target = e.level().getEntity(e.target());
					if (target != null) {
						Vec3 off = target.getPosition(pt).subtract(e.getPosition(pt));
						ps.translate(off.x, off.y, off.z);
					}
					ps.translate(0, e.height() * 0.5f, 0);
					float r = e.size() * k;
					int n = (int) Math.max(18, r * r * 14);
					ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(t * 1.5f));
					for (int i = 0; i < n; i++) {
						Vec3 d = fib(i, n).scale(r * (1 + 0.05 * Math.sin(t * 0.25 + i)));
						voxel(br, ps, buf, light, d.x, d.y, d.z, 0.3f, t, i);
					}
				}
				case FluidFxEntity.COLUMN -> {
					float grow = Mth.clamp(t / 5f, 0, 1);
					float h = e.height() * grow * out;
					int levels = Math.max(2, (int) (h / 0.35f));
					for (int y = 0; y < levels; y++) {
						float f = y / (float) levels;
						float rad = e.size() * 0.45f * (1 - f * 0.5f);
						int ring = 6;
						for (int i = 0; i < ring; i++) {
							float a = i * Mth.TWO_PI / ring + t * 0.25f + y * 0.6f;
							voxel(br, ps, buf, light, Mth.cos(a) * rad, y * 0.35f + 0.15f, Mth.sin(a) * rad, 0.34f * (1 - f * 0.3f), t * 3, y * 5 + i);
						}
					}
					// a splash cap on top
					for (int i = 0; i < 8; i++) {
						Vec3 d = fib(i, 8).scale(e.size() * 0.5f);
						voxel(br, ps, buf, light, d.x, h + d.y * 0.6, d.z, 0.28f, t * 4, i + 3);
					}
				}
				case FluidFxEntity.VORTEX -> {
					float r = e.size();
					for (int arm = 0; arm < 3; arm++) for (int i = 0; i < 9; i++) {
						float f = i / 9f;
						float a = t * 0.25f + arm * Mth.TWO_PI / 3 + f * 4.5f;
						float rr = r * (1 - f * 0.8f);
						voxel(br, ps, buf, light, Mth.cos(a) * rr, 0.25f + f * e.height() * 0.45f, Mth.sin(a) * rr, 0.36f * k * (1 - f * 0.4f), t * 4, arm * 9 + i);
					}
				}
				default -> {}
			}
			ps.popPose();
		}

		/** Micro-cubes flying out of an impact under gravity, shrinking as they go. */
		private static void splashCubes(FluidFxEntity e, float t, float life, PoseStack ps, MultiBufferSource buf, int light) {
			VertexConsumer vc = LiquidCubes.buffer(buf);
			boolean steam = e.height() > 0;
			Vec3 bias = e.vec();
			float s = e.size();
			int n = (int) Math.max(30, 90 * s);
			float fade = Mth.clamp(1 - t / life, 0, 1);
			for (int i = 0; i < n; i++) {
				Vec3 d = fib(i, n);
				if (bias.lengthSqr() > 1e-4) d = d.scale(0.45).add(bias.normalize().scale(0.8 * (0.6 + ((i * 13) % 7) / 10.0)));
				double sp = (steam ? 0.12 : 0.09) * s * (0.6 + ((i * 37) % 10) / 12.0);
				double g = steam ? -0.002 : 0.012;
				double x = d.x * sp * t, y = d.y * sp * t + (steam ? 0 : Math.abs(d.y) * 0.04 * t) - g * t * t, z = d.z * sp * t;
				int c = steam ? (i % 3 == 0 ? 0xFFFFFF : 0xD8E6FF) : (i % 5 == 0 ? LiquidCubes.WATER_LIGHT : (i % 3 == 0 ? LiquidCubes.WATER_DEEP : LiquidCubes.WATER));
				float cs = Math.max(0.03f, s * 0.09f) * (0.6f + 0.6f * ((i * 7) % 10) / 10f) * (steam ? 1 + t / life : fade + 0.2f);
				LiquidCubes.cube(ps, vc, x, y, z, cs, c, (int) ((steam ? 150 : 210) * fade), light);
			}
		}

		@Override
		public ResourceLocation getTextureLocation(FluidFxEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
	}
}
