package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.ClientMagic;
import com.maxi.magic.PathType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashMap;
import java.util.Map;

/**
 * Knees for the bone charge stance (B). The vanilla player model has no knees and PAL's bend does not draw on it, so while
 * a player holds the bone stance its vanilla legs are hidden (PlayerRendererMixin) and this layer draws legs with knees
 * from the Blockbench model geo/bone_stance_legs.geo.json in the player's own skin. Layers share the pose of the body after
 * PAL's body transform (lean and drop about the hip), so the legs move with it; charge_bone in gen_poses.js is matched to
 * the model so the feet stand on the ground.
 */
public class BoneStanceLegs extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	/** Whether this player shows the bone stance right now (holding B with bone as the first path, or the demo still). */
	public static boolean active(AbstractClientPlayer p) {
		ClientMagic.Charge c = ClientMagic.CHARGERS.get(p.getId());
		if (c != null && c.end < 0) {
			PathType[] ps = c.paths();
			return ps.length > 0 && ps[0] == PathType.BONE;
		}
		ClientMagic.PoseState s = ClientMagic.POSES.get(p.getId());
		return s != null && "charge_bone".equals(s.anim()) && p.tickCount - s.startAge() < s.ticks();
	}

	/** The animatable for one player: only carries the skin to draw with. */
	static final class Legs implements GeoAnimatable {
		ResourceLocation skin;
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		@Override public void registerControllers(AnimatableManager.ControllerRegistrar c) {
			c.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(RawAnimation.begin().thenLoop("loop"))));
		}
		@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
		@Override public double getTick(Object o) { return o instanceof AbstractClientPlayer p ? p.tickCount : 0; }
	}

	private static final Map<Integer, Legs> LEGS = new HashMap<>();

	private static final GeoObjectRenderer<Legs> RENDERER = new GeoObjectRenderer<>(new GeoModel<Legs>() {
		@Override public ResourceLocation getModelResource(Legs a) { return Maxi.id("geo/bone_stance_legs.geo.json"); }
		@Override public ResourceLocation getTextureResource(Legs a) { return a.skin; }
		@Override public ResourceLocation getAnimationResource(Legs a) { return Maxi.id("animations/bone_stance_legs.animation.json"); }
	}) {
		@Override
		public void preRender(PoseStack ps, Legs a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
		                      boolean isReRender, float pt, int light, int overlay, int colour) {
			super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
			ps.translate(-0.5f, -0.51f, -0.5f); // the object renderer centres on a block; these legs stand on the origin
		}
	};

	public BoneStanceLegs(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

	@Override
	public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limbSwing, float limbAmount,
	                   float pt, float age, float headYaw, float headPitch) {
		if (p.isInvisible() || !active(p)) return;
		Legs legs = LEGS.computeIfAbsent(p.getId(), id -> new Legs());
		legs.skin = p.getSkin().texture();
		ps.pushPose();
		// the model part space is upside down with the feet at y = 1.501: back to feet at 0, y up
		ps.translate(0, 1.501f, 0);
		ps.scale(-1, -1, 1);
		RENDERER.render(ps, legs, buf, RenderType.entityTranslucent(legs.skin), null, light, pt);
		ps.popPose();
	}
}
