// Made with Blockbench 5.2.2
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class EarthSpikeModel<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("maxi", "earth_spike"), "main");
	private final ModelPart root;

	public EarthSpikeModel(ModelPart root) {
		this.root = root.getChild("root");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition rub3_r1 = root.addOrReplaceChild("rub3_r1", CubeListBuilder.create().texOffs(28, 42).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, 0.0F, 8.0F, 0.0F, -0.1745F, 0.0F));

		PartDefinition rub2_r1 = root.addOrReplaceChild("rub2_r1", CubeListBuilder.create().texOffs(18, 42).addBox(-1.5F, -2.0F, -1.0F, 3.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.5F, 0.0F, 6.0F, 0.0F, 0.5236F, 0.0F));

		PartDefinition rub1_r1 = root.addOrReplaceChild("rub1_r1", CubeListBuilder.create().texOffs(10, 42).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.0F, 0.0F, -4.0F, 0.0F, -0.4363F, 0.0F));

		PartDefinition shard3_r1 = root.addOrReplaceChild("shard3_r1", CubeListBuilder.create().texOffs(0, 42).addBox(-1.0F, -7.0F, -1.5F, 2.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, 0.0F, -5.5F, 0.4189F, -0.5236F, 0.0873F));

		PartDefinition shard2_r1 = root.addOrReplaceChild("shard2_r1", CubeListBuilder.create().texOffs(48, 29).addBox(-1.5F, -8.0F, -1.5F, 3.0F, 8.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.5F, 0.0F, -0.5F, -0.1745F, 0.1745F, -0.4363F));

		PartDefinition shard1_r1 = root.addOrReplaceChild("shard1_r1", CubeListBuilder.create().texOffs(36, 29).addBox(-1.5F, -10.0F, -1.5F, 3.0F, 10.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-6.5F, 0.0F, 3.5F, 0.0F, -0.3491F, 0.384F));

		PartDefinition s6_r1 = root.addOrReplaceChild("s6_r1", CubeListBuilder.create().texOffs(28, 29).addBox(-1.0F, -5.0F, -1.0F, 2.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, -25.0F, 0.0F, -0.1745F, -0.3491F, -0.384F));

		PartDefinition s5_r1 = root.addOrReplaceChild("s5_r1", CubeListBuilder.create().texOffs(16, 29).addBox(-1.5F, -6.0F, -1.5F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, -20.0F, 0.0F, 0.1396F, 0.0F, 0.3142F));

		PartDefinition s4_r1 = root.addOrReplaceChild("s4_r1", CubeListBuilder.create().texOffs(0, 29).addBox(-2.0F, -6.0F, -2.0F, 4.0F, 6.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, -15.0F, 0.0F, -0.2094F, -0.7854F, -0.2443F));

		PartDefinition s3_r1 = root.addOrReplaceChild("s3_r1", CubeListBuilder.create().texOffs(30, 16).addBox(-3.0F, -6.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, -10.0F, 0.5F, 0.1745F, -0.1745F, 0.2094F));

		PartDefinition s2_r1 = root.addOrReplaceChild("s2_r1", CubeListBuilder.create().texOffs(0, 16).addBox(-4.0F, -6.0F, -3.5F, 8.0F, 6.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, -5.0F, 0.0F, -0.1396F, -0.5236F, -0.1745F));

		PartDefinition s1_r1 = root.addOrReplaceChild("s1_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -6.0F, -5.0F, 10.0F, 6.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -0.2618F, 0.0873F));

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