package com.maxi.client.render;

import com.maxi.fx.TetherEntity;
import com.maxi.paths.SpellProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Model renderers for flying spells (blood spear, soul skull) and blood chains. */
public final class SpellRenderers {
	private SpellRenderers() {}

	/** Turns the pose so the model's -Z axis points along dir. */
	static void face(PoseStack ps, Vec3 dir) {
		double h = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
		float yaw = (float) Math.toDegrees(Math.atan2(dir.x, dir.z));
		float pitch = (float) Math.toDegrees(Math.atan2(dir.y, h));
		ps.mulPose(Axis.YP.rotationDegrees(yaw + 180));
		ps.mulPose(Axis.XP.rotationDegrees(pitch));
	}

	public static class Projectile extends EntityRenderer<SpellProjectile> {
		public Projectile(EntityRendererProvider.Context ctx) { super(ctx); FxModels.bake(ctx); }

		@Override
		public void render(SpellProjectile e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			Vec3 v = e.getDeltaMovement();
			float t = e.tickCount + pt;
			Entity owner = e.getOwner();
			if (e.mode() != SpellProjectile.FLY) {
				if (owner == null) return;
				ps.pushPose();
				if (e.mode() == SpellProjectile.IDLE) {
					Vec3 base = e.getPosition(pt);
					Vec3 want = SpellProjectile.fanPos(owner.getPosition(pt), Mth.rotLerp(pt, owner.yRotO, owner.getYRot()), owner.getBbHeight(), e.level().getGameTime() + pt, e.slot());
					Vec3 off = want.subtract(base);
					if (off.lengthSqr() < 4) ps.translate(off.x, off.y, off.z);
				}
				ps.translate(0, 0.2, 0);
				if (e.kind() == SpellProjectile.BLOOD_LANCE) {
					// idle spears stand point-up and turn slowly; charging ones swing to aim
					face(ps, e.mode() == SpellProjectile.IDLE ? new Vec3(0, 1, 0.0001) : owner.getViewVector(pt));
					ps.mulPose(Axis.ZP.rotationDegrees(t * (e.mode() == SpellProjectile.IDLE ? 2 : 12)));
					FxModels.render(FxModels.Kind.SPEAR, ps, buf, 0xF000F0, e.mode() == SpellProjectile.IDLE ? 0.55f : 1.0f, 255);
				} else {
					face(ps, e.mode() == SpellProjectile.IDLE ? owner.getViewVector(pt).multiply(1, 0, 1) : owner.getViewVector(pt));
					ps.translate(0, Mth.sin(t * 0.2f) * 0.03, 0);
					FxModels.render(FxModels.Kind.SKULL, ps, buf, 0xF000F0, e.mode() == SpellProjectile.IDLE ? 0.5f : 0.85f, 255);
				}
				ps.popPose();
				return;
			}
			if (v.lengthSqr() < 1e-6) return;
			ps.pushPose();
			ps.translate(0, 0.2, 0);
			face(ps, v);
			if (e.kind() == SpellProjectile.THORN) {
				var br = net.minecraft.client.Minecraft.getInstance().getBlockRenderer();
				ps.pushPose();
				ps.scale(0.09f, 0.09f, 0.75f);
				ps.translate(-0.5, -0.5, -0.5);
				br.renderSingleBlock(net.minecraft.world.level.block.Blocks.DARK_OAK_LOG.defaultBlockState(), ps, buf, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
				ps.popPose();
				ps.pushPose();
				ps.translate(0, 0, -0.4);
				ps.scale(0.05f, 0.05f, 0.18f);
				ps.translate(-0.5, -0.5, -0.5);
				br.renderSingleBlock(net.minecraft.world.level.block.Blocks.AZALEA_LEAVES.defaultBlockState(), ps, buf, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
				ps.popPose();
				ps.popPose();
				return;
			}
			if (e.kind() == SpellProjectile.BLOOD_LANCE) {
				ps.mulPose(Axis.ZP.rotationDegrees(t * 25));
				FxModels.render(FxModels.Kind.SPEAR, ps, buf, 0xF000F0, 1.1f, 255);
			} else {
				ps.translate(0, Mth.sin(t * 0.6f) * 0.04, 0);
				FxModels.render(FxModels.Kind.SKULL, ps, buf, 0xF000F0, 0.85f, 255);
			}
			ps.popPose();
		}

		@Override
		public ResourceLocation getTextureLocation(SpellProjectile e) { return TextureAtlas.LOCATION_BLOCKS; }
	}

	/** Blood Bind: a chain of blood links from the caster to the bound target, shooting out at the start. */
	public static class Tether extends EntityRenderer<TetherEntity> {
		public Tether(EntityRendererProvider.Context ctx) { super(ctx); FxModels.bake(ctx); }

		@Override
		public boolean shouldRender(TetherEntity e, Frustum f, double x, double y, double z) { return true; }

		@Override
		public void render(TetherEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			Entity a = e.level().getEntity(e.from()), b = e.level().getEntity(e.to());
			if (a == null || b == null) return;
			Vec3 origin = e.getPosition(pt);
			Vec3 start = a.getPosition(pt).add(0, a.getBbHeight() * 0.6, 0).subtract(origin);
			Vec3 end = b.getPosition(pt).add(0, b.getBbHeight() * 0.5, 0).subtract(origin);
			Vec3 d = end.subtract(start);
			double len = d.length();
			if (len < 0.3) return;
			float t = e.tickCount + pt;
			float reach = Math.min(1f, t / 5f);
			float fade = Math.min(1f, (e.life() - t) / 6f);
			if (fade <= 0) return;
			double step = 0.42;
			int n = (int) (len * reach / step);
			Vec3 dir = d.normalize();
			for (int i = 0; i < n; i++) {
				double s = (i + 0.5) * step;
				double sag = Math.sin(s / len * Math.PI) * 0.25 * (1 - reach * 0.5) + Math.sin(t * 0.3 + i * 0.8) * 0.04;
				Vec3 at = start.add(dir.scale(s)).add(0, -sag, 0);
				ps.pushPose();
				ps.translate(at.x, at.y, at.z);
				face(ps, dir);
				ps.mulPose(Axis.ZP.rotationDegrees(i % 2 == 0 ? 0 : 90));
				FxModels.render(FxModels.Kind.CHAIN, ps, buf, light, 0.85f, (int) (230 * fade));
				ps.popPose();
			}
		}

		@Override
		public ResourceLocation getTextureLocation(TetherEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
	}
}
