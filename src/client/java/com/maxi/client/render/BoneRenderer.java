package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.bone.BoneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.SkullModelBase;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import java.util.Map;

/**
 * Draws every BoneEntity from its vanilla-style Blockbench model (geo/bone_<model>.geo.json) with the bone block's side
 * and top textures, lit by the world like any block. Pillars and wall pieces burst up out of the ground and sink back at
 * the end; a javelin flies point first, steady; the sentinel wears a vanilla skeleton skull, drawn by the skull renderer.
 */
public class BoneRenderer extends GeoEntityRenderer<BoneEntity> {
	private BonePasses.Pass pass = BonePasses.Pass.SIDE;
	/** Painted models (tools/gen_bone_painted.js): drawn once with their texture, then once with their glow mask. */
	static final java.util.Set<String> PAINTED = java.util.Set.of("pillar", "javelin");
	private boolean glowPass;
	private String painted;
	private final Map<SkullBlock.Type, SkullModelBase> skulls;

	public BoneRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<BoneEntity>() {
			private String file(BoneEntity e) { return "bone_" + BoneEntity.MODEL[Mth.clamp(e.kind(), 0, BoneEntity.MODEL.length - 1)]; }
			@Override public ResourceLocation getModelResource(BoneEntity e) { return Maxi.id("geo/" + file(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(BoneEntity e) { return BonePasses.SIDE; }
			@Override public ResourceLocation getAnimationResource(BoneEntity e) { return Maxi.id("animations/" + file(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
		this.skulls = SkullBlockRenderer.createSkullRenderers(ctx.getModelSet());
	}

	@Override
	public void render(BoneEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		// your own spear right after it leaves the hand would fill your view in first person
		var mc = net.minecraft.client.Minecraft.getInstance();
		if (e.kind() == BoneEntity.JAVELIN && e.tickCount < 2 && e.ownerId() == (mc.player == null ? -1 : mc.player.getId()) && mc.options.getCameraType().isFirstPerson()) return;
		// the ripped skeleton is a plain vanilla skeleton: one pass with its own texture
		if (e.kind() == BoneEntity.RIP) { pass = BonePasses.Pass.SIDE; super.render(e, yaw, pt, ps, buf, light); return; }
		String m = BoneEntity.MODEL[Mth.clamp(e.kind(), 0, BoneEntity.MODEL.length - 1)];
		if (PAINTED.contains(m)) {
			painted = m;
			glowPass = false;
			super.render(e, yaw, pt, ps, buf, light);
			glowPass = true;
			super.render(e, yaw, pt, ps, buf, light);
			glowPass = false;
			painted = null;
			return;
		}
		for (BonePasses.Pass p : BonePasses.Pass.values()) {
			pass = p;
			super.render(e, yaw, pt, ps, buf, light);
		}
		pass = BonePasses.Pass.SIDE;
		if (e.kind() == BoneEntity.SENTINEL) skull(e, pt, ps, buf, light);
	}

	/** A vanilla skeleton skull on top of the sentinel's column, turned toward what it shoots at. */
	private void skull(BoneEntity e, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		SkullModelBase model = skulls.get(SkullBlock.Types.SKELETON);
		if (model == null) return;
		ps.pushPose();
		ps.translate(0, offsetY(e, pt) + 31 / 16f, 0);
		RenderType rt = SkullBlockRenderer.getRenderType(SkullBlock.Types.SKELETON, null);
		ps.translate(-0.5, 0, -0.5); // renderSkull draws the skull of a block at (0..1, 0, 0..1)
		SkullBlockRenderer.renderSkull(null, 180 - Mth.rotLerp(pt, e.yRotO, e.getYRot()), 0, ps, buf, light, model, rt);
		ps.popPose();
	}

	@Override
	public RenderType getRenderType(BoneEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		if (painted != null) return glowPass ? BoneMaterials.spectral(BoneMaterials.glow(painted)) : BoneMaterials.solid(BoneMaterials.tex(painted));
		return e.kind() == BoneEntity.RIP ? RenderType.entityCutoutNoCull(SKELETON) : BonePasses.type(pass);
	}

	/** Glow pass: vertex alpha is the spectral shader's life, so the runes burn out as the piece sinks away. */
	@Override
	public software.bernie.geckolib.util.Color getRenderColor(BoneEntity e, float pt, int light) {
		if (!glowPass) return super.getRenderColor(e, pt, light);
		float life = Mth.clamp((e.life() - e.tickCount - pt) / 10f, 0, 1);
		return software.bernie.geckolib.util.Color.ofARGB((int) (life * 255), 255, 255, 255);
	}

	static final ResourceLocation SKELETON = ResourceLocation.withDefaultNamespace("textures/entity/skeleton/skeleton.png");

	/** Ease out with a little overshoot (back). */
	static float back(float u) {
		float c1 = 1.8f, c3 = c1 + 1, v = u - 1;
		return 1 + c3 * v * v * v + c1 * v * v;
	}

	/** How far below its place a growing piece is drawn: up out of the ground over 4 ticks, back down over its last 8. */
	static float offsetY(BoneEntity e, float pt) {
		float t = e.tickCount + pt, life = e.life(), s = e.size();
		return switch (e.kind()) {
			case BoneEntity.PILLAR, BoneEntity.WALL -> {
				float up = back(Mth.clamp(t / 4f, 0, 1)), down = Mth.clamp((life - t) / 8f, 0, 1);
				yield -(1 - up) * 2.8f * s - (1 - down) * 2.4f * s;
			}
			case BoneEntity.SENTINEL, BoneEntity.PRISON -> -(1 - Mth.clamp((life - t) / 10f, 0, 1)) * 2.2f;
			default -> 0;
		};
	}

	/**
	 * GeckoLib turns only living entities by their yaw (for anything else it passes 0), so every bone piece is turned by
	 * its own synced yaw here: wall pieces along their arc, the sentinel and the ripped skeleton toward you, and javelins
	 * also by their pitch, so they fly point first where they were thrown.
	 */
	@Override
	protected void applyRotations(BoneEntity e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		super.applyRotations(e, ps, age, yaw, pt, nativeScale);
		ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		if (e.kind() == BoneEntity.JAVELIN) ps.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(pt, e.xRotO, e.getXRot())));
	}

	@Override
	public void preRender(PoseStack ps, BoneEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		if (e.kind() != BoneEntity.RIP && painted == null) BonePasses.showOnly(model, pass);
		float s = e.size();
		ps.translate(0, offsetY(e, pt), 0);
		switch (e.kind()) {
			case BoneEntity.PILLAR, BoneEntity.RIP -> ps.scale(s, s, s);
			case BoneEntity.PRISON -> {
				// fitted to the caged mob: 1 block wide inside and 2 high at scale 1
				float hs = s, vs = Math.max(1, s * 0.9f);
				if (e.target() instanceof net.minecraft.world.entity.LivingEntity t) {
					hs = Math.max(0.8f, (t.getBbWidth() / 2 + 0.22f) / 0.56f);
					vs = Math.max(0.7f, (t.getBbHeight() + 0.25f) / 2f);
				}
				ps.scale(hs, vs, hs);
			}
			case BoneEntity.JAVELIN -> ps.scale(s, s, s);
			default -> {}
		}
	}
}
