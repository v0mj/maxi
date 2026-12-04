package com.maxi.client.fx;

import com.maxi.paths.wind.WindForm;
import com.maxi.paths.wind.WindFormEntity;
import com.maxi.registry.ModEntities;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * The Wind path's Task 4 pieces on the client: Sturmgestalt's wind body (read from the WindFormEntity marker that rides on the walker,
 * drawn by render/WindBodyLayer) and the Windgeist's renderer. {@link #init} registers them (MaxiClient).
 */
public final class WindBodyClient {
	private WindBodyClient() {}

	public static void init() {
		EntityRendererRegistry.register(ModEntities.WIND_FORM, NoopRenderer::new);
		EntityRendererRegistry.register(ModEntities.WIND_SPIRIT, com.maxi.client.render.WindSpiritRenderer::new);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
			if (renderer instanceof PlayerRenderer pr) helper.register(new com.maxi.client.render.WindBodyLayer(pr));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> WindFormEntity.CLIENT.clear());
		ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> WindFormEntity.CLIENT.clear());
		// shots fly through a wind body on the client too, so no arrow bounces off while the server lets it pass
		WindForm.clientForm = id -> marker(id) != null;
	}

	/** The marker on this player (entity id), or null when their body is not wind. */
	public static WindFormEntity marker(int id) {
		if (WindFormEntity.CLIENT.isEmpty()) return null;
		WindFormEntity m = WindFormEntity.CLIENT.get(id);
		Minecraft mc = Minecraft.getInstance();
		if (m == null) return null;
		if (m.isRemoved() || m.level() != mc.level) { WindFormEntity.CLIENT.remove(id, m); return null; }
		return m;
	}

	/** How much of this player's body is wind, 0 (none) .. 1 (whole). */
	public static float life(AbstractClientPlayer p, float pt) {
		WindFormEntity m = marker(p.getId());
		return m == null ? 0f : m.life(pt);
	}

	/** The whole body is wind: the skin and the armour are not drawn (the wind body stands in their place). */
	public static boolean skinHidden(AbstractClientPlayer p) {
		WindFormEntity m = marker(p.getId());
		return m != null && m.life(0f) >= 0.999f;
	}
}
