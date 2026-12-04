package com.maxi.client.render;

import com.maxi.Maxi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.Color;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The spell models. Earth spike, slab, meteor, bone spike and soul skull are painted GeckoLib models from
 * tools/gen_boss_painted.js (geo/fx_<id>.geo.json, textures/entity/fx/<id>.png + _glow.png), drawn like the bosses: painted
 * texture lit by the world, glow mask through the Veil spectral shader and into bloom. The blood kinds are still the older
 * Blockbench ModelPart models with a full-bright glow layer.
 */
public final class FxModels {
	public enum Kind {
		SPIKE("earth_spike", 1.95f), SLAB("earth_slab", 0.6f), BONE("bone_spike", 1.6f), METEOR("meteor", 1.9f),
		SPEAR("blood_spear", 0), CHAIN("blood_chain", 0), CRESCENT("blood_crescent", 0), SKULL("soul_skull", 0),
		LEECH("blood_leech", 0);

		/** Painted GeckoLib model (geo/fx_<id>.geo.json) instead of a ModelPart layer. */
		boolean geo() { return this == SPIKE || this == SLAB || this == BONE || this == METEOR || this == SKULL; }

		/** Tint on the glow mask: earth's white-hot crack cores would otherwise bloom to plain white. */
		int glowTint() { return this == SPIKE || this == SLAB || this == METEOR ? 0xFFA040 : 0xFFFFFF; }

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
		EntityModelLayerRegistry.registerModelLayer(Kind.SPEAR.layer, FxModels::spear);
		EntityModelLayerRegistry.registerModelLayer(Kind.CHAIN.layer, FxModels::chain);
		EntityModelLayerRegistry.registerModelLayer(Kind.CRESCENT.layer, FxModels::crescent);
		EntityModelLayerRegistry.registerModelLayer(Kind.LEECH.layer, FxModels::leech);
	}

	public static void bake(EntityRendererProvider.Context ctx) {
		for (Kind k : Kind.values()) if (!k.geo()) ROOTS[k.ordinal()] = ctx.bakeLayer(k.layer);
	}

	public static ModelPart part(Kind k) { return ROOTS[k.ordinal()]; }

	/** Draws a model standing on the current origin (y = 0 is its base), scaled. */
	public static void render(Kind k, PoseStack ps, MultiBufferSource buf, int light, float scale, int glowAlpha) {
		if (k.geo()) { Fx.of(k).draw(ps, buf, light, scale, glowAlpha); return; }
		ModelPart root = ROOTS[k.ordinal()];
		if (root == null) return;
		ps.pushPose();
		ps.scale(-scale, -scale, scale);
		ps.translate(0, -1.501, 0);
		root.render(ps, buf.getBuffer(RenderType.entityCutoutNoCull(k.tex)), light, OverlayTexture.NO_OVERLAY);
		if (glowAlpha > 0) root.render(ps, buf.getBuffer(RenderType.eyes(k.glow)), 0xF000F0, OverlayTexture.NO_OVERLAY, (glowAlpha << 24) | 0xFFFFFF);
		ps.popPose();
	}

	/** One static model per kind: no animation, so a single shared animatable is enough. */
	private static final class Fx implements GeoAnimatable {
		private static final Fx[] ALL = new Fx[Kind.values().length];
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		private final Renderer renderer;

		private Fx(Kind k) { renderer = new Renderer(k); }

		static Fx of(Kind k) {
			Fx f = ALL[k.ordinal()];
			return f != null ? f : (ALL[k.ordinal()] = new Fx(k));
		}

		@Override public void registerControllers(AnimatableManager.ControllerRegistrar c) {}
		@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
		@Override public double getTick(Object o) { return 0; }

		void draw(PoseStack ps, MultiBufferSource buf, int light, float scale, int glowAlpha) {
			ps.pushPose();
			ps.scale(scale, scale, scale);
			renderer.colour = Color.WHITE;
			renderer.render(ps, this, buf, BoneMaterials.solid(renderer.kind.tex), null, light, 0);
			if (glowAlpha > 0) {
				int t = renderer.kind.glowTint(), r = t >> 16 & 255, g = t >> 8 & 255, b = t & 255;
				renderer.colour = Color.ofARGB(glowAlpha, r, g, b);
				renderer.render(ps, this, buf, BoneMaterials.spectral(renderer.kind.glow), null, 0xF000F0, 0);
				renderer.colour = Color.ofARGB(glowAlpha, r * 7 / 10, g * 7 / 10, b * 7 / 10);
				renderer.render(ps, this, buf, BoneMaterials.spectralBloom(renderer.kind.glow), null, 0xF000F0, 0);
			}
			ps.popPose();
		}
	}

	private static final class Renderer extends GeoObjectRenderer<Fx> {
		final Kind kind;
		Color colour = Color.WHITE;

		Renderer(Kind k) {
			super(new GeoModel<Fx>() {
				@Override public ResourceLocation getModelResource(Fx a) { return Maxi.id("geo/fx_" + k.id + ".geo.json"); }
				@Override public ResourceLocation getTextureResource(Fx a) { return k.tex; }
				@Override public ResourceLocation getAnimationResource(Fx a) { return Maxi.id("animations/fx_" + k.id + ".animation.json"); }
			});
			kind = k;
		}

		/** Base at the current origin: no block-centring translate. */
		@Override
		public void preRender(PoseStack ps, Fx a, BakedGeoModel model, MultiBufferSource buf, VertexConsumer vc, boolean isReRender, float pt, int light, int overlay, int colour) {
			objectRenderTranslations = new org.joml.Matrix4f(ps.last().pose());
		}

		@Override public Color getRenderColor(Fx a, float pt, int light) { return colour; }
	}

	static PartDefinition r(PartDefinition root, String name, int u, int v, float x, float y, float z, float w, float h, float d, float px, float py, float pz, float rx, float ry, float rz) {
		return root.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, CubeDeformation.NONE), PartPose.offsetAndRotation(px, py, pz, rx, ry, rz));
	}

	static PartDefinition base(MeshDefinition m) {
		return m.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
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
