// Made with Blockbench 5.2.2
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class NatureHandModel<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("maxi", "nature_hand"), "main");
	private final ModelPart root;
	private final ModelPart wrist;
	private final ModelPart palm;
	private final ModelPart index_1;
	private final ModelPart index_2;
	private final ModelPart index_3;
	private final ModelPart middle_1;
	private final ModelPart middle_2;
	private final ModelPart middle_3;
	private final ModelPart ring_1;
	private final ModelPart ring_2;
	private final ModelPart ring_3;
	private final ModelPart pinky_1;
	private final ModelPart pinky_2;
	private final ModelPart pinky_3;
	private final ModelPart thumb_1;
	private final ModelPart thumb_2;

	public NatureHandModel(ModelPart root) {
		this.root = root.getChild("root");
		this.wrist = this.root.getChild("wrist");
		this.palm = this.wrist.getChild("palm");
		this.index_1 = this.palm.getChild("index_1");
		this.index_2 = this.index_1.getChild("index_2");
		this.index_3 = this.index_2.getChild("index_3");
		this.middle_1 = this.palm.getChild("middle_1");
		this.middle_2 = this.middle_1.getChild("middle_2");
		this.middle_3 = this.middle_2.getChild("middle_3");
		this.ring_1 = this.palm.getChild("ring_1");
		this.ring_2 = this.ring_1.getChild("ring_2");
		this.ring_3 = this.ring_2.getChild("ring_3");
		this.pinky_1 = this.palm.getChild("pinky_1");
		this.pinky_2 = this.pinky_1.getChild("pinky_2");
		this.pinky_3 = this.pinky_2.getChild("pinky_3");
		this.thumb_1 = this.palm.getChild("thumb_1");
		this.thumb_2 = this.thumb_1.getChild("thumb_2");
	}

	public static LayerDefinition createBodyLayer() {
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

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {

	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}
}