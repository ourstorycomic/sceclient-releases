package me.ethan.sceclient.gui.elements.settings;

import java.util.function.*;
import me.ethan.sceclient.gui.*;
import me.ethan.sceclient.utils.*;
import me.ethan.sceclient.*;
import me.ethan.sceclient.gui.utils.*;
import java.math.*;

public class SettingElementSlider extends SettingElement
{
    private final float min;
    private final float max;
    private final float step;
    private boolean dragging;
    public float sliderValue;
    private final Animation visualSlider = new Animation(0.0f, 0.2f);
    
    public SettingElementSlider(final int x, final int y, final int width, final int height, final float min, final float max, final float step, final float current, final Setting setting, final BiConsumer<Setting, SettingElement> consumer, final GuiScreen parent) {
        super(x, y, width, height, setting, consumer, parent);
        this.min = min;
        this.max = max;
        this.step = step;
        this.sliderValue = MathUtil.normalizeValue(current, min, max, step);
        this.visualSlider.forceValue(this.sliderValue);
        this.front = true;
    }
    
    @Override
    public void renderElement(final float partialTicks) {
        float deltaTime = 1.0f / Math.max(net.minecraft.client.Minecraft.getDebugFPS(), 1);
        visualSlider.setTarget(this.sliderValue);
        visualSlider.update(deltaTime);
        float vVal = visualSlider.getValue();

        GLRectUtils.drawRoundedRect(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 2.0f, Client.getMainColor(50));
        GLRectUtils.drawRoundedRect(this.getX(), this.getY(), this.getX() + vVal * (this.width - 8) + 4.0f, this.getY() + this.height, 2.0f, this.hovered ? Client.getMainColor(150) : Client.getMainColor(100));
        GLRectUtils.drawRoundedRect(this.getX() + vVal * (this.width - 8), this.getY(), this.getX() + vVal * (this.width - 8) + 8.0f, this.getY() + this.height, 2.2f, Client.getMainColor(255));
        float value = MathUtil.denormalizeValue(this.sliderValue, this.min, this.max, this.step);
        value = this.getRoundedValue(value);
        Client.titleRenderer.drawString(String.valueOf(value), this.getX() + this.width, this.getY() - 1, 16777215);
    }
    
    @Override
    public void renderBackground(final float partialTicks) {
        super.renderBackground(partialTicks);
    }
    
    @Override
    public boolean mouseClicked(final int mouseX, final int mouseY, final int mouseButton) {
        if (this.mouseClickedReset(mouseX, mouseY)) {
            return true;
        }
        if (this.enabled && this.hovered) {
            this.sliderValue = (mouseX - (this.getX() + 4f)) / (this.width - 8f);
            return this.dragging = true;
        }
        return false;
    }
    
    @Override
    protected void onReset() {
        if (this.setting != null) {
            float val = (this.setting.getType() == Setting.Type.INT_SLIDER) ? this.setting.getInt() : this.setting.getFloat();
            this.sliderValue = MathUtil.normalizeValue(val, this.min, this.max, this.step);
            this.visualSlider.setTarget(this.sliderValue);
        }
    }
    
    @Override
    public void mouseDragged(final int mouseX, final int mouseY) {
        if (this.dragging) {
            this.sliderValue = (mouseX - (this.getX() + 4f)) / (this.width - 8f);
            this.sliderValue = MathUtil.normalizeValue(MathUtil.denormalizeValue(this.sliderValue, this.min, this.max, this.step), this.min, this.max, this.step);
            this.consumer.accept(this.setting, this);
        }
    }
    
    @Override
    public void mouseReleased(final int mouseX, final int mouseY, final int state) {
        this.dragging = false;
        this.consumer.accept(this.setting, this);
    }
    
    protected float getRoundedValue(final float value) {
        return new BigDecimal(String.valueOf(value)).setScale(2, 4).floatValue();
    }
}
