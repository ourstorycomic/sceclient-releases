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
    private final Animation hoverAnim = new Animation(0.0f, 0.2f);
    
    public SettingElementCheckbox(final int x, final int y, final int width, final int height, final Setting setting, final BiConsumer<Setting, SettingElement> consumer, final GuiScreen parent) {
        super(x, y, width, height, setting, consumer, parent);
    }
    
    @Override
    public void renderElement(final float partialTicks) {
        String text = this.setting.getBoolean() ? "On" : "Off";
        float centerX = this.getX() + this.width / 2.0f;
        Client.titleRenderer.drawCenteredString(text, centerX, this.getY() + (this.height - 8) / 2.0f, 0xFFFFFFFF);
    }
    
    @Override
    public void renderBackground(final float partialTicks) {
        float deltaTime = 1.0f / Math.max(net.minecraft.client.Minecraft.getDebugFPS(), 1);
        hoverAnim.setTarget(this.hovered ? 1.0f : 0.0f);
        hoverAnim.update(deltaTime);
        float hVal = hoverAnim.getValue();

        int fade = (int)(50 + 100 * hVal);
        GLRectUtils.drawRoundedRect(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 2.0f, Client.getMainColor(fade));
        GLRectUtils.drawRoundedOutline(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 2.0f, 2.0f, Client.getMainColor(255));
    }
    
    @Override
    public void update() {
    }
    
    private void renderCheckmark(final float offset, final int color) {
    }
}
