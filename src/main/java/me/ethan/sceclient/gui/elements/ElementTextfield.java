package me.ethan.sceclient.gui.elements;

import me.ethan.sceclient.Client;
import me.ethan.sceclient.gui.GuiScreen;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.gui.utils.GuiUtils;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ChatAllowedCharacters;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import me.ethan.sceclient.utils.Animation;

import java.awt.*;

public class ElementTextfield extends Element
{
    private boolean focused;
    private final String placeholder;
    private String text;
    private int cursorPos;
    private int selectionEnd;
    private final ResourceLocation SEARCH;
    private boolean showIcon = true;
    private final Animation hoverAnim = new Animation(0.0f, 0.2f);
    private final Animation focusAnim = new Animation(0.0f, 0.2f);
    
    public ElementTextfield(final int x, final int y, final int width, final int height, final String placeholder, final GuiScreen parent) {
        super(x, y, width, height, false, null, parent);
        this.SEARCH = new ResourceLocation("sceclient/icons/search.png");
        this.placeholder = placeholder;
        this.text = (placeholder != null) ? placeholder : "";
        this.cursorPos = this.text.length();
        this.selectionEnd = this.cursorPos;
    }
    
    @Override
    public void renderElement(final float partialTicks) {
        float deltaTime = 1.0f / Math.max(net.minecraft.client.Minecraft.getDebugFPS(), 1);
        hoverAnim.setTarget(this.enabled && this.hovered ? 1.0f : 0.0f);
        focusAnim.setTarget(this.enabled && this.focused ? 1.0f : 0.0f);
        hoverAnim.update(deltaTime);
        focusAnim.update(deltaTime);
        float hVal = hoverAnim.getValue();
        float fVal = focusAnim.getValue();

        // Offset text if icon is hidden
        int textOffset = showIcon ? 20 : 6;

        // Center text vertically accurately
        float textY = this.getY() + (this.height - Client.textRenderer.FONT_HEIGHT) / 2.0f + 1.0f;
        
        // icon
        if (showIcon) {
            GlStateManager.pushMatrix();
            GlStateManager.enableBlend();
            float iconBrightness = 0.5f + 0.3f * hVal + 0.2f * fVal;
            GlStateManager.color(iconBrightness, iconBrightness, iconBrightness, 1.0f);
            this.mc.getTextureManager().bindTexture(this.SEARCH);
            final int b = 9;
            GuiUtils.drawModalRectWithCustomSizedTexture(this.getX() + 4, this.getY() + (this.height - b) / 2, 0.0f, 0.0f, b, b, (float)b, (float)b);
            GlStateManager.popMatrix();
            
            // Vertical line
            int lineAlpha = (int)(30 + 40 * fVal);
            GuiUtils.drawRect(this.getX() + 16, this.getY() + 3, this.getX() + 17, this.getY() + this.height - 3, new Color(255, 255, 255, lineAlpha).getRGB());
        }
 
        // Selection highlight
        if (this.focused && this.cursorPos != this.selectionEnd) {
            float x1 = Client.textRenderer.getWidth(this.text.substring(0, Math.min(this.cursorPos, this.selectionEnd)));
            float x2 = Client.textRenderer.getWidth(this.text.substring(0, Math.max(this.cursorPos, this.selectionEnd)));
            GuiUtils.drawRect(this.getX() + textOffset + x1, textY - 1, this.getX() + textOffset + x2, textY + Client.textRenderer.FONT_HEIGHT + 1, new Color(0, 235, 255, 100).getRGB());
        }
 
        // Placeholder
        if (this.placeholder != null && !this.placeholder.isEmpty() && (this.text == null || this.text.isEmpty()) && !this.focused) {
            Client.textRenderer.drawString(this.placeholder, this.getX() + textOffset, textY, new Color(180, 180, 185).getRGB());
        }
 
        // User text
        if (this.text != null && !this.text.isEmpty()) {
            Client.textRenderer.drawString(this.text, this.getX() + textOffset, textY, Color.WHITE.getRGB());
        }
 
        // Blinking cursor
        if (this.focused && this.cursorPos == this.selectionEnd) {
            float tw = (this.text != null && this.cursorPos > 0 && this.cursorPos <= this.text.length())
                    ? Client.textRenderer.getWidth(this.text.substring(0, this.cursorPos))
                    : 0.0f;
            
            if (System.currentTimeMillis() % 1000 < 500) {
                float cursorY = textY - 1.0f;
                GLRectUtils.drawRect(this.getX() + tw + textOffset, cursorY, this.getX() + tw + textOffset + 0.5f, cursorY + 9.5f, Color.WHITE.getRGB());
            }
        }
    }
    
    @Override
    public void renderBackground(final float partialTicks) {
    }
    
    @Override
    public void keyTyped(final char typedChar, final int keyCode) {
        if (!this.focused) return;
        
        boolean isCtrl = Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);
 
        if (keyCode == Keyboard.KEY_LEFT) {
            if (this.cursorPos > 0) this.cursorPos--;
            if (!Keyboard.isKeyDown(Keyboard.KEY_LSHIFT)) this.selectionEnd = this.cursorPos;
            return;
        }
        if (keyCode == Keyboard.KEY_RIGHT) {
            if (this.cursorPos < this.text.length()) this.cursorPos++;
            if (!Keyboard.isKeyDown(Keyboard.KEY_LSHIFT)) this.selectionEnd = this.cursorPos;
            return;
        }
 
        if (isCtrl && keyCode == Keyboard.KEY_A) {
            this.cursorPos = this.text.length();
            this.selectionEnd = 0;
            return;
        }
        
        if (isCtrl && keyCode == Keyboard.KEY_C) {
            if (this.cursorPos != this.selectionEnd) {
                int start = Math.min(this.cursorPos, this.selectionEnd);
                int end = Math.max(this.cursorPos, this.selectionEnd);
                GuiScreen.setClipboardString(this.text.substring(start, end));
            } else {
                GuiScreen.setClipboardString(this.text);
            }
            return;
        }
 
        if (isCtrl && keyCode == Keyboard.KEY_V) {
            String clip = GuiScreen.getClipboardString();
            if (clip != null && !clip.isEmpty()) {
                this.insertText(clip);
            }
            return;
        }
        
        if (keyCode == 211) { // Delete
            if (this.cursorPos != this.selectionEnd) {
                this.insertText("");
            } else if (this.cursorPos < this.text.length()) {
                this.text = this.text.substring(0, this.cursorPos) + this.text.substring(this.cursorPos + 1);
            }
            return;
        }
        if (keyCode == 14) { // Backspace
            if (this.cursorPos != this.selectionEnd) {
                this.insertText("");
            } else if (!this.text.isEmpty() && this.cursorPos > 0) {
                this.text = this.text.substring(0, this.cursorPos - 1) + this.text.substring(this.cursorPos);
                --this.cursorPos;
                this.selectionEnd = this.cursorPos;
            }
            return;
        }
 
        if (ChatAllowedCharacters.isAllowedCharacter(typedChar)) {
            this.insertText(String.valueOf(typedChar));
        }
    }
 
    private void insertText(String str) {
        int start = Math.min(this.cursorPos, this.selectionEnd);
        int end = Math.max(this.cursorPos, this.selectionEnd);
        String t1 = this.text.substring(0, start);
        String t2 = this.text.substring(end);
        this.text = t1 + str + t2;
        this.cursorPos = start + str.length();
        this.selectionEnd = this.cursorPos;
    }
    
    @Override
    public boolean mouseClicked(final int mouseX, final int mouseY, final int mouseButton) {
        this.focused = (this.enabled && this.hovered);
        if (this.focused) {
            // Tạm thời fix cursor về cuối khi click
            this.cursorPos = this.text.length();
            this.selectionEnd = this.cursorPos;
        }
        return super.mouseClicked(mouseX, mouseY, mouseButton);
    }
    
    public boolean isFocused() {
        return this.focused;
    }
    
    public String getText() {
        return this.text;
    }

    public void setShowIcon(boolean showIcon) {
        this.showIcon = showIcon;
    }
}
