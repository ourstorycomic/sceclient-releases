package me.ethan.sceclient.mixins.client.renderer.entity;

import net.minecraft.entity.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.gui.*;
import org.lwjgl.opengl.*;
import me.ethan.sceclient.features.*;
import net.minecraft.client.renderer.vertex.*;
import net.minecraft.client.renderer.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import me.ethan.sceclient.utils.*;
import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.client.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin({ Render.class })
public abstract class MixinRender<T extends Entity>
{
    @Shadow
    @Final
    protected RenderManager renderManager;
    
    @Shadow
    public abstract FontRenderer getFontRendererFromRenderManager();
    
    /**
     * @author ethan the Clown
     */
    @Overwrite
    protected void renderLivingLabel(final T entityIn, final String str, final double x, final double y, final double z, final int maxDistance) {
        if (!(entityIn instanceof EntityPlayer)) {
            // Vanilla-like render for non-players (mob names etc)
            final double d0 = entityIn.getDistanceSqToEntity(this.renderManager.livingPlayer);
            if (d0 <= maxDistance * maxDistance) {
                final FontRenderer fontrenderer = this.getFontRendererFromRenderManager();
                final float f = 1.6f;
                final float f2 = 0.016666668f * f;
                GlStateManager.pushMatrix();
                GlStateManager.translate((float)x + 0.0f, (float)y + entityIn.height + 0.5f, (float)z);
                GL11.glNormal3f(0.0f, 1.0f, 0.0f);
                GlStateManager.rotate(-this.renderManager.playerViewY, 0.0f, 1.0f, 0.0f);
                GlStateManager.rotate(this.renderManager.playerViewX, 1.0f, 0.0f, 0.0f);
                GlStateManager.scale(-f2, -f2, f2);
                GlStateManager.disableLighting();
                GlStateManager.depthMask(false);
                GlStateManager.disableDepth();
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
                
                final Tessellator tessellator = Tessellator.getInstance();
                final WorldRenderer worldrenderer = tessellator.getWorldRenderer();
                int j = fontrenderer.getStringWidth(str) / 2;
                GlStateManager.disableTexture2D();
                worldrenderer.begin(7, DefaultVertexFormats.POSITION_COLOR);
                worldrenderer.pos((double)(-j - 1), -1.0, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
                worldrenderer.pos((double)(-j - 1), 8.0, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
                worldrenderer.pos((double)(j + 1), 8.0, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
                worldrenderer.pos((double)(j + 1), -1.0, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
                tessellator.draw();
                GlStateManager.enableTexture2D();
                fontrenderer.drawString(str, -j, 0, 553648127);
                GlStateManager.enableDepth();
                GlStateManager.depthMask(true);
                fontrenderer.drawString(str, -j, 0, -1);
                GlStateManager.enableLighting();
                GlStateManager.disableBlend();
                GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
                GlStateManager.popMatrix();
            }
            return;
        }

        // --- SCE Nametag Logic for Players ---
        EntityPlayer player = (EntityPlayer) entityIn;
        
        // Determine if this is a Scoreboard health tag
        boolean isScoreboard = false;
        try {
            Scoreboard board = player.getWorldScoreboard();
            ScoreObjective slot2 = board.getObjectiveInDisplaySlot(2);
            if (slot2 != null) {
                int pts = board.getValueFromObjective(player.getName(), slot2).getScorePoints();
                String expected = pts + " " + slot2.getDisplayName();
                if (str.equals(expected)) isScoreboard = true;
            }
        } catch (Exception ignored) {}

        // Suppress scoreboard health if HealthIndicator module is on
        if (isScoreboard && HealthIndicatorModule.INSTANCE != null && ModuleConfig.INSTANCE.isEnabled(HealthIndicatorModule.INSTANCE)) {
            return;
        }

        double distSq = entityIn.getDistanceSqToEntity(this.renderManager.livingPlayer);
        if (distSq <= maxDistance * maxDistance) {
            NametagRenderer.renderTag(str, x, y, z, !isScoreboard, true, player.getUniqueID());
        }
    }
    

    @Inject(method = { "doRender" }, at = { @At("TAIL") })
    private void doRender(final T entity, final double x, final double y, final double z, final float entityYaw, final float partialTicks, final CallbackInfo ci) {
        // Redundant self-rendering removed to fix triple logo issue
        // The nametag for EntityPlayerSP will now be handled inside renderLivingLabel
    }
    
    @ModifyArg(method = { "renderLivingLabel" }, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;rotate(FFFF)V", ordinal = 1), index = 0)
    private float getViewX(final float viewXIn) {
        final float viewX = PerspectiveModule.INSTANCE.isHeld() ? PerspectiveModule.getCameraPitch() : viewXIn;
        return (SettingsManager.INSTANCE.fixNametagRot.getBoolean() && Minecraft.getMinecraft().gameSettings.thirdPersonView == 2) ? (-viewX) : viewX;
    }
    
    @ModifyArg(method = { "renderLivingLabel" }, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;rotate(FFFF)V", ordinal = 0), index = 0)
    private float getViewY(final float viewY) {
        return PerspectiveModule.INSTANCE.isHeld() ? (-PerspectiveModule.getCameraYaw()) : viewY;
    }

    /**
     * Entity culling: skip shadow+fire rendering for non-player entities
     * that are further than 32 blocks away (1024 sq) when "Entity Culling"
     * is enabled.  Saves hundreds of GL draw calls per frame on busy servers.
     * Players always render fully so combat readability is never affected.
     */
    @Inject(method = "doRenderShadowAndFire",
            at = @At("HEAD"), cancellable = true)
    private void cullDistantEntityShadow(Entity entityIn,
            double x, double y, double z,
            float yaw, float partialTicks, CallbackInfo ci) {
        if (!SettingsManager.INSTANCE.entityCulling.getBoolean()) return;
        if (entityIn instanceof EntityPlayer) return;          // always render player shadows
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;
        double distSq = entityIn.getDistanceSqToEntity(mc.thePlayer);
        if (distSq > 1024.0) {    // > 32 blocks → skip shadow & fire for this entity
            ci.cancel();
        }
    }
}
