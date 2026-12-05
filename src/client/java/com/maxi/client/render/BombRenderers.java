package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.fate.BombCoin;
import com.maxi.paths.fate.BubbleBomb;
import com.maxi.paths.fate.SeekerBomb;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * The Zuendung skill entities (plan 2026-12-04-bomb-path, Task 2), GeckoLib models built by the CHEF
 * (geo/bomb_seeker|bomb_bubble|bomb_coin.geo.json, animations/bomb_&lt;m&gt;.animation.json, textures/entity/bomb/bomb_&lt;m&gt;.png and
 * _glow). The scale is baked into the models: drawn at 1.
 * <ul>
 *   <li>{@link Seeker}: the painted beetle, its glow mask (fuse, red eye) added on top and into the bloom; a little ember light.</li>
 *   <li>{@link Bubble}: the shell translucent (cull off), the core's glow only (the shell is skipped in the glow passes).</li>
 *   <li>{@link Coin}: one painted pass (its glow mask is empty), turned the way it flies.</li>
 * </ul>
 */
public final class BombRenderers {
	private BombRenderers() {}

	private static ResourceLocation tex(String m) { return Maxi.id("textures/entity/bomb/bomb_" + m + ".png"); }
	private static ResourceLocation glow(String m) { return Maxi.id("textures/entity/bomb/bomb_" + m + "_glow.png"); }

	private static <T extends net.minecraft.world.entity.Entity & software.bernie.geckolib.animatable.GeoAnimatable> GeoModel<T> model(String m) {
		return new GeoModel<T>() {
			@Override public ResourceLocation getModelResource(T e) { return Maxi.id("geo/bomb_" + m + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(T e) { return tex(m); }
			@Override public ResourceLocation getAnimationResource(T e) { return Maxi.id("animations/bomb_" + m + ".animation.json"); }
		};
	}

	/** At least a faint glimmer in the dark, so the night-blue shell never vanishes. */
	private static int lit(int light) {
		return LightTexture.pack(Math.max(LightTexture.block(light), 6), Math.max(LightTexture.sky(light), 6));
	}

	// ---------------------------------------------------------------- Suchbombe

	public static class Seeker extends GeoEntityRenderer<SeekerBomb> {
		private static final ResourceLocation GLOW = glow("seeker");
		private int pass;

		public Seeker(EntityRendererProvider.Context ctx) {
			super(ctx, model("seeker"));
			this.shadowRadius = 0.25f;
		}

		@Override
		public void render(SeekerBomb e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			for (int p = 0; p < 3; p++) {
				pass = p;
				super.render(e, yaw, pt, ps, buf, p == 0 ? lit(light) : light);
			}
			pass = 0;
			HolyFxClient.lasting(e.getId(), e.getPosition(pt).add(0, 0.6, 0), 2.5f, 0.25f, 1f, 0.45f, 0.15f);
		}

		@Override
		protected void applyRotations(SeekerBomb e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
			super.applyRotations(e, ps, age, yaw, pt, nativeScale);
			// GeckoLib already turned a non-living entity by 180 (front = -z faces south): turn by its own yaw on top
			ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		}

		@Override
		public RenderType getRenderType(SeekerBomb e, ResourceLocation t, @Nullable MultiBufferSource buf, float pt) {
			return switch (pass) {
				case 1 -> HolyRenderTypes.glow(GLOW);
				case 2 -> HolyRenderTypes.bloom(GLOW);
				default -> RenderType.entityCutoutNoCull(t);
			};
		}

		/** The fuse and the eye flicker a little. */
		@Override
		public Color getRenderColor(SeekerBomb e, float pt, int light) {
			if (pass == 0) return super.getRenderColor(e, pt, light);
			float f = 0.8f + 0.2f * Mth.sin((e.tickCount + pt) * 0.9f) * Mth.sin((e.tickCount + pt) * 0.31f);
			return Color.ofARGB((int) ((pass == 1 ? 255 : 170) * f), 255, 255, 255);
		}
	}

	// ---------------------------------------------------------------- Luftblasen

	public static class Bubble extends GeoEntityRenderer<BubbleBomb> {
		private static final ResourceLocation GLOW = glow("bubble");
		private int pass;

		public Bubble(EntityRendererProvider.Context ctx) {
			super(ctx, model("bubble"));
			this.shadowRadius = 0;
		}

		@Override
		public void render(BubbleBomb e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			for (int p = 0; p < 3; p++) {
				pass = p;
				super.render(e, yaw, pt, ps, buf, p == 0 ? lit(light) : light);
			}
			pass = 0;
		}

		@Override
		public RenderType getRenderType(BubbleBomb e, ResourceLocation t, @Nullable MultiBufferSource buf, float pt) {
			return switch (pass) {
				case 1 -> HolyRenderTypes.glow(GLOW);
				case 2 -> HolyRenderTypes.bloom(GLOW);
				default -> RenderType.entityTranslucent(t);
			};
		}

		/** The glow passes draw the ember core only: the shell stays a soap film. */
		@Override
		public void renderRecursively(PoseStack ps, BubbleBomb e, GeoBone bone, RenderType type, MultiBufferSource buf, VertexConsumer vc,
		                              boolean isReRender, float pt, int light, int overlay, int colour) {
			if (pass > 0 && bone.getName().equals("shell")) return;
			super.renderRecursively(ps, e, bone, type, buf, vc, isReRender, pt, light, overlay, colour);
		}

		@Override
		public Color getRenderColor(BubbleBomb e, float pt, int light) {
			if (pass == 0) return super.getRenderColor(e, pt, light);
			float f = 0.75f + 0.25f * Mth.sin((e.tickCount + pt + e.seed()) * 0.4f);
			return Color.ofARGB((int) ((pass == 1 ? 255 : 160) * f), 255, 255, 255);
		}
	}

	// ---------------------------------------------------------------- Splittermuenze

	public static class Coin extends GeoEntityRenderer<BombCoin> {
		public Coin(EntityRendererProvider.Context ctx) {
			super(ctx, model("coin"));
			this.shadowRadius = 0;
		}

		@Override
		public void render(BombCoin e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
			super.render(e, yaw, pt, ps, buf, lit(light));
		}

		@Override
		protected void applyRotations(BombCoin e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
			super.applyRotations(e, ps, age, yaw, pt, nativeScale);
			// a projectile's yaw runs the other way round (atan2(x, z))
			ps.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		}

		@Override
		public RenderType getRenderType(BombCoin e, ResourceLocation t, @Nullable MultiBufferSource buf, float pt) {
			return RenderType.entityCutoutNoCull(t);
		}
	}
}
