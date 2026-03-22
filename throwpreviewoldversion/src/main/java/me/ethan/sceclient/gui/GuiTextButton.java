package me.ethan.sceclient.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import me.ethan.sceclient.utils.IButtonSize;
import net.minecraft.client.gui.GuiButton;
import org.lwjgl.opengl.GL11;

/**
 * Button implementation that renders only text, with no background graphics.
 * Hovering changes the text color.
 */
public class GuiTextButton extends GuiButton implements IButtonSize {
    public GuiTextButton(int buttonId, int x, int y, int widthIn, int heightIn, String buttonText) {
        super(buttonId, x, y, widthIn, heightIn, buttonText);
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!this.visible) {
            return;
        }

        FontRenderer fontrenderer = mc.fontRendererObj;
        this.hovered = mouseX >= this.xPosition && mouseY >= this.yPosition
                && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height;

        // choose color based on hover state
        int color = this.hovered ? 0xFFFFFFFF : 0xFFAAAAAA;

        // center text
        String text = this.displayString;
        int textWidth = (int)me.ethan.sceclient.Client.menuTextRenderer.getWidth(text);
        int tx = this.xPosition + (this.width - textWidth) / 2;
        int ty = this.yPosition + (this.height - (int)me.ethan.sceclient.Client.menuTextRenderer.getHeight(text)) / 2;

        // draw the string without any background
        me.ethan.sceclient.Client.menuTextRenderer.drawString(text, tx, ty, color);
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
