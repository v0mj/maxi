package com.maxi.client.render;

import com.maxi.Maxi;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

/**
 * The Mirror path's material: liquid chrome (docs/superpowers/plans/2026-12-03-mirror-path.md, "The chrome material"). One Veil
 * shader, {@code maxi:mirror/chrome} (assets/maxi/pinwheel/shaders/program/mirror/), does the whole look: a made-up environment
 * reflected on the (rippled) normal, a hard horizon, white streaks, a cold cyan rim, form / melt front, holes. The texture only
 * gives the alpha cutout and a faint luminance detail.
 * <p>
 * A chrome type wraps a vanilla entity type ({@link #chromeOf}): the vanilla type still binds the texture and the lightmap, then the
 * chrome shader takes over (opaque, no culling, depth write). The per-draw values (how liquid, the form front, the holes) come from
 * {@link ChromeState}; draw through {@link ChromeBuffers} so the state is the one of the scope.
 * <p>
 * If Veil cannot build the shader (compile error, resource reload) the wrapped vanilla type draws tinted silver instead: never the
 * missing texture, never a crash. (Subclass of RenderType only to build one.)
 */
public final class MirrorMaterials extends RenderType {
	private MirrorMaterials() { super("", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {}); }

	public static final ResourceLocation CHROME = Maxi.id("mirror/chrome");
	/** Plain white: the model colour comes entirely from the metal. */
	public static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

	private static final Map<RenderType, RenderType> CACHE = new HashMap<>();
	private static boolean warned;

	/** Chrome with this texture as its alpha mask (a model's own texture: light / dark mask, seams). */
	public static RenderType chrome(ResourceLocation tex) { return chromeOf(RenderType.entityTranslucent(tex)); }

	/** Chrome with no mask at all: every pixel is metal (particles, plain shapes). */
	public static RenderType chromeSolid() { return chrome(WHITE); }

	/**
	 * The chrome version of a vanilla entity render type (quads in the entity vertex format), or null for a type that cannot be
	 * chrome (text, lines, enchant glint: other vertex formats). ChromeBuffers throws those away.
	 */
	@Nullable
	public static RenderType chromeOf(RenderType base) {
		if (base instanceof Chromed) return base;
		if (base.format() != DefaultVertexFormat.NEW_ENTITY || base.mode() != VertexFormat.Mode.QUADS) return null;
		return CACHE.computeIfAbsent(base, Chromed::new);
	}

	/** The shader program if Veil has it compiled, else null. */
	@Nullable
	static ShaderProgram program() {
		try {
			var renderer = VeilRenderSystem.renderer();
			if (renderer == null) return null;
			ShaderProgram sp = renderer.getShaderManager().getShader(CHROME);
			if (sp == null || !sp.isValid()) {
				if (!warned) { warned = true; Maxi.LOG.warn("Chrome shader {} unavailable, drawing silver-tinted vanilla instead", CHROME); }
				return null;
			}
			return sp;
		} catch (RuntimeException ex) {
			if (!warned) { warned = true; Maxi.LOG.warn("Chrome shader failed: {}", ex.toString()); }
			return null;
		}
	}

	private static final class Chromed extends RenderType {
		private final RenderType base;

		Chromed(RenderType base) {
			super("maxi_chrome[" + base + "]", base.format(), base.mode(), base.bufferSize(), false, false, setup(base), clear(base));
			this.base = base;
		}

		private static Runnable setup(RenderType base) {
			return () -> {
				base.setupRenderState();
				ShaderProgram sp = program();
				if (sp != null) {
					VeilRenderSystem.setShader(sp);
					RenderSystem.disableBlend();
					RenderSystem.enableDepthTest();
					RenderSystem.depthFunc(GL11.GL_LEQUAL);
					RenderSystem.depthMask(true);
					RenderSystem.disableCull();
					ChromeState.upload(sp);
				} else {
					RenderSystem.setShaderColor(0.78f, 0.80f, 0.84f, 1f);
				}
			};
		}

		private static Runnable clear(RenderType base) {
			return () -> {
				base.clearRenderState();
				RenderSystem.enableCull();
				RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
			};
		}

		@Override
		public String toString() { return "Chromed[" + base + "]"; }
	}
}
