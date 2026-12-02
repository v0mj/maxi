package com.maxi.client.render;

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
}
