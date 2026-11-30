package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.BloodFxClient;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.fx.GlowOptions;
import com.maxi.paths.blood.NightEntity;
import com.maxi.registry.ModParticles;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Draws every vampire effect from its Blockbench model in four passes (dark stone, blood red, red
 * glow, red glow into Veil's bloom; MaterialPasses), fades them at the end of their life and gives
 * the bright ones a red point light. The blood cloud also rains.
 */
public class NightRenderer extends GeoEntityRenderer<NightEntity> {
	private MaterialPasses.Pass pass = MaterialPasses.Pass.WOOD;

	public NightRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<NightEntity>() {
			@Override public ResourceLocation getModelResource(NightEntity e) { return Maxi.id("geo/" + NightEntity.MODELS[e.kind()] + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(NightEntity e) { return MaterialPasses.NIGHT_DARK; }
			@Override public ResourceLocation getAnimationResource(NightEntity e) { return Maxi.id("animations/" + NightEntity.MODELS[e.kind()] + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	@Override
	public void render(NightEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		int lit = LightTexture.pack(Math.max(LightTexture.block(light), 9), Math.max(LightTexture.sky(light), 9));
		for (MaterialPasses.Pass p : MaterialPasses.Pass.values()) {
			pass = p;
			super.render(e, yaw, pt, ps, buf, lit);
		}
		pass = MaterialPasses.Pass.WOOD;
		float r = switch (e.kind()) {
			case NightEntity.MOON -> 14; case NightEntity.WAVE -> 4; case NightEntity.CLOUD -> 4 + e.size(); case NightEntity.CHAINS, NightEntity.SERVANT -> 3;
			default -> 0;
		};
		if (r > 0) HolyFxClient.lasting(e.getId(), e.getPosition(pt).add(0, e.kind() == NightEntity.CLOUD ? -3 : 0.5, 0), r, (e.kind() == NightEntity.MOON ? 1.6f : 1f) * life(e, pt), BloodFxClient.R, BloodFxClient.G, BloodFxClient.B);
		if (e.kind() == NightEntity.CLOUD) rain(e);
	}

	/** Drops of blood falling from the cloud. */
	private static void rain(NightEntity e) {
		if (net.minecraft.client.Minecraft.getInstance().isPaused()) return;
		RandomSource r = e.level().random;
		float s = e.size();
		for (int i = 0; i < 3; i++) {
			double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * s;
			e.level().addParticle(new GlowOptions(ModParticles.BLOOD, r.nextBoolean() ? 0x8A0010 : 0xC4101E, 0.1f, 22, 1f),
					e.getX() + Math.cos(a) * d, e.getY() - 0.3, e.getZ() + Math.sin(a) * d, 0, -0.5, 0);
		}
	}

	@Override
	public RenderType getRenderType(NightEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return MaterialPasses.type(pass, MaterialPasses.NIGHT_DARK, MaterialPasses.NIGHT_RED);
	}

	@Override
	public Color getRenderColor(NightEntity e, float pt, int light) {
		float k = life(e, pt);
		return switch (pass) {
			case GLOW -> Color.ofARGB((int) (220 * k), 255, 40, 50);
			case GLOW_BLOOM -> Color.ofARGB(255, (int) (200 * k), (int) (14 * k), (int) (24 * k));
			default -> Color.WHITE;
		};
	}

	/** 1 while alive, easing to 0 over the last few ticks (short ones fade faster). */
	static float life(NightEntity e, float pt) {
		float fade = e.life() < 12 ? 4f : 10f;
		return Mth.clamp((e.life() - (e.tickCount + pt)) / fade, 0, 1);
	}

	@Override
	public void preRender(PoseStack ps, NightEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		MaterialPasses.showOnly(model, pass);
		float s = e.size(), k = life(e, pt), t = e.tickCount + pt;
		switch (e.kind()) {
			case NightEntity.SLASH -> {
				// the blade's arc sweeps round in a few frames; the back swing is the mirror image
				float sweep = Mth.clamp(t / 4f, 0, 1);
				if (e.phase() == 1) ps.scale(-1, 1, 1);
				ps.mulPose(Axis.YP.rotationDegrees(70 - sweep * 140));
				ps.mulPose(Axis.ZP.rotationDegrees(-12));
				ps.scale(s * (0.8f + sweep * 0.2f), s, s * (0.8f + sweep * 0.2f));
			}
			case NightEntity.WAVE -> {
				float grow = Mth.clamp(t / 4f, 0, 1);
				ps.scale(s * (0.6f + 0.4f * grow), s * (0.6f + 0.4f * grow) * k, s * (0.6f + 0.4f * grow));
			}
			case NightEntity.CHAINS -> {
				// chains shoot up out of the ground, sink back at the end
				float rise = Mth.clamp(t / 4f, 0, 1);
				ps.translate(0, -(1 - rise * k) * 2.5f, 0);
				ps.scale(s, 1, s);
			}
			case NightEntity.MOON -> {
				float grow = Mth.clamp(t / 20f, 0, 1);
				float g = grow * grow * (3 - 2 * grow) * k;
				ps.scale(g, g, g);
			}
			case NightEntity.CLOUD -> {
				float grow = Mth.clamp(t / 15f, 0, 1);
				ps.scale(s * grow * k, 1, s * grow * k);
			}
			case NightEntity.CLOAK -> {
				float g = 0.6f + 0.4f * Mth.clamp(t / 5f, 0, 1);
				ps.scale(g, g * Math.max(k, 0.3f), g);
			}
			case NightEntity.SERVANT -> {
				ps.translate(0, Mth.sin(t * 0.12f + e.getId()) * 0.12f, 0);
				float g = Mth.clamp(t / 8f, 0, 1) * k;
				ps.scale(g, g, g);
			}
			case NightEntity.BATS -> { float g = Mth.clamp(t / 3f, 0.2f, 1) * k; ps.scale(g, g, g); }
			default -> ps.scale(s, s, s);
		}
	}
}
