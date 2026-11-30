// Made with Blockbench 5.2.2
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class SoulSkullModel<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("maxi", "soul_skull"), "main");
	private final ModelPart root;

	public SoulSkullModel(ModelPart root) {
		this.root = root.getChild("root");
	}

	public static LayerDefinition createBodyLayer() {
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

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {

	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}
}