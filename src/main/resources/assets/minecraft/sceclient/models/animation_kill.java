// Made with Blockbench 5.0.7
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class animation_kill - Converted<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("modid", "animation_kill_- converted"), "main");
	private final ModelPart pistol;
	private final ModelPart Attacker;
	private final ModelPart LeftLeg;
	private final ModelPart Waist;
	private final ModelPart Head;
	private final ModelPart Body;
	private final ModelPart RightArm;
	private final ModelPart LeftArm;
	private final ModelPart RightLeg;
	private final ModelPart Victim;
	private final ModelPart Waist2;
	private final ModelPart Head2;
	private final ModelPart Body2;
	private final ModelPart Right_Arm2;
	private final ModelPart Left_Arm2;
	private final ModelPart Right_Leg2;
	private final ModelPart Left_Leg2;

	public animation_kill - Converted(ModelPart root) {
		this.pistol = root.getChild("pistol");
		this.Attacker = root.getChild("Attacker");
		this.LeftLeg = this.Attacker.getChild("LeftLeg");
		this.Waist = this.Attacker.getChild("Waist");
		this.Head = this.Waist.getChild("Head");
		this.Body = this.Waist.getChild("Body");
		this.RightArm = this.Waist.getChild("RightArm");
		this.LeftArm = this.Waist.getChild("LeftArm");
		this.RightLeg = this.Attacker.getChild("RightLeg");
		this.Victim = root.getChild("Victim");
		this.Waist2 = this.Victim.getChild("Waist2");
		this.Head2 = this.Waist2.getChild("Head2");
		this.Body2 = this.Waist2.getChild("Body2");
		this.Right_Arm2 = this.Waist2.getChild("Right_Arm2");
		this.Left_Arm2 = this.Waist2.getChild("Left_Arm2");
		this.Right_Leg2 = this.Victim.getChild("Right_Leg2");
		this.Left_Leg2 = this.Victim.getChild("Left_Leg2");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition pistol = partdefinition.addOrReplaceChild("pistol", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.7F, 13.8F, 5.1F, 0.2182F, 0.0F, 0.0F));

		PartDefinition cube_r1 = pistol.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(0, 62).addBox(-1.0F, -2.0F, 0.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.4F, -0.2F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r2 = pistol.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(0, 62).addBox(-1.0F, -2.0F, 0.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.8F, -0.4F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r3 = pistol.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(0, 52).addBox(-1.0F, -1.0F, -2.0F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(-1, 59).addBox(-0.8F, -1.0F, -2.0F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.1F, -0.4F, 0.2F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r4 = pistol.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(3, 54).addBox(-1.0F, -1.0F, -2.0F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -0.7F, 0.4F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r5 = pistol.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(7, 58).addBox(-1.0F, -2.0F, -1.0F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(3, 61).addBox(-1.0F, 3.0F, -1.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.1F, -1.4F, -1.4F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r6 = pistol.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(0, 56).addBox(-1.0F, -2.0F, -1.0F, 1.0F, 7.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.1F, -1.6F, -2.1F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r7 = pistol.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(1, 61).addBox(-1.0F, -1.0F, -3.0F, 1.0F, 0.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.1F, 3.9F, -2.6F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r8 = pistol.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(2, 62).addBox(-1.0F, -2.0F, 0.0F, 1.0F, 1.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.1F, -1.7F, -1.3F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r9 = pistol.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(1, 61).addBox(-1.0F, -1.0F, -3.0F, 1.0F, 0.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.1F, -1.0F, -0.4F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r10 = pistol.addOrReplaceChild("cube_r10", CubeListBuilder.create().texOffs(1, 61).addBox(-1.0F, -1.0F, -3.0F, 1.0F, 0.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.1F, 3.8F, -3.6F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r11 = pistol.addOrReplaceChild("cube_r11", CubeListBuilder.create().texOffs(2, 62).addBox(-1.0F, 4.0F, 0.0F, 1.0F, 1.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -3.4F, 3.2F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r12 = pistol.addOrReplaceChild("cube_r12", CubeListBuilder.create().texOffs(0, 43).addBox(-1.0F, -1.0F, -2.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.7F, 0.7F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r13 = pistol.addOrReplaceChild("cube_r13", CubeListBuilder.create().texOffs(2, 62).addBox(-1.0F, 4.0F, 0.0F, 1.0F, 1.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -3.7F, 2.8F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r14 = pistol.addOrReplaceChild("cube_r14", CubeListBuilder.create().texOffs(1, 61).addBox(-1.0F, -1.0F, 0.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -2.6F, -1.3F, -1.1868F, 0.0F, 0.0F));

		PartDefinition cube_r15 = pistol.addOrReplaceChild("cube_r15", CubeListBuilder.create().texOffs(2, 61).addBox(0.0F, 3.0F, -1.0F, 0.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.6F, -3.2F, 0.7F, -0.576F, 0.0F, 0.0F));

		PartDefinition cube_r16 = pistol.addOrReplaceChild("cube_r16", CubeListBuilder.create().texOffs(0, 48).addBox(-1.0F, -1.0F, -2.0F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.576F, 0.0F, 0.0F));

		PartDefinition Attacker = partdefinition.addOrReplaceChild("Attacker", CubeListBuilder.create(), PartPose.offsetAndRotation(1.9F, 12.0F, 2.0F, 0.0F, 3.1416F, 0.0F));

		PartDefinition LeftLeg = Attacker.addOrReplaceChild("LeftLeg", CubeListBuilder.create().texOffs(16, 48).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(16, 48).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.1745F, 0.0F, -0.0349F));

		PartDefinition Waist = Attacker.addOrReplaceChild("Waist", CubeListBuilder.create(), PartPose.offset(-1.9F, 0.0F, 0.0F));

		PartDefinition Head = Waist.addOrReplaceChild("Head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.5F)), PartPose.offsetAndRotation(0.0F, -12.0F, 0.0F, -0.1047F, 0.0873F, 0.0F));

		PartDefinition Body = Waist.addOrReplaceChild("Body", CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(16, 32).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)), PartPose.offset(0.0F, -12.0F, 0.0F));

		PartDefinition RightArm = Waist.addOrReplaceChild("RightArm", CubeListBuilder.create().texOffs(40, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(40, 32).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)), PartPose.offsetAndRotation(-5.0F, -10.0F, 0.0F, -0.1745F, 0.0F, 0.0F));

		PartDefinition LeftArm = Waist.addOrReplaceChild("LeftArm", CubeListBuilder.create().texOffs(32, 48).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(48, 48).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)), PartPose.offsetAndRotation(5.0F, -10.0F, 0.0F, 0.2094F, 0.0F, 0.0F));

		PartDefinition RightLeg = Attacker.addOrReplaceChild("RightLeg", CubeListBuilder.create().texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(32, 48).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)), PartPose.offsetAndRotation(-3.8F, 0.0F, 0.0F, 0.192F, 0.0F, 0.0349F));

		PartDefinition Victim = partdefinition.addOrReplaceChild("Victim", CubeListBuilder.create(), PartPose.offset(0.0F, 12.0F, 36.0F));

		PartDefinition Waist2 = Victim.addOrReplaceChild("Waist2", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition Head2 = Waist2.addOrReplaceChild("Head2", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.5F)), PartPose.offsetAndRotation(0.0F, -12.0F, 0.0F, -0.1047F, 0.0873F, 0.0F));

		PartDefinition Body2 = Waist2.addOrReplaceChild("Body2", CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(16, 32).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)), PartPose.offset(0.0F, -12.0F, 0.0F));

		PartDefinition Right_Arm2 = Waist2.addOrReplaceChild("Right_Arm2", CubeListBuilder.create().texOffs(40, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(40, 32).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)), PartPose.offsetAndRotation(-5.0F, -10.0F, 0.0F, -0.1745F, 0.0F, 0.0F));

		PartDefinition Left_Arm2 = Waist2.addOrReplaceChild("Left_Arm2", CubeListBuilder.create().texOffs(32, 48).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(48, 48).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)), PartPose.offsetAndRotation(5.0F, -10.0F, 0.0F, 0.2094F, 0.0F, 0.0F));

		PartDefinition Right_Leg2 = Victim.addOrReplaceChild("Right_Leg2", CubeListBuilder.create().texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(0, 32).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)), PartPose.offsetAndRotation(-1.9F, 0.0F, 0.0F, 0.192F, 0.0F, 0.0349F));

		PartDefinition Left_Leg2 = Victim.addOrReplaceChild("Left_Leg2", CubeListBuilder.create().texOffs(16, 48).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(0, 48).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)), PartPose.offsetAndRotation(1.9F, 0.0F, 0.0F, -0.1745F, 0.0F, -0.0349F));

		return LayerDefinition.create(meshdefinition, 64, 64);
	}

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {

	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		pistol.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		Attacker.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		Victim.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}
}