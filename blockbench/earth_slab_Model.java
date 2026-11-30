// Made with Blockbench 5.2.2
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class EarthSlabModel<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("maxi", "earth_slab"), "main");
	private final ModelPart root;

	public EarthSlabModel(ModelPart root) {
		this.root = root.getChild("root");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition rub3_r1 = root.addOrReplaceChild("rub3_r1", CubeListBuilder.create().texOffs(48, 25).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, 0.0F, 9.0F, 0.0F, -0.6981F, 0.0F));

		PartDefinition rub2_r1 = root.addOrReplaceChild("rub2_r1", CubeListBuilder.create().texOffs(38, 25).addBox(-1.0F, -2.0F, -1.5F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.0F, 0.0F, -2.5F, 0.0F, 0.6109F, 0.0F));

		PartDefinition rub1_r1 = root.addOrReplaceChild("rub1_r1", CubeListBuilder.create().texOffs(28, 25).addBox(-1.5F, -2.0F, -1.0F, 3.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.5F, 0.0F, 5.0F, 0.0F, -0.4363F, 0.0F));

		PartDefinition under_r1 = root.addOrReplaceChild("under_r1", CubeListBuilder.create().texOffs(0, 25).addBox(-4.0F, -3.0F, -3.0F, 8.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.3491F, 0.0F));

		PartDefinition edge3_r1 = root.addOrReplaceChild("edge3_r1", CubeListBuilder.create().texOffs(36, 17).addBox(-2.0F, -5.0F, -1.5F, 4.0F, 5.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, -3.0F, -4.5F, -0.3142F, -0.1745F, -0.5236F));

		PartDefinition edge2_r1 = root.addOrReplaceChild("edge2_r1", CubeListBuilder.create().texOffs(18, 17).addBox(-2.0F, -3.0F, -2.5F, 4.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, -6.0F, 3.5F, 0.2443F, 0.4363F, 0.384F));

		PartDefinition edge1_r1 = root.addOrReplaceChild("edge1_r1", CubeListBuilder.create().texOffs(0, 17).addBox(-2.5F, -4.0F, -2.0F, 5.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.5F, -5.0F, -3.0F, -0.1745F, -0.3491F, -0.3142F));

		PartDefinition slab_r1 = root.addOrReplaceChild("slab_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0F, -5.0F, -6.0F, 14.0F, 5.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, -0.1047F, -0.2094F, 0.4189F));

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