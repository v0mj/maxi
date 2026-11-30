// Made with Blockbench 5.2.2
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class BloodSpearModel<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("maxi", "blood_spear"), "main");
	private final ModelPart root;

	public BloodSpearModel(ModelPart root) {
		this.root = root.getChild("root");
	}

	public static LayerDefinition createBodyLayer() {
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

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {

	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}
}