package me.ethan.sceclient.gui.utils;

import me.ethan.sceclient.Client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/**
 * Shared background drawing utility used by MixinGuiScreen and MixinGuiMultiplayer.
 * Extracted here because Mixin rules forbid non-private static methods in Mixin classes.
 */
public class TacticalBackgroundHelper {

    /**
     * Draws the full tactical background: Client.BACKGROUND texture at 40% brightness
     * + subtle grid + cyan scanline. Matches GuiTacticalMainMenu exactly.
     */
    public static void drawBackground(Minecraft mc, int w, int h) {
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        try {
            mc.getTextureManager().bindTexture(Client.BACKGROUND);
            GlStateManager.color(0.4f, 0.4f, 0.4f, 1.0f);
            Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, w, h, w, h);
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        } catch (Exception e) {
            // fallback solid dark
            GlStateManager.enableBlend();
            GlStateManager.disableTexture2D();
            GlStateManager.color(0.063f, 0.063f, 0.063f, 1.0f);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex2f(0, 0); GL11.glVertex2f(w, 0);
            GL11.glVertex2f(w, h); GL11.glVertex2f(0, h);
            GL11.glEnd();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
        }
        drawOverlay(w, h);

        // Draw dimmed logo in center (matches GuiTacticalMainMenu & MixinGuiScreen)
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 0.1F);
        mc.getTextureManager().bindTexture(new net.minecraft.util.ResourceLocation("sceclient/icons/logo.png"));
        int logoSize = 120;
        Gui.drawModalRectWithCustomSizedTexture((w - logoSize) / 2, (h - logoSize) / 2, 0, 0, logoSize, logoSize, logoSize, logoSize);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }

    /**
     * Draws the tactical overlay (grid + scanline) on top of whatever is already rendered.
     */
    public static void drawOverlay(int w, int h) {
        long time = Minecraft.getSystemTime();
        float scroll = (time % 3000) / 3000.0f;

        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        // Subtle grid
        GlStateManager.color(1.0f, 1.0f, 1.0f, 0.05f);
        GL11.glLineWidth(1.0f);
        GL11.glBegin(GL11.GL_LINES);
        int gs = 40;
        for (int x = 0; x <= w; x += gs) { GL11.glVertex2f(x, 0); GL11.glVertex2f(x, h); }
        for (int y = 0; y <= h; y += gs) { GL11.glVertex2f(0, y); GL11.glVertex2f(w, y); }
        GL11.glEnd();

        // Cyan scanline
        float sy = h * scroll;
        GlStateManager.color(0.0f, 1.0f, 1.0f, 0.1f);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(0, sy); GL11.glVertex2f(w, sy);
        GL11.glVertex2f(w, sy + 2); GL11.glVertex2f(0, sy + 2);
        GL11.glEnd();

        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }
}
