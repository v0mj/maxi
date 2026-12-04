package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.boss.BossBase;
import com.maxi.boss.Urgrund;
import com.maxi.client.fx.HolyFxClient;
import com.mojang.blaze3d.vertex.PoseStack;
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
 * The four ritual bosses: painted GeckoLib models from tools/gen_boss_painted.js (geo/boss_&lt;name&gt;.geo.json, clips in
 * animations/boss_&lt;name&gt;.animation.json, textures/entity/boss/&lt;name&gt;.png + _glow.png). Each is drawn in three passes like
 * the Bone path: the painted texture lit by the world, its glow mask through the Veil spectral shader (eyes, hearts, cracks,
 * veins) and the same mask into the bloom buffer. The glow dissolves while the boss dies (vertex alpha); the Urgrund's white
 * mask takes the colour of its phase. A point light in the boss's colour rides on its chest.
 */
public final class BossRenderers {
	private BossRenderers() {}

	public static class Geo<T extends BossBase> extends GeoEntityRenderer<T> {
		private static final int SOLID = 0, GLOW = 1, BLOOM = 2;
		private final ResourceLocation tex, glow;
		private final int light;
		private final float lightHeight;
		private int pass = SOLID;

		/** name: boss_&lt;name&gt; model; light: RGB of the point light and glow (Urgrund: its phase colour); lightHeight in blocks. */
		public Geo(EntityRendererProvider.Context ctx, String name, float shadow, int light, float lightHeight) {
			super(ctx, new GeoModel<T>() {
				@Override public ResourceLocation getModelResource(T e) { return Maxi.id("geo/boss_" + name + ".geo.json"); }
				@Override public ResourceLocation getTextureResource(T e) { return Maxi.id("textures/entity/boss/" + name + ".png"); }
				@Override public ResourceLocation getAnimationResource(T e) { return Maxi.id("animations/boss_" + name + ".animation.json"); }
			});
			this.tex = Maxi.id("textures/entity/boss/" + name + ".png");
			this.glow = Maxi.id("textures/entity/boss/" + name + "_glow.png");
			this.shadowRadius = shadow;
			this.light = light;
			this.lightHeight = lightHeight;
		}

		private int tint(T e) { return e instanceof Urgrund u ? u.colour() : 0xFFFFFF; }

		/** 1 while alive, the glow burning away over the death clip (the entity is removed after 20 ticks). */
		private static float life(BossBase e, float pt) { return e.deathTime > 0 ? Mth.clamp(1 - (e.deathTime + pt) / 20f, 0, 1) : 1; }

		@Override
		public void render(T e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int packedLight) {
			for (pass = SOLID; pass <= BLOOM; pass++) super.render(e, yaw, pt, ps, buf, packedLight);
			pass = SOLID;
			int c = e instanceof Urgrund ? tint(e) : light;
			float life = life(e, pt);
			if (life > 0.01f && !e.isInvisible())
				HolyFxClient.lasting(e.getId(), e.getPosition(pt).add(0, lightHeight, 0), 7, 1.1f * life, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f);
		}

		@Override
		public RenderType getRenderType(T e, ResourceLocation texture, @Nullable MultiBufferSource buf, float pt) {
			return switch (pass) {
				case SOLID -> BoneMaterials.solid(tex);
				case GLOW -> BoneMaterials.spectral(glow);
				default -> BoneMaterials.spectralBloom(glow);
			};
		}

		@Override
		public Color getRenderColor(T e, float pt, int packedLight) {
			if (pass == SOLID) return Color.WHITE;
			int c = tint(e), a = (int) (life(e, pt) * 255);
			float k = pass == BLOOM ? 0.7f : 1f;
			return Color.ofARGB(a, (int) ((c >> 16 & 255) * k), (int) ((c >> 8 & 255) * k), (int) ((c & 255) * k));
		}

		/** No vanilla tip-over on death: the death clip does the falling. */
		@Override
		protected float getDeathMaxRotation(T e) { return 0; }
	}
}
