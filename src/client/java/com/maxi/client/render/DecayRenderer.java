package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.paths.decay.DecayEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws every DecayEntity from its Blockbench model (geo/decay_<model>.geo.json, texture textures/entity/decay_<model>.png,
 * clips rise/loop/end in animations/decay_<model>.animation.json; tools/gen_decay_models.js), scaled by its size and
 * turned to its yaw. The cloud and the blight carry a faint sickly Veil light.
 */
public class DecayRenderer extends GeoEntityRenderer<DecayEntity> {
	public DecayRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<DecayEntity>() {
			private String file(DecayEntity e) { return "decay_" + DecayEntity.MODEL[Mth.clamp(e.kind(), 0, DecayEntity.MODEL.length - 1)]; }
			@Override public ResourceLocation getModelResource(DecayEntity e) { return Maxi.id("geo/" + file(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(DecayEntity e) { return Maxi.id("textures/entity/" + file(e) + ".png"); }
			@Override public ResourceLocation getAnimationResource(DecayEntity e) { return Maxi.id("animations/" + file(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	/** 0 = painted model, 1 = its glow mask through the corruption shader (smoke for the cloud). */
	private int pass;

	@Override
	public void render(DecayEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		// the cloud is only smoke (no solid cubes); everything else: painted model, then the pulsing veins
		if (e.kind() != DecayEntity.CLOUD) { pass = 0; super.render(e, yaw, pt, ps, buf, light); }
		pass = 1;
		super.render(e, yaw, pt, ps, buf, light);
		pass = 0;
		if (e.kind() == DecayEntity.CLOUD || e.kind() == DecayEntity.BLIGHT || e.kind() == DecayEntity.GROUND) {
			float fade = e.ending() ? Math.max(0, (e.life() - e.tickCount - pt) / DecayEntity.END) : Math.min(1, (e.tickCount + pt) / 10f);
			float radius = e.kind() == DecayEntity.BLIGHT ? 9 : 4.5f * e.size();
			HolyFxClient.lasting(e.getId(), e.getPosition(pt).add(0, 1, 0), radius, 0.35f * fade, 0.55f, 0.85f, 0.25f);
		}
	}

	@Override
	protected void applyRotations(DecayEntity e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		super.applyRotations(e, ps, age, yaw, pt, nativeScale);
		ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		float s = e.size();
		ps.scale(s, s, s);
	}

	@Override
	public RenderType getRenderType(DecayEntity e, ResourceLocation tex, @Nullable MultiBufferSource buf, float pt) {
		String m = DecayEntity.MODEL[Mth.clamp(e.kind(), 0, DecayEntity.MODEL.length - 1)];
		if (pass == 1) return e.kind() == DecayEntity.CLOUD ? DecayMaterials.smoke(DecayMaterials.glow(m)) : DecayMaterials.corruption(DecayMaterials.glow(m));
		return RenderType.entityCutoutNoCull(tex);
	}

	/** Glow pass: vertex alpha is the corruption shader's life: it creeps in as the piece rises and is eaten away at its end. */
	@Override
	public software.bernie.geckolib.util.Color getRenderColor(DecayEntity e, float pt, int light) {
		if (pass != 1) return super.getRenderColor(e, pt, light);
		float t = e.tickCount + pt;
		float life = Math.min(Mth.clamp(t / 8f, 0, 1), Mth.clamp((e.life() - t) / DecayEntity.END, 0, 1));
		return software.bernie.geckolib.util.Color.ofARGB((int) (life * 255), 255, 255, 255);
	}
}
