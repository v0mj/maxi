package com.maxi.client.render;

import com.maxi.client.anim.PlayerRig;
import com.maxi.client.fx.WindBodyClient;
import com.maxi.client.perf.ClientPerf;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Sturmgestalt (wind_form): the walker's body drawn as jade wind, in the air material's body mode (WindMaterials.body with the
 * player's own skin: only its shape is kept, the colour is air white going pale jade at the outline, streaks flowing over it, a
 * jade glow along the outline). While the body forms and disperses the vertex alpha (the marker's life) dissolves it along smooth
 * streak bands; once whole, the skin and the armour are not drawn (WindBodyMixin, WindArmorMixin): the walker is only wind.
 * <p>
 * Both bodies of a player: the vanilla model (this layer) and the player rig during a cast (PlayerRigRenderer calls {@link #rigPass}).
 */
public class WindBodyLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public WindBodyLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

	/** Jade glow at the outline, flow speed, Fresnel strength of the body (vertex r, g, b). */
	private static final float CORE = 0.85f, FLOW = 0.75f, FRESNEL = 1f;

	@Override
	public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limbSwing, float limbAmount,
	                   float pt, float age, float headYaw, float headPitch) {
		if (p.isInvisible() || p.isSpectator() || buf instanceof ChromeBuffers) return;
		float life = WindBodyClient.life(p, pt);
		if (life <= 0.003f) return;
		long perfT0 = ClientPerf.begin();
		try {
			getParentModel().renderToBuffer(ps, buf.getBuffer(type(p)), light, OverlayTexture.NO_OVERLAY, colour(life));
		} finally {
			ClientPerf.end("WindBodyLayer.render", perfT0);
		}
	}

	/** The same body on the player rig (called right after the skin pass, the pose stack still at the rig's transform). */
	static void rigPass(AbstractClientPlayer p, PlayerRig rig, PoseStack ps, MultiBufferSource buf, int light, float pt) {
		if (p.isInvisible() || buf instanceof ChromeBuffers) return;
		float life = WindBodyClient.life(p, pt);
		if (life <= 0.003f) return;
		// the rig draws white: the air material's vertex colour is put on every vertex on the way to the buffer
		PlayerRigRenderer.chromePass(ps, rig, new Recolor(buf, colour(life)), type(p), light, pt, false);
	}

	private static RenderType type(AbstractClientPlayer p) { return WindMaterials.body(p.getSkin().texture()); }

	private static int colour(float life) {
		return WindMaterials.bodyReady() ? WindMaterials.color(CORE, FLOW, FRESNEL, life) : WindMaterials.fallbackColor(life);
	}

	/** A buffer source whose consumers write one fixed colour (ARGB) on every vertex, whatever colour they are given. */
	static final class Recolor implements MultiBufferSource {
		private final MultiBufferSource in;
		private final int r, g, b, a;

		Recolor(MultiBufferSource in, int argb) {
			this.in = in;
			a = argb >>> 24; r = (argb >> 16) & 0xFF; g = (argb >> 8) & 0xFF; b = argb & 0xFF;
		}

		@Override
		public VertexConsumer getBuffer(RenderType rt) {
			VertexConsumer out = in.getBuffer(rt);
			return new VertexConsumer() {
				@Override public VertexConsumer addVertex(float x, float y, float z) { out.addVertex(x, y, z); return this; }
				@Override public VertexConsumer setColor(int rr, int gg, int bb, int aa) { out.setColor(r, g, b, a); return this; }
				@Override public VertexConsumer setUv(float u, float v) { out.setUv(u, v); return this; }
				@Override public VertexConsumer setUv1(int u, int v) { out.setUv1(u, v); return this; }
				@Override public VertexConsumer setUv2(int u, int v) { out.setUv2(u, v); return this; }
				@Override public VertexConsumer setNormal(float x, float y, float z) { out.setNormal(x, y, z); return this; }
			};
		}
	}
}
