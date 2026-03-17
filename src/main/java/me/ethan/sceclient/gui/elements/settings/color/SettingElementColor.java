package me.ethan.sceclient.gui.elements.settings.color;

import me.ethan.sceclient.gui.elements.Checkbox;
import me.ethan.sceclient.gui.elements.settings.*;
import me.ethan.sceclient.utils.*;
import java.util.function.BiConsumer;
import me.ethan.sceclient.gui.*;
import me.ethan.sceclient.gui.elements.*;
import me.ethan.sceclient.Client;
import java.awt.*;
import me.ethan.sceclient.gui.utils.*;

public class SettingElementColor extends SettingElement
{
    public int color;
    public int alpha;
    public final Checkbox chroma;
    public final Slider chromaSpeed;
    public final ColorPane colorPane;
    public final AlphaPane alphaPane;
    public final HuePane huePane;
    private final ColorExpandCallback update;
    public boolean expanded;
    
    public SettingElementColor(final int x, final int y, final int width, final int height, final int xOffset, final int yOffset, final Setting setting, final ColorExpandCallback update, final BiConsumer<Setting, SettingElement> consumer, final GuiScreen parent) {
        super(x, y, width, height, xOffset, yOffset, setting, consumer, parent);
        this.expanded = false;
        this.front = true;
        this.chroma = new Checkbox(0, this.getY(), 10, 10, "Chroma", setting.getColorObject().isChroma(), null);
        this.chromaSpeed = new Slider(0, this.getY() + 12, 50, 5, 0.0f, 80.0f, 1.0f, setting.getColorObject().getChromaSpeed(), "Chroma Speed", null, parent);
        this.colorPane = new ColorPane(0, this.getY(), 100, 48);
        this.alphaPane = new AlphaPane(0, this.getY(), 10, 48);
        this.huePane = new HuePane(0, this.getY(), 10, 48);
        this.update = update;
        this.color = new Color(setting.getColor(), true).getRGB();
        final int[] hsv = GuiUtils.rgbToHsv(this.color & 0xFFFFFF);
        this.huePane.hue = ((hsv[0] == -1) ? 0 : hsv[0]);
        this.colorPane.saturation = hsv[1];
        this.colorPane.value = hsv[2];
        this.alphaPane.alpha = GuiUtils.getAlpha(this.color);
    }
    
    @Override
    public void renderElement(final float partialTicks) {
        int titleW = (int) Client.titleRenderer.getWidth(this.setting.getDescription());
        int startX = this.x + titleW + 15;
        
        this.colorPane.x = startX;
        this.alphaPane.x = startX + 104;
        this.huePane.x = startX + 118;
        this.chromaSpeed.x = startX + 132;
        this.chroma.x = startX + 132 + 54;
        
        this.chroma.y = this.getY();
        this.chromaSpeed.y = this.getY() + 12;
        this.colorPane.y = this.getY();
        this.alphaPane.y = this.getY();
        this.huePane.y = this.getY();
        this.color = GuiUtils.hsvToRgb(this.huePane.hue, this.colorPane.saturation, this.colorPane.value);
        FontUtils.drawString(String.format("#%02x%02x%02x", GuiUtils.getColor(this.color).getRed(), GuiUtils.getColor(this.color).getGreen(), GuiUtils.getColor(this.color).getBlue()), startX + 35, this.getY() + 1.5f, 16777215);
        this.alpha = this.alphaPane.alpha;
        if (this.expanded) {
            this.chroma.render(this.mouseX, this.mouseY, partialTicks);
            this.chromaSpeed.render(this.mouseX, this.mouseY, partialTicks);
            this.colorPane.renderPane(this.huePane.hue, this.mouseX, this.mouseY);
            this.alphaPane.renderPane(this.color, this.mouseX, this.mouseY);
            this.huePane.renderPane(this.mouseX, this.mouseY);
            this.consumer.accept(this.setting, this);
        }
    }
    
    @Override
    public boolean mouseClicked(final int mouseX, final int mouseY, final int mouseButton) {
        // Check if any sub-pane consumed the click first
        boolean subPaneClicked = false;
        if (this.expanded) {
            subPaneClicked |= this.chroma.mouseClicked(mouseX, mouseY, mouseButton);
            subPaneClicked |= this.chromaSpeed.mouseClicked(mouseX, mouseY, mouseButton);
            subPaneClicked |= this.colorPane.mouseClicked(mouseX, mouseY, mouseButton);
            subPaneClicked |= this.alphaPane.mouseClicked(mouseX, mouseY, mouseButton);
            subPaneClicked |= this.huePane.mouseClicked(mouseX, mouseY, mouseButton);
        }
        // Only toggle expanded if the click was NOT on a sub-pane
        if (!subPaneClicked && this.enabled && this.hovered) {
            this.expanded = !this.expanded;
            this.update.apply(this, this.expanded);
        }
        return super.mouseClicked(mouseX, mouseY, mouseButton);
    }
    
    @Override
    public void mouseReleased(final int mouseX, final int mouseY, final int state) {
        super.mouseReleased(mouseX, mouseY, state);
        this.chroma.mouseReleased(mouseX, mouseY, state);
        this.chromaSpeed.mouseReleased(mouseX, mouseY, state);
        this.colorPane.mouseReleased();
        this.alphaPane.mouseReleased();
        this.huePane.mouseReleased();
    }
    
    @Override
    public void renderBackground(final float partialTicks) {
        int titleW = (int) Client.titleRenderer.getWidth(this.setting.getDescription());
        int startX = this.x + titleW + 15;
        GLRectUtils.drawRoundedRect(startX, this.getY(), startX + 30, this.getY() + 10, 2.0f, this.setting.getColor());
        GLRectUtils.drawRoundedOutline(startX, this.getY(), startX + 30, this.getY() + 10, 2.0f, 2.0f, new Color(255, 255, 255, 100).getRGB());
    }
    
    @Override
    public boolean hovered(final int mouseX, final int mouseY) {
        // The swatch is rendered at (this.x + titleW + 15), not at getX(),
        // so we must check hover against the actual swatch position.
        int titleW = (int) Client.titleRenderer.getWidth(this.setting.getDescription());
        int startX = this.x + titleW + 15;
        return this.hovered = (mouseX >= startX && mouseX <= startX + 30 && mouseY >= this.getY() && mouseY <= this.getY() + 10);
    }
    
    @FunctionalInterface
    public interface ColorExpandCallback
    {
        void apply(final SettingElementColor p0, final Boolean p1);
    }
}
