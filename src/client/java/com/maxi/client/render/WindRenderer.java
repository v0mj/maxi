package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.wind.WindFxEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws every {@link WindFxEntity} from its Blockbench model (geo/wind_&lt;kind&gt;.geo.json, clips in
 * animations/wind_&lt;kind&gt;.animation.json, textures textures/entity/wind/wind_&lt;kind&gt;.png + _glow.png) in the air material
 * ({@link WindMaterials}): one translucent air pass, then the jade core into Veil's bloom. Vertex alpha is the effect's life
 * (it forms and disperses by it), green the flow speed and blue the Fresnel strength of the kind.
 * <p>
 * Missing pieces never crash and never show the missing texture: no model yet -> a plain cube in the air material; no
 * texture -> vanilla's breeze wind; no glow mask -> the texture stands in with a faint core. If Veil cannot build the
 * material, the pale jade vanilla fallback draws and the bloom pass is skipped. A jade point light rides on the bigger kinds.
 */
public class WindRenderer extends GeoEntityRenderer<WindFxEntity> {
	private static final int AIR = 0, BLOOM = 1;
	/** Jade #3FCFA0 for the point light. */
	private static final float LR = 0.247f, LG = 0.812f, LB = 0.627f;

	private int pass = AIR;
	private boolean veil = true;
	private float life = 1;

	public WindRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<WindFxEntity>() {
			@Override public ResourceLocation getModelResource(WindFxEntity e) { return model(e); }
			@Override public ResourceLocation getTextureResource(WindFxEntity e) { return tex(e); }
			@Override public ResourceLocation getAnimationResource(WindFxEntity e) { return Maxi.id("animations/" + e.kind().model + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	static ResourceLocation model(WindFxEntity e) { return Maxi.id("geo/" + e.kind().model + ".geo.json"); }

	/** The painted texture, or vanilla's breeze wind while it is not painted. */
	static ResourceLocation tex(WindFxEntity e) {
		ResourceLocation t = WindMaterials.tex(e.kind().model);
		return exists(t) ? t : WindMaterials.FALLBACK_TEX;
	}

	/** The glow mask, or the texture itself (with a faint core, {@link #coreOf}) while it is not painted. */
	static ResourceLocation glow(WindFxEntity e) {
		ResourceLocation g = WindMaterials.glow(e.kind().model);
		return exists(g) ? g : tex(e);
	}

	static float coreOf(WindFxEntity e) { return gale(e) || exists(WindMaterials.glow(e.kind().model)) ? 1f : 0.3f; }

	/** Drawn in the Jade Gale material: every kind but the storm cloud, once tools/gen_wind_fx.js has painted its shape. */
	static boolean gale(WindFxEntity e) {
		return e.kind() != WindFxEntity.Kind.CLOUD && exists(WindMaterials.shape(e.kind().model));
	}

	// ---- which resources exist; forgotten whenever GeckoLib reloads its caches (F3+T)

	private static final Map<ResourceLocation, Boolean> EXISTS = new HashMap<>();
	private static Map<?, ?> seenModels;

	private static void checkReload() {
		Map<?, ?> m = GeckoLibCache.getBakedModels();
		if (m != seenModels) { seenModels = m; EXISTS.clear(); }
	}

	static boolean exists(ResourceLocation tex) {
		checkReload();
		return EXISTS.computeIfAbsent(tex, l -> Minecraft.getInstance().getResourceManager().getResource(l).isPresent());
	}

	static boolean hasModel(WindFxEntity e) {
		checkReload();
		return GeckoLibCache.getBakedModels().containsKey(model(e));
	}

	// ---- drawing

	@Override
	public boolean shouldRender(WindFxEntity e, Frustum f, double x, double y, double z) {
		// a 6-block funnel on a half-block entity: the frustum test would drop it whenever its foot is off screen
		return e.distanceToSqr(x, y, z) < 128 * 128;
	}

	@Override
	public void render(WindFxEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		life = e.lifeAlpha(pt);
		if (life > 0.003f) {
			veil = WindMaterials.airReady();
			if (e.kind() == WindFxEntity.Kind.VACUUM) VacuumFx.render(e, pt, ps, buf, life); // drawn in code: breath stream and bubble
			else if (!hasModel(e)) fallbackCube(e, pt, ps, buf, light);
			else {
				pass = AIR;
				super.render(e, yaw, pt, ps, buf, light);
				if (veil && WindMaterials.airBloom(tex(e), glow(e)) != null) {
					pass = BLOOM;
					super.render(e, yaw, pt, ps, buf, light);
				}
				pass = AIR;
			}
		}
		float r = lightRadius(e);
		if (r > 0 && life > 0.01f) HolyFxClient.lasting(e.getId(), anchor(e, pt).add(0, lightHeight(e), 0), r, 0.9f * life, LR, LG, LB);
	}

	@Override
	public RenderType getRenderType(WindFxEntity e, ResourceLocation texture, @Nullable MultiBufferSource buf, float pt) {
		if (pass == BLOOM) {
			RenderType rt = bloomType(e);
			if (rt != null) return rt;
		}
		if (gale(e)) return WindMaterials.gale(tex(e), WindMaterials.shape(e.kind().model));
		return WindMaterials.air(tex(e), glow(e));
	}

	@Nullable
	private static RenderType bloomType(WindFxEntity e) {
		return gale(e) ? WindMaterials.galeBloom(tex(e), WindMaterials.shape(e.kind().model)) : WindMaterials.airBloom(tex(e), glow(e));
	}

	@Override
	public Color getRenderColor(WindFxEntity e, float pt, int light) {
		return new Color(colour(e));
	}

	private int colour(WindFxEntity e) {
		if (!veil) return WindMaterials.fallbackColor(life);
		WindFxEntity.Kind k = e.kind();
		return WindMaterials.color(coreOf(e) * (pass == BLOOM && !gale(e) ? 0.8f : 1f), k.flow, k.fresnel, life);
	}

	@Override
	public void preRender(PoseStack ps, WindFxEntity e, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
	                      boolean isReRender, float pt, int light, int overlay, int colour) {
		super.preRender(ps, e, model, buf, vc, isReRender, pt, light, overlay, colour);
		// stay on the owner smoothly (smoother than the synced position), then the effect's scale
		Vec3 off = anchor(e, pt).subtract(e.getPosition(pt));
		ps.translate(off.x, off.y, off.z);
		float s = Math.max(0.01f, e.scale());
		ps.scale(s, s, s);
	}

	/** GeckoLib turns only living entities: face every wind effect the way it was cast (pitch tilts it). */
	@Override
	protected void applyRotations(WindFxEntity e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		super.applyRotations(e, ps, age, yaw, pt, nativeScale);
		ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		float pitch = Mth.lerp(pt, e.xRotO, e.getXRot());
		if (pitch != 0) ps.mulPose(Axis.XP.rotationDegrees(pitch));
	}

	/** Where the effect is this frame: on its owner if it follows one. */
	static Vec3 anchor(WindFxEntity e, float pt) {
		Entity t = e.target();
		if (t != null) return t.getEyePosition(pt);
		if (e.follows()) {
			Entity o = e.owner();
			if (o != null) return o.getPosition(pt).add(0, e.yOff(), 0);
		}
		return e.getPosition(pt);
	}

	static float lightRadius(WindFxEntity e) {
		float s = e.scale();
		return switch (e.kind()) {
			case TORNADO -> 6 * s;
			case VACUUM -> e.tickCount > com.maxi.paths.wind.WindVacuum.FORM ? 2.5f * s : 0; // s = the bubble's radius
			case WARD -> 3.5f * s;
			case SICKLE -> 3 * s;
			case GUST -> 2.5f * s;
			case RING -> e.tickCount < 8 ? 5 * s : 0;
			case CLOUD -> 0;
		};
	}

	static float lightHeight(WindFxEntity e) {
		return switch (e.kind()) {
			case TORNADO -> 2f * e.scale();
			case WARD -> 1f - e.yOff();
			case RING -> 0.5f;
			default -> 0f;
		};
	}

	/**
	 * No model yet: a plain cube (half a block, times the scale), turning slowly, in the air material, so the effect is
	 * still seen where it is. Only a stand-in until tools/gen_wind_models.js has exported the kind's model.
	 */
	private void fallbackCube(WindFxEntity e, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		ps.pushPose();
		Vec3 off = anchor(e, pt).subtract(e.getPosition(pt));
		ps.translate(off.x, off.y + 0.5 * e.scale(), off.z);
		ps.mulPose(Axis.YP.rotationDegrees((e.tickCount + pt) * 6f));
		float h = 0.5f * Math.max(0.01f, e.scale());
		pass = AIR;
		VertexConsumer vc = buf.getBuffer(WindMaterials.air(tex(e), glow(e)));
		int argb = colour(e);
		PoseStack.Pose pose = ps.last();
		float[][] q = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
		for (Direction d : Direction.values()) {
			Vector3f n = d.step();
			Vector3f u = d.getAxis() == Direction.Axis.Y ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
			Vector3f v = new Vector3f(n).cross(u);
			for (float[] c : q) {
				vc.addVertex(pose, (n.x + u.x * c[0] + v.x * c[1]) * h, (n.y + u.y * c[0] + v.y * c[1]) * h, (n.z + u.z * c[0] + v.z * c[1]) * h)
						.setColor(argb).setUv(c[0] * 0.5f + 0.5f, c[1] * 0.5f + 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
						.setLight(light).setNormal(pose, n.x, n.y, n.z);
			}
		}
		ps.popPose();
	}
}
