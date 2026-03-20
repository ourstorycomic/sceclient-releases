package me.ethan.sceclient.gui.elements;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.*;
import java.util.function.*;
import me.ethan.sceclient.features.modules.utils.*;
import me.ethan.sceclient.config.*;
import me.ethan.sceclient.utils.*;
import me.ethan.sceclient.*;
import java.awt.*;
import net.minecraft.client.renderer.*;
import me.ethan.sceclient.gui.utils.*;
import net.minecraft.util.*;
import org.lwjgl.input.*;
import me.ethan.sceclient.gui.settings.*;
import net.minecraft.client.gui.*;

public class ElementLocation extends Element
{
    private final Module module;
    public boolean resizeHovered;
    
    public ElementLocation(final Module module, final Consumer<Element> consumer) {
        super(0, 0, 0, 0, consumer);
        this.module = module;
    }
    
    @Override
    public void render(final int mouseX, final int mouseY, final float partialTicks) {
        if (this.enabled) {
            final float scale = ModuleConfig.INSTANCE.getScale(this.module);
            final int rawW = ((IModuleRenderer)this.module).getWidth();
            final int rawH = ((IModuleRenderer)this.module).getHeight();
            final int width = (int)(rawW * scale);
            final int height = (int)(rawH * scale);
            final float x = BoxUtils.getBoxOffX(this.module, (int)ModuleConfig.INSTANCE.getActualX(this.module), width);
            final float y = BoxUtils.getBoxOffY(this.module, (int)ModuleConfig.INSTANCE.getActualY(this.module), height);
            
            this.hovered = (mouseX >= x && mouseY >= y && mouseX <= x + width && mouseY <= y + height);
            // Resize handle area: bottom-right 10x10
            this.resizeHovered = (this.hovered && mouseX >= x + width - 10 && mouseY >= y + height - 10);
            
            if (this.hovered) {
                GuiHUDEditor.lastDragging = this.module;
            }
            
            GLRectUtils.drawRect(x, y, x + width, y + height, this.hovered ? Client.getMainColor(50) : new Color(20, 20, 20, 50).getRGB());
            GLRectUtils.drawRectOutline(x, y, x + width, y + height, this.resizeHovered ? new Color(255, 255, 0, 255).getRGB() : (this.hovered ? Client.getMainColor(255) : new Color(0, 0, 0, 255).getRGB()));
            
            // Scaled render
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, 0);
            GlStateManager.scale(scale, scale, 1);
            ((IModuleRenderer)this.module).render(0, 0);
            GlStateManager.popMatrix();
            
            if (this.module.settings.size() > 0 && this.hovered && !this.resizeHovered) {
                final int b = (height > 10) ? 10 : 8;
                GlStateManager.enableBlend();
                GuiUtils.setGlColor(new Color(0, 0, 0, 150).getRGB());
                this.mc.getTextureManager().bindTexture(new ResourceLocation("sceclient/icons/settings.png"));
                GuiUtils.drawModalRectWithCustomSizedTexture(x + width - b + 1.0f, y + height - b + 1.0f, 0.0f, 0.0f, b, b, b, b);
                if (mouseX > x + width - b && mouseX < x + width && mouseY > y + height - b && mouseY < y + height) {
                    GuiUtils.setGlColor(Client.getMainColor(255));
                    if (Mouse.isButtonDown(0)) {
                        this.mc.displayGuiScreen((GuiScreen)new GuiModuleSettings(this.module, null));
                    }
                }
                else {
                    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
                }
                this.mc.getTextureManager().bindTexture(new ResourceLocation("sceclient/icons/settings.png"));
                GuiUtils.drawModalRectWithCustomSizedTexture(x + width - b, y + height - b, 0.0f, 0.0f, b, b, b, b);
            }
        }
    }
}
