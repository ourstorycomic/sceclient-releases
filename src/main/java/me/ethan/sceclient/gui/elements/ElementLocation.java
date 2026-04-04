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
    public HoverZone currentZone = HoverZone.NONE;
    private HoverZone activeZone = HoverZone.NONE;
    private float renderX, renderY;
    private int renderW, renderH;

    public float getRenderX() { return renderX; }
    public float getRenderY() { return renderY; }
    public int getRenderW() { return renderW; }
    public int getRenderH() { return renderH; }

    public void setActiveZone(HoverZone activeZone) {
        this.activeZone = activeZone;
    }

    public Module getModule() {
        return this.module;
    }

    public enum HoverZone {
        NONE, CENTER, TOP, BOTTOM, LEFT, RIGHT, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
    }
    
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
            this.renderW = (int)(rawW * scale);
            this.renderH = (int)(rawH * scale);
            this.renderX = BoxUtils.getBoxOffX(this.module, (int)ModuleConfig.INSTANCE.getActualX(this.module), renderW);
            this.renderY = BoxUtils.getBoxOffY(this.module, (int)ModuleConfig.INSTANCE.getActualY(this.module), renderH);
            
            float x = renderX;
            float y = renderY;
            int width = renderW;
            int height = renderH;
            
            // --- Dynamic Handle Logic ---
            ScaledResolution sr = new ScaledResolution(this.mc);
            float screenCX = sr.getScaledWidth() / 2f;
            float screenCY = sr.getScaledHeight() / 2f;
            float modCX = x + width / 2f;
            float modCY = y + height / 2f;
            
            // Determine inward corner (towards screen center)
            HoverZone dynamicHandle = HoverZone.BOTTOM_RIGHT;
            if (modCX < screenCX && modCY < screenCY) dynamicHandle = HoverZone.BOTTOM_RIGHT;
            else if (modCX > screenCX && modCY < screenCY) dynamicHandle = HoverZone.BOTTOM_LEFT;
            else if (modCX < screenCX && modCY > screenCY) dynamicHandle = HoverZone.TOP_RIGHT;
            else if (modCX > screenCX && modCY > screenCY) dynamicHandle = HoverZone.TOP_LEFT;
            this.currentZone = dynamicHandle;

            int hitboxSize = 8;
            float hx = x, hy = y;
            switch (dynamicHandle) {
                case TOP_LEFT:     hx = x;         hy = y;          break;
                case TOP_RIGHT:    hx = x + width; hy = y;          break;
                case BOTTOM_LEFT:  hx = x;         hy = y + height; break;
                case BOTTOM_RIGHT: hx = x + width; hy = y + height; break;
                default: break;
            }

            // Clamp handle to screen boundaries (6px margin) so it's always clickable
            hx = Math.max(6.0f, Math.min(sr.getScaledWidth() - 6.0f, hx));
            hy = Math.max(6.0f, Math.min(sr.getScaledHeight() - 6.0f, hy));

            boolean overHandle = mouseX >= hx - hitboxSize / 2f && mouseX <= hx + hitboxSize / 2f && 
                                 mouseY >= hy - hitboxSize / 2f && mouseY <= hy + hitboxSize / 2f;
            
            this.hovered = (mouseX >= x && mouseY >= y && mouseX <= x + width && mouseY <= y + height);
            
            if (overHandle) {
                this.resizeHovered = true;
                GuiHUDEditor.lastDragging = this.module;
            } else if (this.hovered) {
                this.currentZone = HoverZone.CENTER;
                this.resizeHovered = false;
                GuiHUDEditor.lastDragging = this.module;
            } else {
                this.currentZone = HoverZone.NONE;
                this.resizeHovered = false;
            }
            
            GLRectUtils.drawRect(x, y, x + width, y + height, this.hovered ? Client.getMainColor(50) : new Color(20, 20, 20, 50).getRGB());
            GLRectUtils.drawRectOutline(x, y, x + width, y + height, this.hovered ? Client.getMainColor(200) : new Color(0, 0, 0, 150).getRGB());

            // Draw Single Dynamic Handle if hovered
            if (this.hovered || this.activeZone != HoverZone.NONE) {
                float s = 2.0f; // visual half-size (4x4)
                boolean h = overHandle || this.activeZone == dynamicHandle;
                GLRectUtils.drawRect(hx - s, hy - s, hx + s, hy + s, h ? Client.getMainColor(255) : 0xFFFFFFFF);
                GLRectUtils.drawRectOutline(hx - s, hy - s, hx + s, hy + s, 0xAA000000);
            }
            
            // Scaled render
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, 0);
            GlStateManager.scale(scale, scale, 1);
            ((IModuleRenderer)this.module).render(0, 0);
            GlStateManager.popMatrix();
            
            if (this.hovered && !this.resizeHovered && !GuiHUDEditor.isBusy()) {
                final int b = (height > 10) ? 10 : 8;
                GlStateManager.enableBlend();
                
                // 1. Render & Handle Close Icon (Top-Right)
                float closeX = x + width - b;
                float closeY = y;
                boolean hoverClose = mouseX > closeX && mouseX < closeX + b && mouseY > closeY && mouseY < closeY + b;
                
                this.mc.getTextureManager().bindTexture(new ResourceLocation("sceclient/icons/close.png"));
                GuiUtils.setGlColor(hoverClose ? Client.getMainColor(255) : new Color(255, 255, 255, 150).getRGB());
                GuiUtils.drawModalRectWithCustomSizedTexture(closeX, closeY, 0.0f, 0.0f, b, b, b, b);
                
                if (hoverClose && Mouse.isButtonDown(0) && !GuiHUDEditor.isDragSelecting()) {
                    ModuleConfig.INSTANCE.setEnabled(this.module, false);
                    if (me.ethan.sceclient.gui.settings.GuiHUDEditor.getInstance() != null) {
                        me.ethan.sceclient.gui.settings.GuiHUDEditor.getInstance().markDirty();
                    }
                    return; // Stop rendering this element as it's now disabled
                }

                // 2. Render & Handle Settings Icon (Bottom-Right) - only if module has settings
                if (this.module.settings.size() > 0) {
                    float setX = x + width - b;
                    float setY = y + height - b;
                    boolean hoverSet = mouseX > setX && mouseX < setX + b && mouseY > setY && mouseY < setY + b;
                    
                    this.mc.getTextureManager().bindTexture(new ResourceLocation("sceclient/icons/settings.png"));
                    GuiUtils.setGlColor(hoverSet ? Client.getMainColor(255) : new Color(255, 255, 255, 150).getRGB());
                    GuiUtils.drawModalRectWithCustomSizedTexture(setX, setY, 0.0f, 0.0f, b, b, b, b);
                    
                    if (hoverSet && Mouse.isButtonDown(0) && !GuiHUDEditor.isDragSelecting()) {
                        this.mc.displayGuiScreen(new GuiModuleSettings(this.module, null));
                    }
                }
                GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            }
        }
    }
}
