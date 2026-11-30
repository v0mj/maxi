package com.maxi.client.render;

import com.maxi.fx.CageEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bone cage built from stretched bone blocks: bars shoot up one after another around the prisoner,
 * a frame and roof beams close over the top, and at the end everything sinks back into the ground.
 */
public class CageRenderer extends EntityRenderer<CageEntity> {
	private static final BlockState BONE_Y = Blocks.BONE_BLOCK.defaultBlockState();
	private static final BlockState BONE_X = BONE_Y.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
	private static final BlockState BONE_Z = BONE_Y.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
	private final BlockRenderDispatcher br;

	public CageRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		br = ctx.getBlockRenderDispatcher();
	}

	/** A stretched bone block from (x0,y0,z0) with size (sx,sy,sz). */
	private void beam(PoseStack ps, MultiBufferSource buf, BlockState s, double x, double y, double z, float sx, float sy, float sz, int light) {
		if (sx <= 0.001f || sy <= 0.001f || sz <= 0.001f) return;
		ps.pushPose();
		ps.translate(x, y, z);
		ps.scale(sx, sy, sz);
		br.renderSingleBlock(s, ps, buf, light, OverlayTexture.NO_OVERLAY);
		ps.popPose();
	}

	private static float ease(float t) {
		t = Mth.clamp(t, 0, 1);
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	@Override
	public void render(CageEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		float age = e.tickCount + pt;
		float w = e.width(), h = e.height();
		float half = w / 2;
		float sink = Mth.clamp((e.life() - age) / 10f, 0, 1);
		float bar = Math.max(0.12f, Math.min(0.2f, w * 0.09f));
		int perSide = Math.max(2, Math.round(w / 0.45f));
		ps.pushPose();
		ps.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
		ps.translate(0, -h * (1 - sink), 0);

		// vertical bars, rising one after another around the perimeter
		int idx = 0, total = perSide * 4;
		for (int side = 0; side < 4; side++) {
			for (int i = 0; i < perSide; i++) {
				float f = i / (float) perSide;
				float x, z;
				switch (side) {
					case 0 -> { x = -half + f * w; z = -half; }
					case 1 -> { x = half; z = -half + f * w; }
					case 2 -> { x = half - f * w; z = half; }
					default -> { x = -half; z = half - f * w; }
				}
				float delay = idx * 6f / total;
				float grow = ease((age - delay) / 5f);
				boolean corner = i == 0;
				float b = corner ? bar * 1.5f : bar;
				beam(ps, buf, BONE_Y, x - b / 2, 0, z - b / 2, b, h * grow, b, light);
				// knobbly joint where the bar meets the ground
				if (grow > 0.2f) beam(ps, buf, BONE_Y, x - b * 0.8f, 0, z - b * 0.8f, b * 1.6f, b * 1.2f, b * 1.6f, light);
				idx++;
			}
		}
		// top frame and roof beams slide in once the bars are up
		float close = ease((age - 7f) / 5f);
		if (close > 0) {
			float len = w * close;
			beam(ps, buf, BONE_X, -half, h - bar, -half - bar / 2, len + bar / 2, bar, bar, light);
			beam(ps, buf, BONE_X, half - len, h - bar, half - bar / 2, len + bar / 2, bar, bar, light);
			beam(ps, buf, BONE_Z, -half - bar / 2, h - bar, half - len, bar, bar, len + bar / 2, light);
			beam(ps, buf, BONE_Z, half - bar / 2, h - bar, -half, bar, bar, len + bar / 2, light);
			int roof = Math.max(1, perSide - 1);
			for (int i = 1; i <= roof; i++) {
				float x = -half + i * w / (roof + 1);
				beam(ps, buf, BONE_Z, x - bar / 2, h - bar * 0.6f, -half, bar * 0.8f, bar * 0.8f, w * close, light);
			}
			// a band halfway up holds the bars together
			beam(ps, buf, BONE_X, -half, h * 0.5f, -half - bar * 0.4f, w * close, bar * 0.7f, bar * 0.7f, light);
			beam(ps, buf, BONE_X, half - w * close, h * 0.5f, half - bar * 0.3f, w * close, bar * 0.7f, bar * 0.7f, light);
		}
		ps.popPose();
	}

	@Override
	public ResourceLocation getTextureLocation(CageEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
