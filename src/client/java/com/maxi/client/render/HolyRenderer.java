package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.client.perf.ClientPerf;
import com.maxi.paths.light.HolyEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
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
 * Draws every HolyEntity from its Blockbench model (geo/holy_<kind>.geo.json; the thrown hammer
 * reuses light_hammer) in glowing gold, twice: once additive into the world, once into Veil's bloom
 * buffer. Each effect also carries a Veil point light.
 */
public class HolyRenderer extends GeoEntityRenderer<HolyEntity> {
	private boolean bloomPass;

	public HolyRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<HolyEntity>() {
			private String file(HolyEntity e) { return e.kind() == HolyEntity.HAMMER ? "light_hammer" : "holy_" + HolyEntity.NAMES[e.kind()]; }
			@Override public ResourceLocation getModelResource(HolyEntity e) { return Maxi.id("geo/" + file(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(HolyEntity e) { return HolyRenderTypes.WHITE; }
			@Override public ResourceLocation getAnimationResource(HolyEntity e) { return Maxi.id("animations/" + file(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	@Override
	public void render(HolyEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		long perfT0 = ClientPerf.begin();
		bloomPass = false;
		super.render(e, yaw, pt, ps, buf, light);
		bloomPass = true;
		super.render(e, yaw, pt, ps, buf, light);
		bloomPass = false;
		float a = alpha(e, pt);
		if (a > 0.02f) HolyFxClient.lasting(e.getId(), e.getPosition(pt).add(0, e.kind() == HolyEntity.AVATAR ? 1.5 : 1, 0), lightRadius(e), a * lightBright(e));
		ClientPerf.end("HolyRenderer.render", perfT0);
	}

	@Override
	public RenderType getRenderType(HolyEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return bloomPass ? HolyRenderTypes.bloom(tex) : HolyRenderTypes.glow(tex);
	}

	@Override
	public Color getRenderColor(HolyEntity e, float pt, int light) {
		float a = alpha(e, pt) * (bloomPass ? 1f : 0.85f);
		// the bloom pass needs alpha 1 to bloom at all; its strength comes from the colour instead
		float k = bloomPass ? a * 0.8f : 0.75f;
		int r = (int) (255 * k), g = (int) (190 * k), b = (int) (70 * k);
		return Color.ofARGB(bloomPass ? 255 : (int) (255 * a), r, g, b);
	}

	/** Fade in and out over each effect's life. */
	static float alpha(HolyEntity e, float pt) {
		float t = e.tickCount + pt, life = Math.max(1, e.life());
		float in = Mth.clamp(t / 4f, 0, 1), out = Mth.clamp((life - t) / 12f, 0, 1);
		float a = Math.min(in, out);
		switch (e.kind()) {
			case HolyEntity.CRACKS -> a = Mth.clamp((life - t) / (life * 0.7f), 0, 1);
			case HolyEntity.JUDGEMENT -> {
				float strike = life - 20;
				a = t < strike ? 0.45f + 0.25f * Mth.sin(t * 0.8f) : Mth.clamp(1 - (t - strike) / 20f, 0, 1);
			}
			case HolyEntity.BASTION -> a *= 0.55f + 0.1f * Mth.sin(t * 0.3f);
			case HolyEntity.CONSECRATE -> a *= 0.8f;
			default -> {}
		}
		return a;
	}

	static float lightRadius(HolyEntity e) {
		return switch (e.kind()) {
			case HolyEntity.JUDGEMENT -> 8 + e.size() * 3;
			case HolyEntity.CONSECRATE, HolyEntity.BASTION -> 4 + e.size() * 1.5f;
			case HolyEntity.AVATAR -> 9;
			case HolyEntity.AWAKEN -> 8;
			default -> 5;
		};
	}

	static float lightBright(HolyEntity e) {
		return switch (e.kind()) {
			case HolyEntity.JUDGEMENT -> e.tickCount >= e.life() - 20 ? 3f : 0.8f;
			case HolyEntity.CRACKS -> 0.8f;
			default -> 1.4f;
		};
	}

	@Override
	public void preRender(PoseStack ps, HolyEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		float t = e.tickCount + pt, s = e.size();
		switch (e.kind()) {
			case HolyEntity.HAMMER -> {
				// spinning end over end around its middle
				ps.translate(0, 0.4, 0);
				ps.mulPose(Axis.XP.rotationDegrees(t * 48));
				ps.translate(0, -0.65, 0); // spins about the middle of the light blade
			}
			case HolyEntity.JUDGEMENT -> {
				boolean struck = e.tickCount >= e.life() - 20;
				float since = t - (e.life() - 20);
				model.getBone("warn").ifPresent(b -> b.setHidden(struck));
				model.getBone("pillar").ifPresent(b -> {
					b.setHidden(!struck);
					// the shaft slams down wide, then narrows to a thread as it fades
					float w = struck ? Mth.lerp(Mth.clamp(since / 20f, 0, 1), 1.3f, 0.25f) : 0;
					b.setScaleX(w);
					b.setScaleZ(w);
				});
				ps.scale(s, 1, s);
			}
			case HolyEntity.BASTION -> {
				float grow = Mth.clamp(t / 6f, 0, 1), end = Mth.clamp((t - (e.life() - 10)) / 10f, 0, 1);
				float k = s * (grow * grow * (3 - 2 * grow)) * (1 + end * 0.5f);
				ps.scale(k, k, k);
			}
			case HolyEntity.AVATAR -> {}
			case HolyEntity.AEGIS -> {
				// held a step in front of the caster, at chest height
				float deg = Mth.rotLerp(pt, e.yRotO, e.getYRot()), yaw = deg * Mth.DEG_TO_RAD;
				ps.translate(-Mth.sin(yaw) * 1.1f, 0.3f, Mth.cos(yaw) * 1.1f);
				// GeckoLib does not turn non-living entities: face the shield the way the caster looks
				ps.mulPose(Axis.YP.rotationDegrees(-deg));
			}
			default -> ps.scale(s, 1, s);
		}
	}
}
