// Made with Blockbench 5.2.2
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class MeteorModel<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("maxi", "meteor"), "main");
	private final ModelPart root;

	public MeteorModel(ModelPart root) {
		this.root = root.getChild("root");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition c9_r1 = root.addOrReplaceChild("c9_r1", CubeListBuilder.create().texOffs(0, 34).addBox(-3.0F, -3.5F, -3.5F, 6.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-10.0F, -5.5F, 0.5F, -0.6981F, -0.4363F, 0.1745F));

		PartDefinition c8_r1 = root.addOrReplaceChild("c8_r1", CubeListBuilder.create().texOffs(30, 18).addBox(-3.5F, -3.5F, -4.0F, 7.0F, 7.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.5F, -20.5F, 6.0F, -0.384F, 0.5236F, -0.3491F));

		PartDefinition c7_r1 = root.addOrReplaceChild("c7_r1", CubeListBuilder.create().texOffs(0, 18).addBox(-3.5F, -4.0F, -4.0F, 7.0F, 8.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.5F, -24.0F, -5.0F, 0.5236F, -0.2618F, 0.6981F));

		PartDefinition c6_r1 = root.addOrReplaceChild("c6_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -4.5F, -4.5F, 9.0F, 9.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.5F, -12.5F, 7.5F, -0.2094F, 0.7854F, 0.384F));

		PartDefinition c5_r1 = root.addOrReplaceChild("c5_r1", CubeListBuilder.create().texOffs(0, 34).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.0F, -10.0F, 8.0F, -0.6109F, -0.1745F, -0.5236F));

		PartDefinition c4_r1 = root.addOrReplaceChild("c4_r1", CubeListBuilder.create().texOffs(0, 17).addBox(-4.5F, -4.0F, -4.5F, 9.0F, 8.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, -7.0F, -3.5F, 0.4363F, -0.6981F, -0.1745F));

		PartDefinition c3_r1 = root.addOrReplaceChild("c3_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -4.5F, -4.0F, 9.0F, 9.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, -23.5F, 0.0F, -0.5236F, 0.2618F, 0.1745F));

		PartDefinition c2_r1 = root.addOrReplaceChild("c2_r1", CubeListBuilder.create().texOffs(0, 46).addBox(-4.5F, -4.0F, -4.0F, 9.0F, 8.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.5F, -17.0F, -4.0F, 0.2618F, -0.4363F, 0.4363F));

		PartDefinition c1_r1 = root.addOrReplaceChild("c1_r1", CubeListBuilder.create().texOffs(0, 28).addBox(-4.5F, -4.5F, -4.5F, 9.0F, 9.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(9.5F, -16.5F, -0.5F, -0.3491F, -0.6109F, -0.2094F));

		PartDefinition core_r1 = root.addOrReplaceChild("core_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0F, -7.0F, -7.0F, 14.0F, 14.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -16.0F, 0.0F, -0.1745F, -0.3491F, 0.1396F));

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