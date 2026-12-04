package com.maxi.client.render;

import com.maxi.Maxi;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.rendertype.VeilRenderType;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * The Wind path's material: moving air (docs/superpowers/plans/2026-12-03-wind-path.md, "The air material"). One Veil
 * program family, {@code maxi:wind/air*} (assets/maxi/pinwheel/shaders/program/wind/), render types in
 * pinwheel/rendertypes/wind/:
 * <ul>
 *   <li>{@link #air}: the painted texture (Sampler0) as translucent air, alpha by Fresnel (clear head-on, dense at grazing
 *       angles), streaks flowing along U, plus the {@code _glow} mask (Sampler1) as an emissive jade core;</li>
 *   <li>{@link #airBloom}: that core once more into Veil's bloom buffer;</li>
 *   <li>{@link #body}: body mode, any entity texture (the player skin) drawn as jade wind over the model.</li>
 * </ul>
 * The vertex colour is not a tint: pack it with {@link #color} (r core, g flow speed, b Fresnel strength, a life).
 * When Veil cannot build the program (compile error, reload in progress) {@link #air} and {@link #body} hand back
 * {@code entityTranslucent} instead: then draw with {@link #fallbackColor} (pale jade). {@link #airBloom} is null then.
 * Never the missing texture, never a crash.
 */
public final class WindMaterials {
	private WindMaterials() {}

	public static final ResourceLocation AIR = Maxi.id("wind/air"), AIR_BLOOM = Maxi.id("wind/air_bloom"), AIR_BODY = Maxi.id("wind/air_body");
	public static final ResourceLocation GALE = Maxi.id("wind/gale"), GALE_BLOOM = Maxi.id("wind/gale_bloom");
	private static final ResourceLocation PROG_GALE = Maxi.id("wind/gale"), PROG_GALE_BLOOM = Maxi.id("wind/gale_bloom");
	private static final ResourceLocation PROG_AIR = Maxi.id("wind/air"), PROG_CORE = Maxi.id("wind/air_core"), PROG_BODY = Maxi.id("wind/air_body");
	/** Vanilla's breeze wind: stands in for a wind texture that is not painted yet. */
	public static final ResourceLocation FALLBACK_TEX = ResourceLocation.withDefaultNamespace("textures/entity/breeze/breeze_wind.png");
	/** Pale jade #A8F0D8: the fallback tint. */
	public static final int PALE_JADE = 0xA8F0D8;

	private static boolean warned;

	/** Translucent moving air with a jade core: tex = painted texture, glow = its _glow mask. */
	public static RenderType air(ResourceLocation tex, ResourceLocation glow) {
		RenderType rt = ready(PROG_AIR) ? veil(AIR, tex.toString(), glow.toString()) : null;
		return rt != null ? rt : RenderType.entityTranslucent(tex);
	}

	/** The jade core into Veil's bloom, or null when Veil cannot draw it (skip the pass then). */
	@Nullable
	public static RenderType airBloom(ResourceLocation tex, ResourceLocation glow) {
		return ready(PROG_CORE) ? veil(AIR_BLOOM, tex.toString(), glow.toString()) : null;
	}

	/** Body mode: the entity's own texture (the player skin) drawn as jade wind. Back faces culled. */
	public static RenderType body(ResourceLocation skin) {
		RenderType rt = ready(PROG_BODY) ? veil(AIR_BODY, skin.toString()) : null;
		return rt != null ? rt : RenderType.entityTranslucent(skin);
	}

	/**
	 * The "Jade Gale" material (tools/gen_wind_fx.js models): flow = streak texture scrolled along U, shape = envelope and
	 * haze colour. Same vertex colour as {@link #air} (r streak brightness). Falls back to {@link #air} without Veil.
	 */
	public static RenderType gale(ResourceLocation flow, ResourceLocation shape) {
		RenderType rt = ready(PROG_GALE) ? veil(GALE, flow.toString(), shape.toString()) : null;
		return rt != null ? rt : air(flow, flow);
	}

	/** The bright streak heads of {@link #gale} into Veil's bloom, or null (skip the pass). */
	@Nullable
	public static RenderType galeBloom(ResourceLocation flow, ResourceLocation shape) {
		return ready(PROG_GALE_BLOOM) ? veil(GALE_BLOOM, flow.toString(), shape.toString()) : null;
	}

	/** The shape texture of a gale model (textures/entity/wind/wind_<kind>_shape.png). */
	public static ResourceLocation shape(String model) { return Maxi.id("textures/entity/wind/" + model + "_shape.png"); }

	/** True when {@link #air} gives the real material (else it is the pale jade fallback). */
	public static boolean airReady() { return ready(PROG_AIR) && veil(AIR, FALLBACK_TEX.toString(), FALLBACK_TEX.toString()) != null; }

	/** True when {@link #body} gives the real material. */
	public static boolean bodyReady() { return ready(PROG_BODY) && veil(AIR_BODY, FALLBACK_TEX.toString()) != null; }

	/**
	 * The vertex colour of the air material (ARGB).
	 *
	 * @param core    jade core strength 0..1 (body mode: jade glow at the outline)
	 * @param speed   flow speed 0 (still) .. 1 (fast)
	 * @param fresnel Fresnel strength 0 (flat, ~0.6 everywhere) .. 1 (clear head-on, dense at grazing angles)
	 * @param life    1 whole .. 0 dispersed
	 */
	public static int color(float core, float speed, float fresnel, float life) {
		return (byte255(life) << 24) | (byte255(core) << 16) | (byte255(speed) << 8) | byte255(fresnel);
	}

	/** The vertex colour for the fallback type: pale jade, see-through, fading with life. */
	public static int fallbackColor(float life) {
		return (byte255(life * 0.55f) << 24) | PALE_JADE;
	}

	private static int byte255(float v) { return Mth.clamp((int) (v * 255f + 0.5f), 0, 255); }

	/** The painted texture of a wind model and its glow mask (textures/entity/wind/wind_<kind>.png, _glow.png). */
	public static ResourceLocation tex(String model) { return Maxi.id("textures/entity/wind/" + model + ".png"); }
	public static ResourceLocation glow(String model) { return Maxi.id("textures/entity/wind/" + model + "_glow.png"); }

	private static boolean ready(ResourceLocation program) {
		try {
			var renderer = VeilRenderSystem.renderer();
			if (renderer == null) return false;
			ShaderProgram sp = renderer.getShaderManager().getShader(program);
			if (sp == null || !sp.isValid()) {
				if (!warned) { warned = true; Maxi.LOG.warn("Wind material {} unavailable, drawing pale jade vanilla instead", program); }
				return false;
			}
			return true;
		} catch (RuntimeException ex) {
			if (!warned) { warned = true; Maxi.LOG.warn("Wind material {} failed: {}", program, ex.toString()); }
			return false;
		}
	}

	@Nullable
	private static RenderType veil(ResourceLocation id, Object... params) {
		try {
			return VeilRenderType.get(id, params);
		} catch (RuntimeException ex) {
			if (!warned) { warned = true; Maxi.LOG.warn("Wind render type {} failed: {}", id, ex.toString()); }
			return null;
		}
	}
}
