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
import net.minecraft.client.entity.*;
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
        boolean isScoreboard = false;
        String displayStr = str;

        if (entityIn instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) entityIn;
            Scoreboard board = player.getWorldScoreboard();
            ScoreObjective slot2 = board.getObjectiveInDisplaySlot(2);
            if (slot2 != null) {
                try {
                    int pts = board.getValueFromObjective(player.getName(), slot2).getScorePoints();
                    String expected = pts + " " + slot2.getDisplayName();
                    if (str.equals(expected)) isScoreboard = true;
                } catch (Exception ignored) {}
            }
            
            if (!isScoreboard && SceClientDetector.INSTANCE.isDetected(player.getUniqueID())) {
                int elo = KillTracker.getElo(player.getName());
                displayStr = str + " \u00a7b[" + elo + " ELO]";
            }
        }

        // Suppress the below-name scoreboard score tag for other players when
        // HealthIndicator is active — the module's own overlay replaces it.
        if (isScoreboard && HealthIndicatorModule.INSTANCE != null
                && ModuleConfig.INSTANCE.isEnabled(HealthIndicatorModule.INSTANCE)) {
            return;
        }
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
            int i = 0;
            if (str.equals("deadmau5") || displayStr.equals("deadmau5")) {
                i = -10;
            }
            if (!SettingsManager.INSTANCE.transparentNametags.getBoolean()) {
                final int j = fontrenderer.getStringWidth(displayStr) / 2;
                GlStateManager.disableTexture2D();
                worldrenderer.begin(7, DefaultVertexFormats.POSITION_COLOR);
                worldrenderer.pos((double)(-j - 1), (double)(-1 + i), 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
                worldrenderer.pos((double)(-j - 1), (double)(8 + i), 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
                worldrenderer.pos((double)(j + 1), (double)(8 + i), 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
                worldrenderer.pos((double)(j + 1), (double)(-1 + i), 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
                tessellator.draw();
                GlStateManager.enableTexture2D();
            }
            fontrenderer.drawString(displayStr, -fontrenderer.getStringWidth(displayStr) / 2, i, 553648127);
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            fontrenderer.drawString(displayStr, -fontrenderer.getStringWidth(displayStr) / 2, i, -1);
            // Draw SCE Client logo badge next to nametag for detected SCE users
            if (!isScoreboard && entityIn instanceof EntityPlayer
                    && SceClientDetector.INSTANCE.isDetected(((EntityPlayer) entityIn).getUniqueID())) {
                float hw = fontrenderer.getStringWidth(displayStr) / 2f;
                float padding = 4f;  // Khoảng cách an toàn để Logo không dính vào Ingame Name
                float size = 9f;     // Kích thước chuẩn của Logo
                float lx2 = -hw - padding;
                float lx1 = lx2 - size;
                float ly1 = (float) i;
                float ly2 = ly1 + size;
                GlStateManager.enableTexture2D();
                GlStateManager.color(1f, 1f, 1f, 1f);
                Minecraft.getMinecraft().getTextureManager().bindTexture(me.ethan.sceclient.Client.LOGO);
                worldrenderer.begin(7, DefaultVertexFormats.POSITION_TEX);
                worldrenderer.pos(lx1, ly2, 0).tex(0, 1).endVertex();
                worldrenderer.pos(lx2, ly2, 0).tex(1, 1).endVertex();
                worldrenderer.pos(lx2, ly1, 0).tex(1, 0).endVertex();
                worldrenderer.pos(lx1, ly1, 0).tex(0, 0).endVertex();
                tessellator.draw();
            }
            GlStateManager.enableLighting();
            GlStateManager.disableBlend();
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            GlStateManager.popMatrix();
        }
    }
    
    @Inject(method = { "doRender" }, at = { @At("TAIL") })
    private void doRender(final T entity, final double x, final double y, final double z, final float entityYaw, final float partialTicks, final CallbackInfo ci) {
        if (SettingsManager.INSTANCE.showName.getBoolean() && entity instanceof EntityPlayerSP) {
            NametagRenderer.render(0.0, 0.0, 0.0);
        }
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
