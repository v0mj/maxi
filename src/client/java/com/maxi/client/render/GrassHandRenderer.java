package com.maxi.client.render;

import com.maxi.paths.nature.GrassHandEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The grass hand: a mossy arm from the ground to the palm, and five leafy fingers that curl shut. */
public class GrassHandRenderer extends EntityRenderer<GrassHandEntity> {
	private static final BlockState MOSS = Blocks.MOSS_BLOCK.defaultBlockState(), ROOT = Blocks.ROOTED_DIRT.defaultBlockState(),
			LEAF = Blocks.AZALEA_LEAVES.defaultBlockState(), BLOOM = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState(),
			GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
	private final BlockRenderDispatcher br;
	private Vec3 lastPalm;

	public GrassHandRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		br = ctx.getBlockRenderDispatcher();
	}

	@Override
	public boolean shouldRender(GrassHandEntity e, Frustum f, double x, double y, double z) { return true; }

	private void cube(PoseStack ps, MultiBufferSource buf, BlockState s, Vec3 at, float size, float yaw, float pitch, int light) {
		ps.pushPose();
		ps.translate(at.x, at.y, at.z);
		ps.mulPose(Axis.YP.rotationDegrees(yaw));
		ps.mulPose(Axis.XP.rotationDegrees(pitch));
		ps.scale(size, size, size);
		ps.translate(-0.5, -0.5, -0.5);
		br.renderSingleBlock(s, ps, buf, light, OverlayTexture.NO_OVERLAY);
		ps.popPose();
	}

	@Override
	public void render(GrassHandEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		float s = e.scale();
		float t = e.tickCount + pt;
		Vec3 base = e.getPosition(pt);
		Vec3 palm = e.palm().subtract(base);
		float curl = e.curl();

		// arm: a bending column of moss from below ground up to the palm
		Vec3 root = new Vec3(0, -0.6 * s, 0);
		Vec3 ctrl = new Vec3(palm.x * 0.2, Math.max(palm.y, 0) * 0.55, palm.z * 0.2);
		double len = palm.subtract(root).length();
		int n = Math.max(3, (int) (len / (0.32 * s)));
		for (int i = 0; i <= n; i++) {
			double f = i / (double) n;
			Vec3 p = root.scale((1 - f) * (1 - f)).add(ctrl.scale(2 * f * (1 - f))).add(palm.scale(f * f));
			float w = (float) (0.62 - 0.18 * f) * s;
			cube(ps, buf, i % 4 == 1 ? ROOT : MOSS, p, w, i * 37 + t * 0.5f, (float) Math.sin(i + t * 0.05) * 6, light);
		}

		// palm and five fingers around the palm, pointing out and up, curling inward as they close
		Vec3 up = new Vec3(0, 1, 0);
		for (int fgr = 0; fgr < 5; fgr++) {
			float a = fgr * Mth.TWO_PI / 5 + 0.3f;
			Vec3 out = new Vec3(Mth.cos(a), 0, Mth.sin(a));
			Vec3 p = palm.add(out.scale(0.42 * s)).add(0, 0.1 * s, 0);
			int segs = fgr == 0 ? 3 : 4;
			for (int k = 0; k < segs; k++) {
				// open: lean 55° outward; closed: each joint folds a bit more over the centre
				double ang = Math.toRadians(55 - curl * (40 + k * 38));
				Vec3 dir = out.scale(Math.sin(ang)).add(up.scale(Math.cos(ang)));
				p = p.add(dir.scale(0.3 * s));
				float wob = Mth.sin(t * 0.2f + fgr + k) * 3;
				cube(ps, buf, k == segs - 1 ? BLOOM : (k == 0 ? MOSS : LEAF), p, (0.3f - k * 0.035f) * s, a * Mth.RAD_TO_DEG + wob, (float) Math.toDegrees(ang), light);
			}
		}
		for (int i = 0; i < 4; i++) {
			float a = i * Mth.HALF_PI + 0.78f;
			cube(ps, buf, i % 2 == 0 ? GRASS : MOSS, palm.add(Mth.cos(a) * 0.22 * s, 0, Mth.sin(a) * 0.22 * s), 0.42f * s, a * Mth.RAD_TO_DEG, 0, light);
		}
	}

	@Override
	public ResourceLocation getTextureLocation(GrassHandEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
