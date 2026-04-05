package me.ethan.sceclient.utils;

import net.minecraft.client.*;
import org.lwjgl.opengl.*;
import me.ethan.sceclient.features.modules.*;
import me.ethan.sceclient.features.*;
import net.minecraft.client.renderer.vertex.*;
import net.minecraft.entity.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.*;
import net.minecraft.scoreboard.*;
import me.ethan.sceclient.config.ModuleConfig;

public class NametagRenderer
{
    public static void renderTag(String tag, final double x, final double y, final double z, boolean isName, boolean drawLogo, java.util.UUID playerUuid) {
        if (isName && SettingsManager.INSTANCE.showEloInTab.getBoolean() && playerUuid != null) {
            // Only show ELO if the player is using SCEClient (Detected) or is the local player
            boolean isDetected = SceClientDetector.INSTANCE.isDetected(playerUuid);
            boolean isSelf = Minecraft.getMinecraft().thePlayer != null && 
                             playerUuid.equals(Minecraft.getMinecraft().thePlayer.getUniqueID());

            if (isDetected || isSelf) {
                // Avoid double appending if already has ELO (e.g. from mixin)
                if (!tag.contains("[") || !tag.contains("ELO]")) {
                    RoleManager.PlayerRankInfo info = RoleManager.INSTANCE.getInfo(playerUuid);
                    tag = tag + " \u00a7b[" + info.elo + " ELO]";
                }
            }
        }
        
        final Minecraft mc = Minecraft.getMinecraft();
        final Entity entity = mc.getRenderManager().livingPlayer;
        if (entity != null) {
            final FontRenderer fontrenderer = mc.fontRendererObj;
            final float f = 1.6f;
            final float f2 = 0.016666668f * f;
            GlStateManager.pushMatrix();
            GlStateManager.translate((float)x + 0.0f, (float)y + mc.thePlayer.height + 0.5f, (float)z);
            GL11.glNormal3f(0.0f, 1.0f, 0.0f);
            
            final float viewX = PerspectiveModule.INSTANCE.isHeld() ? PerspectiveModule.INSTANCE.cameraPitch : mc.getRenderManager().playerViewX;
            final float viewY = PerspectiveModule.INSTANCE.isHeld() ? PerspectiveModule.INSTANCE.cameraYaw : mc.getRenderManager().playerViewY;
            
            GlStateManager.rotate(-viewY, 0.0f, 1.0f, 0.0f);
            GlStateManager.rotate((SettingsManager.INSTANCE.fixNametagRot.getBoolean() && mc.gameSettings.thirdPersonView == 2) ? (-viewX) : viewX, 1.0f, 0.0f, 0.0f);
            GlStateManager.scale(-f2, -f2, f2);
            
            if (mc.thePlayer.isSneaking()) {
                GlStateManager.translate(0.0f, 9.374999f, 0.0f);
            }
            
            GlStateManager.disableLighting();
            GlStateManager.depthMask(false);
            
            // ADMIN OVERRIDE: Only Admins can see nametags through walls (ESP)
            if (me.ethan.sceclient.utils.RoleManager.INSTANCE.isLocalAdmin()) {
                GlStateManager.disableDepth();
            }
            
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            
            final Tessellator tessellator = Tessellator.getInstance();
            final WorldRenderer worldrenderer = tessellator.getWorldRenderer();
            final int i = fontrenderer.getStringWidth(tag) / 2;
            
            if (!SettingsManager.INSTANCE.transparentNametags.getBoolean()) {
                GlStateManager.disableTexture2D();
                worldrenderer.begin(7, DefaultVertexFormats.POSITION_COLOR);
                worldrenderer.pos((double)(-i - 1), -1.0, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
                worldrenderer.pos((double)(-i - 1), 8.0, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
                worldrenderer.pos((double)(i + 1), 8.0, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
                worldrenderer.pos((double)(i + 1), -1.0, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
                tessellator.draw();
                GlStateManager.enableTexture2D();
            }
            
            fontrenderer.drawString(tag, -fontrenderer.getStringWidth(tag) / 2, 0, 553648127);
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            
            if (!mc.thePlayer.isSneaking()) {
                fontrenderer.drawString(tag, -fontrenderer.getStringWidth(tag) / 2, 0, -1);
            } else {
                fontrenderer.drawString(tag, -fontrenderer.getStringWidth(tag) / 2, 0, 553648127);
            }
            
            // Draw SCE badge to the left of the name
            if (drawLogo && playerUuid != null) {
                java.util.UUID u = playerUuid;
                // Fallback for self
                if (mc.thePlayer != null && u.equals(mc.thePlayer.getUniqueID()) && mc.getSession() != null) {
                    u = mc.getSession().getProfile().getId();
                }

                if (SceClientDetector.INSTANCE.isDetected(u) || (mc.thePlayer != null && u.equals(mc.thePlayer.getUniqueID()))) {
                    float padding = 4f;
                    float size = 9f;
                    float lx2 = -i - padding;
                    float lx1 = lx2 - size;

                    GlStateManager.enableTexture2D();
                    GlStateManager.color(1f, 1f, 1f, 1f);
                    mc.getTextureManager().bindTexture(RoleManager.INSTANCE.getLogo(u));
                    worldrenderer.begin(7, DefaultVertexFormats.POSITION_TEX);
                    worldrenderer.pos(lx1, size, 0).tex(0.0, 1.0).endVertex();
                    worldrenderer.pos(lx2, size, 0).tex(1.0, 1.0).endVertex();
                    worldrenderer.pos(lx2, 0, 0).tex(1.0, 0.0).endVertex();
                    worldrenderer.pos(lx1, 0, 0).tex(0.0, 0.0).endVertex();
                    tessellator.draw();
                }
            }
            
            GlStateManager.enableLighting();
            GlStateManager.disableBlend();
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            GlStateManager.popMatrix();
        }
    }
    
    public static void render(final double x, double y, final double z) {
        final Minecraft mc = Minecraft.getMinecraft();
        // NickHider: show fake name instead of real name
        final boolean nickHide = NickHiderModule.INSTANCE != null
                && ModuleConfig.INSTANCE.isEnabled(NickHiderModule.INSTANCE);
        String displayName = nickHide
                ? NickHiderModule.INSTANCE.nick.getObject().toString()
                : (mc.thePlayer.getCustomNameTag() == null || mc.thePlayer.getCustomNameTag().isEmpty()
                        ? mc.thePlayer.getDisplayName().getFormattedText()
                        : mc.thePlayer.getCustomNameTag());
                        
        final Scoreboard scoreboard = mc.thePlayer.getWorldScoreboard();
        final ScoreObjective scoreobjective = scoreboard.getObjectiveInDisplaySlot(2);
        if (scoreobjective != null && !mc.thePlayer.isSneaking()) {
            final Score score = scoreboard.getValueFromObjective(mc.thePlayer.getName(), scoreobjective);
            renderTag(score.getScorePoints() + " " + scoreobjective.getDisplayName(), x, y, z, false, false, mc.thePlayer.getUniqueID());
            y += mc.fontRendererObj.FONT_HEIGHT * 1.15f * 0.02666667;
        }
        renderTag(displayName, x, y, z, true, true, mc.thePlayer.getUniqueID());
    }
}
