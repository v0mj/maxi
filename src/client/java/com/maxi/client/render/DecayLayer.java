package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.DecayClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The rot on a body, drawn over any living creature's own model (players included), while it lives:
 * - decay from the Decay path's spells: textures/entity/decay_rot_1..4.png, one per stage (Contamination, Deterioration,
 *   Decomposition, Terminal Decay), painted in Blockbench in normalised texture space, so they land on any model's skin:
 *   a darkening over everything, then patches of raw flesh, then bone showing through, then blackened holes and bare
 *   bone over most of the body. The next stage fades in as the decay climbs, so it creeps;
 * - a player is not painted: chunks of its body are carved out (DecayBody), here on the vanilla model's parts.
 */
public class DecayLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
	public static final ResourceLocation[] ROT = new ResourceLocation[5], SELF = new ResourceLocation[5], CRACKS = new ResourceLocation[5];
	static {
		for (int i = 1; i <= 4; i++) {
			ROT[i] = Maxi.id("textures/entity/decay_rot_" + i + ".png");
			SELF[i] = Maxi.id("textures/entity/decay_self_" + i + ".png");
			if (i >= 2) CRACKS[i] = Maxi.id("textures/entity/decay_cracks_" + i + ".png"); // tools/decay_cracks_art.js
		}
	}

	public DecayLayer(RenderLayerParent<T, M> parent) { super(parent); }

	/** Register on every living renderer (LivingEntityFeatureRendererRegistrationCallback). */
	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void attach(LivingEntityRenderer<?, ?> r, java.util.function.Consumer<RenderLayer> add) { add.accept(new DecayLayer(r)); }

	/**
	 * {texture, alpha} passes for a creature that cannot be carved: its rot by how much of its life is gone (DecayBody.healthTier),
	 * the next stage fading in as the health drops. Players, zombies and husks are carved instead (DecayBody).
	 */
	static void passes(LivingEntity e, java.util.function.BiConsumer<ResourceLocation, Float> out) {
		if (DecayBody.carvable(e)) return;
		int s = DecayBody.healthTier(e);
		if (s <= 0) return;
		float lost = e.isDeadOrDying() ? 1 : 1 - e.getHealth() / Math.max(1, e.getMaxHealth());
		float frac = Math.min(1, lost * 4 - (s - 1));
		out.accept(ROT[s], 1f);
		if (s < 4 && frac > 0.02f) out.accept(ROT[s + 1], frac);
	}

	@Override
	public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limbSwing, float limbAmount, float pt, float age, float headYaw, float headPitch) {
		if (e.isInvisible()) return;
		int overlay = LivingEntityRenderer.getOverlayCoords(e, 0);
		passes(e, (tex, a) -> getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucent(tex)), light, overlay,
				FastColor.ARGB32.color((int) (a * 255), 255, 255, 255)));
		// the curse (docs/decay-style.md): crimson cracks in the skin from stage II, and the mark (brand, restraints, ground brand)
		int curse = com.maxi.paths.decay.Decay.stage(DecayClient.intensity(e.getId()));
		if (curse >= 2) getParentModel().renderToBuffer(ps, buf.getBuffer(DecayMaterials.brand(CRACKS[Math.min(4, curse)])),
				net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, overlay, 0xFFFFFFFF);
		DecayMarkRenderer.render(e, ps, buf, light, pt, getParentModel() instanceof HumanoidModel<?>);
		// a rotting body: carved on its parts as posed (its own parts are hidden: LivingRendererDecayMixin), green eyes when transformed
		if (getParentModel() instanceof HumanoidModel<?> hm && DecayBody.carvable(e)) {
			int t = DecayBody.tier(e);
			var js = DecayBody.vanillaJoints(ps, hm);
			if (t > 0 && DecayBody.hidden == e.getId()) {
				if (e instanceof net.minecraft.client.player.AbstractClientPlayer p) DecayBody.render(p, t, js, buf, light);
				else DecayBody.render(e, getTextureLocation(e), false, t, js, buf, light);
			}
			var head = js.get("head");
			if (e instanceof Player) DecayHead.render(head.pose(), head.normal(), t, DecayClient.mode(e.getId()), age, buf, light, pt);
		}
	}
}
