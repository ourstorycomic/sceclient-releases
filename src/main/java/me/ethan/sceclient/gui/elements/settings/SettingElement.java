package me.ethan.sceclient.gui.elements.settings;

import me.ethan.sceclient.gui.elements.*;
import me.ethan.sceclient.utils.*;
import me.ethan.sceclient.gui.*;
import java.util.function.*;
import me.ethan.sceclient.*;
import net.minecraft.client.Minecraft;

public class SettingElement extends Element
{
    protected final Setting setting;
    protected final BiConsumer<Setting, SettingElement> consumer;
    protected boolean front;
    public int yOffset;
    
    public SettingElement(final int x, final int y, final int width, final int height, final Setting setting, final BiConsumer<Setting, SettingElement> consumer, final GuiScreen parent) {
        super(x, y, width, height, true, null, parent);
        this.setting = setting;
        this.consumer = consumer;
    }
    
    public SettingElement(final int x, final int y, final int width, final int height, final int xOffset, final int yOffset, final Setting setting, final BiConsumer<Setting, SettingElement> consumer, final GuiScreen parent) {
        super(x, y, width, height, true, null, parent);
        this.setting = setting;
        this.consumer = consumer;
        this.setXOffset(xOffset);
        this.setYOffset(yOffset);
    }
    
    protected boolean showDescription = true;

    @Override
    public void render(final int mouseX, final int mouseY, final float partialTicks) {
        this.hovered(this.mouseX = mouseX, this.mouseY = mouseY);
        this.renderBackground(partialTicks);
        this.renderElement(partialTicks);
        if (this.setting.getDescription() != null && showDescription) {
            this.drawString();
        }
        if (this.enabled) {
            this.mouseDragged(mouseX, mouseY);
        }
    }
    
    protected void drawString() {
        // Title should ALWAYS be at the start of the row (this.x), NOT getX()
        // This ensures consistent alignment across all setting types (Color, Keybind, Mode)
        int labelX = this.x + 5; 
        int maxWidth = (parent.width - 20) - this.getX(); 
        
        String desc = this.setting.getDescription();
        if (Client.titleRenderer.getWidth(desc) > maxWidth) {
            desc = Minecraft.getMinecraft().fontRendererObj.trimStringToWidth(desc, maxWidth - 5) + "...";
        }
        
        Client.titleRenderer.drawString(desc, labelX, this.getY() + (this.height - 10) / 2.0f + this.yOffset, 0xFFFFFFFF);
    }
    
    @Override
    public boolean mouseClicked(final int mouseX, final int mouseY, final int mouseButton) {
        if (this.enabled && this.hovered && this.consumer != null) {
            this.consumer.accept(this.setting, this);
        }
        return this.enabled && this.hovered;
    }
}
