package com.maxi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * Ascension of the Bone Sovereign: while it lasts the player's body is drawn once more as bone, a shell of ivory bone
 * over the whole figure (the bone block texture on the player model), with a pale glow round it and crimson pulsing
 * through like blood in the marrow. Uses the player model itself, so poses and animations carry over; the crown, mantle,
 * ribs, wings and orbiting bone come from the sovereign model (BoneRenderer).
 */
public class BoneBodyLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public BoneBodyLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

	@Override
	public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limbSwing, float limbAmount,
	                   float pt, float age, float headYaw, float headPitch) {
		if (p.isInvisible() || !BoneGlaiveRenderer.sovereign(p)) return;
		float pulse = 0.5f + 0.5f * Mth.sin(age * 0.18f);
		ps.pushPose();
		ps.scale(1.04f, 1.02f, 1.04f);
		getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucent(BonePasses.TEX)), BonePasses.lit(light),
				OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(150, 236, 226, 206));
		ps.popPose();
		getParentModel().renderToBuffer(ps, buf.getBuffer(HolyRenderTypes.glow(HolyRenderTypes.WHITE)), LightTexture.FULL_BRIGHT,
				OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (60 + 40 * pulse), 255, 236, 210));
		getParentModel().renderToBuffer(ps, buf.getBuffer(HolyRenderTypes.bloom(HolyRenderTypes.WHITE)), LightTexture.FULL_BRIGHT,
				OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, (int) (70 + 80 * pulse), (int) (8 + 6 * pulse), (int) (10 + 6 * pulse)));
	}
}
