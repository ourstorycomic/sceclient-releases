package me.ethan.sceclient.gui.elements;

import me.ethan.sceclient.gui.*;
import java.util.function.*;
import me.ethan.sceclient.*;
import net.minecraft.client.renderer.*;
import me.ethan.sceclient.gui.utils.*;
import java.awt.*;
import net.minecraft.util.*;
import org.lwjgl.input.Keyboard;

public class ElementTextfield extends Element
{
    private boolean focused;
    private final String placeholder;
    private String text;
    private int cursorPos;
    private final ResourceLocation SEARCH;
    
    public ElementTextfield(final int x, final int y, final int width, final int height, final String placeholder, final GuiScreen parent) {
        super(x, y, width, height, false, null, parent);
        this.text = "";
        this.SEARCH = new ResourceLocation("sceclient/icons/search.png");
        this.placeholder = placeholder;
    }
    
    @Override
    public void renderElement(final float partialTicks) {
        // center text vertically inside the box (add +1 to compensate for font height vs FONT_HEIGHT constant)
        float textY = this.getY() + (this.height - Client.textRenderer.FONT_HEIGHT) / 2.0f + 1.0f;
        if (this.text != null && !this.text.isEmpty()) {
            Client.textRenderer.drawString(this.text, this.getX() + 14, textY, new Color(255, 255, 255, 255).getRGB());
        }
        if (this.focused) {
            // show blinking cursor at current position
            float tw = (this.text != null && this.cursorPos > 0)
                    ? Client.textRenderer.getWidth(this.text.substring(0, this.cursorPos))
                    : 0.0f;
            GLRectUtils.drawRect(this.getX() + tw + 14.0f, textY, this.getX() + tw + 15.0f, textY + Client.textRenderer.FONT_HEIGHT, Integer.MAX_VALUE);
        }
        if (this.placeholder != null && !this.placeholder.isEmpty() && (this.text == null || this.text.isEmpty())) {
            GlStateManager.pushMatrix();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.color(0.5f, 0.5f, 0.5f, 1.0f);
            this.mc.getTextureManager().bindTexture(this.SEARCH);
            final int b = 9;
            GuiUtils.drawModalRectWithCustomSizedTexture(this.getX() + 2, this.getY() + (this.height - b) / 2, 0.0f, 0.0f, b, b, (float)b, (float)b);
            GuiUtils.drawRect(this.getX() + 12, this.getY() + 2, this.getX() + 13, this.getY() + this.height - 2, new Color(150, 150, 150, 100).getRGB());
            Client.textRenderer.drawString(this.placeholder, this.getX() + 14, textY, this.hovered ? new Color(175, 175, 175, 110).getRGB() : new Color(150, 150, 150, 100).getRGB());
            GlStateManager.popMatrix();
        }
    }
    
    @Override
    public void renderBackground(final float partialTicks) {
        GLRectUtils.drawRoundedRect(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 2.0f, this.hovered ? new Color(0, 0, 0, 150).getRGB() : new Color(0, 0, 0, 100).getRGB());
        if (this.focused) {
            GLRectUtils.drawRoundedOutline(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 2.0f, 2.0f, Client.getMainColor(125));
        }
    }
    
    @Override
    public void keyTyped(final char typedChar, final int keyCode) {
        if (!this.focused) return;

        // paste: Ctrl+V or Shift+Insert
        if ((keyCode == Keyboard.KEY_V && (Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL)))
                || keyCode == Keyboard.KEY_INSERT && Keyboard.isKeyDown(Keyboard.KEY_LSHIFT)) {
            String clip = GuiScreen.getClipboardString();
            if (clip != null && !clip.isEmpty()) {
                this.text += clip;
                this.cursorPos = this.text.length();
            }
            return;
        }
        if (keyCode == 211) { // delete key
            if (this.cursorPos < this.text.length()) {
                this.text = this.text.substring(0, this.cursorPos) + this.text.substring(this.cursorPos + 1);
            }
            return;
        }
        if (keyCode == 14) { // backspace
            if (!this.text.isEmpty() && this.cursorPos > 0) {
                this.text = this.text.substring(0, this.cursorPos - 1) + this.text.substring(this.cursorPos);
                --this.cursorPos;
            }
            return;
        }
        if (ChatAllowedCharacters.isAllowedCharacter(typedChar)) {
            ++this.cursorPos;
            this.text += typedChar;
        }
    }
    
    @Override
    public boolean mouseClicked(final int mouseX, final int mouseY, final int mouseButton) {
        this.focused = (this.enabled && this.hovered);
        return super.mouseClicked(mouseX, mouseY, mouseButton);
    }
    
    public boolean isFocused() {
        return this.focused;
    }
    
    public String getText() {
        return this.text;
    }
}
