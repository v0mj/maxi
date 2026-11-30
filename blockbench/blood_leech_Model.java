// Made with Blockbench 5.2.2
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class BloodLeechModel<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("maxi", "blood_leech"), "main");
	private final ModelPart root;
	private final ModelPart seg_1;
	private final ModelPart seg_2;
	private final ModelPart seg_3;
	private final ModelPart seg_4;
	private final ModelPart seg_5;

	public BloodLeechModel(ModelPart root) {
		this.root = root.getChild("root");
		this.seg_1 = this.root.getChild("seg_1");
		this.seg_2 = this.seg_1.getChild("seg_2");
		this.seg_3 = this.seg_2.getChild("seg_3");
		this.seg_4 = this.seg_3.getChild("seg_4");
		this.seg_5 = this.seg_4.getChild("seg_5");
	}

	public static LayerDefinition createBodyLayer() {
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

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {

	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}
}