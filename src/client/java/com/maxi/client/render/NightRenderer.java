package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.BloodFxClient;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.blood.NightEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Draws every vampire effect from its Blockbench model in four passes (dark stone, blood red, red
 * glow, red glow into Veil's bloom; MaterialPasses), fades them at the end of their life and gives
 * the bright ones a red point light. Chains and the blood stream are drawn as a row of tiles between
 * two moving points (the model is repeated, never stretched).
 */
public class NightRenderer extends GeoEntityRenderer<NightEntity> {
	private MaterialPasses.Pass pass = MaterialPasses.Pass.WOOD;
	/** While drawing tiles: the tile model to use instead of the entity's own, and the length of this tile (0..1). */
	private String tile;
	private float tilePart = 1f;

	public NightRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<NightEntity>() {
			@Override public ResourceLocation getModelResource(NightEntity e) { return Maxi.id("geo/" + name(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(NightEntity e) { return MaterialPasses.NIGHT_DARK; }
			@Override public ResourceLocation getAnimationResource(NightEntity e) { return Maxi.id("animations/" + name(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
		INSTANCE = this;
	}

	private static NightRenderer INSTANCE;

	private static String name(NightEntity e) { return INSTANCE != null && INSTANCE.tile != null ? INSTANCE.tile : NightEntity.MODELS[e.kind()]; }

	@Override
	public void render(NightEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		int lit = LightTexture.pack(Math.max(LightTexture.block(light), 10), Math.max(LightTexture.sky(light), 10));
		Vec3 base = e.getPosition(pt);
		if (e.kind() == NightEntity.STREAM || e.kind() == NightEntity.CHAINS) {
			Entity t = e.target(), o = e.owner();
			if (t != null) {
				Vec3 tm = t.getPosition(pt).add(0, t.getBbHeight() * 0.55, 0);
				if (e.kind() == NightEntity.STREAM) tiles(e, yaw, pt, ps, buf, lit, Vec3.ZERO, tm.subtract(base), "night_stream", 1f);
				else if (o != null) tiles(e, yaw, pt, ps, buf, lit, tm.subtract(base), o.getPosition(pt).add(0, 1.1, 0).subtract(base), "night_chainlink", 0.5f);
			}
		}
		if (e.kind() != NightEntity.STREAM) {
			for (MaterialPasses.Pass p : MaterialPasses.Pass.values()) {
				pass = p;
				super.render(e, yaw, pt, ps, buf, lit);
			}
		}
		pass = MaterialPasses.Pass.WOOD;
		float r = switch (e.kind()) {
			case NightEntity.MOON -> 16; case NightEntity.WAVE -> 5; case NightEntity.CLOUD -> 4 + e.size(); case NightEntity.CHAINS, NightEntity.SERVANT, NightEntity.STREAM -> 3.5f;
			case NightEntity.WINGS -> 4; case NightEntity.SLASH -> 4;
			default -> 0;
		};
		if (r > 0) HolyFxClient.lasting(e.getId(), base.add(0, e.kind() == NightEntity.CLOUD ? -3 : e.kind() == NightEntity.WINGS ? 1.4 : 0.5, 0), r,
				(e.kind() == NightEntity.MOON ? 1.8f : 1.1f) * life(e, pt), BloodFxClient.R, BloodFxClient.G, BloodFxClient.B);
	}

	/** Repeats a tile model from a to b (relative to the entity), each tile len blocks long along its -Z. */
	private void tiles(NightEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light, Vec3 a, Vec3 b, String model, float len) {
		Vec3 d = b.subtract(a);
		double dist = d.length();
		if (dist < 0.05) return;
		Vec3 n = d.scale(1 / dist);
		// the renderer turns the model by 180 - yaw (yaw kept at 0), so its -Z already points along +Z: turn +Z onto the line
		float ry = (float) Math.atan2(n.x, n.z), rx = (float) -Math.asin(Mth.clamp(n.y, -1, 1));
		float k = life(e, pt), grow = Mth.clamp((e.tickCount + pt) / 4f, 0, 1);
		double shown = dist * grow;
		int count = (int) Math.ceil(shown / len);
		tile = model;
		for (int i = 0; i < count; i++) {
			tilePart = (float) Math.min(1, (shown - i * len) / len);
			ps.pushPose();
			Vec3 at = a.add(n.scale(i * len));
			ps.translate(at.x, at.y, at.z);
			ps.mulPose(Axis.YP.rotation(ry));
			ps.mulPose(Axis.XP.rotation(rx));
			float w = 0.6f + 0.4f * k;
			ps.scale(w, w, tilePart);
			for (MaterialPasses.Pass p : MaterialPasses.Pass.values()) {
				pass = p;
				super.render(e, 0, pt, ps, buf, light);
			}
			ps.popPose();
		}
		tile = null;
		tilePart = 1f;
	}

	@Override
	public RenderType getRenderType(NightEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		return MaterialPasses.type(pass, MaterialPasses.NIGHT_DARK, MaterialPasses.NIGHT_RED);
	}

	@Override
	public Color getRenderColor(NightEntity e, float pt, int light) {
		float k = life(e, pt);
		boolean soft = tile == null && (e.kind() == NightEntity.MOON || e.kind() == NightEntity.CLOUD);
		// bats, wings and servants are creatures of the night: their red is dark, only eyes and claws glow
		boolean dark = e.kind() == NightEntity.BATS || e.kind() == NightEntity.WINGS || e.kind() == NightEntity.CLOAK || e.kind() == NightEntity.SERVANT;
		return switch (pass) {
			case LEAF -> dark ? Color.ofARGB(255, 120, 95, 100) : e.kind() == NightEntity.CLOUD && tile == null ? Color.ofARGB(255, 175, 120, 125) : Color.WHITE;
			// additive passes ignore alpha: a soft glow (moon corona, cloud belly) must be a dim colour, not a transparent one
			case GLOW -> soft ? Color.ofARGB(255, (int) (52 * k), (int) (4 * k), (int) (7 * k)) : Color.ofARGB((int) (220 * k), 255, 40, 50);
			case GLOW_BLOOM -> soft ? Color.ofARGB(255, (int) (30 * k), (int) (2 * k), (int) (4 * k)) : Color.ofARGB(255, (int) (200 * k), (int) (12 * k), (int) (22 * k));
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
		if (tile != null) return;
		float s = e.size(), k = life(e, pt), t = e.tickCount + pt;
		// GeckoLib only turns living entities; turn ours to where they face (the moon instead always faces the camera)
		if (e.kind() == NightEntity.MOON) ps.mulPose(this.entityRenderDispatcher.cameraOrientation());
		else ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		switch (e.kind()) {
			case NightEntity.SLASH -> {
				// the trail sweeps round by itself (its animation); the back swing is the mirror image, tilted along the blade
				if (e.phase() == 1) ps.scale(-1, 1, 1);
				ps.mulPose(Axis.ZP.rotationDegrees(e.phase() == 1 ? 10 : -14));
				ps.scale(s, s, s);
			}
			case NightEntity.WAVE -> {
				float grow = Mth.clamp(t / 4f, 0, 1);
				float g = s * (0.5f + 0.5f * grow * grow * (3 - 2 * grow));
				ps.scale(g, g * (0.4f + 0.6f * k), g);
			}
			case NightEntity.CHAINS -> {
				// chains shoot up out of the ground, sink back at the end
				float rise = Mth.clamp(t / 4f, 0, 1);
				ps.translate(0, -(1 - rise * k) * 1.5f, 0);
				ps.scale(s, 1, s);
			}
			case NightEntity.MOON -> {
				float grow = Mth.clamp(t / 25f, 0, 1);
				float g = grow * grow * (3 - 2 * grow) * Math.max(k, 0.01f) * 1.35f;
				ps.scale(g, g, g);
			}
			case NightEntity.CLOUD -> {
				float grow = Mth.clamp(t / 20f, 0, 1);
				float g = (s / 6f) * (0.3f + 0.7f * grow * grow * (3 - 2 * grow)) * (0.5f + 0.5f * k);
				ps.scale(g, g * (0.6f + 0.4f * grow), g);
			}
			case NightEntity.CLOAK -> {
				float g = Mth.clamp(t / 3f, 0.3f, 1) * 0.75f;
				ps.scale(g, g, g);
			}
			case NightEntity.WINGS -> {
				// wings unfold out of the back over the first half second, fold away at the end
				float g = Mth.clamp(t / 10f, 0.05f, 1) * Math.max(k, 0.05f);
				ps.scale(g, g, 1f);
			}
			case NightEntity.SERVANT -> {
				ps.translate(0, Mth.sin(t * 0.12f + e.getId()) * 0.12f, 0);
				float g = Mth.clamp(t / 8f, 0, 1) * k * 1.25f;
				ps.scale(g, g, g);
			}
			case NightEntity.BATS -> { float g = Mth.clamp(t / 3f, 0.3f, 1) * Math.max(k, 0.2f) * 1.25f; ps.scale(g, g, g); }
			default -> ps.scale(s, s, s);
		}
	}
}
