package me.ethan.sceclient.features.tacticalkill;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;

/**
 * ModelTacticalKill - Converted from Blockbench to MCP 1.8.9 format
 * 
 * This model represents a tactical kill animation scene with two entities:
 * - Attacker: The player performing the execution (holding pistol)
 * - Victim: The entity being executed
 * 
 * Note: All rotation angles are stored in radians (MCP 1.8.9 standard)
 * Conversion: degrees * (Math.PI / 180.0) = radians
 */
public class ModelTacticalKill extends ModelBase {

    // Attacker parts (the player performing the execution)
    public ModelRenderer Attacker;
    public ModelRenderer LeftLeg;
    public ModelRenderer Waist;
    public ModelRenderer Head;
    public ModelRenderer Body;
    public ModelRenderer RightArm;
    public ModelRenderer LeftArm;
    public ModelRenderer RightLeg;
    public ModelRenderer pistol;
    
    // Victim parts (the entity being executed)
    public ModelRenderer Victim;
    public ModelRenderer Waist2;
    public ModelRenderer Head2;
    public ModelRenderer Body2;
    public ModelRenderer Right_Arm2;
    public ModelRenderer Left_Arm2;
    public ModelRenderer Right_Leg2;
    public ModelRenderer Left_Leg2;

    public ModelTacticalKill() {
        this.textureWidth = 64;
        this.textureHeight = 64;
        
        // === ATTACKER GROUP ===
        // Root group for attacker, positioned at (1.9, 12, 2) and rotated 180 degrees on Y
        this.Attacker = new ModelRenderer(this, 0, 0);
        this.Attacker.setRotationPoint(1.9F, 12.0F, 2.0F); // South-local
        this.Attacker.rotateAngleY = (float) Math.PI; // Trả lại y như model gốc
        
        // Left Leg - rotated -10 degrees X, -2 degrees Z
        this.LeftLeg = new ModelRenderer(this, 16, 48);
        this.LeftLeg.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F);
        this.LeftLeg.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.LeftLeg.rotateAngleX = -0.1745F; // -10 degrees
        this.LeftLeg.rotateAngleZ = -0.0349F;  // -2 degrees
        this.Attacker.addChild(this.LeftLeg);
        
        // Left Leg overlay (layer)
        ModelRenderer leftLegLayer = new ModelRenderer(this, 0, 48);
        leftLegLayer.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, 0.25F);
        leftLegLayer.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.LeftLeg.addChild(leftLegLayer);
        
        // Waist/hips group
        this.Waist = new ModelRenderer(this, 0, 0);
        this.Waist.setRotationPoint(-1.9F, 0.0F, 0.0F);
        this.Attacker.addChild(this.Waist);
        
        // Head - rotated -6 degrees X, 5 degrees Y
        this.Head = new ModelRenderer(this, 0, 0);
        this.Head.addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, 0.0F);
        this.Head.setRotationPoint(0.0F, -12.0F, 0.0F);
        this.Head.rotateAngleX = -0.1047F; // -6 degrees
        this.Head.rotateAngleY = 0.0873F;   // 5 degrees
        this.Waist.addChild(this.Head);
        
        // Head overlay (hat layer)
        ModelRenderer headLayer = new ModelRenderer(this, 32, 0);
        headLayer.addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, 0.5F);
        headLayer.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.Head.addChild(headLayer);
        
        // Body/Torso
        this.Body = new ModelRenderer(this, 16, 16);
        this.Body.addBox(-4.0F, 0.0F, -2.0F, 8, 12, 4, 0.0F);
        this.Body.setRotationPoint(0.0F, -12.0F, 0.0F);
        this.Waist.addChild(this.Body);
        
        // Body overlay (jacket layer)
        ModelRenderer bodyLayer = new ModelRenderer(this, 16, 32);
        bodyLayer.addBox(-4.0F, 0.0F, -2.0F, 8, 12, 4, 0.25F);
        bodyLayer.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.Body.addChild(bodyLayer);
        
        // Right Arm - rotated -10 degrees X (holding pistol pose)
        this.RightArm = new ModelRenderer(this, 40, 16);
        this.RightArm.addBox(-3.0F, -2.0F, -2.0F, 4, 12, 4, 0.0F);
        this.RightArm.setRotationPoint(-5.0F, -10.0F, 0.0F);
        this.RightArm.rotateAngleX = -0.1745F; // -10 degrees
        this.Waist.addChild(this.RightArm);
        
        // Right Arm overlay
        ModelRenderer rightArmLayer = new ModelRenderer(this, 40, 32);
        rightArmLayer.addBox(-3.0F, -2.0F, -2.0F, 4, 12, 4, 0.25F);
        rightArmLayer.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.RightArm.addChild(rightArmLayer);
        
        // Left Arm - rotated 12 degrees X
        this.LeftArm = new ModelRenderer(this, 32, 48);
        this.LeftArm.addBox(-1.0F, -2.0F, -2.0F, 4, 12, 4, 0.0F);
        this.LeftArm.setRotationPoint(5.0F, -10.0F, 0.0F);
        this.LeftArm.rotateAngleX = 0.2094F; // 12 degrees
        this.Waist.addChild(this.LeftArm);
        
        // Left Arm overlay
        ModelRenderer leftArmLayer = new ModelRenderer(this, 48, 48);
        leftArmLayer.addBox(-1.0F, -2.0F, -2.0F, 4, 12, 4, 0.25F);
        leftArmLayer.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.LeftArm.addChild(leftArmLayer);
        
        // Right Leg - rotated 11 degrees X, 2 degrees Z
        this.RightLeg = new ModelRenderer(this, 0, 16);
        this.RightLeg.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F);
        this.RightLeg.setRotationPoint(-3.8F, 0.0F, 0.0F);
        this.RightLeg.rotateAngleX = 0.1920F; // 11 degrees
        this.RightLeg.rotateAngleZ = 0.0349F;  // 2 degrees
        this.Attacker.addChild(this.RightLeg);
        
        // Right Leg overlay
        ModelRenderer rightLegLayer = new ModelRenderer(this, 0, 32);
        rightLegLayer.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, 0.25F);
        rightLegLayer.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.RightLeg.addChild(rightLegLayer);
        
        // === PISTOL ===
        this.pistol = new ModelRenderer(this, 0, 43);
        this.pistol.setRotationPoint(-3.7F, 13.8F, 5.1F); // Trả lại y như model gốc
        this.pistol.rotateAngleX = 0.2182F;
        
        ModelRenderer cube_r1 = new ModelRenderer(this, 0, 62);
        cube_r1.setRotationPoint(0.0F, 0.4F, -0.2F);
        cube_r1.rotateAngleX = -0.576F;
        cube_r1.addBox(-1.0F, -2.0F, 0.0F, 1, 1, 1);
        this.pistol.addChild(cube_r1);
        
        ModelRenderer cube_r2 = new ModelRenderer(this, 0, 62);
        cube_r2.setRotationPoint(0.0F, 0.8F, -0.4F);
        cube_r2.rotateAngleX = -0.576F;
        cube_r2.addBox(-1.0F, -2.0F, 0.0F, 1, 1, 1);
        this.pistol.addChild(cube_r2);
        
        ModelRenderer cube_r3 = new ModelRenderer(this, 0, 52);
        cube_r3.setRotationPoint(-0.1F, -0.4F, 0.2F);
        cube_r3.rotateAngleX = -0.576F;
        cube_r3.addBox(-1.0F, -1.0F, -2.0F, 1, 1, 3);
        cube_r3.setTextureOffset(0, 59).addBox(-0.8F, -1.0F, -2.0F, 1, 1, 3);
        this.pistol.addChild(cube_r3);
        
        ModelRenderer cube_r4 = new ModelRenderer(this, 3, 54);
        cube_r4.setRotationPoint(0.0F, -0.7F, 0.4F);
        cube_r4.rotateAngleX = -0.576F;
        cube_r4.addBox(-1.0F, -1.0F, -2.0F, 1, 1, 3);
        this.pistol.addChild(cube_r4);
        
        ModelRenderer cube_r5 = new ModelRenderer(this, 7, 58);
        cube_r5.setRotationPoint(-0.1F, -1.4F, -1.4F);
        cube_r5.rotateAngleX = -0.576F;
        cube_r5.addBox(-1.0F, -2.0F, -1.0F, 1, 5, 1);
        cube_r5.setTextureOffset(3, 61).addBox(-1.0F, 3.0F, -1.0F, 1, 2, 1);
        this.pistol.addChild(cube_r5);
        
        ModelRenderer cube_r6 = new ModelRenderer(this, 0, 56);
        cube_r6.setRotationPoint(-0.1F, -1.6F, -2.1F);
        cube_r6.rotateAngleX = -0.576F;
        cube_r6.addBox(-1.0F, -2.0F, -1.0F, 1, 7, 1);
        this.pistol.addChild(cube_r6);
        
        ModelRenderer cube_r7 = new ModelRenderer(this, 1, 61);
        cube_r7.setRotationPoint(-0.1F, 3.9F, -2.6F);
        cube_r7.rotateAngleX = -0.576F;
        cube_r7.addBox(-1.0F, -1.0F, -3.0F, 1, 1, 1);
        this.pistol.addChild(cube_r7);
        
        ModelRenderer cube_r8 = new ModelRenderer(this, 2, 62);
        cube_r8.setRotationPoint(-0.1F, -1.7F, -1.3F);
        cube_r8.rotateAngleX = -0.576F;
        cube_r8.addBox(-1.0F, -2.0F, 0.0F, 1, 1, 1);
        this.pistol.addChild(cube_r8);
        
        ModelRenderer cube_r9 = new ModelRenderer(this, 1, 61);
        cube_r9.setRotationPoint(-0.1F, -1.0F, -0.4F);
        cube_r9.rotateAngleX = -0.576F;
        cube_r9.addBox(-1.0F, -1.0F, -3.0F, 1, 1, 1);
        this.pistol.addChild(cube_r9);
        
        ModelRenderer cube_r10 = new ModelRenderer(this, 1, 61);
        cube_r10.setRotationPoint(-0.1F, 3.8F, -3.6F);
        cube_r10.rotateAngleX = -0.576F;
        cube_r10.addBox(-1.0F, -1.0F, -3.0F, 1, 1, 1);
        this.pistol.addChild(cube_r10);
        
        ModelRenderer cube_r11 = new ModelRenderer(this, 2, 62);
        cube_r11.setRotationPoint(0.0F, -3.4F, 3.2F);
        cube_r11.rotateAngleX = -0.576F;
        cube_r11.addBox(-1.0F, 4.0F, 0.0F, 1, 1, 1);
        this.pistol.addChild(cube_r11);
        
        ModelRenderer cube_r12 = new ModelRenderer(this, 0, 43);
        cube_r12.setRotationPoint(0.0F, 0.7F, 0.7F);
        cube_r12.rotateAngleX = -0.576F;
        cube_r12.addBox(-1.0F, -1.0F, -2.0F, 1, 1, 2);
        this.pistol.addChild(cube_r12);
        
        ModelRenderer cube_r13 = new ModelRenderer(this, 2, 62);
        cube_r13.setRotationPoint(0.0F, -3.7F, 2.8F);
        cube_r13.rotateAngleX = -0.576F;
        cube_r13.addBox(-1.0F, 4.0F, 0.0F, 1, 1, 1);
        this.pistol.addChild(cube_r13);
        
        ModelRenderer cube_r14 = new ModelRenderer(this, 1, 61);
        cube_r14.setRotationPoint(0.0F, -2.6F, -1.3F);
        cube_r14.rotateAngleX = -1.1868F;
        cube_r14.addBox(-1.0F, -1.0F, 0.0F, 1, 1, 1);
        this.pistol.addChild(cube_r14);
        
        ModelRenderer cube_r15 = new ModelRenderer(this, 2, 61);
        cube_r15.setRotationPoint(-0.6F, -3.2F, 0.7F);
        cube_r15.rotateAngleX = -0.576F;
        cube_r15.addBox(0.0F, 3.0F, -1.0F, 1, 2, 1);
        this.pistol.addChild(cube_r15);
        
        ModelRenderer cube_r16 = new ModelRenderer(this, 0, 48);
        cube_r16.setRotationPoint(0.0F, 0.0F, 0.0F);
        cube_r16.rotateAngleX = -0.576F;
        cube_r16.addBox(-1.0F, -1.0F, -2.0F, 1, 1, 3);
        this.pistol.addChild(cube_r16);
        
        // Add pistol to the scene. In the 1.17 model it was a root child.
        // But for animation it usually should follow the attacker or be moved by bones.
        // We'll leave it as a standalone part for the TacticalKillRenderer to handle.
        
        // === VICTIM GROUP ===
        // Root group for victim, positioned in front of the attacker
        this.Victim = new ModelRenderer(this, 0, 0);
        this.Victim.setRotationPoint(0.0F, 12.0F, 36.0F); // Đưa Victim ra phía trước mặt Player
        
        // Victim Waist
        this.Waist2 = new ModelRenderer(this, 0, 0);
        this.Waist2.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.Victim.addChild(this.Waist2);
        
        // Victim Head
        this.Head2 = new ModelRenderer(this, 0, 0);
        this.Head2.addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, 0.0F);
        this.Head2.setRotationPoint(0.0F, -12.0F, 0.0F);
        this.Head2.rotateAngleX = -0.1047F; // -6 degrees
        this.Head2.rotateAngleY = 0.0873F;   // 5 degrees
        this.Waist2.addChild(this.Head2);
        
        // Victim Head overlay
        ModelRenderer head2Layer = new ModelRenderer(this, 32, 0);
        head2Layer.addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, 0.5F);
        head2Layer.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.Head2.addChild(head2Layer);
        
        // Victim Body
        this.Body2 = new ModelRenderer(this, 16, 16);
        this.Body2.addBox(-4.0F, 0.0F, -2.0F, 8, 12, 4, 0.0F);
        this.Body2.setRotationPoint(0.0F, -12.0F, 0.0F);
        this.Waist2.addChild(this.Body2);
        
        // Victim Body overlay
        ModelRenderer body2Layer = new ModelRenderer(this, 16, 32);
        body2Layer.addBox(-4.0F, 0.0F, -2.0F, 8, 12, 4, 0.25F);
        body2Layer.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.Body2.addChild(body2Layer);
        
        // Victim Right Arm
        this.Right_Arm2 = new ModelRenderer(this, 40, 16);
        this.Right_Arm2.addBox(-3.0F, -2.0F, -2.0F, 4, 12, 4, 0.0F);
        this.Right_Arm2.setRotationPoint(-5.0F, -10.0F, 0.0F);
        this.Right_Arm2.rotateAngleX = -0.1745F; // -10 degrees
        this.Waist2.addChild(this.Right_Arm2);
        
        // Victim Right Arm overlay
        ModelRenderer rightArm2Layer = new ModelRenderer(this, 40, 32);
        rightArm2Layer.addBox(-3.0F, -2.0F, -2.0F, 4, 12, 4, 0.25F);
        rightArm2Layer.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.Right_Arm2.addChild(rightArm2Layer);
        
        // Victim Left Arm
        this.Left_Arm2 = new ModelRenderer(this, 32, 48);
        this.Left_Arm2.addBox(-1.0F, -2.0F, -2.0F, 4, 12, 4, 0.0F);
        this.Left_Arm2.setRotationPoint(5.0F, -10.0F, 0.0F);
        this.Left_Arm2.rotateAngleX = 0.2094F; // 12 degrees
        this.Waist2.addChild(this.Left_Arm2);
        
        // Victim Left Arm overlay
        ModelRenderer leftArm2Layer = new ModelRenderer(this, 48, 48);
        leftArm2Layer.addBox(-1.0F, -2.0F, -2.0F, 4, 12, 4, 0.25F);
        leftArm2Layer.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.Left_Arm2.addChild(leftArm2Layer);
        
        // Victim Right Leg
        this.Right_Leg2 = new ModelRenderer(this, 0, 16);
        this.Right_Leg2.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F);
        this.Right_Leg2.setRotationPoint(-1.9F, 0.0F, 0.0F);
        this.Right_Leg2.rotateAngleX = 0.1920F; // 11 degrees
        this.Right_Leg2.rotateAngleZ = 0.0349F; // 2 degrees
        this.Victim.addChild(this.Right_Leg2);
        
        // Victim Right Leg overlay
        ModelRenderer rightLeg2Layer = new ModelRenderer(this, 0, 32);
        rightLeg2Layer.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, 0.25F);
        rightLeg2Layer.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.Right_Leg2.addChild(rightLeg2Layer);
        
        // Victim Left Leg
        this.Left_Leg2 = new ModelRenderer(this, 16, 48);
        this.Left_Leg2.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F);
        this.Left_Leg2.setRotationPoint(1.9F, 0.0F, 0.0F);
        this.Left_Leg2.rotateAngleX = -0.1745F; // -10 degrees
        this.Left_Leg2.rotateAngleZ = -0.0349F; // -2 degrees
        this.Victim.addChild(this.Left_Leg2);
        
        // Victim Left Leg overlay
        ModelRenderer leftLeg2Layer = new ModelRenderer(this, 0, 48);
        leftLeg2Layer.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, 0.25F);
        leftLeg2Layer.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.Left_Leg2.addChild(leftLeg2Layer);
    }

    @Override
    public void render(Entity entityIn, float p_78088_2_, float p_78088_3_, float p_78088_4_, float p_78088_5_, float p_78088_6_, float scale) {
        this.Attacker.render(scale);
        this.Victim.render(scale);
        this.pistol.render(scale);
    }

    /**
     * Resets all model parts to their default rotation angles.
     * Call this when starting or stopping the animation.
     */
    public void resetPose() {
        // Reset Attacker rotations to initial values
        this.Attacker.rotateAngleX = 0.0F;
        this.Attacker.rotateAngleY = (float) Math.PI; // Trả lại y như model gốc
        this.Attacker.rotateAngleZ = 0.0F;
        this.Attacker.setRotationPoint(1.9F, 12.0F, 2.0F);
        this.Attacker.offsetX = 0;
        this.Attacker.offsetY = 0;
        this.Attacker.offsetZ = 0;
        
        this.pistol.rotateAngleX = 0.2182F; // Trả lại y như model gốc
        this.pistol.rotateAngleY = 0.0F;
        this.pistol.rotateAngleZ = 0.0F;
        this.pistol.setRotationPoint(-3.7F, 13.8F, 5.1F);
        this.pistol.offsetX = 0;
        this.pistol.offsetY = 0;
        this.pistol.offsetZ = 0;
        
        this.LeftLeg.rotateAngleX = -0.1745F;
        this.LeftLeg.rotateAngleY = 0.0F;
        this.LeftLeg.rotateAngleZ = -0.0349F;
        this.LeftLeg.setRotationPoint(0.0F, 0.0F, 0.0F);
        
        this.RightLeg.rotateAngleX = 0.1920F;
        this.RightLeg.rotateAngleY = 0.0F;
        this.RightLeg.rotateAngleZ = 0.0349F;
        this.RightLeg.setRotationPoint(-3.8F, 0.0F, 0.0F);
        
        this.Waist.rotateAngleX = 0.0F;
        this.Waist.rotateAngleY = 0.0F;
        this.Waist.rotateAngleZ = 0.0F;
        this.Waist.setRotationPoint(-1.9F, 0.0F, 0.0F);
        
        this.Head.rotateAngleX = -0.1047F;
        this.Head.rotateAngleY = 0.0873F;
        this.Head.rotateAngleZ = 0.0F;
        this.Head.setRotationPoint(0.0F, -12.0F, 0.0F);
        
        this.Body.rotateAngleX = 0.0F;
        this.Body.rotateAngleY = 0.0F;
        this.Body.rotateAngleZ = 0.0F;
        this.Body.setRotationPoint(0.0F, -12.0F, 0.0F);
        
        this.RightArm.rotateAngleX = -0.1745F;
        this.RightArm.rotateAngleY = 0.0F;
        this.RightArm.rotateAngleZ = 0.0F;
        this.RightArm.setRotationPoint(-5.0F, -10.0F, 0.0F);
        
        this.LeftArm.rotateAngleX = 0.2094F;
        this.LeftArm.rotateAngleY = 0.0F;
        this.LeftArm.rotateAngleZ = 0.0F;
        this.LeftArm.setRotationPoint(5.0F, -10.0F, 0.0F);
        
        // Reset Victim rotations
        this.Victim.rotateAngleX = 0.0F;
        this.Victim.rotateAngleY = 0.0F;
        this.Victim.rotateAngleZ = 0.0F;
        this.Victim.setRotationPoint(0.0F, 12.0F, 36.0F); // Đưa Victim ra phía trước mặt Player
        this.Victim.offsetX = 0;
        this.Victim.offsetY = 0;
        this.Victim.offsetZ = 0;
        
        this.Waist2.rotateAngleX = 0.0F;
        this.Waist2.rotateAngleY = 0.0F;
        this.Waist2.rotateAngleZ = 0.0F;
        this.Waist2.setRotationPoint(0.0F, 0.0F, 0.0F);
        
        this.Head2.rotateAngleX = -0.1047F;
        this.Head2.rotateAngleY = 0.0873F;
        this.Head2.rotateAngleZ = 0.0F;
        this.Head2.setRotationPoint(0.0F, -12.0F, 0.0F);
        
        this.Body2.rotateAngleX = 0.0F;
        this.Body2.rotateAngleY = 0.0F;
        this.Body2.rotateAngleZ = 0.0F;
        this.Body2.setRotationPoint(0.0F, -12.0F, 0.0F);
        
        this.Right_Arm2.rotateAngleX = -0.1745F;
        this.Right_Arm2.rotateAngleY = 0.0F;
        this.Right_Arm2.rotateAngleZ = 0.0F;
        this.Right_Arm2.setRotationPoint(-5.0F, -10.0F, 0.0F);
        
        this.Left_Arm2.rotateAngleX = 0.2094F;
        this.Left_Arm2.rotateAngleY = 0.0F;
        this.Left_Arm2.rotateAngleZ = 0.0F;
        this.Left_Arm2.setRotationPoint(5.0F, -10.0F, 0.0F);
        
        this.Right_Leg2.rotateAngleX = 0.1920F;
        this.Right_Leg2.rotateAngleY = 0.0F;
        this.Right_Leg2.rotateAngleZ = 0.0349F;
        this.Right_Leg2.setRotationPoint(-1.9F, 0.0F, 0.0F);
        
        this.Left_Leg2.rotateAngleX = -0.1745F;
        this.Left_Leg2.rotateAngleY = 0.0F;
        this.Left_Leg2.rotateAngleZ = -0.0349F;
        this.Left_Leg2.setRotationPoint(1.9F, 0.0F, 0.0F);
    }
}
