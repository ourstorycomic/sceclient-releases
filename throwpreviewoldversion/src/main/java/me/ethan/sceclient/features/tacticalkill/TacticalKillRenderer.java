package me.ethan.sceclient.features.tacticalkill;

import me.ethan.sceclient.features.tacticalkill.animation.AnimationData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import java.util.HashMap;
import java.util.Map;

/**
 * TacticalKillRenderer - Handles rendering of the tactical kill animation model.
 * 
 * Responsibilities:
 * 1. Apply interpolated rotations from animation data to ModelTacticalKill parts
 * 2. Render the model at the player's position
 * 3. Handle OpenGL state setup for proper rendering
 * 
 * Bone mapping:
 * - Attacker: Root group for the executing player
 * - LeftLeg, RightLeg, Waist, Head, Body, RightArm, LeftArm: Attacker parts
 * - Victim: Root group for the victim
 * - Waist2, Head2, Body2, Right_Arm2, Left_Arm2, Right_Leg2, Left_Leg2: Victim parts
 */
public class TacticalKillRenderer {
    
    // Singleton instance
    public static final TacticalKillRenderer INSTANCE = new TacticalKillRenderer();
    
    private final ModelTacticalKill model;
    
    // Khai báo đường dẫn tới file texture của súng/vũ khí
    private ResourceLocation gunTexture;
    
    // Maps bone names from JSON to ModelRenderer fields in the model
    private final Map<String, ModelRenderer> boneMap;
    
    private TacticalKillRenderer() {
        this.model = new ModelTacticalKill();
        this.boneMap = new HashMap<>();
        buildBoneMap();
    }
    
    public void setGunTexture(ResourceLocation texture) {
        this.gunTexture = texture;
    }
    
    /**
     * Builds the mapping between animation bone names and model parts.
     * This allows the animation system to control specific model parts by name.
     */
    private void buildBoneMap() {
        // Attacker bones
        boneMap.put("Attacker", model.Attacker);
        boneMap.put("LeftLeg", model.LeftLeg);
        boneMap.put("RightLeg", model.RightLeg);
        boneMap.put("Waist", model.Waist);
        boneMap.put("Head", model.Head);
        boneMap.put("Body", model.Body);
        boneMap.put("RightArm", model.RightArm);
        boneMap.put("LeftArm", model.LeftArm);
        
        // Victim bones
        boneMap.put("Victim", model.Victim);
        boneMap.put("Waist2", model.Waist2);
        boneMap.put("Head2", model.Head2);
        boneMap.put("Body2", model.Body2);
        boneMap.put("Right_Arm2", model.Right_Arm2);
        boneMap.put("Left_Arm2", model.Left_Arm2);
        boneMap.put("Right_Leg2", model.Right_Leg2);
        boneMap.put("Left_Leg2", model.Left_Leg2);
        
        // Thêm Gun vào boneMap để nó có thể nhận animation di chuyển/xoay từ file JSON
        if (model.pistol != null) boneMap.put("pistol", model.pistol);
    }
    
    /**
     * Updates the model's bone rotations based on animation data at the current time.
     * This is called every tick to animate the model smoothly.
     * 
     * @param animationData The loaded animation data
     * @param time Current animation time in seconds
     * @param partialTicks Partial tick for smooth interpolation between frames
     */
    public void updateModel(AnimationData animationData, float time, float partialTicks) {
        if (animationData == null) {
            return;
        }
        
        // Debug
        System.out.println("[TacticalKill] UpdateModel - time: " + time + ", partialTicks: " + partialTicks);
        
        // Khôi phục pose mặc định để cộng dồn animation (tránh lỗi tay chân bị xoắn)
        model.resetPose();
        
        for (Map.Entry<String, ModelRenderer> entry : boneMap.entrySet()) {
            String boneName = entry.getKey();
            ModelRenderer bone = entry.getValue();
            
            // Get interpolated rotation for this bone
            float[] rotation = animationData.getRotation(boneName, time, partialTicks);
            
            // TRẢ LẠI CÔNG THỨC CHUẨN CỦA BẢN TRƯỚC (Bản mà animation mượt, súng dính chặt vào tay)
            bone.rotateAngleX += rotation[0];
            bone.rotateAngleY += rotation[1];
            bone.rotateAngleZ += rotation[2];
            
            // Get interpolated position (delta from setup pose)
            float[] position = animationData.getPosition(boneName, time, partialTicks);
            
            // Trả lại ánh xạ toạ độ chuẩn
            bone.rotationPointX += position[0];
            bone.rotationPointY -= position[1];
            bone.rotationPointZ += position[2];
            
            // Ensure offsets are zero to avoid interference
            bone.offsetX = 0;
            bone.offsetY = 0;
            bone.offsetZ = 0;
        }
    }
    
    /**
     * Resets all model parts to their default pose.
     * Call this when starting or stopping the animation.
     */
    public void resetModel() {
        model.resetPose();
    }
    
    /**
     * Renders the tactical kill model at the player's position.
     * This should be called from the render hook when animation is active.
     * 
     * @param player The local player
     * @param renderManager The entity render manager
     * @param partialTicks Partial tick for smooth rendering
     * @param x Player X position
     * @param y Player Y position  
     * @param z Player Z position
     */
    public void render(EntityPlayer player, RenderManager renderManager, 
                       float partialTicks, double x, double y, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        TacticalKillManager.ActiveAnim anim = TacticalKillManager.INSTANCE.getActiveAnim(player.getUniqueID());
        if (anim == null) return;
        
        // Cập nhật model (chuyển động của xương) dựa trên thời gian thực trước khi render
        float time = (System.currentTimeMillis() - anim.startTime) / 1000.0f;
        updateModel(anim.data, time, partialTicks);
        
        // Save OpenGL state
        GlStateManager.pushMatrix();
        
        // Position at the player's location
        GlStateManager.translate(x, y, z);
        
        // Đóng băng góc xoay camera.
        float yaw = anim.initialYaw;
        GlStateManager.rotate(-yaw, 0, 1, 0);
        
        // Flip model to stand correctly (Minecraft model space is Y-down)
        GlStateManager.scale(-1.0F, -1.0F, 1.0F);
        // Translate up by 24 pixels (1.5 blocks) to stand on ground
        GlStateManager.translate(0.0F, -1.501F, 0.0F);
        
        // Scale: 0.0625 = 1/16 (converts pixels to blocks)
        float scale = 0.0625f;
        
        // Enable lighting
        GlStateManager.enableLighting();
        GlStateManager.enableRescaleNormal();
        
        // Tạm thời giấu súng khỏi Attacker để tránh việc súng bị render đè bằng skin người chơi
        // (nếu súng vô tình được gắn vào Attacker trong Model class)
        if (model.pistol != null) {
            model.pistol.isHidden = true;
        }

        // 1. Render Attacker với skin của chính thực thể thực hiện kill (Hỗ trợ Multiplayer nhìn chuẩn)
        ResourceLocation attackerSkin = net.minecraft.client.resources.DefaultPlayerSkin.getDefaultSkinLegacy();
        if (player instanceof net.minecraft.client.entity.AbstractClientPlayer) {
            attackerSkin = ((net.minecraft.client.entity.AbstractClientPlayer) player).getLocationSkin();
        }
        mc.getTextureManager().bindTexture(attackerSkin);
        if (model.Attacker != null) model.Attacker.render(scale);
        
        if (model.pistol != null) {
            model.pistol.isHidden = false;
        }

        // 2. Render Victim (Đối thủ) với skin của đối thủ
        ResourceLocation victimSkin = net.minecraft.client.resources.DefaultPlayerSkin.getDefaultSkinLegacy();
        if (anim.victim instanceof net.minecraft.client.entity.AbstractClientPlayer) {
            victimSkin = ((net.minecraft.client.entity.AbstractClientPlayer) anim.victim).getLocationSkin();
        } else {
            // Cố gắng tìm skin của đối thủ trong Network/Tablist thông qua Tên nếu Entity đã bị xóa
            if (anim.victimName != null && !anim.victimName.isEmpty() && mc.getNetHandler() != null) {
                net.minecraft.client.network.NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(anim.victimName);
                if (info != null) {
                    victimSkin = info.getLocationSkin();
                }
            }
        }
        mc.getTextureManager().bindTexture(victimSkin);
        if (model.Victim != null) model.Victim.render(scale);
        
        // 3. Render Gun (Vũ khí) với texture riêng biệt
        ResourceLocation tex = anim.gunTexture != null ? anim.gunTexture : this.gunTexture;
        if (tex != null && model.pistol != null) {
            mc.getTextureManager().bindTexture(tex);
            
            GlStateManager.pushMatrix();
            // Nếu súng trong Blockbench của bạn là child (con) của Tay Phải (RightArm), 
            // BẠN CẦN BỎ COMMENT 3 dòng dưới đây để súng dịch chuyển đi theo cánh tay:
            /*
            if (model.Attacker != null) model.Attacker.postRender(scale);
            if (model.Body != null) model.Body.postRender(scale);
            if (model.RightArm != null) model.RightArm.postRender(scale);
            */
            
            model.pistol.render(scale);
            GlStateManager.popMatrix();
        }
        
        // Restore OpenGL state
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
    }
    
    /**
     * Gets the model instance for direct access if needed.
     */
    public ModelTacticalKill getModel() {
        return model;
    }
}
