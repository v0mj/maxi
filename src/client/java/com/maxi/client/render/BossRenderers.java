package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.boss.*;
import com.maxi.client.anim.ClientPoses;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class BossRenderers {
	public static final ModelLayerLocation HUMANOID = new ModelLayerLocation(Maxi.id("boss_humanoid"), "main");

	private BossRenderers() {}

	public static LayerDefinition humanoidLayer() {
		return LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0f), 64, 64);
	}

	/** Humanoid boss model: hovering legs plus the shared casting poses. */
	public static class BossModel<T extends BossBase> extends HumanoidModel<T> {
		public BossModel(ModelPart root) { super(root); }

		@Override
		public void setupAnim(T e, float limb, float limbAmt, float age, float yaw, float pitch) {
			super.setupAnim(e, limb, limbAmt, age, yaw, pitch);
			if (e.isNoGravity()) {
				rightLeg.xRot = 0.25f + Mth.sin(age * 0.08f) * 0.06f;
				leftLeg.xRot = 0.12f + Mth.sin(age * 0.08f + 1) * 0.06f;
				rightLeg.zRot = 0.04f;
				leftLeg.zRot = -0.04f;
				rightArm.zRot += 0.18f;
				leftArm.zRot -= 0.18f;
			}
			ClientPoses.applyBoss(this, e, age);
		}
	}

	/** Emissive overlay, optionally tinted (Urgrund's cracks change colour per phase). */
	static class Glow<T extends BossBase, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
		final ResourceLocation tex;
		final boolean tint;
		Glow(RenderLayerParent<T, M> p, ResourceLocation tex, boolean tint) { super(p); this.tex = tex; this.tint = tint; }

		@Override
		public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limb, float limbAmt, float pt, float age, float yaw, float pitch) {
			int c = tint && e instanceof com.maxi.boss.Urgrund u ? 0xFF000000 | u.colour() : 0xFFFFFFFF;
			float pulse = 0.75f + 0.25f * Mth.sin(age * 0.15f);
			int a = (int) (255 * pulse);
			c = (a << 24) | (c & 0xFFFFFF);
			getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.eyes(tex)), 0xF000F0, OverlayTexture.NO_OVERLAY, c);
		}
	}

	public static class Countess extends MobRenderer<BloodCountess, BossModel<BloodCountess>> {
		static final ResourceLocation TEX = Maxi.id("textures/entity/blood_countess.png");
		public Countess(EntityRendererProvider.Context ctx) {
			super(ctx, new BossModel<>(ctx.bakeLayer(HUMANOID)), 0.6f);
			addLayer(new Glow<>(this, Maxi.id("textures/entity/blood_countess_glow.png"), false));
		}
		@Override public ResourceLocation getTextureLocation(BloodCountess e) { return TEX; }
	}

	public static class Urgrund extends MobRenderer<com.maxi.boss.Urgrund, BossModel<com.maxi.boss.Urgrund>> {
		static final ResourceLocation TEX = Maxi.id("textures/entity/urgrund.png");
		private final BlockRenderDispatcher br;
		public Urgrund(EntityRendererProvider.Context ctx) {
			super(ctx, new BossModel<>(ctx.bakeLayer(HUMANOID)), 1.4f);
			br = ctx.getBlockRenderDispatcher();
			addLayer(new Glow<>(this, Maxi.id("textures/entity/urgrund_glow.png"), true));
		}
		@Override public ResourceLocation getTextureLocation(com.maxi.boss.Urgrund e) { return TEX; }
		@Override protected void scale(com.maxi.boss.Urgrund e, PoseStack ps, float pt) { ps.scale(2.6f, 2.6f, 2.6f); }

		@Override
		public void render(com.maxi.boss.Urgrund e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			super.render(e, yaw, pt, ps, buf, light);
			if (e.phase() != 0) return;
			float t = e.tickCount + pt;
			for (int i = 0; i < 7; i++) {
				double a = t * 0.04 + i * Math.PI * 2 / 7;
				ps.pushPose();
				ps.translate(Math.cos(a) * 2.6, 2.4 + Math.sin(t * 0.07 + i) * 0.8, Math.sin(a) * 2.6);
				ps.mulPose(Axis.YP.rotationDegrees(t * 4 + i * 50));
				ps.mulPose(Axis.XP.rotationDegrees(t * 3 + i * 20));
				BlockFxRenderers.block(br, i % 2 == 0 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.MAGMA_BLOCK.defaultBlockState(), ps, buf, i % 2 == 0 ? light : 0xF000F0, 0.7f);
				ps.popPose();
			}
		}
	}

	public static class King extends HumanoidMobRenderer<BoneKing, BossModel<BoneKing>> {
		static final ResourceLocation TEX = ResourceLocation.withDefaultNamespace("textures/entity/skeleton/wither_skeleton.png");
		public King(EntityRendererProvider.Context ctx) {
			super(ctx, new BossModel<>(ctx.bakeLayer(ModelLayers.WITHER_SKELETON)), 0.7f);
			addLayer(new Glow<>(this, Maxi.id("textures/entity/bone_king_eyes.png"), false));
			addLayer(new Crown(this, ctx.getBlockRenderDispatcher()));
		}
		@Override public ResourceLocation getTextureLocation(BoneKing e) { return TEX; }
	}

	/** A small crown of gold and gems on the Bone King's skull. */
	static class Crown extends RenderLayer<BoneKing, BossModel<BoneKing>> {
		final BlockRenderDispatcher br;
		Crown(RenderLayerParent<BoneKing, BossModel<BoneKing>> p, BlockRenderDispatcher br) { super(p); this.br = br; }

		@Override
		public void render(PoseStack ps, MultiBufferSource buf, int light, BoneKing e, float limb, float limbAmt, float pt, float age, float yaw, float pitch) {
			ps.pushPose();
			getParentModel().head.translateAndRotate(ps);
			for (int i = 0; i < 8; i++) {
				double a = i * Math.PI / 4;
				ps.pushPose();
				ps.translate(Math.cos(a) * 0.26, -0.56 - (i % 2 == 0 ? 0.06 : 0), Math.sin(a) * 0.26);
				ps.scale(0.11f, i % 2 == 0 ? 0.24f : 0.14f, 0.11f);
				ps.translate(-0.5, -0.5, -0.5);
				br.renderSingleBlock(Blocks.GOLD_BLOCK.defaultBlockState(), ps, buf, light, OverlayTexture.NO_OVERLAY);
				ps.popPose();
			}
			for (int i = 0; i < 4; i++) {
				double a = i * Math.PI / 2 + Math.PI / 4;
				ps.pushPose();
				ps.translate(Math.cos(a) * 0.29, -0.52, Math.sin(a) * 0.29);
				ps.scale(0.07f, 0.07f, 0.07f);
				ps.translate(-0.5, -0.5, -0.5);
				br.renderSingleBlock(Blocks.EMERALD_BLOCK.defaultBlockState(), ps, buf, 0xF000F0, OverlayTexture.NO_OVERLAY);
				ps.popPose();
			}
			ps.popPose();
		}
	}

	/** The Stone Colossus is built out of real block models, animated limb by limb. */
	public static class Colossus extends EntityRenderer<StoneColossus> {
		private static final BlockState DEEP = Blocks.COBBLED_DEEPSLATE.defaultBlockState(), STONE = Blocks.STONE.defaultBlockState(),
				MOSS = Blocks.MOSSY_COBBLESTONE.defaultBlockState(), TUFF = Blocks.TUFF.defaultBlockState(), HEAD = Blocks.POLISHED_BLACKSTONE.defaultBlockState(),
				EYE = Blocks.OCHRE_FROGLIGHT.defaultBlockState(), DIRT = Blocks.ROOTED_DIRT.defaultBlockState();
		private final BlockRenderDispatcher br;

		public Colossus(EntityRendererProvider.Context ctx) { super(ctx); br = ctx.getBlockRenderDispatcher(); shadowRadius = 1.6f; }

		private void cube(PoseStack ps, MultiBufferSource buf, BlockState s, double x, double y, double z, float sc, int light, int overlay) {
			ps.pushPose();
			ps.translate(x, y, z);
			ps.scale(sc, sc, sc);
			ps.translate(-0.5, -0.5, -0.5);
			br.renderSingleBlock(s, ps, buf, light, overlay);
			ps.popPose();
		}

		static float key(float p, float... tv) {
			if (p <= tv[0]) return tv[1];
			for (int i = 2; i < tv.length; i += 2) if (p <= tv[i]) {
				float t = (p - tv[i - 2]) / (tv[i] - tv[i - 2]);
				t = t * t * (3 - 2 * t);
				return Mth.lerp(t, tv[i - 1], tv[i + 1]);
			}
			return tv[tv.length - 1];
		}

		@Override
		public void render(StoneColossus e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			int ov = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(e.hurtTime > 0 || e.deathTime > 0));
			float body = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
			float head = Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) - body;
			float walk = e.walkAnimation.position(pt), spd = Math.min(1, e.walkAnimation.speed(pt));
			float swing = Mth.cos(walk * 0.45f) * 28 * spd;
			float t = e.tickCount + pt;
			float rArm = -swing, lArm = swing, lean = 0;
			int anim = e.anim();
			float ap = (e.animAge() + pt) / 22f;
			if (anim != 0 && ap <= 1) {
				switch (anim) {
					case StoneColossus.SLAM -> { float a = key(ap, 0, 0, 0.5f, -175, 0.62f, -40, 1, -20); rArm = a; lArm = a; lean = key(ap, 0.5f, -8, 0.62f, 22, 1, 6); }
					case StoneColossus.THROW -> { rArm = key(ap, 0, 0, 0.45f, -165, 0.58f, -70, 1, -30); lArm = key(ap, 0.45f, 20, 1, 0); lean = key(ap, 0.45f, -6, 0.58f, 12, 1, 0); }
					case StoneColossus.SPIKES -> { float a = key(ap, 0, 0, 0.35f, -120, 0.5f, -15, 1, -10); rArm = a; lArm = a; lean = key(ap, 0.35f, -5, 0.5f, 28, 1, 8); }
					default -> {}
				}
			}
			ps.pushPose();
			ps.mulPose(Axis.YP.rotationDegrees(-body));
			if (e.deathTime > 0) {
				float d = Math.min(1, (e.deathTime + pt) / 20f);
				ps.translate(0, -d * 1.2, 0);
				ps.mulPose(Axis.XP.rotationDegrees(d * 70));
			}
			float bob = Mth.sin(t * 0.08f) * 0.04f + Math.abs(Mth.sin(walk * 0.45f)) * 0.08f * spd;
			// legs
			for (int side = -1; side <= 1; side += 2) {
				ps.pushPose();
				ps.translate(0.58 * side, 1.8, 0);
				ps.mulPose(Axis.XP.rotationDegrees(side * swing));
				cube(ps, buf, DEEP, 0, -0.45, 0, 0.92f, light, ov);
				cube(ps, buf, TUFF, 0, -1.35, 0.05, 0.95f, light, ov);
				ps.popPose();
			}
			// torso
			ps.pushPose();
			ps.translate(0, 1.8 + bob, 0);
			ps.mulPose(Axis.XP.rotationDegrees(lean));
			BlockState[] mix = {DEEP, STONE, MOSS, DEEP, TUFF, STONE};
			int i = 0;
			for (double y : new double[]{0.45, 1.25})
				for (double x : new double[]{-0.78, 0, 0.78}) cube(ps, buf, mix[i++ % mix.length], x, y, 0, 0.86f, light, ov);
			cube(ps, buf, DIRT, 0, 0.85, -0.45, 0.8f, light, ov);
			cube(ps, buf, MOSS, -0.5, 1.6, -0.3, 0.55f, light, ov);
			// head
			ps.pushPose();
			ps.translate(0, 2.0, 0.15);
			ps.mulPose(Axis.YP.rotationDegrees(-Mth.clamp(head, -50, 50)));
			cube(ps, buf, HEAD, 0, 0, 0, 0.78f, light, ov);
			cube(ps, buf, EYE, -0.17, 0.05, 0.4, 0.13f, 0xF000F0, OverlayTexture.NO_OVERLAY);
			cube(ps, buf, EYE, 0.17, 0.05, 0.4, 0.13f, 0xF000F0, OverlayTexture.NO_OVERLAY);
			ps.popPose();
			// arms
			for (int side = -1; side <= 1; side += 2) {
				ps.pushPose();
				ps.translate(1.38 * side, 1.5, 0);
				ps.mulPose(Axis.XP.rotationDegrees(side < 0 ? lArm : rArm));
				ps.mulPose(Axis.ZP.rotationDegrees(side * 6));
				cube(ps, buf, STONE, 0, -0.35, 0, 0.72f, light, ov);
				cube(ps, buf, DEEP, 0, -1.05, 0, 0.74f, light, ov);
				cube(ps, buf, MOSS, 0, -1.85, 0.05, 0.92f, light, ov);
				ps.popPose();
			}
			// floating rubble
			for (int k = 0; k < 4; k++) {
				double a = t * 0.05 + k * Math.PI / 2;
				ps.pushPose();
				ps.translate(Math.cos(a) * 1.9, 1.6 + Math.sin(t * 0.1 + k) * 0.25, Math.sin(a) * 1.2);
				ps.mulPose(Axis.YP.rotationDegrees(t * 5 + k * 40));
				cube(ps, buf, k % 2 == 0 ? DEEP : DIRT, 0, 0, 0, 0.3f, light, ov);
				ps.popPose();
			}
			ps.popPose();
			ps.popPose();
			super.render(e, yaw, pt, ps, buf, light);
		}

		@Override
		public ResourceLocation getTextureLocation(StoneColossus e) { return TextureAtlas.LOCATION_BLOCKS; }
	}
}
