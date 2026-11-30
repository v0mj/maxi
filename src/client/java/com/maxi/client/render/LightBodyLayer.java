package com.maxi.client.render;

import com.maxi.paths.light.HolyEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Awakening of light (light_avatar): while it lasts, the player's body is drawn a second time as pure light, a gold
 * and white glow over the whole figure with bloom, breathing slowly. Uses the player model itself, so armour, poses
 * and the PAL animations all carry over.
 */
public class LightBodyLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public LightBodyLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

	@Override
	public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limbSwing, float limbAmount,
	                   float pt, float age, float headYaw, float headPitch) {
		if (p.isInvisible() || !awakened(p)) return;
		float pulse = 0.8f + 0.2f * Mth.sin(age * 0.25f);
		getParentModel().renderToBuffer(ps, buf.getBuffer(HolyRenderTypes.glow(HolyRenderTypes.WHITE)), LightTexture.FULL_BRIGHT,
				OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (210 * pulse), 255, 225, 150));
		// the bloom pass needs full alpha; its strength comes from the colour
		getParentModel().renderToBuffer(ps, buf.getBuffer(HolyRenderTypes.bloom(HolyRenderTypes.WHITE)), LightTexture.FULL_BRIGHT,
				OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, (int) (210 * pulse), (int) (160 * pulse), (int) (70 * pulse)));
	}

	/** Whether this player has an awakening of light running (its effect entity follows them). */
	public static boolean awakened(Entity p) {
		var level = Minecraft.getInstance().level;
		if (level == null) return false;
		for (var e : level.entitiesForRendering())
			if (e instanceof HolyEntity h && h.kind() == HolyEntity.AWAKEN && h.ownerId() == p.getId()) return true;
		return false;
	}
}
