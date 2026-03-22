package me.ethan.sceclient.gui.elements.settings.mode;

import me.ethan.sceclient.gui.elements.settings.*;
import me.ethan.sceclient.utils.*;
import java.util.function.*;
import me.ethan.sceclient.gui.*;
import me.ethan.sceclient.*;
import me.ethan.sceclient.gui.utils.*;
import net.minecraft.client.renderer.*;
import me.ethan.sceclient.gui.settings.GuiSceBase;
import org.lwjgl.opengl.*;

public class SettingElementModeButton extends SettingElement
{
    private final boolean next;
    
    public SettingElementModeButton(final int x, final int y, final int width, final int height, final boolean next, final Setting setting, final BiConsumer<Setting, SettingElement> consumer) {
        super(x, y, width, height, setting, consumer, null);
        this.next = next;
    }
    
    @Override
    public void renderElement(final float partialTicks) {
        GuiUtils.setGlColor(this.enabled ? (this.hovered ? GuiSceBase.getMainColor(255) : GuiSceBase.getMainColor(150)) : GuiSceBase.getMainColor(80));
        GlStateManager.disableTexture2D();
        GL11.glLineWidth(1.5f);
        GL11.glEnable(2848);
        GL11.glBegin(1);
        
        int bx = this.getX();
        int by = this.getY();
        if (this.next) {
            GL11.glVertex2i(bx + 3, by + 2);
            GL11.glVertex2i(bx + 7, by + 5);
            GL11.glVertex2i(bx + 7, by + 5);
            GL11.glVertex2i(bx + 3, by + 8);
        } else {
            GL11.glVertex2i(bx + 7, by + 2);
            GL11.glVertex2i(bx + 3, by + 5);
            GL11.glVertex2i(bx + 3, by + 5);
            GL11.glVertex2i(bx + 7, by + 8);
        }
        
        GL11.glEnd();
        GlStateManager.enableTexture2D();
    }
    
    @Override
    public void renderBackground(final float partialTicks) {
    }
    
    @Override
    protected void drawString() {
    }
    
    @Override
    public void update() {
        super.update();
    }
}
