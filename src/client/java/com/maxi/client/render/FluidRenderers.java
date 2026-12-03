package com.maxi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Tumbling block cubes for the charge auras: blood-red voxels (blood path) and any block (other paths). */
public final class FluidRenderers {
	private FluidRenderers() {}

	static final BlockState[] BLOOD_BLOCKS = {
			Blocks.RED_STAINED_GLASS.defaultBlockState(),
			Blocks.NETHER_WART_BLOCK.defaultBlockState(),
			Blocks.RED_STAINED_GLASS.defaultBlockState(),
			Blocks.REDSTONE_BLOCK.defaultBlockState()};

	/** One small tumbling blood-red cube at x,y,z (full bright). */
	static void voxel(BlockRenderDispatcher br, PoseStack ps, MultiBufferSource buf, int light, double x, double y, double z, float size, float spin, int seed) {
		ps.pushPose();
		ps.translate(x, y, z);
		ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(spin + seed * 47));
		ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(spin * 0.7f + seed * 31));
		ps.scale(size, size, size);
		ps.translate(-0.5, -0.5, -0.5);
		br.renderSingleBlock(BLOOD_BLOCKS[Math.floorMod(seed, BLOOD_BLOCKS.length)], ps, buf, 0xF000F0, OverlayTexture.NO_OVERLAY);
		ps.popPose();
	}

	/** A tumbling cube of any block (used by the charge aura). */
	static void voxelState(BlockRenderDispatcher br, PoseStack ps, MultiBufferSource buf, BlockState s, int light, double x, double y, double z, float size, float spin, int seed) {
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
}
