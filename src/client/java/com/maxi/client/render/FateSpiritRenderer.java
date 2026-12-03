package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.fate.FateSpirit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Draws the Fate spirit from its Blockbench model (geo/fate_spirit.geo.json, clips idle / flicker / gaze / point / cast in
 * animations/fate_spirit.animation.json; tools/gen_fate_spirit.js) in three passes: the painted body lit by the world, its gold
 * glow mask added on top, and the same mask again into Veil's bloom. Gone while it flickers (FateSpirit.flicker above SHOWN_AT).
 * A small faint gold light goes with it.
 */
public class FateSpiritRenderer extends GeoEntityRenderer<FateSpirit> {
	private static final ResourceLocation TEX = Maxi.id("textures/entity/fate_spirit.png");
	private static final ResourceLocation GLOW = Maxi.id("textures/entity/fate_spirit_glow.png");

	/** 0 = painted body, 1 = glow mask added to the world, 2 = glow mask into the bloom buffer. */
	private int pass;

	public FateSpiritRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<FateSpirit>() {
			@Override public ResourceLocation getModelResource(FateSpirit e) { return Maxi.id("geo/fate_spirit.geo.json"); }
			@Override public ResourceLocation getTextureResource(FateSpirit e) { return TEX; }
			@Override public ResourceLocation getAnimationResource(FateSpirit e) { return Maxi.id("animations/fate_spirit.animation.json"); }
		});
		this.shadowRadius = 0;
	}

	@Override
	public void render(FateSpirit e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		if (e.flicker() > FateSpirit.SHOWN_AT) return;
		// charcoal in a dark cave would vanish: the body never gets darker than a faint glimmer
		int lit = LightTexture.pack(Math.max(LightTexture.block(light), 7), Math.max(LightTexture.sky(light), 7));
		for (int p = 0; p < 3; p++) {
			pass = p;
			super.render(e, yaw, pt, ps, buf, lit);
		}
		pass = 0;
		HolyFxClient.lasting(e.getId(), e.getPosition(pt).add(0, 1.6, 0), 3.5f, 0.2f, 0.85f, 0.7f, 0.35f);
	}

	/** GeckoLib turns only living entities by their yaw (for anything else it passes 0): turn by the spirit's own synced yaw, like the grove pieces. */
	@Override
	protected void applyRotations(FateSpirit e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		super.applyRotations(e, ps, age, yaw, pt, nativeScale);
		ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
	}

	@Override
	public RenderType getRenderType(FateSpirit e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return switch (pass) {
			case 1 -> HolyRenderTypes.glow(GLOW);
			case 2 -> HolyRenderTypes.bloom(GLOW);
			default -> RenderType.entityCutoutNoCull(tex);
		};
	}

	/** The gold breathes slowly; the bloom pass is the fainter one, so the crack glows rather than blazes. */
	@Override
	public Color getRenderColor(FateSpirit e, float pt, int light) {
		if (pass == 0) return super.getRenderColor(e, pt, light);
		float breath = 0.78f + 0.22f * Mth.sin((e.tickCount + pt) * 0.09f);
		return Color.ofARGB((int) ((pass == 1 ? 255 : 150) * breath), 255, 255, 255);
	}
}
