package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.alchemy.AlchemyFxEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Draws every AlchemyFxEntity from its Blockbench model (geo/alchemy_<model>.geo.json): glass, liquid, brass and iron.
 * Three passes per frame; the bone name prefix says what a bone is:
 * <ul>
 *   <li>Pass 0, translucent and lit: "glass" pale glass (alpha 0.35), "liquid" element colour (alpha 0.85), "metal" brass,
 *       "iron" dark iron, "stone" grey stone, "cork" brown, "dark" soot (alpha 0.9); "hot" is invisible here. No prefix
 *       inherits the parent, brass by default.</li>
 *   <li>Pass 1, additive glow (HolyRenderTypes.glow): "hot" (element colour lightened; red-gold for STONE) at full strength,
 *       "liquid" at half; every other bone is black, which adds nothing.</li>
 *   <li>Pass 2, the same into Veil's bloom buffer at half strength.</li>
 * </ul>
 * Fade in 3 ticks, out 7: through alpha in pass 0, through the colour in the additive passes. Some kinds carry a Veil point light.
 */
public class AlchemyRenderer extends GeoEntityRenderer<AlchemyFxEntity> {
	// the translucent pass draws these about twice as bright as written (full light, no shading): the solid parts are
	// set darker so black iron reads as black iron, brass as old brass
	static final int GLASS = 0xDDEEF0, BRASS = 0x7A5C2A, IRON = 0x1E2026, STONE = 0x4E4E4A, CORK = 0x4A3220, DARK = 0x120E16;
	static final int STONE_HOT = 0xFF4A3A, PATH = 0xE060B0;

	/** 0 translucent body, 1 additive glow, 2 bloom. */
	private int pass;
	private int base, glass, liquid, metal, iron, stone, cork, dark, hot;

	public AlchemyRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<AlchemyFxEntity>() {
			private String file(AlchemyFxEntity e) { return "alchemy_" + AlchemyFxEntity.MODEL[Mth.clamp(e.kind(), 0, AlchemyFxEntity.MODEL.length - 1)]; }
			@Override public ResourceLocation getModelResource(AlchemyFxEntity e) { return Maxi.id("geo/" + file(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(AlchemyFxEntity e) { return HolyRenderTypes.WHITE; }
			@Override public ResourceLocation getAnimationResource(AlchemyFxEntity e) { return Maxi.id("animations/" + file(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	@Override
	public boolean shouldRender(AlchemyFxEntity e, Frustum f, double x, double y, double z) { return true; }

	/** Colour of an element: 0 acid, 1 flame, 2 frost, 3 volatile, anything else the path colour. */
	static int elementColour(int element) {
		return switch (element) {
			case 0 -> 0x8CE03A;
			case 1 -> 0xFF7A2A;
			case 2 -> 0x8FE8FF;
			case 3 -> 0xB060FF;
			default -> PATH;
		};
	}

	/** The colour mixed halfway to white, for glowing parts. */
	static int lighten(int rgb) {
		int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
		return ((r + 255) / 2 << 16) | ((g + 255) / 2 << 8) | ((b + 255) / 2);
	}

	/** ARGB with the alpha as a 0..1 fraction. */
	static int argb(int rgb, float alpha) {
		return ((int) (Mth.clamp(alpha, 0, 1) * 255) << 24) | (rgb & 0xFFFFFF);
	}

	@Override
	public void render(AlchemyFxEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		float fade = alpha(e, pt);
		if (fade <= 0.01f) return;
		int elem = elementColour(e.element());
		int hotCol = e.kind() == AlchemyFxEntity.STONE ? STONE_HOT : lighten(elem);
		// near full light, but keep the sun/torch difference so the shapes still shade
		int lit = LightTexture.pack(Math.max(LightTexture.block(light), 12), Math.max(LightTexture.sky(light), 12));
		for (pass = 0; pass < 3; pass++) {
			if (pass == 0) {
				glass = argb(GLASS, 0.35f * fade);
				liquid = argb(elem, 0.85f * fade);
				metal = argb(BRASS, fade);
				iron = argb(IRON, fade);
				stone = argb(STONE, fade);
				cork = argb(CORK, fade);
				dark = argb(DARK, 0.9f * fade);
				hot = argb(0xFFFFFF, 0);
				base = metal;
			} else {
				float k = fade * (pass == 2 ? 0.5f : 1f);
				base = glass = metal = iron = stone = cork = dark = 0xFF000000;
				liquid = TimeRenderer.scale(elem, k * 0.5f);
				hot = TimeRenderer.scale(hotCol, k);
			}
			super.render(e, yaw, pt, ps, buf, pass == 0 ? lit : light);
		}
		pass = 0;
		float r = lightRadius(e);
		if (r > 0) {
			int c = e.kind() == AlchemyFxEntity.STONE ? STONE_HOT : elem;
			HolyFxClient.lasting(e.getId(), anchor(e, pt).add(0, lightHeight(e), 0), r, fade * lightBright(e),
					((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f);
		}
	}

	@Override
	public RenderType getRenderType(AlchemyFxEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return switch (pass) {
			case 0 -> RenderType.entityTranslucent(tex);
			case 1 -> HolyRenderTypes.glow(tex);
			default -> HolyRenderTypes.bloom(tex);
		};
	}

	@Override
	public Color getRenderColor(AlchemyFxEntity e, float pt, int light) { return Color.ofARGB((base >>> 24) & 255, (base >> 16) & 255, (base >> 8) & 255, base & 255); }

	@Override
	public void renderRecursively(PoseStack ps, AlchemyFxEntity e, GeoBone bone, RenderType type, MultiBufferSource buf, VertexConsumer vc,
	                              boolean isReRender, float pt, int light, int overlay, int colour) {
		// the bone's prefix picks its colour; children without a prefix keep their parent's
		String n = bone.getName();
		if (n.startsWith("glass")) colour = glass;
		else if (n.startsWith("liquid")) colour = liquid;
		else if (n.startsWith("metal")) colour = metal;
		else if (n.startsWith("iron")) colour = iron;
		else if (n.startsWith("stone")) colour = stone;
		else if (n.startsWith("cork")) colour = cork;
		else if (n.startsWith("hot")) colour = hot;
		else if (n.startsWith("dark")) colour = dark;
		super.renderRecursively(ps, e, bone, type, buf, vc, isReRender, pt, light, overlay, colour);
	}

	/** Fade in over 3 ticks, out over the last 7. */
	static float alpha(AlchemyFxEntity e, float pt) {
		float t = e.tickCount + pt, life = Math.max(1, e.life());
		return Math.min(Mth.clamp(t / 3f, 0, 1), Mth.clamp((life - t) / 7f, 0, 1));
	}

	@Nullable
	private static Entity targetOf(AlchemyFxEntity e) { return e.target() >= 0 ? e.level().getEntity(e.target()) : null; }

	/** Where the effect sits this frame: on its target if it has one (smoother than the synced position). */
	static Vec3 anchor(AlchemyFxEntity e, float pt) {
		Entity t = targetOf(e);
		return (t != null ? t.getPosition(pt) : e.getPosition(pt)).add(0, e.yOff(), 0);
	}

	static float lightHeight(AlchemyFxEntity e) {
		return switch (e.kind()) {
			// above the brew, so the light does not wash the black iron out
			case AlchemyFxEntity.CAULDRON -> 1.7f;
			case AlchemyFxEntity.STONE -> 0.2f;
			case AlchemyFxEntity.CLOUD -> 0f;
			default -> 0.3f;
		};
	}

	static float lightRadius(AlchemyFxEntity e) {
		return switch (e.kind()) {
			case AlchemyFxEntity.CAULDRON -> 3;
			case AlchemyFxEntity.STONE -> 5;
			case AlchemyFxEntity.PUDDLE -> 2 + e.size();
			case AlchemyFxEntity.CIRCLE -> e.size();
			default -> 0;
		};
	}

	static float lightBright(AlchemyFxEntity e) {
		return switch (e.kind()) {
			case AlchemyFxEntity.STONE -> 1.6f;
			case AlchemyFxEntity.CAULDRON -> 0.35f;
			default -> 0.7f;
		};
	}

	@Override
	public void preRender(PoseStack ps, AlchemyFxEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		// follow the target smoothly, and lift to the effect's height
		Vec3 off = anchor(e, pt).subtract(e.getPosition(pt));
		ps.translate(off.x, off.y, off.z);
		float s = e.size();
		float t = e.tickCount + pt;
		switch (e.kind()) {
			// model radius 16 px = 1 block
			case AlchemyFxEntity.CIRCLE, AlchemyFxEntity.CLOUD -> ps.scale(s, 1, s);
			case AlchemyFxEntity.PUDDLE -> {
				float k = s * Mth.lerp(Mth.clamp(t / 10f, 0, 1), 0.3f, 1f);
				ps.scale(k, 1, k);
			}
			case AlchemyFxEntity.STATUE -> {
				// the model is a 2 block tall shell, 0.6 wide: fit it round the target
				Entity tg = targetOf(e);
				float h = tg == null ? s : tg.getBbHeight();
				float w = tg == null ? s : tg.getBbWidth();
				ps.scale(w / 0.6f, h / 2f, w / 0.6f);
			}
			case AlchemyFxEntity.HOMUNCULUS -> {
				// 0.9 to the right and 0.4 behind the target's body, bobbing a little
				Entity tg = targetOf(e);
				float body = tg instanceof LivingEntity le ? Mth.rotLerp(pt, le.yBodyRotO, le.yBodyRot) : Mth.rotLerp(pt, e.yRotO, e.getYRot());
				float rad = body * Mth.DEG_TO_RAD, sin = Mth.sin(rad), cos = Mth.cos(rad);
				// forward = (-sin, cos); right = (-cos, -sin); back = (sin, -cos)
				ps.translate(-cos * 0.9f + sin * 0.4f, 0.08f * Mth.sin(t * 0.15f), -sin * 0.9f - cos * 0.4f);
				ps.mulPose(Axis.YP.rotationDegrees(-body));
			}
			// the stone hovers over the head: larger than modelled so it reads at a distance
			case AlchemyFxEntity.STONE -> ps.scale(1.8f, 1.8f, 1.8f);
			default -> { } // CAULDRON: as modelled
		}
	}
}
