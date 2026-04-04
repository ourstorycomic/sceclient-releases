package me.ethan.sceclient.gui;

import me.ethan.sceclient.features.SettingsManager;
import me.ethan.sceclient.utils.CustomFontRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;

public class SplashProgress {

    private static final int MAX_PROGRESS = 7;
    private static int currentProgress = 0;
    private static String currentText = "Starting Minecraft...";
    
    private static ResourceLocation mojangLogo;
    private static CustomFontRenderer fontRenderer;
    private static Framebuffer framebuffer;
    private static boolean initialized = false;

    public static void update() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getLanguageManager() == null) {
            return;
        }
        drawSplash(mc.getTextureManager());
    }

    public static void setProgress(int progress, String text) {
        currentProgress = progress;
        currentText = text;
        update();
    }

    public static void drawSplash(TextureManager textureManager) {
        if (!initialized) {
            try {
                fontRenderer = new CustomFontRenderer("Roboto", 15);
            } catch (Exception e) {}
            initialized = true;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        
        ScaledResolution sr = new ScaledResolution(mc);
        int scaleFactor = sr.getScaleFactor();
        int width = sr.getScaledWidth();
        int height = sr.getScaledHeight();

        if (framebuffer == null || framebuffer.framebufferWidth != width * scaleFactor || framebuffer.framebufferHeight != height * scaleFactor) {
            if (framebuffer != null) framebuffer.deleteFramebuffer();
            framebuffer = new Framebuffer(width * scaleFactor, height * scaleFactor, true);
        }
        framebuffer.bindFramebuffer(false);
        
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0.0D, width, height, 0.0D, 1000.0D, 3000.0D);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.loadIdentity();
        GlStateManager.translate(0.0F, 0.0F, -2000.0F);
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        int theme = 0x00B0FF;
        if (SettingsManager.INSTANCE != null && SettingsManager.INSTANCE.mainColor != null) {
            theme = SettingsManager.INSTANCE.mainColor.getColor();
        }

        // 1. Background (Tactical Image if ready, else solid)
        if (mc.getTextureManager() != null) {
            GlStateManager.enableTexture2D();
            mc.getTextureManager().bindTexture(new ResourceLocation("minecraft", "sceclient/bg.png"));
            GlStateManager.color(0.25f, 0.25f, 0.25f, 1.0f); // Even darker for contrast
            Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, width, height, (float)width, (float)height);
        } else {
            GlStateManager.disableTexture2D();
            WorldRenderer wr = Tessellator.getInstance().getWorldRenderer();
            wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
            wr.pos(0, height, 0).color(10, 12, 16, 255).endVertex();
            wr.pos(width, height, 0).color(10, 12, 16, 255).endVertex();
            wr.pos(width, 0, 0).color(20, 24, 30, 255).endVertex();
            wr.pos(0, 0, 0).color(20, 24, 30, 255).endVertex();
            Tessellator.getInstance().draw();
        }

        // 2. Tactical Overlay (Grid + Scanline)
        drawTacticalOverlay(width, height, theme);

        // 3. Logo (Centered)
        drawLogo(textureManager, width, height);

        // 4. Progress Bar
        drawProgressBar(width, height, theme);

        // Finish rendering
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        framebuffer.unbindFramebuffer();
        framebuffer.framebufferRender(width * scaleFactor, height * scaleFactor);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1F);
        mc.updateDisplay();
    }

    private static void drawTacticalOverlay(int width, int height, int theme) {
        long time = Minecraft.getSystemTime();
        float scroll = (time % 7000) / 7000.0f; // Slower, smoother scan
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        
        // Grid
        GlStateManager.color(1.0f, 1.0f, 1.0f, 0.08f); 
        GL11.glLineWidth(1.0f);
        GL11.glBegin(GL11.GL_LINES);
        int gridSize = 50;
        for (int x = 0; x <= width; x += gridSize) { GL11.glVertex2f(x, 0); GL11.glVertex2f(x, height); }
        for (int y = 0; y <= height; y += gridSize) { GL11.glVertex2f(0, y); GL11.glVertex2f(width, y); }
        GL11.glEnd();
        
        // Scanline
        float scanY = height * scroll;
        float r = ((theme >> 16) & 0xFF) / 255f, g = ((theme >> 8) & 0xFF) / 255f, b = (theme & 0xFF) / 255f;
        GlStateManager.color(r, g, b, 0.12f);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(0, scanY); GL11.glVertex2f(width, scanY); GL11.glVertex2f(width, scanY + 1); GL11.glVertex2f(0, scanY + 1);
        GL11.glEnd();
        
        GlStateManager.enableTexture2D();
    }

    private static void drawLogo(TextureManager textureManager, int width, int height) {
        if (textureManager == null) return;
        if (mojangLogo == null) {
            try {
                InputStream inputstream = SplashProgress.class.getResourceAsStream("/assets/minecraft/sceclient/icons/logo.png");
                if (inputstream == null) {
                    inputstream = SplashProgress.class.getResourceAsStream("/assets/minecraft/textures/gui/title/mojang.png");
                }
                if (inputstream != null) {
                    BufferedImage img = ImageIO.read(inputstream);
                    mojangLogo = textureManager.getDynamicTextureLocation("logo", new DynamicTexture(img));
                    inputstream.close();
                }
            } catch (Exception e) {}
        }
        
        if (mojangLogo != null) {
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(516, 0.1F);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            textureManager.bindTexture(mojangLogo);
            int logoWidth = 140; 
            int logoHeight = 40; // Assumed SCE logo is rectangular, adjust as needed
            Gui.drawModalRectWithCustomSizedTexture((width - logoWidth) / 2, (height - logoHeight) / 2 - 40, 0, 0, logoWidth, logoHeight, (float)logoWidth, (float)logoHeight);
        }
    }

    private static void drawProgressBar(int width, int height, int theme) {
        int barWidth = width / 3; // Wider
        int barHeight = 2;
        int barX = (width - barWidth) / 2;
        int barY = height / 2 + 50; // Move down below logo

        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer worldrenderer = tessellator.getWorldRenderer();

        // Background
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        worldrenderer.begin(7, DefaultVertexFormats.POSITION_COLOR);
        worldrenderer.pos(barX, (double)(barY + barHeight), 0.0D).color(255, 255, 255, 30).endVertex();
        worldrenderer.pos(barX + barWidth, (double)(barY + barHeight), 0.0D).color(255, 255, 255, 30).endVertex();
        worldrenderer.pos(barX + barWidth, barY, 0.0D).color(255, 255, 255, 30).endVertex();
        worldrenderer.pos(barX, barY, 0.0D).color(255, 255, 255, 30).endVertex();
        tessellator.draw();

        // Foreground
        float progressStep = (currentProgress / (float) MAX_PROGRESS) * barWidth;
        int r = (theme >> 16) & 0xFF, g = (theme >> 8) & 0xFF, b = (theme & 0xFF);
        
        worldrenderer.begin(7, DefaultVertexFormats.POSITION_COLOR);
        worldrenderer.pos(barX, (double)(barY + barHeight), 0.0D).color(r, g, b, 255).endVertex();
        worldrenderer.pos(barX + progressStep, (double)(barY + barHeight), 0.0D).color(r, g, b, 255).endVertex();
        worldrenderer.pos(barX + progressStep, barY, 0.0D).color(r, g, b, 255).endVertex();
        worldrenderer.pos(barX, barY, 0.0D).color(r, g, b, 255).endVertex();
        tessellator.draw();

        // Text
        GlStateManager.enableTexture2D();
        String displayString = currentProgress + "/" + MAX_PROGRESS + " - " + currentText;
        if (fontRenderer != null) {
            fontRenderer.drawCenteredString(displayString, width / 2f, barY + 10f, 0xBBBBBB);
        }
    }
}
