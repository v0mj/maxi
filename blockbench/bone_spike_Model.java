// Made with Blockbench 5.2.2
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class BoneSpikeModel<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("maxi", "bone_spike"), "main");
	private final ModelPart root;

	public BoneSpikeModel(ModelPart root) {
		this.root = root.getChild("root");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition seg5_r1 = root.addOrReplaceChild("seg5_r1", CubeListBuilder.create().texOffs(42, 11).addBox(-1.0F, -4.0F, -1.0F, 2.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(9.5F, -21.0F, 0.0F, 0.0F, -0.3491F, 0.8727F));

		PartDefinition seg4_r1 = root.addOrReplaceChild("seg4_r1", CubeListBuilder.create().texOffs(30, 11).addBox(-1.5F, -5.0F, -1.5F, 3.0F, 5.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(6.0F, -17.5F, 0.0F, 0.0F, 0.0F, 0.6283F));

		PartDefinition seg3_r1 = root.addOrReplaceChild("seg3_r1", CubeListBuilder.create().texOffs(16, 11).addBox(-1.75F, -6.0F, -1.75F, 3.5F, 6.0F, 3.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.25F, -13.0F, -0.05F, 0.0F, -0.2618F, 0.4189F));

		PartDefinition seg2_r1 = root.addOrReplaceChild("seg2_r1", CubeListBuilder.create().texOffs(0, 11).addBox(-2.0F, -6.0F, -2.0F, 4.0F, 6.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -8.5F, 0.0F, 0.0F, 0.0F, 0.2443F));

		PartDefinition seg1_r1 = root.addOrReplaceChild("seg1_r1", CubeListBuilder.create().texOffs(40, 0).addBox(-2.5F, -6.0F, -2.5F, 5.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -3.0F, 0.0F, 0.0F, -0.1745F, 0.1047F));

		PartDefinition knob2_r1 = root.addOrReplaceChild("knob2_r1", CubeListBuilder.create().texOffs(28, 0).addBox(-1.5F, -3.0F, -1.5F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, 0.0F, 0.5F, -0.2618F, -0.1745F, 0.4363F));

		PartDefinition knob_r1 = root.addOrReplaceChild("knob_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -4.0F, -3.5F, 7.0F, 4.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.0873F, -0.3491F, 0.1396F));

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