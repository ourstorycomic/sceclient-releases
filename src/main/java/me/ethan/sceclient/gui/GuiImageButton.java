package me.ethan.sceclient.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import me.ethan.sceclient.utils.Animation;

/**
 * Button that displays a full-size texture and only text.
 * Hovering paints a translucent overlay.
 */
public class GuiImageButton extends GuiButton {
    private final ResourceLocation texture;

    // Animation States
    private final Animation scaleAnimation = new Animation(1.0f, 0.2f);
    private final Animation hoverAlphaAnimation = new Animation(0.0f, 0.2f);

    public GuiImageButton(int id, int x, int y, int w, int h,
                          String text, ResourceLocation tex) {
        super(id, x, y, w, h, text);
        this.texture = tex;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!this.visible) return;

        float deltaTime = 1.0f / Math.max(Minecraft.getDebugFPS(), 1);
        this.hovered = mouseX >= this.xPosition && mouseY >= this.yPosition
                && mouseX < this.xPosition + this.width
                && mouseY < this.yPosition + this.height;

        // 1. Animation Logic
        scaleAnimation.setTarget(this.enabled && this.hovered ? 1.02f : 1.0f);
        hoverAlphaAnimation.setTarget(this.enabled && this.hovered ? 255.0f : 0.0f);
        
        scaleAnimation.update(deltaTime);
        hoverAlphaAnimation.update(deltaTime);

        float currentScale = scaleAnimation.getValue();
        float hoverAlpha = hoverAlphaAnimation.getValue();

        // Center point for scaling matrix
        int cx = this.xPosition + this.width / 2;
        int cy = this.yPosition + this.height / 2;

        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, 0);
        GlStateManager.scale(currentScale, currentScale, 1.0f);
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
        // Interpolate text color from 0xCCCCCC to 0xFFFFFF based on hover animation
        int textGrey = (int)(204 + (51 * (hoverAlpha / 255.0f)));
        int textColor = (255 << 24) | (textGrey << 16) | (textGrey << 8) | textGrey;
        
        int textX = this.xPosition + 8;
        int textY = this.yPosition + this.height - 8 - (int)me.ethan.sceclient.Client.menuTitleRenderer.getHeight(this.displayString);
        
        me.ethan.sceclient.Client.menuTitleRenderer.drawString(this.displayString, textX, textY, textColor);

        // 5. Smooth Outline (Alpha Animation)
        if (hoverAlpha > 1.0f) {
            int alpha = (int) hoverAlpha;
            int color = (alpha << 24) | 0xFFFFFF;
            
            // Draw a slightly thicker outline if hovered
            drawRect(this.xPosition, this.yPosition, this.xPosition + this.width, this.yPosition + 1, color);
            drawRect(this.xPosition, this.yPosition + this.height - 1, this.xPosition + this.width, this.yPosition + this.height, color);
            drawRect(this.xPosition, this.yPosition, this.xPosition + 1, this.yPosition + this.height, color);
            drawRect(this.xPosition + this.width - 1, this.yPosition, this.xPosition + this.width, this.yPosition + this.height, color);
        }

        GlStateManager.popMatrix();
        GlStateManager.disableBlend();
        GlStateManager.color(1F,1F,1F,1F);
    }
}
