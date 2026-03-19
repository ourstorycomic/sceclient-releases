package me.ethan.sceclient.gui.elements.settings.mode;

import me.ethan.sceclient.gui.elements.settings.*;
import me.ethan.sceclient.utils.*;
import java.util.function.*;
import me.ethan.sceclient.gui.*;
import me.ethan.sceclient.*;
import me.ethan.sceclient.gui.utils.*;
import me.ethan.sceclient.gui.utils.GLRectUtils;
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
        
        int btnW = 16;
        int btnH = 12;
        int btnY = this.getY() + (this.height - btnH) / 2;
        
        // Start after title
        int baseAreaX = this.x + titleW + 10;
        int areaW = this.width - titleW - 15; // All remaining space
        
        // Prev Button
        int startX = baseAreaX;
        boolean prevEnabled = this.mode > 0;
        boolean prevHov = prevEnabled && this.mouseX >= startX && this.mouseX <= startX + btnW && this.mouseY >= btnY && this.mouseY <= btnY + btnH;
        if (prevHov) {
            GLRectUtils.drawRoundedRect(startX, btnY, startX + btnW, btnY + btnH, 2.0f, new Color(255, 255, 255, 30).getRGB());
        }
        drawArrow(startX + 1, btnY, btnW - 2, btnH, false, prevEnabled, prevHov);
        
        // Next Button at far right of area
        int nextX = baseAreaX + areaW - btnW;
        boolean nextEnabled = this.mode < this.setting.getValue().size() - 2;
        boolean nextHov = nextEnabled && this.mouseX >= nextX && this.mouseX <= nextX + btnW && this.mouseY >= btnY && this.mouseY <= btnY + btnH;
        if (nextHov) {
            GLRectUtils.drawRoundedRect(nextX, btnY, nextX + btnW, btnY + btnH, 2.0f, new Color(255, 255, 255, 30).getRGB());
        }
        drawArrow(nextX + 1, btnY, btnW - 2, btnH, true, nextEnabled, nextHov);
        
        // Text centered between buttons
        float centerX = (startX + btnW + nextX) / 2.0f;
        Client.titleRenderer.drawCenteredString(text, centerX, this.getY() + (this.height - 10) / 2.0f, 0xFFFFFFFF);
    }

    private void drawArrow(int x, int y, int w, int h, boolean next, boolean enabled, boolean hov) {
        // Disabled color should be VERY dark/transparent so it doesn't look white
        int color = enabled ? (hov ? 0xFFFFFFFF : 0xFFCCCCCC) : 0x22FFFFFF;
        GuiUtils.setGlColor(color);
        
        GlStateManager.disableTexture2D();
        GL11.glLineWidth(2.0f);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glBegin(GL11.GL_LINES);
        if (next) {
            GL11.glVertex2f(x + 3, y + 2);
            GL11.glVertex2f(x + w - 3, y + h / 2f);
            GL11.glVertex2f(x + w - 3, y + h / 2f);
            GL11.glVertex2f(x + 3, y + h - 2);
        } else {
            GL11.glVertex2f(x + w - 3, y + 2);
            GL11.glVertex2f(x + 3, y + h / 2f);
            GL11.glVertex2f(x + 3, y + h / 2f);
            GL11.glVertex2f(x + w - 3, y + h - 2);
        }
        GL11.glEnd();
        GlStateManager.enableTexture2D();
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (!this.enabled) return false;
        
        int titleW = (int) Client.titleRenderer.getWidth(this.setting.getDescription());
        int btnW = 16;
        int btnH = 12;
        int btnY = this.getY() + (this.height - btnH) / 2;
        int baseAreaX = this.x + titleW + 10;
        int areaW = this.width - titleW - 15;

        // Prev (startX)
        int startX = baseAreaX;
        if (this.mode > 0 && mouseX >= startX && mouseX <= startX + btnW && mouseY >= btnY && mouseY <= btnY + btnH) {
            this.mode--;
            if (this.consumer != null) this.consumer.accept(this.setting, this);
            return true;
        }

        // Next (nextX at far right)
        int nextX = baseAreaX + areaW - btnW;
        if (this.mode < this.setting.getValue().size() - 2 && mouseX >= nextX && mouseX <= nextX + btnW && mouseY >= btnY && mouseY <= btnY + btnH) {
            this.mode++;
            if (this.consumer != null) this.consumer.accept(this.setting, this);
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, mouseButton);
    }
}
