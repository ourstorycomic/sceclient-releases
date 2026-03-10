package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.modules.utils.*;
import me.ethan.sceclient.config.*;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.gui.utils.*;

public class CoordinatesModule extends DefaultModuleRenderer
{
    private int width;
    private int height;
    
    public CoordinatesModule() {
        super("Coordinates");
    }
    
    @Override
    public int getWidth() {
        return this.width;
    }
    
    @Override
    public int getHeight() {
        return this.height;
    }
    
    @Override
    public void render(final float x, final float y) {
        String[] lines = (String[]) this.getValue();
        int fontH = this.mc.fontRendererObj.FONT_HEIGHT;

        // Pre-pass: compute max width
        this.width = 0;
        for (String s : lines) {
            this.width = Math.max(this.width, this.mc.fontRendererObj.getStringWidth(s));
        }
        int lineHeight = fontH + 1;
        this.height = lineHeight * lines.length;

        // Background
        if (this.background.getBoolean()) {
            int padX = this.backgroundWidth.getInt();
            int padY = this.backgroundHeight.getInt();
            GLRectUtils.drawRect(
                x - padX, y - padY,
                x + this.width + padX, y + this.height + padY,
                this.backgroundColor.getColor());
        }

        // Text
        for (int i = 0; i < lines.length; i++) {
            float coordX = x;
            if (ModuleConfig.INSTANCE.getPosition(this).getAnchorPoint().isRightSide()) {
                coordX += this.width - this.mc.fontRendererObj.getStringWidth(lines[i]);
            }
            FontUtils.drawString(lines[i], coordX, y + 1.0f + i * lineHeight);
        }
    }
    
    @Override
    public Object getValue() {
        return new String[] {
            "X: " + this.mc.thePlayer.getPosition().getX(),
            "Y: " + this.mc.thePlayer.getPosition().getY(),
            "Z: " + this.mc.thePlayer.getPosition().getZ()
        };
    }
}
