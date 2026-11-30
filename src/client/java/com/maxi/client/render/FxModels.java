package com.maxi.client.render;

import com.maxi.Maxi;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** The hand-built Blockbench spell models (blockbench/*.bbmodel), each with a full-bright glow layer. */
public final class FxModels {
	public enum Kind {
		SPIKE("earth_spike", 1.95f), SLAB("earth_slab", 0.6f), BONE("bone_spike", 1.6f), METEOR("meteor", 1.9f),
		SPEAR("blood_spear", 0), CHAIN("blood_chain", 0), CRESCENT("blood_crescent", 0), SKULL("soul_skull", 0),
		HAND("nature_hand", 0), VINE("vine_segment", 0), LEECH("blood_leech", 0);

		public final String id;
		/** Height of the model in blocks at scale 1. */
		public final float height;
		final ModelLayerLocation layer;
		final ResourceLocation tex, glow;

		Kind(String id, float height) {
			this.id = id;
			this.height = height;
			this.layer = new ModelLayerLocation(Maxi.id(id), "main");
			this.tex = Maxi.id("textures/entity/fx/" + id + ".png");
			this.glow = Maxi.id("textures/entity/fx/" + id + "_glow.png");
		}
	}

	private static final ModelPart[] ROOTS = new ModelPart[Kind.values().length];

	private FxModels() {}

	public static void register() {
		EntityModelLayerRegistry.registerModelLayer(Kind.SPIKE.layer, FxModels::spike);
		EntityModelLayerRegistry.registerModelLayer(Kind.SLAB.layer, FxModels::slab);
		EntityModelLayerRegistry.registerModelLayer(Kind.BONE.layer, FxModels::bone);
		EntityModelLayerRegistry.registerModelLayer(Kind.METEOR.layer, FxModels::meteor);
		EntityModelLayerRegistry.registerModelLayer(Kind.SPEAR.layer, FxModels::spear);
		EntityModelLayerRegistry.registerModelLayer(Kind.CHAIN.layer, FxModels::chain);
		EntityModelLayerRegistry.registerModelLayer(Kind.CRESCENT.layer, FxModels::crescent);
		EntityModelLayerRegistry.registerModelLayer(Kind.SKULL.layer, FxModels::skull);
		EntityModelLayerRegistry.registerModelLayer(Kind.HAND.layer, FxModels::hand);
		EntityModelLayerRegistry.registerModelLayer(Kind.VINE.layer, FxModels::vine);
		EntityModelLayerRegistry.registerModelLayer(Kind.LEECH.layer, FxModels::leech);
	}

	public static void bake(EntityRendererProvider.Context ctx) {
		for (Kind k : Kind.values()) ROOTS[k.ordinal()] = ctx.bakeLayer(k.layer);
	}

	public static ModelPart part(Kind k) { return ROOTS[k.ordinal()]; }

	/** Draws a model standing on the current origin (y = 0 is its base), scaled. */
	public static void render(Kind k, PoseStack ps, MultiBufferSource buf, int light, float scale, int glowAlpha) {
		ModelPart root = ROOTS[k.ordinal()];
		if (root == null) return;
		ps.pushPose();
		ps.scale(-scale, -scale, scale);
		ps.translate(0, -1.501, 0);
		root.render(ps, buf.getBuffer(RenderType.entityCutoutNoCull(k.tex)), light, OverlayTexture.NO_OVERLAY);
		if (glowAlpha > 0) root.render(ps, buf.getBuffer(RenderType.eyes(k.glow)), 0xF000F0, OverlayTexture.NO_OVERLAY, (glowAlpha << 24) | 0xFFFFFF);
		ps.popPose();
	}

	static PartDefinition r(PartDefinition root, String name, int u, int v, float x, float y, float z, float w, float h, float d, float px, float py, float pz, float rx, float ry, float rz) {
		return root.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, CubeDeformation.NONE), PartPose.offsetAndRotation(px, py, pz, rx, ry, rz));
	}

	static PartDefinition base(MeshDefinition m) {
		return m.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
	}

	static LayerDefinition spike() {
		MeshDefinition m = new MeshDefinition();
		PartDefinition root = base(m);
		r(root, "rub3", 28, 42, -1, -2, -1, 2, 2, 2, -4, 0, 8, 0, -0.1745f, 0);
		r(root, "rub2", 18, 42, -1.5f, -2, -1, 3, 2, 2, 4.5f, 0, 6, 0, 0.5236f, 0);
		r(root, "rub1", 10, 42, -1, -2, -1, 2, 2, 2, -7, 0, -4, 0, -0.4363f, 0);
		r(root, "shard3", 0, 42, -1, -7, -1.5f, 2, 7, 3, -2, 0, -5.5f, 0.4189f, -0.5236f, 0.0873f);
		r(root, "shard2", 48, 29, -1.5f, -8, -1.5f, 3, 8, 3, 5.5f, 0, -0.5f, -0.1745f, 0.1745f, -0.4363f);
		r(root, "shard1", 36, 29, -1.5f, -10, -1.5f, 3, 10, 3, -6.5f, 0, 3.5f, 0, -0.3491f, 0.384f);
		r(root, "s6", 28, 29, -1, -5, -1, 2, 5, 2, -1, -25, 0, -0.1745f, -0.3491f, -0.384f);
		r(root, "s5", 16, 29, -1.5f, -6, -1.5f, 3, 6, 3, -0.5f, -20, 0, 0.1396f, 0, 0.3142f);
		r(root, "s4", 0, 29, -2, -6, -2, 4, 6, 4, -0.5f, -15, 0, -0.2094f, -0.7854f, -0.2443f);
		r(root, "s3", 30, 16, -3, -6, -3, 6, 6, 6, -1, -10, 0.5f, 0.1745f, -0.1745f, 0.2094f);
		r(root, "s2", 0, 16, -4, -6, -3.5f, 8, 6, 7, -0.5f, -5, 0, -0.1396f, -0.5236f, -0.1745f);
		r(root, "s1", 0, 0, -5, -6, -5, 10, 6, 10, 0, 0, 0, 0, -0.2618f, 0.0873f);
		return LayerDefinition.create(m, 64, 64);
	}

	static LayerDefinition slab() {
		MeshDefinition m = new MeshDefinition();
		PartDefinition root = base(m);
		r(root, "rub3", 48, 25, -1, -2, -1, 2, 2, 2, -3, 0, 9, 0, -0.6981f, 0);
		r(root, "rub2", 38, 25, -1, -2, -1.5f, 2, 2, 3, 8, 0, -2.5f, 0, 0.6109f, 0);
		r(root, "rub1", 28, 25, -1.5f, -2, -1, 3, 2, 2, -9.5f, 0, 5, 0, -0.4363f, 0);
		r(root, "under", 0, 25, -4, -3, -3, 8, 3, 6, 0, 0, 0, 0, 0.3491f, 0);
		r(root, "edge3", 36, 17, -2, -5, -1.5f, 4, 5, 3, -5, -3, -4.5f, -0.3142f, -0.1745f, -0.5236f);
		r(root, "edge2", 18, 17, -2, -3, -2.5f, 4, 3, 5, -2, -6, 3.5f, 0.2443f, 0.4363f, 0.384f);
		r(root, "edge1", 0, 17, -2.5f, -4, -2, 5, 4, 4, 3.5f, -5, -3, -0.1745f, -0.3491f, -0.3142f);
		r(root, "slab", 0, 0, -7, -5, -6, 14, 5, 12, 0, -1, 0, -0.1047f, -0.2094f, 0.4189f);
		return LayerDefinition.create(m, 64, 64);
	}

	static LayerDefinition meteor() {
		MeshDefinition m = new MeshDefinition();
		PartDefinition root = base(m);
		r(root, "c9", 0, 34, -3, -3.5f, -3.5f, 6, 7, 7, -10, -5.5f, 0.5f, -0.6981f, -0.4363f, 0.1745f);
		r(root, "c8", 30, 18, -3.5f, -3.5f, -4, 7, 7, 8, 8.5f, -20.5f, 6, -0.384f, 0.5236f, -0.3491f);
		r(root, "c7", 0, 18, -3.5f, -4, -4, 7, 8, 8, -5.5f, -24, -5, 0.5236f, -0.2618f, 0.6981f);
		r(root, "c6", 0, 0, -4.5f, -4.5f, -4.5f, 9, 9, 9, -7.5f, -12.5f, 7.5f, -0.2094f, 0.7854f, 0.384f);
		r(root, "c5", 0, 34, -4, -4, -4, 8, 8, 8, 4, -10, 8, -0.6109f, -0.1745f, -0.5236f);
		r(root, "c4", 0, 17, -4.5f, -4, -4.5f, 9, 8, 9, -0.5f, -7, -3.5f, 0.4363f, -0.6981f, -0.1745f);
		r(root, "c3", 0, 0, -4.5f, -4.5f, -4, 9, 9, 8, 1.5f, -23.5f, 0, -0.5236f, 0.2618f, 0.1745f);
		r(root, "c2", 0, 46, -4.5f, -4, -4, 9, 8, 8, -9.5f, -17, -4, 0.2618f, -0.4363f, 0.4363f);
		r(root, "c1", 0, 28, -4.5f, -4.5f, -4.5f, 9, 9, 9, 9.5f, -16.5f, -0.5f, -0.3491f, -0.6109f, -0.2094f);
		r(root, "core", 0, 0, -7, -7, -7, 14, 14, 14, 0, -16, 0, -0.1745f, -0.3491f, 0.1396f);
		return LayerDefinition.create(m, 64, 64);
	}

	static LayerDefinition bone() {
		MeshDefinition m = new MeshDefinition();
		PartDefinition root = base(m);
		r(root, "seg5", 42, 11, -1, -4, -1, 2, 4, 2, 9.5f, -21, 0, 0, -0.3491f, 0.8727f);
		r(root, "seg4", 30, 11, -1.5f, -5, -1.5f, 3, 5, 3, 6, -17.5f, 0, 0, 0, 0.6283f);
		r(root, "seg3", 16, 11, -1.75f, -6, -1.75f, 3.5f, 6, 3.5f, 3.25f, -13, -0.05f, 0, -0.2618f, 0.4189f);
		r(root, "seg2", 0, 11, -2, -6, -2, 4, 6, 4, 1, -8.5f, 0, 0, 0, 0.2443f);
		r(root, "seg1", 40, 0, -2.5f, -6, -2.5f, 5, 6, 5, 0, -3, 0, 0, -0.1745f, 0.1047f);
		r(root, "knob2", 28, 0, -1.5f, -3, -1.5f, 3, 3, 3, -3, 0, 0.5f, -0.2618f, -0.1745f, 0.4363f);
		r(root, "knob", 0, 0, -3.5f, -4, -3.5f, 7, 4, 7, 0, 0, 0, -0.0873f, -0.3491f, 0.1396f);
		return LayerDefinition.create(m, 64, 64);
	}

	static LayerDefinition spear() {
			MeshDefinition meshdefinition = new MeshDefinition();
			PartDefinition partdefinition = meshdefinition.getRoot();
	
			PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create().texOffs(18, 0).addBox(-1.0F, -1.0F, 3.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
			.texOffs(28, 14).addBox(-0.5F, -0.5F, -14.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 24.0F, 0.0F));
	
			PartDefinition drip3_r1 = root.addOrReplaceChild("drip3_r1", CubeListBuilder.create().texOffs(24, 14).addBox(-0.5F, -1.0F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 2.0F, -5.5F, 0.0F, 0.0F, 0.0873F));
	
			PartDefinition drip2_r1 = root.addOrReplaceChild("drip2_r1", CubeListBuilder.create().texOffs(16, 14).addBox(-0.5F, -1.5F, -0.5F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 2.5F, -1.0F, 0.0F, 0.0F, -0.1396F));
	
			PartDefinition drip1_r1 = root.addOrReplaceChild("drip1_r1", CubeListBuilder.create().texOffs(20, 14).addBox(-0.5F, -1.0F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, 2.0F, -3.0F, 0.0F, 0.0F, 0.1745F));
	
			PartDefinition crysB_r1 = root.addOrReplaceChild("crysB_r1", CubeListBuilder.create().texOffs(8, 14).addBox(-0.5F, -0.5F, -1.5F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.8F, 1.8F, -10.5F, -0.2618F, 0.3491F, 0.0F));
	
			PartDefinition crysA_r1 = root.addOrReplaceChild("crysA_r1", CubeListBuilder.create().texOffs(0, 14).addBox(-0.5F, -0.5F, -1.5F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.8F, -1.8F, -10.5F, 0.2618F, -0.3491F, 0.0F));
	
			PartDefinition barbD_r1 = root.addOrReplaceChild("barbD_r1", CubeListBuilder.create().texOffs(40, 9).addBox(-0.5F, -0.5F, -2.0F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.5F, -7.5F, -0.4363F, 0.0F, 0.0F));
	
			PartDefinition barbU_r1 = root.addOrReplaceChild("barbU_r1", CubeListBuilder.create().texOffs(30, 9).addBox(-0.5F, -0.5F, -2.0F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -2.5F, -7.5F, 0.4363F, 0.0F, 0.0F));
	
			PartDefinition barbL_r1 = root.addOrReplaceChild("barbL_r1", CubeListBuilder.create().texOffs(20, 9).addBox(-0.5F, -0.5F, -2.0F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, 0.0F, -7.5F, 0.0F, 0.4363F, 0.0F));
	
			PartDefinition barbR_r1 = root.addOrReplaceChild("barbR_r1", CubeListBuilder.create().texOffs(10, 9).addBox(-0.5F, -0.5F, -2.0F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, 0.0F, -7.5F, 0.0F, -0.4363F, 0.0F));
	
			PartDefinition tip1_r1 = root.addOrReplaceChild("tip1_r1", CubeListBuilder.create().texOffs(0, 9).addBox(-1.0F, -1.0F, -1.5F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
			.texOffs(0, 0).addBox(-1.5F, -1.5F, 0.5F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F))
			.texOffs(50, 9).addBox(-1.5F, -1.5F, 21.5F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -12.5F, 0.0F, 0.0F, 0.7854F));
	
			PartDefinition sh3_r1 = root.addOrReplaceChild("sh3_r1", CubeListBuilder.create().texOffs(50, 0).addBox(-1.0F, -1.0F, -2.5F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -4.5F, 0.0F, 0.0262F, 1.0472F));
	
			PartDefinition sh2_r1 = root.addOrReplaceChild("sh2_r1", CubeListBuilder.create().texOffs(34, 0).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.5F, 0.0F, -0.0262F, 0.5236F));
	
			return LayerDefinition.create(meshdefinition, 64, 64);
		}
	static LayerDefinition chain() {
			MeshDefinition meshdefinition = new MeshDefinition();
			PartDefinition partdefinition = meshdefinition.getRoot();
	
			PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -0.5F, -3.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
			.texOffs(14, 0).addBox(1.0F, -0.5F, -3.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
			.texOffs(28, 0).addBox(-2.0F, -0.5F, -4.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
			.texOffs(38, 0).addBox(-2.0F, -0.5F, 3.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 24.0F, 0.0F));
	
			PartDefinition thorn2_r1 = root.addOrReplaceChild("thorn2_r1", CubeListBuilder.create().texOffs(54, 0).addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, -1.0F, 1.5F, 0.0F, -0.7854F, 0.7854F));
	
			PartDefinition thorn_r1 = root.addOrReplaceChild("thorn_r1", CubeListBuilder.create().texOffs(48, 0).addBox(-1.0F, -0.5F, -0.5F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, 0.0F, -1.5F, 0.0F, -0.4363F, 0.0F));
	
			return LayerDefinition.create(meshdefinition, 64, 64);
		}
	static LayerDefinition crescent() {
			MeshDefinition meshdefinition = new MeshDefinition();
			PartDefinition partdefinition = meshdefinition.getRoot();
	
			PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create().texOffs(40, 13).addBox(-1.0F, -0.5F, -3.0F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 24.0F, 0.0F));
	
			PartDefinition dropD_r1 = root.addOrReplaceChild("dropD_r1", CubeListBuilder.create().texOffs(46, 13).addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-11.0F, 0.0F, -5.0F, 0.0F, -0.5236F, 0.0F));
	
			PartDefinition dropB_r1 = root.addOrReplaceChild("dropB_r1", CubeListBuilder.create().texOffs(36, 13).addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, 0.5F, -2.0F, 0.0F, 0.2618F, 0.0F));
	
			PartDefinition dropA_r1 = root.addOrReplaceChild("dropA_r1", CubeListBuilder.create().texOffs(54, 7).addBox(-0.5F, -0.5F, -1.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(7.0F, 0.0F, -3.0F, 0.0F, -0.3491F, 0.0F));
	
			PartDefinition arc7_r1 = root.addOrReplaceChild("arc7_r1", CubeListBuilder.create().texOffs(18, 13).addBox(-4.0F, -0.5F, -0.5F, 8.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-15.75F, 0.0F, -6.1875F, 0.0F, 0.7679F, 0.0F));
	
			PartDefinition arc6_r1 = root.addOrReplaceChild("arc6_r1", CubeListBuilder.create().texOffs(36, 7).addBox(-3.5F, -1.0F, -1.0F, 7.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-11.25F, 0.0F, -9.9375F, 0.0F, 0.6109F, 0.0F));
	
			PartDefinition arc5_r1 = root.addOrReplaceChild("arc5_r1", CubeListBuilder.create().texOffs(0, 7).addBox(-3.0F, -1.5F, -1.5F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-6.75F, 0.0F, -12.4375F, 0.0F, 0.4014F, 0.0F));
	
			PartDefinition arc4_r1 = root.addOrReplaceChild("arc4_r1", CubeListBuilder.create().texOffs(18, 0).addBox(-3.0F, -2.0F, -1.5F, 6.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.25F, 0.0F, -13.6875F, 0.0F, 0.1396F, 0.0F));
	
			PartDefinition arc3_r1 = root.addOrReplaceChild("arc3_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -2.0F, -1.5F, 6.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.25F, 0.0F, -13.6875F, 0.0F, -0.1396F, 0.0F));
	
			PartDefinition arc2_r1 = root.addOrReplaceChild("arc2_r1", CubeListBuilder.create().texOffs(36, 0).addBox(-3.0F, -1.5F, -1.5F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(6.75F, 0.0F, -12.4375F, 0.0F, -0.4014F, 0.0F));
	
			PartDefinition arc1_r1 = root.addOrReplaceChild("arc1_r1", CubeListBuilder.create().texOffs(18, 7).addBox(-3.5F, -1.0F, -1.0F, 7.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(11.25F, 0.0F, -9.9375F, 0.0F, -0.6109F, 0.0F));
	
			PartDefinition arc0_r1 = root.addOrReplaceChild("arc0_r1", CubeListBuilder.create().texOffs(0, 13).addBox(-4.0F, -0.5F, -0.5F, 8.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(15.75F, 0.0F, -6.1875F, 0.0F, -0.7679F, 0.0F));
	
			return LayerDefinition.create(meshdefinition, 64, 64);
		}
	static LayerDefinition skull() {
			MeshDefinition meshdefinition = new MeshDefinition();
			PartDefinition partdefinition = meshdefinition.getRoot();
	
			PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 5.0F, 7.0F, new CubeDeformation(0.0F))
			.texOffs(0, 12).addBox(-3.0F, 1.0F, -3.0F, 6.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
			.texOffs(56, 19).addBox(-4.0F, 0.5F, -5.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
			.texOffs(60, 19).addBox(3.0F, 0.5F, -5.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 24.0F, 0.0F));
	
			PartDefinition fD2_r1 = root.addOrReplaceChild("fD2_r1", CubeListBuilder.create().texOffs(38, 19).addBox(-0.5F, -0.5F, -2.0F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.2F, 9.5F, -0.2094F, 0.0F, 0.0F));
	
			PartDefinition fD1_r1 = root.addOrReplaceChild("fD1_r1", CubeListBuilder.create().texOffs(0, 19).addBox(-1.0F, -1.0F, -2.5F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 1.0F, 5.0F, -0.1396F, 0.0F, 0.0F));
	
			PartDefinition fC2_r1 = root.addOrReplaceChild("fC2_r1", CubeListBuilder.create().texOffs(26, 19).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.3F, -2.0F, 10.0F, -0.0698F, 0.3142F, 0.0F));
	
			PartDefinition fC1_r1 = root.addOrReplaceChild("fC1_r1", CubeListBuilder.create().texOffs(50, 12).addBox(-1.0F, -1.0F, -2.5F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, -1.5F, 5.5F, 0.0F, 0.2094F, 0.0F));
	
			PartDefinition fB2_r1 = root.addOrReplaceChild("fB2_r1", CubeListBuilder.create().texOffs(14, 19).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.3F, -2.0F, 10.0F, -0.0698F, -0.3142F, 0.0F));
	
			PartDefinition fB1_r1 = root.addOrReplaceChild("fB1_r1", CubeListBuilder.create().texOffs(36, 12).addBox(-1.0F, -1.0F, -2.5F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, -1.5F, 5.5F, 0.0F, -0.2094F, 0.0F));
	
			PartDefinition fA3_r1 = root.addOrReplaceChild("fA3_r1", CubeListBuilder.create().texOffs(48, 19).addBox(-0.5F, -0.5F, -1.5F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -5.5F, 14.0F, 0.2094F, 0.0F, 0.0F));
	
			PartDefinition fA2_r1 = root.addOrReplaceChild("fA2_r1", CubeListBuilder.create().texOffs(22, 12).addBox(-1.0F, -1.0F, -2.5F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -4.2F, 10.0F, 0.1745F, 0.0F, 0.0F));
	
			PartDefinition fA1_r1 = root.addOrReplaceChild("fA1_r1", CubeListBuilder.create().texOffs(30, 0).addBox(-1.5F, -1.5F, -2.5F, 3.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -3.0F, 5.5F, 0.1047F, 0.0F, 0.0F));
	
			return LayerDefinition.create(meshdefinition, 64, 64);
		}

	static LayerDefinition hand() {
			MeshDefinition meshdefinition = new MeshDefinition();
			PartDefinition partdefinition = meshdefinition.getRoot();
	
			PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
	
			PartDefinition wrist = root.addOrReplaceChild("wrist", CubeListBuilder.create().texOffs(0, 16).addBox(-4.0F, -3.0F, 0.0F, 8.0F, 6.0F, 4.0F, new CubeDeformation(0.0F))
			.texOffs(20, 44).addBox(-4.5F, -4.0F, 0.0F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(48, 0).addBox(-5.0F, -3.0F, 1.0F, 1.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(42, 46).addBox(-4.5F, 3.0F, 2.0F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(54, 0).addBox(4.0F, -3.0F, 3.0F, 1.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(18, 47).addBox(-2.0F, -4.0F, 2.0F, 5.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(0, 50).addBox(-1.0F, -5.0F, 1.0F, 3.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));
	
			PartDefinition leaf_4_r1 = wrist.addOrReplaceChild("leaf_4_r1", CubeListBuilder.create().texOffs(12, 50).addBox(-3.0F, -0.5F, -1.0F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, -0.5F, 2.0F, 0.0F, 0.4363F, -0.3491F));
	
			PartDefinition leaf_3_r1 = wrist.addOrReplaceChild("leaf_3_r1", CubeListBuilder.create().texOffs(32, 47).addBox(0.0F, -0.5F, -1.0F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, 0.5F, 4.0F, 0.0F, -0.5236F, 0.2618F));
	
			PartDefinition palm = wrist.addOrReplaceChild("palm", CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, -2.0F, -12.0F, 12.0F, 4.0F, 12.0F, new CubeDeformation(0.0F))
			.texOffs(28, 38).addBox(-2.0F, 2.0F, -9.0F, 6.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
			.texOffs(0, 39).addBox(-2.0F, -3.0F, -9.0F, 5.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
			.texOffs(0, 45).addBox(-6.0F, -3.0F, -6.0F, 5.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
			.texOffs(0, 58).addBox(-6.0F, -4.0F, -5.0F, 3.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));
	
			PartDefinition leaf_6_r1 = palm.addOrReplaceChild("leaf_6_r1", CubeListBuilder.create().texOffs(12, 56).addBox(-0.9F, -0.7F, -2.0F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.9F, -4.8F, -6.0F, 0.1745F, 0.3491F, -0.1745F));
	
			PartDefinition leaf_5_r1 = palm.addOrReplaceChild("leaf_5_r1", CubeListBuilder.create().texOffs(12, 53).addBox(-1.7F, -0.9F, -2.0F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.3F, -5.1F, -5.0F, 0.1745F, -0.2618F, 0.0F));
	
			PartDefinition twig_b_r1 = palm.addOrReplaceChild("twig_b_r1", CubeListBuilder.create().texOffs(20, 39).addBox(-0.5F, -0.5F, -3.0F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.5F, -2.5F, -3.0F, -0.6109F, -0.4363F, 0.0F));
	
			PartDefinition twig_a_r1 = palm.addOrReplaceChild("twig_a_r1", CubeListBuilder.create().texOffs(56, 24).addBox(-0.5F, -0.5F, -3.0F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, -2.5F, -2.0F, -0.6981F, 0.2618F, 0.0F));
	
			PartDefinition flower_a_r1 = palm.addOrReplaceChild("flower_a_r1", CubeListBuilder.create().texOffs(0, 54).addBox(-1.5F, -1.0F, -1.5F, 3.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -3.0F, -6.5F, 0.0F, -0.3491F, 0.1047F));
	
			PartDefinition index_1 = palm.addOrReplaceChild("index_1", CubeListBuilder.create().texOffs(48, 8).addBox(-1.5F, -1.5F, -5.0F, 3.0F, 3.0F, 5.0F, new CubeDeformation(0.0F))
			.texOffs(56, 28).addBox(-1.0F, -2.5F, -1.5F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(4.5F, 0.0F, -12.0F));
	
			PartDefinition leaf_1_r1 = index_1.addOrReplaceChild("leaf_1_r1", CubeListBuilder.create().texOffs(30, 50).addBox(-1.5F, -1.0F, -2.0F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -2.5F, -1.0F, 0.3491F, -0.4363F, 0.0F));
	
			PartDefinition index_2 = index_1.addOrReplaceChild("index_2", CubeListBuilder.create().texOffs(42, 24).addBox(-1.5F, -1.5F, -4.0F, 3.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -5.0F));
	
			PartDefinition index_3 = index_2.addOrReplaceChild("index_3", CubeListBuilder.create().texOffs(28, 32).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
			.texOffs(60, 41).addBox(-0.5F, -0.5F, -4.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -4.0F));
	
			PartDefinition middle_1 = palm.addOrReplaceChild("middle_1", CubeListBuilder.create().texOffs(24, 16).addBox(-1.5F, -1.5F, -6.0F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F))
			.texOffs(12, 59).addBox(-1.0F, -2.5F, -1.5F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(1.5F, 0.0F, -12.0F));
	
			PartDefinition middle_2 = middle_1.addOrReplaceChild("middle_2", CubeListBuilder.create().texOffs(24, 25).addBox(-1.5F, -1.5F, -4.0F, 3.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -6.0F));
	
			PartDefinition middle_3 = middle_2.addOrReplaceChild("middle_3", CubeListBuilder.create().texOffs(52, 31).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
			.texOffs(60, 43).addBox(-0.5F, -0.5F, -4.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -4.0F));
	
			PartDefinition ring_1 = palm.addOrReplaceChild("ring_1", CubeListBuilder.create().texOffs(42, 16).addBox(-1.5F, -1.5F, -5.0F, 3.0F, 3.0F, 5.0F, new CubeDeformation(0.0F))
			.texOffs(20, 59).addBox(-1.0F, -2.5F, -1.5F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-1.5F, 0.0F, -12.0F));
	
			PartDefinition leaf_2_r1 = ring_1.addOrReplaceChild("leaf_2_r1", CubeListBuilder.create().texOffs(22, 56).addBox(-1.5F, -1.0F, -2.0F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -2.5F, -0.5F, 0.4363F, 0.5236F, 0.1745F));
	
			PartDefinition ring_2 = ring_1.addOrReplaceChild("ring_2", CubeListBuilder.create().texOffs(0, 26).addBox(-1.5F, -1.5F, -4.0F, 3.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -5.0F));
	
			PartDefinition ring_3 = ring_2.addOrReplaceChild("ring_3", CubeListBuilder.create().texOffs(52, 36).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
			.texOffs(38, 25).addBox(-0.5F, -0.5F, -4.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -4.0F));
	
			PartDefinition pinky_1 = palm.addOrReplaceChild("pinky_1", CubeListBuilder.create().texOffs(38, 31).addBox(-1.5F, -1.5F, -4.0F, 3.0F, 3.0F, 4.0F, new CubeDeformation(0.0F))
			.texOffs(22, 50).addBox(-1.0F, -2.5F, -1.5F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.5F, 0.0F, -12.0F));
	
			PartDefinition pinky_2 = pinky_1.addOrReplaceChild("pinky_2", CubeListBuilder.create().texOffs(14, 26).addBox(-1.0F, -1.5F, -3.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -4.0F));
	
			PartDefinition pinky_3 = pinky_2.addOrReplaceChild("pinky_3", CubeListBuilder.create().texOffs(50, 41).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
			.texOffs(38, 27).addBox(-0.5F, -0.5F, -4.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -3.0F));
	
			PartDefinition thumb_1 = palm.addOrReplaceChild("thumb_1", CubeListBuilder.create().texOffs(14, 32).addBox(-1.5F, -1.5F, -4.0F, 3.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.5F, 0.0F, -3.0F, 0.0F, -0.5236F, 0.0F));
	
			PartDefinition leaf_thumb_r1 = thumb_1.addOrReplaceChild("leaf_thumb_r1", CubeListBuilder.create().texOffs(22, 53).addBox(-1.5F, -1.0F, -1.5F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -1.5F, -1.5F, 0.2618F, -0.3491F, 0.1745F));
	
			PartDefinition thumb_2 = thumb_1.addOrReplaceChild("thumb_2", CubeListBuilder.create().texOffs(0, 33).addBox(-1.5F, -1.5F, -3.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
			.texOffs(38, 29).addBox(-0.5F, -0.5F, -4.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -4.0F, 0.0F, -0.1745F, 0.0F));
	
			return LayerDefinition.create(meshdefinition, 64, 64);
		}
	static LayerDefinition vine() {
			MeshDefinition meshdefinition = new MeshDefinition();
			PartDefinition partdefinition = meshdefinition.getRoot();
	
			PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.5F, -4.0F, 3.0F, 3.0F, 8.0F, new CubeDeformation(0.0F))
			.texOffs(22, 0).addBox(-2.5F, -1.0F, -4.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(30, 0).addBox(0.5F, -1.0F, -4.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(38, 0).addBox(-1.0F, -2.5F, -2.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(46, 0).addBox(-1.0F, 0.5F, -2.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(54, 0).addBox(0.5F, -1.0F, 0.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(0, 11).addBox(-2.5F, -1.0F, 0.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(8, 11).addBox(-1.0F, 0.5F, 2.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(16, 11).addBox(-1.0F, -2.5F, 2.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(24, 11).addBox(-1.0F, -2.5F, -4.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 24.0F, 0.0F));
	
			PartDefinition leaf_b_r1 = root.addOrReplaceChild("leaf_b_r1", CubeListBuilder.create().texOffs(42, 11).addBox(-3.0F, -0.5F, -1.5F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, 0.0F, -0.5F, 0.0F, 0.4363F, -0.2618F));
	
			PartDefinition leaf_a_r1 = root.addOrReplaceChild("leaf_a_r1", CubeListBuilder.create().texOffs(32, 11).addBox(-1.5F, -1.0F, -2.0F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -1.5F, 2.0F, -0.5236F, -0.2618F, 0.0F));
	
			return LayerDefinition.create(meshdefinition, 64, 64);
		}

	static LayerDefinition leech() {
			MeshDefinition meshdefinition = new MeshDefinition();
			PartDefinition partdefinition = meshdefinition.getRoot();
	
			PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
	
			PartDefinition seg_1 = root.addOrReplaceChild("seg_1", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.5F, 0.0F, 3.0F, 2.5F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(0, 14).addBox(-2.0F, -1.5F, -0.5F, 4.0F, 2.5F, 0.5F, new CubeDeformation(0.0F))
			.texOffs(9, 14).addBox(-0.25F, -1.5F, -0.9F, 0.5F, 0.5F, 0.4F, new CubeDeformation(0.0F))
			.texOffs(11, 14).addBox(-0.25F, 0.4F, -0.9F, 0.5F, 0.5F, 0.4F, new CubeDeformation(0.0F))
			.texOffs(13, 14).addBox(1.25F, -0.5F, -0.9F, 0.5F, 0.5F, 0.4F, new CubeDeformation(0.0F))
			.texOffs(15, 14).addBox(-1.75F, -0.5F, -0.9F, 0.5F, 0.5F, 0.4F, new CubeDeformation(0.0F))
			.texOffs(17, 14).addBox(1.15F, -1.25F, -0.9F, 0.5F, 0.5F, 0.4F, new CubeDeformation(0.0F))
			.texOffs(19, 14).addBox(-1.65F, -1.25F, -0.9F, 0.5F, 0.5F, 0.4F, new CubeDeformation(0.0F))
			.texOffs(21, 14).addBox(1.15F, 0.25F, -0.9F, 0.5F, 0.5F, 0.4F, new CubeDeformation(0.0F))
			.texOffs(23, 14).addBox(-1.65F, 0.25F, -0.9F, 0.5F, 0.5F, 0.4F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -1.0F, -5.0F));
	
			PartDefinition seg_2 = seg_1.addOrReplaceChild("seg_2", CubeListBuilder.create().texOffs(10, 0).addBox(-2.0F, -2.0F, 0.0F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(22, 0).addBox(-2.25F, -2.25F, -0.25F, 4.5F, 3.25F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 2.0F));
	
			PartDefinition seg_3 = seg_2.addOrReplaceChild("seg_3", CubeListBuilder.create().texOffs(0, 5).addBox(-2.0F, -2.0F, 0.0F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(12, 5).addBox(-2.25F, -2.25F, -0.25F, 4.5F, 3.25F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 2.0F));
	
			PartDefinition seg_4 = seg_3.addOrReplaceChild("seg_4", CubeListBuilder.create().texOffs(22, 5).addBox(-1.5F, -1.5F, 0.0F, 3.0F, 2.5F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(0, 10).addBox(-2.25F, -2.25F, -0.25F, 4.5F, 3.25F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 2.0F));
	
			PartDefinition seg_5 = seg_4.addOrReplaceChild("seg_5", CubeListBuilder.create().texOffs(10, 10).addBox(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(18, 10).addBox(-1.75F, -1.75F, -0.25F, 3.5F, 2.75F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 2.0F));
	
			return LayerDefinition.create(meshdefinition, 32, 32);
		}
}
