package me.ethan.sceclient.gui.elements.settings;

import me.ethan.sceclient.utils.*;
import java.util.function.*;
import me.ethan.sceclient.gui.*;
import java.awt.*;
import me.ethan.sceclient.*;
import me.ethan.sceclient.gui.utils.*;
import net.minecraft.client.renderer.*;
import org.lwjgl.opengl.*;

public class SettingElementCheckbox extends SettingElement
{
    private int bgFade;
    
    public SettingElementCheckbox(final int x, final int y, final int width, final int height, final Setting setting, final BiConsumer<Setting, SettingElement> consumer, final GuiScreen parent) {
        super(x, y, width, height, setting, consumer, parent);
        this.bgFade = 50;
    }
    
    @Override
    public void renderElement(final float partialTicks) {
        String text = this.setting.getBoolean() ? "On" : "Off";
        float centerX = this.getX() + this.width / 2.0f;
        Client.titleRenderer.drawCenteredString(text, centerX, this.getY() + (this.height - 8) / 2.0f, 0xFFFFFFFF);
    }
    
    @Override
    public void renderBackground(final float partialTicks) {
        GLRectUtils.drawRoundedRect(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 2.0f, Client.getMainColor(this.bgFade));
        GLRectUtils.drawRoundedOutline(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 2.0f, 2.0f, Client.getMainColor(255));
    }
    
    @Override
    public void update() {
        if (this.hovered && this.bgFade + 10 < 150) {
            this.bgFade += 10;
        }
        else if (!this.hovered && this.bgFade - 10 > 50) {
            this.bgFade -= 10;
        }
    }
    
    private void renderCheckmark(final float offset, final int color) {
    }
}
