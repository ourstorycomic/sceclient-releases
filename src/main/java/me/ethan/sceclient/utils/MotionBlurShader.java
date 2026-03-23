package me.ethan.sceclient.utils;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.MotionBlurModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;

public class MotionBlurShader {
    public static final MotionBlurShader INSTANCE = new MotionBlurShader();
    private final Minecraft mc = Minecraft.getMinecraft();
    private Framebuffer blurBuffer;

    public void onRenderTick() {
        if (mc.theWorld == null || mc.thePlayer == null) return;
        
        boolean enabled = MotionBlurModule.INSTANCE != null && ModuleConfig.INSTANCE.isEnabled(MotionBlurModule.INSTANCE);
        if (!enabled) {
            if (blurBuffer != null) {
                blurBuffer.deleteFramebuffer();
                blurBuffer = null;
            }
            return;
        }

        float strength = MotionBlurModule.INSTANCE.strength.getFloat() / 10.0f;
        // Clamp strength to prevent 100% stagnation or 0% invisibility
        strength = Math.max(0.01f, Math.min(0.99f, strength));

        // Re-create buffer on resize
        if (blurBuffer == null || blurBuffer.framebufferWidth != mc.displayWidth || blurBuffer.framebufferHeight != mc.displayHeight) {
            if (blurBuffer != null) blurBuffer.deleteFramebuffer();
            blurBuffer = new Framebuffer(mc.displayWidth, mc.displayHeight, false);
            blurBuffer.setFramebufferFilter(GL11.GL_NEAREST);
        }

        // 1. Draw the accumulation buffer over the screen
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 0, 1);
        GlStateManager.color(1.0f, 1.0f, 1.0f, strength);
        
        blurBuffer.bindFramebufferTexture();
        drawFullQuad();
        blurBuffer.unbindFramebufferTexture();
        GlStateManager.disableBlend();

        // 2. Capture the current screen into our buffer for the next frame
        // This includes what we just drew (recursive accumulation)
        mc.getFramebuffer().bindFramebufferTexture();
        blurBuffer.bindFramebuffer(true);
        // Copy main FB to our blurBuffer
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        drawFullQuad();
        blurBuffer.unbindFramebuffer();
        
        mc.getFramebuffer().bindFramebuffer(true);
    }

    private void drawFullQuad() {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer worldrenderer = tessellator.getWorldRenderer();
        worldrenderer.begin(7, DefaultVertexFormats.POSITION_TEX);
        worldrenderer.pos(0.0D, mc.displayHeight, 0.0D).tex(0.0D, 0.0D).endVertex();
        worldrenderer.pos(mc.displayWidth, mc.displayHeight, 0.0D).tex(1.0D, 0.0D).endVertex();
        worldrenderer.pos(mc.displayWidth, 0.0D, 0.0D).tex(1.0D, 1.0D).endVertex();
        worldrenderer.pos(0.0D, 0.0D, 0.0D).tex(0.0D, 1.0D).endVertex();
        tessellator.draw();
    }
}
