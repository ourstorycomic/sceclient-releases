package me.ethan.sceclient.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import me.ethan.sceclient.utils.IButtonSize;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import me.ethan.sceclient.utils.Animation;
import org.lwjgl.opengl.GL11;
import java.awt.Color;

/**
 * Button implementation that renders only text, with no background graphics.
 * Hovering changes the text color.
 */
public class GuiTextButton extends GuiButton implements IButtonSize {
    
    private final Animation hoverAnimation = new Animation(0.0f, 0.2f);

    public GuiTextButton(int buttonId, int x, int y, int widthIn, int heightIn, String buttonText) {
        super(buttonId, x, y, widthIn, heightIn, buttonText);
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!this.visible) {
            return;
        }

        float deltaTime = 1.0f / Math.max(Minecraft.getDebugFPS(), 1);
        this.hovered = mouseX >= this.xPosition && mouseY >= this.yPosition
                && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height;

        // Update animation
        hoverAnimation.setTarget(this.enabled && this.hovered ? 1.0f : 0.0f);
        hoverAnimation.update(deltaTime);
        float hVal = hoverAnimation.getValue();

        // Interpolate color from 0xAAAAAA to 0xFFFFFF
        int grey = (int)(170 + (85 * hVal));
        int color = (255 << 24) | (grey << 16) | (grey << 8) | grey;

        // Subtle scale effect (1.0 to 1.05)
        float scale = 1.0f + (0.05f * hVal);

        // center text
        String text = this.displayString;
        int textWidth = (int)me.ethan.sceclient.Client.menuTextRenderer.getWidth(text);
        int tx = this.xPosition + (this.width - textWidth) / 2;
        int ty = this.yPosition + (this.height - (int)me.ethan.sceclient.Client.menuTextRenderer.getHeight(text)) / 2;

        GlStateManager.pushMatrix();
        GlStateManager.translate(tx + textWidth / 2.0f, ty + 4, 0);
        GlStateManager.scale(scale, scale, 1.0f);
        GlStateManager.translate(-(tx + textWidth / 2.0f), -(ty + 4), 0);

        // draw the string without any background
        me.ethan.sceclient.Client.menuTextRenderer.drawString(text, tx, ty, color);
        
        GlStateManager.popMatrix();
    }

    @Override
    public int getButtonWidth() {
        return this.width;
    }

    @Override
    public int getButtonHeight() {
        return this.height;
    }
}
