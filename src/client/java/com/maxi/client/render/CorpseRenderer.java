package com.maxi.client.render;

import com.maxi.paths.necro.CorpseEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/** Draws the fallen mob itself, lying on its side and darkened. */
public class CorpseRenderer extends EntityRenderer<CorpseEntity> {
	private static final Map<EntityType<?>, Entity> DUMMIES = new HashMap<>();
	private static Level dummyLevel;

	public CorpseRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

	private static Entity dummy(CorpseEntity c) {
		if (dummyLevel != c.level()) { DUMMIES.clear(); dummyLevel = c.level(); }
		EntityType<?> t = c.mobType();
		if (t == null) return null;
		return DUMMIES.computeIfAbsent(t, k -> {
			try { return k.create(c.level()); } catch (Exception ex) { return null; }
		});
	}

	@Override
	public void render(CorpseEntity c, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		Entity d = dummy(c);
		if (d == null) return;
		float sinkIn = Math.min(1, (c.tickCount + pt) / 10f);
		float fade = Math.max(0, (c.tickCount + pt - (CorpseEntity.LIFE - 60)) / 60f);
		ps.pushPose();
		ps.mulPose(Axis.YP.rotationDegrees(-c.getYRot()));
		float w = d.getBbWidth();
		ps.translate(0, w * 0.45 - fade * w, 0);
		ps.mulPose(Axis.ZP.rotationDegrees(90 * sinkIn));
		if (d instanceof LivingEntity le) { le.yBodyRot = le.yBodyRotO = 0; le.yHeadRot = le.yHeadRotO = 0; le.setXRot(0); }
		d.setYRot(0);
		d.yRotO = 0;
		int dark = LightTexture.pack(Math.min(LightTexture.block(light), 5), Math.min(LightTexture.sky(light), 7));
		try {
			Minecraft.getInstance().getEntityRenderDispatcher().render(d, 0, 0, 0, 0, 0, ps, buf, dark);
		} catch (Exception ignored) {}
		ps.popPose();
	}

	@Override
	public ResourceLocation getTextureLocation(CorpseEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
