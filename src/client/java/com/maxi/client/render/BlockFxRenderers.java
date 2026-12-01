package com.maxi.client.render;

import com.maxi.fx.FxBlockEntity;
import com.maxi.paths.earth.FlyingBlockEntity;
import com.maxi.paths.earth.MeteorEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Renderers that draw real block models: flying terrain, eruptions, and the meteor. */
public final class BlockFxRenderers {
	private BlockFxRenderers() {}

	static void block(BlockRenderDispatcher br, BlockState s, PoseStack ps, MultiBufferSource buf, int light, float scale) {
		ps.pushPose();
		ps.scale(scale, scale, scale);
		ps.translate(-0.5, -0.5, -0.5);
		br.renderSingleBlock(s, ps, buf, light, OverlayTexture.NO_OVERLAY);
		ps.popPose();
	}

	public static class Flying extends EntityRenderer<FlyingBlockEntity> {
		private final BlockRenderDispatcher br;
		public Flying(EntityRendererProvider.Context ctx) { super(ctx); br = ctx.getBlockRenderDispatcher(); shadowRadius = 0.3f; }

		@Override
		public void render(FlyingBlockEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			float size = e.size();
			ps.pushPose();
			Vec3 base = new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
			if (e.mode() == FlyingBlockEntity.ORBIT) {
				Entity owner = e.level().getEntity(e.ownerId());
				if (owner != null) {
					Vec3 want = FlyingBlockEntity.orbitPos(owner.getPosition(pt), Mth.rotLerp(pt, owner.yRotO, owner.getYRot()), owner.getBbHeight(), e.level().getGameTime() + pt, e.slot()).subtract(0, size / 2, 0);
					Vec3 off = want.subtract(base);
					if (off.lengthSqr() < 9) ps.translate(off.x, off.y, off.z);
				}
			}
			ps.translate(0, size / 2, 0);
			float t = e.tickCount + pt;
			float spin = e.mode() == FlyingBlockEntity.FLYING || e.mode() == FlyingBlockEntity.SWALLOW ? t * 22 : t * 1.2f;
			ps.mulPose(Axis.YP.rotationDegrees(spin + e.getId() * 37));
			ps.mulPose(Axis.XP.rotationDegrees(spin * 0.7f + e.getId() * 11));
			BlockState s = e.magma() ? Blocks.MAGMA_BLOCK.defaultBlockState() : e.state();
			block(br, s, ps, buf, e.magma() ? 0xF000F0 : light, size);
			ps.popPose();
			super.render(e, yaw, pt, ps, buf, light);
		}

		@Override
		public ResourceLocation getTextureLocation(FlyingBlockEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
	}

	public static class Fx extends EntityRenderer<FxBlockEntity> {
		private final BlockRenderDispatcher br;
		public Fx(EntityRendererProvider.Context ctx) { super(ctx); br = ctx.getBlockRenderDispatcher(); FxModels.bake(ctx); }

		@Override
		public void render(FxBlockEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			float age = e.tickCount + pt;
			int life = e.life();
			float sc = e.scale();
			float rise = Mth.clamp(age / 4f, 0, 1);
			rise = 1 - (1 - rise) * (1 - rise);
			float sink = Mth.clamp((life - age) / 7f, 0, 1);
			float k = Math.min(rise, sink);
			if (e.model() == FxBlockEntity.BUMP) {
				// a smooth hop: up and back down exactly into the block's own cell
				float p = Mth.clamp(age / Math.max(1, life - 1), 0, 1);
				float y = (float) Math.sin(p * Math.PI) * e.height();
				ps.pushPose();
				ps.translate(-0.5, y, -0.5);
				br.renderSingleBlock(e.state(), ps, buf, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
				ps.popPose();
				return;
			}
			if (e.model() == FxBlockEntity.CRESCENT) {
				// blood crescent: sweeps right to left in front of the caster and fades
				float p = Mth.clamp(age / life, 0, 1);
				ps.pushPose();
				ps.mulPose(Axis.YP.rotationDegrees(180 - e.getYRot() + Mth.lerp(p, 55, -55)));
				ps.mulPose(Axis.ZP.rotationDegrees(-18));
				FxModels.render(FxModels.Kind.CRESCENT, ps, buf, 0xF000F0, 1.3f + p * 0.5f, (int) (255 * (1 - p * p)));
				ps.popPose();
				return;
			}
			if (e.model() == FxBlockEntity.SPIKE) {
				spike(e, ps, buf, light, k);
				return;
			}
			if (e.model() != FxBlockEntity.BLOCK) {
				FxModels.Kind kind = switch (e.model()) { case FxBlockEntity.SLAB -> FxModels.Kind.SLAB; case FxBlockEntity.BONE -> FxModels.Kind.BONE; default -> FxModels.Kind.SPIKE; };
				ps.pushPose();
				// burst up out of the ground, sink back at the end
				ps.translate(0, -kind.height * sc * (1 - k), 0);
				ps.mulPose(Axis.YP.rotationDegrees(e.getYRot()));
				if (kind != FxModels.Kind.BONE) {
					float tilt = ((e.getId() * 53) % 20) - 10;
					ps.mulPose(Axis.XP.rotationDegrees(tilt * 0.6f));
				}
				FxModels.render(kind, ps, buf, light, sc, (int) (255 * Math.min(1, k * 1.5f)));
				ps.popPose();
				return;
			}
			float bottom = -sc + (e.height()) * k;
			ps.pushPose();
			ps.translate(0, bottom + sc / 2, 0);
			ps.mulPose(Axis.YP.rotationDegrees(e.getYRot()));
			float tilt = ((e.getId() * 53) % 30) - 15;
			ps.mulPose(Axis.XP.rotationDegrees(tilt * 0.6f));
			ps.mulPose(Axis.ZP.rotationDegrees(tilt * 0.4f));
			block(br, e.state(), ps, buf, e.glow() ? 0xF000F0 : light, sc);
			ps.popPose();
		}

		/**
		 * A spike built from stretched copies of the ground block's model: thick base, thinning to a
		 * point, each segment a little offset and twisted so it is never a perfect straight line.
		 */
		private void spike(FxBlockEntity e, PoseStack ps, MultiBufferSource buf, int light, float k) {
			java.util.Random r = new java.util.Random(e.getId() * 341873128712L);
			float h = e.height(), w = e.scale();
			int n = 7;
			float segH = h / n;
			ps.pushPose();
			ps.translate(0, -h * (1 - k), 0);
			ps.mulPose(Axis.YP.rotationDegrees(e.getYRot()));
			// the whole spike leans a little
			ps.mulPose(Axis.XP.rotationDegrees((r.nextFloat() - 0.5f) * 14));
			ps.mulPose(Axis.ZP.rotationDegrees((r.nextFloat() - 0.5f) * 14));
			float x = 0, z = 0;
			for (int i = 0; i < n; i++) {
				float t = i / (float) n;
				float width = w * (1 - t * 0.9f) + 0.03f;
				x += (r.nextFloat() - 0.5f) * 0.09f * w;
				z += (r.nextFloat() - 0.5f) * 0.09f * w;
				ps.pushPose();
				ps.translate(x, i * segH, z);
				ps.mulPose(Axis.YP.rotationDegrees(r.nextFloat() * 90));
				ps.mulPose(Axis.XP.rotationDegrees((r.nextFloat() - 0.5f) * 8));
				ps.scale(width, segH * 1.25f, width);
				ps.translate(-0.5, 0, -0.5);
				br.renderSingleBlock(e.state(), ps, buf, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
				ps.popPose();
			}
			ps.popPose();
		}

		@Override
		public ResourceLocation getTextureLocation(FxBlockEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
	}

	public static class Meteor extends EntityRenderer<MeteorEntity> {
		private static final BlockState[] MIX = {Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState(), Blocks.COBBLED_DEEPSLATE.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.STONE.defaultBlockState()};
		private final BlockRenderDispatcher br;
		public Meteor(EntityRendererProvider.Context ctx) { super(ctx); br = ctx.getBlockRenderDispatcher(); }

		@Override
		public void render(MeteorEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			float t = e.tickCount + pt;
			ps.pushPose();
			ps.translate(0, 1.5, 0);
			ps.mulPose(Axis.YP.rotationDegrees(t * 9));
			ps.mulPose(Axis.XP.rotationDegrees(t * 6));
			ps.translate(0, -1.6, 0);
			FxModels.render(FxModels.Kind.METEOR, ps, buf, 0xF000F0, 1.7f, 255);
			ps.popPose();
		}

		@Override
		public boolean shouldRender(MeteorEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) { return true; }

		@Override
		public ResourceLocation getTextureLocation(MeteorEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
	}

	@SuppressWarnings("unused")
	private static Minecraft mc() { return Minecraft.getInstance(); }
}
