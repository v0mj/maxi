package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.nature.GroveEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Draws every druid effect from its Blockbench model, sinks it back into the ground at the end of its life and gives
 * the living ones a spring-green point light. Every kind is painted (PAINTED, docs/life-style.md): its own texture, then
 * its sap glow mask and the same mask into Veil's bloom (LifeMaterials).
 */
public class GroveRenderer extends GeoEntityRenderer<GroveEntity> {
	/** Texture name per kind (textures/entity/life/<name>.png and _glow.png). */
	static final java.util.Map<Integer, String> PAINTED = java.util.Map.ofEntries(
			java.util.Map.entry(GroveEntity.SEED, "orb"), java.util.Map.entry(GroveEntity.FRUIT, "orb"),
			java.util.Map.entry(GroveEntity.THORNS, "thorns"), java.util.Map.entry(GroveEntity.ROOTS, "roots"),
			java.util.Map.entry(GroveEntity.TREE, "tree"), java.util.Map.entry(GroveEntity.WALL, "wall"),
			java.util.Map.entry(GroveEntity.BLOSSOM, "blossom"), java.util.Map.entry(GroveEntity.GIANT, "giant"),
			java.util.Map.entry(GroveEntity.GROVE, "circle"), java.util.Map.entry(GroveEntity.SPRING, "circle"),
			java.util.Map.entry(GroveEntity.COCOON, "cocoon"));
	private static final int SOLID = 0, SAP = 1, SAP_BLOOM = 2;
	/** The pass being drawn. */
	private int paintPass = SOLID;

	static String painted(GroveEntity e) { return PAINTED.getOrDefault(e.kind(), "orb"); }

	/**
	 * Sap fill-in per kind, roughly the grow clip: {start tick, ticks to full}. The tree fills from its heart over its
	 * 1.6 s grow, small pieces almost at once, circle and cocoon over 15 ticks / from the start.
	 */
	static float sapIn(GroveEntity e, float pt) {
		float t = e.tickCount + pt;
		float[] in = switch (e.kind()) {
			case GroveEntity.TREE -> new float[]{6, 26};
			case GroveEntity.GIANT -> new float[]{4, 18};
			case GroveEntity.WALL -> new float[]{2, 14};
			case GroveEntity.ROOTS, GroveEntity.BLOSSOM -> new float[]{0, 8};
			case GroveEntity.GROVE, GroveEntity.SPRING -> new float[]{0, 15};
			case GroveEntity.COCOON -> new float[]{0, 1};
			default -> new float[]{0, 5}; // orb, fruit, thorns
		};
		return Mth.clamp((t - in[0]) / in[1], 0, 1);
	}

	public GroveRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<GroveEntity>() {
			@Override public ResourceLocation getModelResource(GroveEntity e) { return Maxi.id("geo/" + GroveEntity.MODELS[e.kind()] + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(GroveEntity e) { return LifeMaterials.tex(painted(e)); }
			@Override public ResourceLocation getAnimationResource(GroveEntity e) { return Maxi.id("animations/" + GroveEntity.MODELS[e.kind()] + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	/** grove_circle: 1 / the X/Z stretch of this frame, undone on the tuft* bones so grass and flowers keep their shape. */
	private float tuftUnstretch = 1f;

	/**
	 * GeckoLib applies the clip (handleAnimations in actuallyRender) after preRender and before the bones are drawn, so
	 * here the tuft bones already carry their animated scale (grow 0 -> 1.2 -> 1): multiply it by the unstretch for this
	 * bone's draw, then put the animated value back.
	 */
	@Override
	public void renderRecursively(PoseStack ps, GroveEntity e, software.bernie.geckolib.cache.object.GeoBone bone, RenderType rt, MultiBufferSource buf,
	                              VertexConsumer vc, boolean isReRender, float pt, int light, int overlay, int colour) {
		if (tuftUnstretch == 1f || !bone.getName().startsWith("tuft")) {
			super.renderRecursively(ps, e, bone, rt, buf, vc, isReRender, pt, light, overlay, colour);
			return;
		}
		float sx = bone.getScaleX(), sz = bone.getScaleZ();
		bone.setScaleX(sx * tuftUnstretch);
		bone.setScaleZ(sz * tuftUnstretch);
		super.renderRecursively(ps, e, bone, rt, buf, vc, isReRender, pt, light, overlay, colour);
		bone.setScaleX(sx);
		bone.setScaleZ(sz);
	}

	/** Per hand: lean angle about X and Z and their velocities (a damped spring driven by the hand's motion). */
	private static final java.util.Map<Integer, float[]> SPRING = new java.util.HashMap<>();
	private static long lastFrame;

	static void stepSpring(GroveEntity e, float pt) {
		float[] sp = SPRING.computeIfAbsent(e.getId(), id -> new float[4]);
		long now = net.minecraft.Util.getMillis();
		float dt = lastFrame == 0 ? 0.016f : Math.min(0.05f, Math.max(0.001f, (now - lastFrame) / 1000f));
		lastFrame = now;
		// lean against the motion, like a stalk dragged through the air
		double vx = e.getX() - e.xo, vz = e.getZ() - e.zo;
		float tx = Mth.clamp((float) (vz * 90), -28, 28), tz = Mth.clamp((float) (-vx * 90), -28, 28);
		for (int i = 0; i < 2; i++) {
			float target = i == 0 ? tx : tz;
			sp[2 + i] += ((target - sp[i]) * 60f - sp[2 + i] * 7f) * dt;
			sp[i] += sp[2 + i] * dt;
		}
	}

	@Override
	public void render(GroveEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		if (e.kind() == GroveEntity.COCOON) stepSpring(e, pt);
		if (e.kind() == GroveEntity.COCOON && e.tickCount < 2) SPRING.keySet().removeIf(id -> e.level().getEntity(id) == null);
		// living wood and leaves carry a little light of their own, so they never vanish into the dark
		int lit = e.kind() == GroveEntity.COCOON ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT
				: net.minecraft.client.renderer.LightTexture.pack(Math.max(net.minecraft.client.renderer.LightTexture.block(light), 11), Math.max(net.minecraft.client.renderer.LightTexture.sky(light), 11));
		// entities never draw in a GUI, so the bloom pass always runs
		for (int p = SOLID; p <= SAP_BLOOM; p++) {
			paintPass = p;
			super.render(e, yaw, pt, ps, buf, lit);
		}
		paintPass = SOLID;
		float r = switch (e.kind()) {
			case GroveEntity.TREE -> 7; case GroveEntity.GROVE, GroveEntity.SPRING -> 4 + e.size(); case GroveEntity.BLOSSOM -> 6;
			case GroveEntity.SEED, GroveEntity.FRUIT -> 3; case GroveEntity.COCOON -> 6; default -> 0;
		};
		// spring green (docs/life-style.md)
		if (r > 0) HolyFxClient.lasting(e.getId(), e.getPosition(pt).add(0, e.kind() == GroveEntity.TREE ? 3 : 1, 0), r, 1.2f * life(e, pt), 0.55f, 1f, 0.5f);
	}

	/** GeckoLib turns only living entities by their yaw; face every grove effect the way it was cast (the thorn wall lies across your view). */
	@Override
	protected void applyRotations(GroveEntity e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		super.applyRotations(e, ps, age, yaw, pt, nativeScale);
		ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
	}

	@Override
	public RenderType getRenderType(GroveEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		String m = painted(e);
		return switch (paintPass) {
			case SOLID -> LifeMaterials.solid(LifeMaterials.tex(m));
			case SAP -> LifeMaterials.sap(LifeMaterials.glow(m));
			default -> LifeMaterials.sapBloom(LifeMaterials.glow(m));
		};
	}

	@Override
	public Color getRenderColor(GroveEntity e, float pt, int light) {
		// sap: vertex alpha is the shader's life. It fills in from the heart while the piece grows (sapIn, about the
		// grow clip) and leaves from the tips over the last 12 ticks (the wither clip); bloom a little softer than the sap
		if (paintPass == SOLID) return Color.WHITE;
		float a = Math.min(life(e, pt), sapIn(e, pt));
		int v = paintPass == SAP ? 255 : 180;
		return Color.ofARGB((int) (a * 255), v, v, v);
	}

	/** 1 while alive, easing to 0 over the last 12 ticks. */
	static float life(GroveEntity e, float pt) {
		return Mth.clamp((e.life() - (e.tickCount + pt)) / 12f, 0, 1);
	}

	@Override
	public void preRender(PoseStack ps, GroveEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		tuftUnstretch = 1f;
		float s = e.size(), k = life(e, pt), t = e.tickCount + pt;
		// everything grown from the ground sinks back into it at the end, on top of its wither clip (the clip curls and
		// browns it, the sink takes it out of sight)
		boolean grown = switch (e.kind()) { case GroveEntity.SEED, GroveEntity.FRUIT, GroveEntity.BLOSSOM, GroveEntity.GROVE, GroveEntity.SPRING, GroveEntity.COCOON -> false; default -> true; };
		if (grown && k < 1) ps.translate(0, -(1 - k) * (e.kind() == GroveEntity.TREE ? 4 : 2), 0);
		switch (e.kind()) {
			case GroveEntity.SEED -> ps.scale(0.9f, 0.9f, 0.9f);
			case GroveEntity.FRUIT -> { ps.translate(0, Mth.sin(t * 0.15f) * 0.08f, 0); ps.scale(1.2f, 1.2f, 1.2f); }
			case GroveEntity.ROOTS -> ps.scale(s, Math.max(1, s * 0.8f), s);
			case GroveEntity.GROVE, GroveEntity.SPRING -> {
				float grow = Mth.clamp(t / 15f, 0, 1);
				float xz = s * grow * k;
				ps.scale(xz, 1, xz);
				// the tufts stand where the stretch puts them but keep their own shape (renderRecursively)
				tuftUnstretch = xz > 1e-3f ? 1f / xz : 0f;
			}
			case GroveEntity.WALL, GroveEntity.BLOSSOM -> {}
			case GroveEntity.COCOON -> {
				// the arm bends from its root toward where it is being dragged, and springs back when it stops
				float[] sp = SPRING.get(e.getId());
				if (sp != null) {
					ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(sp[0]));
					ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(sp[1]));
				}
				ps.scale(s, s, s);
			}
			default -> ps.scale(s, s, s);
		}
	}
}
