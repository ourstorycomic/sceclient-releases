package me.ethan.sceclient.gui.elements.settings.mode;

import me.ethan.sceclient.gui.elements.settings.*;
import me.ethan.sceclient.utils.*;
import java.util.function.*;
import me.ethan.sceclient.gui.*;
import me.ethan.sceclient.*;
import me.ethan.sceclient.gui.utils.*;
import me.ethan.sceclient.gui.settings.GuiSceBase;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import java.awt.Color;

public class SettingElementMode extends SettingElement
{
    public int mode;
    
    public SettingElementMode(final int x, final int y, final int xOffset, final int width, final int height, final int mode, final Setting setting, final BiConsumer<Setting, SettingElement> consumer, final GuiScreen parent) {
        super(x, y, width, height, setting, consumer, parent);
        this.mode = mode;
        this.setXOffset(xOffset);
        this.front = true;
    }
    
    @Override
    public void renderElement(final float partialTicks) {
        String text = (String) this.setting.getValue().get(this.mode + 1);
        int titleW = (int) Client.titleRenderer.getWidth(this.setting.getDescription());
        int startX = this.x + titleW + 15;
        
        int btnW = 16;
        int btnH = 12;
        int btnY = this.getY() + (this.height - btnH) / 2;
        
        // Prev Button
        boolean prevEnabled = this.mode > 0;
        boolean prevHov = prevEnabled && this.mouseX >= startX && this.mouseX <= startX + btnW && this.mouseY >= btnY && this.mouseY <= btnY + btnH;
        if (prevHov) {
            GLRectUtils.drawRoundedRect(startX, btnY, startX + btnW, btnY + btnH, 2.0f, new Color(255, 255, 255, 30).getRGB());
        }
        drawArrow(startX + 2, btnY, btnW - 4, btnH, false, prevEnabled, prevHov);
        
        // Text (Fixed area of 70px)
        int textX = startX + btnW + 2;
        int textAreaW = 70;
        Client.titleRenderer.drawCenteredString(text, textX + textAreaW / 2.0f, this.getY() + (this.height - 10) / 2.0f, 0xFFFFFFFF);
        
        // Next Button (Fixed position at startX + btnW + 2 + 70 + 2)
        int nextX = textX + textAreaW + 2;
        boolean nextEnabled = this.mode < this.setting.getValue().size() - 2;
        boolean nextHov = nextEnabled && this.mouseX >= nextX && this.mouseX <= nextX + btnW && this.mouseY >= btnY && this.mouseY <= btnY + btnH;
        if (nextHov) {
            GLRectUtils.drawRoundedRect(nextX, btnY, nextX + btnW, btnY + btnH, 2.0f, new Color(255, 255, 255, 30).getRGB());
        }
        drawArrow(nextX + 2, btnY, btnW - 4, btnH, true, nextEnabled, nextHov);
    }

    private void drawArrow(int x, int y, int w, int h, boolean next, boolean enabled, boolean hov) {
        // More distinct colors
        int color = enabled ? (hov ? 0xFFFFFFFF : 0xFFCCCCCC) : 0x66FFFFFF;
        GuiUtils.setGlColor(color);
        
        GlStateManager.disableTexture2D();
        GL11.glLineWidth(2.0f);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glBegin(GL11.GL_LINES);
        if (next) {
            GL11.glVertex2f(x + 2, y + 2);
            GL11.glVertex2f(x + w - 2, y + h / 2f);
            GL11.glVertex2f(x + w - 2, y + h / 2f);
            GL11.glVertex2f(x + 2, y + h - 2);
        } else {
            GL11.glVertex2f(x + w - 2, y + 2);
            GL11.glVertex2f(x + 2, y + h / 2f);
            GL11.glVertex2f(x + 2, y + h / 2f);
            GL11.glVertex2f(x + w - 2, y + h - 2);
        }
        GL11.glEnd();
        GlStateManager.enableTexture2D();
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (!this.enabled) return false;
        
        int titleW = (int) Client.titleRenderer.getWidth(this.setting.getDescription());
        int startX = this.x + titleW + 15;
        int btnW = 18; // Even larger hitbox
        int btnH = 14;
        int btnY = this.getY() + (this.height - btnH) / 2;

        // Prev
        if (this.mode > 0 && mouseX >= startX - 2 && mouseX <= startX + btnW && mouseY >= btnY - 2 && mouseY <= btnY + btnH + 2) {
            this.mode--;
            if (this.consumer != null) this.consumer.accept(this.setting, this);
            return true;
        }

        // Next (Fixed position matching render)
        int nextX = startX + 16 + 2 + 70 + 2;
        if (this.mode < this.setting.getValue().size() - 2 && mouseX >= nextX && mouseX <= nextX + btnW && mouseY >= btnY - 2 && mouseY <= btnY + btnH + 2) {
            this.mode++;
            if (this.consumer != null) this.consumer.accept(this.setting, this);
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, mouseButton);
    }
}
