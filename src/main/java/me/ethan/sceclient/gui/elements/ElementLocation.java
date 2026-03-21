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
            
            this.hovered = (mouseX >= x && mouseY >= y && mouseX <= x + width && mouseY <= y + height);
            
            // Detect Hover Zone
            if (this.hovered) {
                int border = 4; // 4px border for resizing
                boolean left = mouseX < x + border;
                boolean right = mouseX > x + width - border;
                boolean top = mouseY < y + border;
                boolean bottom = mouseY > y + height - border;
                
                if (top && left) this.currentZone = HoverZone.TOP_LEFT;
                else if (top && right) this.currentZone = HoverZone.TOP_RIGHT;
                else if (bottom && left) this.currentZone = HoverZone.BOTTOM_LEFT;
                else if (bottom && right) this.currentZone = HoverZone.BOTTOM_RIGHT;
                else if (top) this.currentZone = HoverZone.TOP;
                else if (bottom) this.currentZone = HoverZone.BOTTOM;
                else if (left) this.currentZone = HoverZone.LEFT;
                else if (right) this.currentZone = HoverZone.RIGHT;
                else this.currentZone = HoverZone.CENTER;
                
                this.resizeHovered = (this.currentZone != HoverZone.CENTER);
                GuiHUDEditor.lastDragging = this.module;
            } else {
                this.currentZone = HoverZone.NONE;
                this.resizeHovered = false;
            }
            
            GLRectUtils.drawRect(x, y, x + width, y + height, this.hovered ? Client.getMainColor(50) : new Color(20, 20, 20, 50).getRGB());
            GLRectUtils.drawRectOutline(x, y, x + width, y + height, this.hovered ? Client.getMainColor(200) : new Color(0, 0, 0, 150).getRGB());

            // Draw 8 Anchors if hovered
            if (this.hovered) {
                float s = 3.0f; // Anchor half-size
                float[] xs = {x, x + width / 2f, x + width, x, x + width, x, x + width / 2f, x + width};
                float[] ys = {y, y, y, y + height / 2f, y + height / 2f, y + height, y + height, y + height};
                HoverZone[] zones = {HoverZone.TOP_LEFT, HoverZone.TOP, HoverZone.TOP_RIGHT, HoverZone.LEFT, HoverZone.RIGHT, HoverZone.BOTTOM_LEFT, HoverZone.BOTTOM, HoverZone.BOTTOM_RIGHT};
                
                for (int i = 0; i < 8; i++) {
                    boolean h = (this.currentZone == zones[i] || this.activeZone == zones[i]);
                    GLRectUtils.drawRect(xs[i] - s, ys[i] - s, xs[i] + s, ys[i] + s, h ? new Color(255, 255, 0, 255).getRGB() : 0xFFFFFFFF);
                    GLRectUtils.drawRectOutline(xs[i] - s, ys[i] - s, xs[i] + s, ys[i] + s, 0xAA000000);
                }
            }
            
            // Scaled render
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, 0);
            GlStateManager.scale(scale, scale, 1);
            ((IModuleRenderer)this.module).render(0, 0);
            GlStateManager.popMatrix();
            
            if (this.module.settings.size() > 0 && this.hovered && !this.resizeHovered && !GuiHUDEditor.isBusy()) {
                final int b = (height > 10) ? 10 : 8;
                GlStateManager.enableBlend();
                GuiUtils.setGlColor(new Color(0, 0, 0, 150).getRGB());
                this.mc.getTextureManager().bindTexture(new ResourceLocation("sceclient/icons/settings.png"));
                GuiUtils.drawModalRectWithCustomSizedTexture(x + width - b + 1.0f, y + height - b + 1.0f, 0.0f, 0.0f, b, b, b, b);
                if (mouseX > x + width - b && mouseX < x + width && mouseY > y + height - b && mouseY < y + height) {
                    GuiUtils.setGlColor(Client.getMainColor(255));
                    if (Mouse.isButtonDown(0) && !GuiHUDEditor.isDragSelecting()) {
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
