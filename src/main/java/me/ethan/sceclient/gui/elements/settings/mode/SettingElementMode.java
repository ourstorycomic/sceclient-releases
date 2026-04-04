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
    private final Animation prevAnim = new Animation(0.0f, 0.2f);
    private final Animation nextAnim = new Animation(0.0f, 0.2f);
    
    public SettingElementMode(final int x, final int y, final int xOffset, final int width, final int height, final int mode, final Setting setting, final BiConsumer<Setting, SettingElement> consumer, final GuiScreen parent) {
        super(x, y, width, height, setting, consumer, parent);
        this.mode = mode;
        this.setXOffset(xOffset);
        this.front = true;
    }
    
    @Override
    public void renderElement(final float partialTicks) {
        float deltaTime = 1.0f / Math.max(net.minecraft.client.Minecraft.getDebugFPS(), 1);
        String text = (String) this.setting.getValue().get(this.mode + 1);
        
        int btnW = 10;
        int btnH = 8;
        int btnY = this.getY() + (this.height - btnH) / 2;
        
        int rightX = this.getX() + this.width - 5;
        int leftX = this.getX();
        
        // Prev Button
        boolean prevEnabled = this.mode > 0;
        boolean prevHov = prevEnabled && this.mouseX >= leftX && this.mouseX <= leftX + btnW + 2 && this.mouseY >= btnY - 2 && this.mouseY <= btnY + btnH + 2;
        prevAnim.setTarget(prevHov ? 1.0f : 0.0f);
        prevAnim.update(deltaTime);
        GuiUtils.drawArrow(leftX, btnY, btnW, btnH, false, prevEnabled, prevAnim.getValue());
        
        // Next Button
        boolean nextEnabled = this.mode < this.setting.getValue().size() - 2;
        boolean nextHov = nextEnabled && this.mouseX >= rightX - btnW - 2 && this.mouseX <= rightX && this.mouseY >= btnY - 2 && this.mouseY <= btnY + btnH + 2;
        nextAnim.setTarget(nextHov ? 1.0f : 0.0f);
        nextAnim.update(deltaTime);
        GuiUtils.drawArrow(rightX - btnW, btnY, btnW, btnH, true, nextEnabled, nextAnim.getValue());
        
        // Text centered
        float centerX = (leftX + btnW + rightX - btnW) / 2.0f;
        Client.titleRenderer.drawCenteredString(text, centerX, this.getY() + (this.height - 10) / 2.0f, 0xFFFFFFFF);
    }

    @Override
    public void renderBackground(final float partialTicks) {
    }


    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.mouseClickedReset(mouseX, mouseY)) {
            return true;
        }
        if (!this.enabled) return false;
        
        int btnW = 10;
        int btnH = 8;
        int btnY = this.getY() + (this.height - btnH) / 2;
        int rightX = this.getX() + this.width - 5;
        int leftX = this.getX();

        int pad = 5;

        // Prev
        if (this.mode > 0 && mouseX >= leftX - pad && mouseX <= leftX + btnW + pad && mouseY >= btnY - pad && mouseY <= btnY + btnH + pad) {
            this.mode--;
            if (this.consumer != null) this.consumer.accept(this.setting, this);
            return true;
        }

        // Next
        if (this.mode < this.setting.getValue().size() - 2 && mouseX >= rightX - btnW - pad && mouseX <= rightX + pad && mouseY >= btnY - pad && mouseY <= btnY + btnH + pad) {
            this.mode++;
            if (this.consumer != null) this.consumer.accept(this.setting, this);
            return true;
        }

        return this.hovered;
    }

    @Override
    protected void onReset() {
        if (this.setting != null) {
            this.mode = this.setting.getInt();
        }
    }
}
