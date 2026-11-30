// Made with Blockbench 5.2.2
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class BloodCrescentModel<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("maxi", "blood_crescent"), "main");
	private final ModelPart root;

	public BloodCrescentModel(ModelPart root) {
		this.root = root.getChild("root");
	}

	public static LayerDefinition createBodyLayer() {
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

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {

	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}
}