package me.ethan.sceclient.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

/**
 * Button that displays a full-size texture and only text.
 * Hovering paints a translucent overlay.
 */
public class GuiImageButton extends GuiButton {
    private final ResourceLocation texture;

    // Animation State
    private float currentScale = 1.0f;
    private float hoverAlpha = 0.0f;

    public GuiImageButton(int id, int x, int y, int w, int h,
                          String text, ResourceLocation tex) {
        super(id, x, y, w, h, text);
        this.texture = tex;
    }

    /**
     * Linear Interpolation utility.
     */
    private float lerp(float start, float end, float factor) {
        return start + (end - start) * factor;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!this.visible) return;

        this.hovered = mouseX >= this.xPosition && mouseY >= this.yPosition
                && mouseX < this.xPosition + this.width
                && mouseY < this.yPosition + this.height;

        // 1. Animation Logic (Lerp)
        // Reduced scale slightly for a tighter, more tactical feel
        float targetScale = this.hovered ? 1.02f : 1.0f;
        this.currentScale = lerp(this.currentScale, targetScale, 0.2f);

        float targetAlpha = this.hovered ? 255.0f : 0.0f;
        this.hoverAlpha = lerp(this.hoverAlpha, targetAlpha, 0.2f);

        // Center point for scaling matrix
        int cx = this.xPosition + this.width / 2;
        int cy = this.yPosition + this.height / 2;

        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, 0);
        GlStateManager.scale(this.currentScale, this.currentScale, 1.0f);
        GlStateManager.translate(-cx, -cy, 0);

        // 2. Render Image
        GlStateManager.color(1F,1F,1F,1F);
        GlStateManager.enableBlend();
        mc.getTextureManager().bindTexture(texture);

        Gui.drawScaledCustomSizeModalRect(
                this.xPosition, this.yPosition,
                0, 0,
                this.width, this.height,
                this.width, this.height,
                this.width, this.height
        );

        // 3. Tactical Darkening (Native Overlay) & Gradient
        // Darken the whole image slightly
        drawRect(this.xPosition, this.yPosition, this.xPosition + this.width, this.yPosition + this.height, 0x40000000);

        // Gradient Banner (Bottom 30% only)
        int gradientHeight = (int)(this.height * 0.30);
        drawGradientRect(
                this.xPosition, this.yPosition + this.height - gradientHeight,
                this.xPosition + this.width, this.yPosition + this.height,
                0x00000000, 0xDD000000);

        // 4. Typography (Fixed Position)
        int textColor = this.hovered ? 0xFFFFFFFF : 0xFFCCCCCC;
        
        // Exactly 10px from left, 10px from bottom (accounting for font height)
        int textX = this.xPosition + 10;
        int textY = this.yPosition + this.height - 10 - (int)me.ethan.sceclient.Client.menuTitleRenderer.getHeight(this.displayString);
        
        me.ethan.sceclient.Client.menuTitleRenderer.drawString(this.displayString, textX, textY, textColor);

        // 5. Smooth Outline (Alpha Lerp)
        if (this.hoverAlpha > 1.0f) {
            int alpha = (int) this.hoverAlpha;
            int color = (alpha << 24) | 0xFFFFFF;
            
            // Top
            drawRect(this.xPosition, this.yPosition, this.xPosition + this.width, this.yPosition + 1, color);
            // Bottom
            drawRect(this.xPosition, this.yPosition + this.height - 1, this.xPosition + this.width, this.yPosition + this.height, color);
            // Left
            drawRect(this.xPosition, this.yPosition, this.xPosition + 1, this.yPosition + this.height, color);
            // Right
            drawRect(this.xPosition + this.width - 1, this.yPosition, this.xPosition + this.width, this.yPosition + this.height, color);
        }

        GlStateManager.popMatrix();
        GlStateManager.disableBlend();
        GlStateManager.color(1F,1F,1F,1F);
    }
}
