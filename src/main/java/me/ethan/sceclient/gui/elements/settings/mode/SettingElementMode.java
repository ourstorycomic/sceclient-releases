package me.ethan.sceclient.gui.elements.settings.mode;

import me.ethan.sceclient.gui.elements.settings.*;
import me.ethan.sceclient.utils.*;
import java.util.function.*;
import me.ethan.sceclient.gui.*;
import me.ethan.sceclient.*;
import me.ethan.sceclient.gui.utils.*;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.gui.settings.GuiSceBase;
import me.ethan.sceclient.features.SettingsManager;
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
        
        int btnW = 14;
        int btnH = 10;
        int btnY = this.getY() + (this.height - btnH) / 2;
        
        // Ensure buttons are always at the far right, independent of title width
        // This prevents "squishing" when the title is long.
        int controlWidth = 85; // Fixed width for the < Text > area
        int nextX = this.x + this.width - btnW - 5;
        int startX = nextX - controlWidth + btnW;
        
        // Title (left-aligned)
        Client.titleRenderer.drawString(this.setting.getDescription(), this.x + 5, this.getY() + (this.height - 10) / 2.0f, 0xFFFFFFFF);
        
        // Prev Button
        boolean prevEnabled = this.mode > 0;
        boolean prevHov = prevEnabled && this.mouseX >= startX - 2 && this.mouseX <= startX + btnW + 2 && this.mouseY >= btnY - 2 && this.mouseY <= btnY + btnH + 2;
        if (prevHov) {
            GLRectUtils.drawRoundedRect(startX, btnY, startX + btnW, btnY + btnH, 2.0f, new Color(255, 255, 255, 30).getRGB());
        }
        drawArrow(startX, btnY, btnW, btnH, false, prevEnabled, prevHov);
        
        // Next Button
        boolean nextEnabled = this.mode < this.setting.getValue().size() - 2;
        boolean nextHov = nextEnabled && this.mouseX >= nextX - 2 && this.mouseX <= nextX + btnW + 2 && this.mouseY >= btnY - 2 && this.mouseY <= btnY + btnH + 2;
        if (nextHov) {
            GLRectUtils.drawRoundedRect(nextX, btnY, nextX + btnW, btnY + btnH, 2.0f, new Color(255, 255, 255, 30).getRGB());
        }
        drawArrow(nextX, btnY, btnW, btnH, true, nextEnabled, nextHov);
        
        // Text centered between buttons
        float centerX = (startX + btnW + nextX) / 2.0f;
        Client.titleRenderer.drawCenteredString(text, centerX, this.getY() + (this.height - 10) / 2.0f, 0xFFFFFFFF);
    }

    private void drawArrow(int x, int y, int w, int h, boolean next, boolean enabled, boolean hov) {
        // Use theme color for enabled arrows (active or hover)
        int themeColor = SettingsManager.INSTANCE.mainColor.getColor();
        int color;
        if (enabled) {
            if (hov) color = 0xFFFFFFFF; // White on hover
            else color = themeColor;     // Theme color when active
        } else {
            color = 0x22FFFFFF;          // Dark/faded when disabled
        }
        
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
        
        int btnW = 14;
        int btnH = 10;
        int btnY = this.getY() + (this.height - btnH) / 2;
        int controlWidth = 85;
        int nextX = this.x + this.width - btnW - 5;
        int startX = nextX - controlWidth + btnW;

        // Expanded hitbox for easier clicking
        int pad = 4;

        // Prev (startX)
        if (this.mode > 0 && mouseX >= startX - pad && mouseX <= startX + btnW + pad && mouseY >= btnY - pad && mouseY <= btnY + btnH + pad) {
            this.mode--;
            if (this.consumer != null) this.consumer.accept(this.setting, this);
            return true;
        }

        // Next (nextX at far right)
        if (this.mode < this.setting.getValue().size() - 2 && mouseX >= nextX - pad && mouseX <= nextX + btnW + pad && mouseY >= btnY - pad && mouseY <= btnY + btnH + pad) {
            this.mode++;
            if (this.consumer != null) this.consumer.accept(this.setting, this);
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, mouseButton);
    }
}
