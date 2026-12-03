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
 * Draws every druid effect from its Blockbench model in up to four passes (bark, leaves, glow, glow
 * into Veil's bloom; MaterialPasses), sinks it back into the ground at the end of its life and gives
 * the living ones a green point light.
 */
public class GroveRenderer extends GeoEntityRenderer<GroveEntity> {
	private MaterialPasses.Pass pass = MaterialPasses.Pass.WOOD;

	public GroveRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<GroveEntity>() {
			@Override public ResourceLocation getModelResource(GroveEntity e) { return Maxi.id("geo/" + GroveEntity.MODELS[e.kind()] + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(GroveEntity e) { return MaterialPasses.BARK; }
			@Override public ResourceLocation getAnimationResource(GroveEntity e) { return Maxi.id("animations/" + GroveEntity.MODELS[e.kind()] + ".animation.json"); }
		});
		this.shadowRadius = 0;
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
		for (MaterialPasses.Pass p : MaterialPasses.Pass.values()) {
			pass = p;
			super.render(e, yaw, pt, ps, buf, lit);
		}
		pass = MaterialPasses.Pass.WOOD;
		float r = switch (e.kind()) {
			case GroveEntity.TREE -> 7; case GroveEntity.GROVE, GroveEntity.SPRING -> 4 + e.size(); case GroveEntity.BLOSSOM -> 6;
			case GroveEntity.SEED, GroveEntity.FRUIT -> 3; case GroveEntity.COCOON -> 6; default -> 0;
		};
		if (r > 0) HolyFxClient.lasting(e.getId(), e.getPosition(pt).add(0, e.kind() == GroveEntity.TREE ? 3 : 1, 0), r, 1.2f * life(e, pt), 0.55f, 1f, 0.45f);
	}

	/** GeckoLib turns only living entities by their yaw; face every grove effect the way it was cast (the thorn wall lies across your view). */
	@Override
	protected void applyRotations(GroveEntity e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		super.applyRotations(e, ps, age, yaw, pt, nativeScale);
		ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
	}

	@Override
	public RenderType getRenderType(GroveEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return MaterialPasses.type(pass, e.kind() == GroveEntity.BLOSSOM || e.kind() == GroveEntity.SPRING ? MaterialPasses.BLOSSOM : MaterialPasses.LEAVES);
	}

	@Override
	public Color getRenderColor(GroveEntity e, float pt, int light) {
		float k = life(e, pt);
		return switch (pass) {
			case GLOW -> Color.ofARGB((int) (200 * k), 170, 255, 110);
			case GLOW_BLOOM -> Color.ofARGB(255, (int) (110 * k), (int) (200 * k), (int) (70 * k));
			default -> Color.WHITE;
		};
	}

	/** 1 while alive, easing to 0 over the last 12 ticks. */
	static float life(GroveEntity e, float pt) {
		return Mth.clamp((e.life() - (e.tickCount + pt)) / 12f, 0, 1);
	}

	@Override
	public void preRender(PoseStack ps, GroveEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		MaterialPasses.showOnly(model, pass);
		float s = e.size(), k = life(e, pt), t = e.tickCount + pt;
		// everything grown from the ground sinks back into it at the end
		boolean grown = switch (e.kind()) { case GroveEntity.SEED, GroveEntity.FRUIT, GroveEntity.BLOSSOM, GroveEntity.GROVE, GroveEntity.SPRING, GroveEntity.COCOON -> false; default -> true; };
		if (grown && k < 1) ps.translate(0, -(1 - k) * (e.kind() == GroveEntity.TREE ? 4 : 2), 0);
		switch (e.kind()) {
			case GroveEntity.SEED -> ps.scale(0.9f, 0.9f, 0.9f);
			case GroveEntity.FRUIT -> { ps.translate(0, Mth.sin(t * 0.15f) * 0.08f, 0); ps.scale(1.2f, 1.2f, 1.2f); }
			case GroveEntity.ROOTS -> ps.scale(s, Math.max(1, s * 0.8f), s);
			case GroveEntity.GROVE, GroveEntity.SPRING -> {
				float grow = Mth.clamp(t / 15f, 0, 1);
				ps.scale(s * grow * k, 1, s * grow * k);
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
