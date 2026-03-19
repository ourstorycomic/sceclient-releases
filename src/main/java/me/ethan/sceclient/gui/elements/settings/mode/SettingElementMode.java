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
        
        int btnW = 14;
        int btnH = 10;
        int btnY = this.getY() + (this.height - btnH) / 2;
        
        // Prev Button
        boolean prevEnabled = this.mode > 0;
        boolean prevHov = prevEnabled && this.mouseX >= startX && this.mouseX <= startX + btnW && this.mouseY >= btnY && this.mouseY <= btnY + btnH;
        drawArrow(startX, btnY, btnW, btnH, false, prevEnabled, prevHov);
        
        // Text
        int textX = startX + btnW + 5;
        Client.titleRenderer.drawString(text, textX, this.getY() + (this.height - 10) / 2, 0xFFFFFFFF);
        
        // Next Button
        int nextX = textX + (int)Client.titleRenderer.getWidth(text) + 5;
        boolean nextEnabled = this.mode < this.setting.getValue().size() - 2;
        boolean nextHov = nextEnabled && this.mouseX >= nextX && this.mouseX <= nextX + btnW && this.mouseY >= btnY && this.mouseY <= btnY + btnH;
        drawArrow(nextX, btnY, btnW, btnH, true, nextEnabled, nextHov);
    }

    private void drawArrow(int x, int y, int w, int h, boolean next, boolean enabled, boolean hov) {
        GuiUtils.setGlColor(enabled ? (hov ? GuiSceBase.getMainColor(255) : GuiSceBase.getMainColor(160)) : GuiSceBase.getMainColor(60));
        GlStateManager.disableTexture2D();
        GL11.glLineWidth(2.0f);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glBegin(GL11.GL_LINES);
        if (next) {
            GL11.glVertex2f(x + 4, y + 2);
            GL11.glVertex2f(x + w - 4, y + h / 2f);
            GL11.glVertex2f(x + w - 4, y + h / 2f);
            GL11.glVertex2f(x + 4, y + h - 2);
        } else {
            GL11.glVertex2f(x + w - 4, y + 2);
            GL11.glVertex2f(x + 4, y + h / 2f);
            GL11.glVertex2f(x + 4, y + h / 2f);
            GL11.glVertex2f(x + w - 4, y + h - 2);
        }
        GL11.glEnd();
        GlStateManager.enableTexture2D();
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (!this.enabled) return false;
        
        String text = (String) this.setting.getValue().get(this.mode + 1);
        int titleW = (int) Client.titleRenderer.getWidth(this.setting.getDescription());
        int startX = this.x + titleW + 15;
        int btnW = 16; // Hitbox slightly larger
        int btnH = 12;
        int btnY = this.getY() + (this.height - btnH) / 2;

        // Prev
        if (this.mode > 0 && mouseX >= startX && mouseX <= startX + btnW && mouseY >= btnY && mouseY <= btnY + btnH) {
            this.mode--;
            if (this.consumer != null) this.consumer.accept(this.setting, this);
            return true;
        }

        // Next
        int nextX = startX + 14 + 5 + (int)Client.titleRenderer.getWidth(text) + 5;
        if (this.mode < this.setting.getValue().size() - 2 && mouseX >= nextX && mouseX <= nextX + btnW && mouseY >= btnY && mouseY <= btnY + btnH) {
            this.mode++;
            if (this.consumer != null) this.consumer.accept(this.setting, this);
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, mouseButton);
    }
}
