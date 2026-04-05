package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.*;
import net.minecraft.util.ResourceLocation;

public class ScopeGlintModule extends Module {
    public static ScopeGlintModule INSTANCE;
    private final ResourceLocation glintTex = new ResourceLocation("sceclient/textures/scopeglint.png");

    public final Setting scale;
    public final Setting rotationSpeed;
    public final Setting pulseSpeed;
    public final Setting opacity;

    public ScopeGlintModule() {
        super("Scope Glint", Category.RENDER);
        new Setting(this, "Visuals");
        this.scale = new Setting(this, "Scale").setDefault(0.8f).setRange(0.2f, 2.0f, 0.1f);
        this.opacity = new Setting(this, "Opacity").setDefault(0.8f).setRange(0.1f, 1.0f, 0.1f);
        this.rotationSpeed = new Setting(this, "Rotation Speed").setDefault(5.0f).setRange(0.0f, 20.0f, 1.0f);
        this.pulseSpeed = new Setting(this, "Pulse Speed").setDefault(3.0f).setRange(0.0f, 10.0f, 0.5f);
        
        ScopeGlintModule.INSTANCE = this;
    }

    /**
     * Called from MixinRenderPlayer.doRender
     */
    public void renderGlint(EntityPlayer player, double x, double y, double z, float partialTicks) {
        if (!ModuleConfig.INSTANCE.isEnabled(this)) return;

        ItemStack held = player.getHeldItem();
        if (held == null) return;
        Item item = held.getItem();

        boolean shouldShow = false;

        if (item instanceof ItemBow) {
            // Only show if they are actually pulling the bow
            if (player.getItemInUse() != null && player.getItemInUse().getItem() instanceof ItemBow && player.getItemInUseDuration() > 0) {
                shouldShow = true;
            }
        } else if (item instanceof ItemSnowball || item instanceof ItemEgg || item instanceof ItemEnderPearl || 
                   item instanceof ItemExpBottle || item instanceof ItemFireball) {
            // Throwables always show when held
            shouldShow = true;
        } else if (item instanceof ItemPotion && ItemPotion.isSplash(held.getMetadata())) {
            // Splash potions only
            shouldShow = true;
        }

        if (!shouldShow) return;

        Minecraft mc = Minecraft.getMinecraft();
        
        // Animation calculations
        long time = System.currentTimeMillis();
        float rot = (time / 10.0f * rotationSpeed.getFloat()) % 360f;
        float pulse = (float) Math.sin(time / 1000.0 * pulseSpeed.getFloat() * Math.PI);
        
        // Distance-based scaling: Increase size as entity gets further away
        double distSq = player.getDistanceSqToEntity(mc.getRenderViewEntity());
        double dist = Math.sqrt(distSq);
        float distanceScale = (float) (1.0f + Math.min(dist, 100.0) * 0.03f); // Grow 3% per block, cap at 100 blocks
        
        float currentScale = scale.getFloat() * distanceScale * (1.0f + 0.15f * pulse);

        double renderPosX = x;
        double renderPosY = y + player.getEyeHeight() - 0.2;
        double renderPosZ = z;

        GlStateManager.pushMatrix();
        GlStateManager.translate(renderPosX, renderPosY, renderPosZ);
        
        // Billboard rotation (facing camera)
        GlStateManager.rotate(-mc.getRenderManager().playerViewY, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(mc.getRenderManager().playerViewX, 1.0F, 0.0F, 0.0F);
        
        // Small nudge towards camera to avoid z-fighting with the player model
        GlStateManager.translate(0, 0, 0.1);

        GlStateManager.scale(-0.025F * currentScale, -0.025F * currentScale, 0.025F);
        GlStateManager.rotate(rot, 0, 0, 1); // Spin animation

        mc.getTextureManager().bindTexture(glintTex);
        
        GlStateManager.enableBlend();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        
        // ADMIN OVERRIDE: Only Admins can see glints through walls (ESP)
        if (me.ethan.sceclient.utils.RoleManager.INSTANCE.isLocalAdmin()) {
            GlStateManager.disableDepth();
        }
        
        // Additive blending for a glow effect
        GlStateManager.tryBlendFuncSeparate(770, 1, 1, 0); 
        
        float alpha = opacity.getFloat();
        GlStateManager.color(1.0f, 1.0f, 1.0f, alpha);

        // Draw quad using Tessellator
        net.minecraft.client.renderer.Tessellator tessellator = net.minecraft.client.renderer.Tessellator.getInstance();
        net.minecraft.client.renderer.WorldRenderer worldrenderer = tessellator.getWorldRenderer();
        worldrenderer.begin(7, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION_TEX);
        worldrenderer.pos(-16.0D, -16.0D, 0.0D).tex(0.0D, 0.0D).endVertex();
        worldrenderer.pos(-16.0D, 16.0D, 0.0D).tex(0.0D, 1.0D).endVertex();
        worldrenderer.pos(16.0D, 16.0D, 0.0D).tex(1.0D, 1.0D).endVertex();
        worldrenderer.pos(16.0D, -16.0D, 0.0D).tex(1.0D, 0.0D).endVertex();
        tessellator.draw();

        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.popMatrix();
    }
}
