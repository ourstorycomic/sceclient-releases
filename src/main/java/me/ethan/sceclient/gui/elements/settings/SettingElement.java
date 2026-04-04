package me.ethan.sceclient.gui.elements.settings;

import me.ethan.sceclient.gui.elements.*;
import me.ethan.sceclient.utils.*;
import me.ethan.sceclient.gui.*;
import me.ethan.sceclient.gui.utils.GuiUtils;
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
    private static final net.minecraft.util.ResourceLocation RESET_ICON = new net.minecraft.util.ResourceLocation("sceclient/icons/reset.png");

    @Override
    public void render(final int mouseX, final int mouseY, final float partialTicks) {
        this.hovered(this.mouseX = mouseX, this.mouseY = mouseY);
        this.renderBackground(partialTicks);
        this.renderElement(partialTicks);
        if (this.setting.getDescription() != null && showDescription) {
            this.drawString();
        }

        // Draw Reset Icon if setting is NOT at its default value
        if (this.enabled && !this.setting.isDefault()) {
            int resetX = this.getX() - 22; // Moved further left for better spacing
            int resetY = (int) (this.getY() + (this.height - 10) / 2.0f);
            this.mc.getTextureManager().bindTexture(RESET_ICON);
            boolean resetHovered = mouseX >= resetX && mouseX <= resetX + 10 && mouseY >= resetY && mouseY <= resetY + 10;
            GuiUtils.setGlColor(resetHovered ? Client.getMainColor(255) : 0xAAFFFFFF);
            GuiUtils.drawModalRectWithCustomSizedTexture(resetX, resetY, 0, 0, 10, 10, 10, 10);
        }

        if (this.enabled) {
            this.mouseDragged(mouseX, mouseY);
        }
    }
    
    protected void drawString() {
        // Title should ALWAYS be at the start of the row (this.x), NOT getX()
        // This ensures consistent alignment across all setting types (Color, Keybind, Mode)
        int labelX = this.x + 5; 
        
        // Calculate maxWidth as the distance between labelX and the actual start of the element (getX())
        int maxWidth = this.getX() - labelX - 28; // Increased padding for reset icon
        if (maxWidth < 40) maxWidth = (parent.width - 20) - labelX; 
        
        String desc = this.setting.getDescription();
        if (Client.titleRenderer.getWidth(desc) > maxWidth) {
            desc = Minecraft.getMinecraft().fontRendererObj.trimStringToWidth(desc, maxWidth - 5) + "...";
        }
        
        float labelY = this.getY() + (this.height - 10) / 2.0f;
        Client.titleRenderer.drawString(desc, labelX, labelY, 0xFFFFFFFF);
    }
    
    @Override
    public boolean mouseClicked(final int mouseX, final int mouseY, final int mouseButton) {
        if (!this.enabled) return false;

        // Fallback for simple elements (Checkbox, Keybind)
        if (mouseClickedReset(mouseX, mouseY)) {
            return true;
        }

        if (this.hovered && this.consumer != null) {
            this.consumer.accept(this.setting, this);
            return true;
        }
        
        return false;
    }

    /** Specifically checks for and handles the Reset Icon click.
     *  Subclasses should call this at the start of their mouseClicked overrides. */
    protected boolean mouseClickedReset(int mouseX, int mouseY) {
        if (this.enabled && !this.setting.isDefault()) {
            int resetX = this.getX() - 22;
            int resetY = (int) (this.getY() + (this.height - 10) / 2.0f);
            if (mouseX >= resetX && mouseX <= resetX + 10 && mouseY >= resetY && mouseY <= resetY + 10) {
                this.setting.reset();
                mc.thePlayer.playSound("gui.button.press", 1, 1);
                this.onReset();
                return true;
            }
        }
        return false;
    }

    /** Subclasses can override this to sync their internal states (like sliderValue or mode)
     * after the underlying setting has been reset. */
    protected void onReset() {}
}
