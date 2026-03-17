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
import me.ethan.sceclient.Client;

public class NametagRenderer
{
    public static void renderTag(final String tag, final double x, final double y, final double z) {
        final Minecraft mc = Minecraft.getMinecraft();
        final Entity entity = mc.getRenderManager().livingPlayer;
        if (entity != null && entity.getDisplayName() != null) {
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
            if (entity.isSneaking()) {
                GlStateManager.translate(0.0f, 9.374999f, 0.0f);
            }
            GlStateManager.disableLighting();
            GlStateManager.depthMask(false);
            GlStateManager.disableDepth();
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
            if (!entity.isSneaking()) {
                fontrenderer.drawString(tag, -fontrenderer.getStringWidth(tag) / 2, 0, -1);
            }
            else {
                fontrenderer.drawString(tag, -fontrenderer.getStringWidth(tag) / 2, 0, 553648127);
            }
            // Draw SCE badge to the right of the name (self is always an SCE user), cố định ở góc phải nametag
            {
                float badgeScale = 0.75f;
                float badgeSize = 8f * badgeScale;
                float badgeX = 9f; // Khoảng cách từ phải sang
                float badgeY = 1f;

                GlStateManager.enableTexture2D();
                GlStateManager.color(1f, 1f, 1f, 1f);
                Minecraft.getMinecraft().getTextureManager().bindTexture(Client.LOGO);
                worldrenderer.begin(7, DefaultVertexFormats.POSITION_TEX);
                worldrenderer.pos(badgeX, badgeY + badgeSize, 0).tex(0.0, 1.0).endVertex();
                worldrenderer.pos(badgeX + badgeSize, badgeY + badgeSize, 0).tex(1.0, 1.0).endVertex();
                worldrenderer.pos(badgeX + badgeSize, badgeY, 0).tex(1.0, 0.0).endVertex();
                worldrenderer.pos(badgeX, badgeY, 0).tex(0.0, 0.0).endVertex();
                tessellator.draw();
                GlStateManager.color(1f, 1f, 1f, 1f);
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
        final String displayName = nickHide
                ? NickHiderModule.INSTANCE.nick.getObject().toString()
                : (mc.thePlayer.getCustomNameTag() == null || mc.thePlayer.getCustomNameTag().isEmpty()
                        ? mc.thePlayer.getDisplayName().getFormattedText()
                        : mc.thePlayer.getCustomNameTag());
        final Scoreboard scoreboard = mc.thePlayer.getWorldScoreboard();
        final ScoreObjective scoreobjective = scoreboard.getObjectiveInDisplaySlot(2);
        if (scoreobjective != null && !mc.thePlayer.isSneaking()) {
            final Score score = scoreboard.getValueFromObjective(mc.thePlayer.getName(), scoreobjective);
            renderTag(score.getScorePoints() + " " + scoreobjective.getDisplayName(), x, y, z);
            y += mc.fontRendererObj.FONT_HEIGHT * 1.15f * 0.02666667;
        }
        renderTag(displayName, x, y, z);
    }
}
