package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.wind.WindSpirit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Draws the Windgeist ({@link WindSpirit}) from its Blockbench model (geo/wind_spirit.geo.json, clips idle / throw / form / fade in
 * animations/wind_spirit.animation.json) in the Wind path's air material ({@link WindMaterials}): one translucent air pass (Fresnel,
 * flowing streaks, the jade core of the _glow mask), then the core once more into Veil's bloom. Vertex alpha is its life: it gathers
 * and disperses by it. Without Veil the pale jade vanilla fallback draws and the bloom pass is skipped. A faint jade light goes with it.
 */
public class WindSpiritRenderer extends GeoEntityRenderer<WindSpirit> {
	private static final ResourceLocation TEX = WindMaterials.tex("wind_spirit"), GLOW = WindMaterials.glow("wind_spirit");
	/** It floats at the walker's shoulder: a little smaller than the model's own size. */
	private static final float SCALE = 0.85f;
	private static final int AIR = 0, BLOOM = 1;

	private int pass = AIR;
	private boolean veil = true;
	private float life = 1;

	public WindSpiritRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<WindSpirit>() {
			@Override public ResourceLocation getModelResource(WindSpirit e) { return Maxi.id("geo/wind_spirit.geo.json"); }
			@Override public ResourceLocation getTextureResource(WindSpirit e) { return TEX; }
			@Override public ResourceLocation getAnimationResource(WindSpirit e) { return Maxi.id("animations/wind_spirit.animation.json"); }
		});
		this.shadowRadius = 0;
	}

	@Override
	public boolean shouldRender(WindSpirit e, Frustum f, double x, double y, double z) {
		return e.distanceToSqr(x, y, z) < 96 * 96;
	}

	@Override
	public void render(WindSpirit e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		life = e.lifeAlpha(pt);
		if (life <= 0.003f) return;
		veil = WindMaterials.airReady();
		pass = AIR;
		super.render(e, yaw, pt, ps, buf, light);
		if (veil && WindMaterials.airBloom(TEX, GLOW) != null) {
			pass = BLOOM;
			super.render(e, yaw, pt, ps, buf, light);
		}
		pass = AIR;
		HolyFxClient.lasting(e.getId(), e.getPosition(pt).add(0, 1.4, 0), 3.5f, 0.6f * life, 0.247f, 0.812f, 0.627f);
	}

	@Override
	public RenderType getRenderType(WindSpirit e, ResourceLocation texture, @Nullable MultiBufferSource buf, float pt) {
		if (pass == BLOOM) {
			RenderType rt = WindMaterials.airBloom(TEX, GLOW);
			if (rt != null) return rt;
		}
		return WindMaterials.air(TEX, GLOW);
	}

	/** The air material's vertex colour: a strong jade core, brisk flow, strong Fresnel, alpha = life. */
	@Override
	public Color getRenderColor(WindSpirit e, float pt, int light) {
		if (!veil) return new Color(WindMaterials.fallbackColor(life));
		return new Color(WindMaterials.color(pass == BLOOM ? 0.8f : 1f, 0.85f, 0.9f, life));
	}

	@Override
	public void preRender(PoseStack ps, WindSpirit e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		ps.scale(SCALE, SCALE, SCALE);
	}

	/** GeckoLib turns only living entities by their yaw: turn by the spirit's own synced yaw. */
	@Override
	protected void applyRotations(WindSpirit e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		super.applyRotations(e, ps, age, yaw, pt, nativeScale);
		ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
	}
}
