package me.ethan.sceclient.gui.settings;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.gui.*;
import me.ethan.sceclient.gui.GuiScreen;
import net.minecraft.client.gui.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.GlStateManager;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.config.*;
import org.lwjgl.input.*;
import me.ethan.sceclient.features.modules.utils.*;
import me.ethan.sceclient.utils.*;
import me.ethan.sceclient.gui.components.*;
import me.ethan.sceclient.gui.elements.*;
import java.util.*;
import java.awt.*;
import me.ethan.sceclient.gui.utils.*;
import net.minecraft.util.ResourceLocation;
import java.io.*;

public class GuiHUDEditor extends GuiScreen
{
    private static GuiHUDEditor instance;
    private Module dragging;
    private Module resizing;
    private ElementLocation.HoverZone resizingZone = ElementLocation.HoverZone.NONE;
    private ElementLocation resizingElement;
    private float startScale;
    private int startMouseX;
    private int startMouseY;
    public static Module lastDragging;
    private int dragClickX;
    private int dragClickY;
    private int offsetX;
    private int offsetY;
    private ScaledResolution sr;
    private final net.minecraft.client.gui.GuiScreen parentScreen;
    
    private final ResourceLocation logoLocation = new ResourceLocation("sceclient/icons/logo.png");
    
    public GuiHUDEditor(final net.minecraft.client.gui.GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        instance = this;
    }

    public static boolean isBusy() {
        return instance != null && (instance.dragging != null || instance.resizing != null);
    }
    
    @Override
    public void initGui() {
        super.initGui();
        this.sr = new ScaledResolution(Minecraft.getMinecraft());
        
        // Modules location elements (for drag & drop)
        this.elements.clear();
        for (final Module module : ModuleManager.INSTANCE.modules) {
            if (module.isRender() && ModuleConfig.INSTANCE.isEnabled(module)) {
                this.elements.add(new ElementLocation(module, element -> {
                    ElementLocation el = (ElementLocation)element;
                    if (el.currentZone != ElementLocation.HoverZone.CENTER && el.currentZone != ElementLocation.HoverZone.NONE) {
                        this.resizing = module;
                        this.resizingZone = el.currentZone;
                        this.resizingElement = el;
                        el.setActiveZone(el.currentZone);
                        this.startScale = ModuleConfig.INSTANCE.getScale(module);
                        this.startMouseX = (int)(Mouse.getX() / this.sr.getScaleFactor());
                        this.startMouseY = (int)((this.mc.displayHeight - Mouse.getY()) / this.sr.getScaleFactor());
                    } else if (el.currentZone == ElementLocation.HoverZone.CENTER) {
                        this.dragging = module;
                        final float mouseX = Mouse.getX() / this.sr.getScaleFactor();
                        final float mouseY = (this.mc.displayHeight - Mouse.getY()) / this.sr.getScaleFactor();
                        this.offsetX = (int)(-(mouseX - ModuleConfig.INSTANCE.getActualX(module)) - BoxUtils.getOffsetX(module, (int)(((IModuleRenderer)module).getWidth() * ModuleConfig.INSTANCE.getScale(module))));
                        this.offsetY = (int)(-(mouseY - ModuleConfig.INSTANCE.getActualY(module)) - BoxUtils.getOffsetY(module, (int)(((IModuleRenderer)module).getHeight() * ModuleConfig.INSTANCE.getScale(module))));
                    }
                }));
            }
        }
        
        this.components.clear();
        this.buttonList.clear();
        
        // Thêm 3 nút điều hướng mới ở gần logo trung tâm
        int btnW = 90;
        int btnH = 20;
        int spacing = 10;
        int totalW = btnW * 3 + spacing * 2;
        int startX = this.width / 2 - totalW / 2;
        int yPos = this.height / 2 + 70; // Dưới logo 1 chút
        
        this.buttonList.add(new GuiButton(0, startX, yPos, btnW, btnH, "COSMETIC"));
        this.buttonList.add(new GuiButton(1, startX + btnW + spacing, yPos, btnW, btnH, "MODULES"));
        this.buttonList.add(new GuiButton(2, startX + (btnW + spacing) * 2, yPos, btnW, btnH, "X"));
    }
    
    @Override
    public void drawScreen(final int mouseX, final int mouseY, final float partialTicks) {
        // Draw centered logo (Mờ mờ để ko rối)
        int logoSize = 100;
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 0.25f);
        this.mc.getTextureManager().bindTexture(logoLocation);
        net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(
            this.width / 2 - logoSize / 2, 
            this.height / 2 - logoSize / 2 - 10, 
            0, 0, logoSize, logoSize, logoSize, logoSize
        );
        GlStateManager.color(1f, 1f, 1f, 1f);

        // Nền tối xíu
        GuiUtils.drawRect(0, 0, this.width, this.height, new Color(0, 0, 0, 40).getRGB());

        if (this.dragging != null && Mouse.isButtonDown(0)) {
            this.updateModulePosition(mouseX, mouseY);
        }
        if (this.resizing != null && Mouse.isButtonDown(0)) {
            this.updateModuleScale(mouseX, mouseY);
        }
        if (Mouse.isButtonDown(0) && this.dragClickX != 0 && this.dragClickY != 0 && this.dragClickX != mouseX && this.dragClickY != mouseY) {
            GuiUtils.drawRect(this.dragClickX, this.dragClickY, mouseX, mouseY, new Color(150, 150, 150, 100).getRGB());
            GLRectUtils.drawRectOutline(Math.min(this.dragClickX, mouseX), Math.min(this.dragClickY, mouseY), Math.max(this.dragClickX, mouseX), Math.max(this.dragClickY, mouseY), new Color(150, 150, 150, 150).getRGB());
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
    
    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        super.actionPerformed(button);
        if (button.id == 0) {
            this.mc.displayGuiScreen(new me.ethan.sceclient.cosmetics.gui.GuiCosmetics(this.parentScreen));
        } else if (button.id == 1) {
            this.mc.displayGuiScreen(new GuiModules(this.parentScreen, -1));
        } else if (button.id == 2) {
            this.mc.displayGuiScreen(this.parentScreen);
        }
    }
    
    @Override
    protected void keyTyped(final char typedChar, final int keyCode) throws IOException {
        super.keyTyped(typedChar, keyCode);
        if (GuiHUDEditor.lastDragging != null) {
            float xOffset = 0.0f;
            float yOffset = 0.0f;
            switch (keyCode) {
                case 203: { --xOffset; break; }
                case 205: { ++xOffset; break; }
                case 200: { --yOffset; break; }
                case 208: { ++yOffset; break; }
            }
            final float x = ModuleConfig.INSTANCE.getPosition(GuiHUDEditor.lastDragging).getX() + xOffset;
            final float y = ModuleConfig.INSTANCE.getPosition(GuiHUDEditor.lastDragging).getY() + yOffset;
            ModuleConfig.INSTANCE.setPosition(GuiHUDEditor.lastDragging, ModuleConfig.INSTANCE.getPosition(GuiHUDEditor.lastDragging).getAnchorPoint(), x, y);
        }
    }
    
    @Override
    protected void mouseClicked(final int mouseX, final int mouseY, final int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (this.elements.stream().filter(element -> element instanceof ElementLocation).noneMatch(element -> element.hovered)) {
            this.dragClickX = mouseX;
            this.dragClickY = mouseY;
        }
    }
    
    @Override
    protected void mouseReleased(final int mouseX, final int mouseY, final int state) {
        super.mouseReleased(mouseX, mouseY, state);
        this.dragClickX = 0;
        this.dragClickY = 0;
        if (this.dragging != null) {
            ModuleConfig.INSTANCE.setClosestAnchorPoint(this.dragging);
            this.updateModulePosition(mouseX, mouseY);
            this.dragging = null;
        }
        if (this.resizing != null) {
            if (this.resizingElement != null) {
                this.resizingElement.setActiveZone(ElementLocation.HoverZone.NONE);
                this.resizingElement = null;
            }
            this.resizing = null;
            this.resizingZone = ElementLocation.HoverZone.NONE;
        }
    }
    
    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        GuiHUDEditor.lastDragging = null;
        ModuleConfig.INSTANCE.saveConfig();
    }
    
    private void updateModulePosition(final int mouseX, final int mouseY) {
        final float x = mouseX - BoxUtils.getBoxOffX(this.dragging, (int)ModuleConfig.INSTANCE.getPosition(this.dragging).getAnchorPoint().getX(this.sr.getScaledWidth()), (int)(((IModuleRenderer)this.dragging).getWidth() * ModuleConfig.INSTANCE.getScale(this.dragging))) + this.offsetX;
        final float y = mouseY - BoxUtils.getBoxOffY(this.dragging, (int)ModuleConfig.INSTANCE.getPosition(this.dragging).getAnchorPoint().getY(this.sr.getScaledHeight()), (int)(((IModuleRenderer)this.dragging).getHeight() * ModuleConfig.INSTANCE.getScale(this.dragging))) + this.offsetY;
        ModuleConfig.INSTANCE.setPosition(this.dragging, ModuleConfig.INSTANCE.getPosition(this.dragging).getAnchorPoint(), x, y);
    }

    private void updateModuleScale(final int mouseX, final int mouseY) {
        if (this.resizing == null || this.resizingZone == ElementLocation.HoverZone.NONE) return;

        int diffX = mouseX - this.startMouseX;
        int diffY = mouseY - this.startMouseY;

        float factorX = 0;
        float factorY = 0;

        switch (this.resizingZone) {
            case BOTTOM_RIGHT: factorX = 1; factorY = 1; break;
            case TOP_LEFT: factorX = -1; factorY = -1; break;
            case BOTTOM_LEFT: factorX = -1; factorY = 1; break;
            case TOP_RIGHT: factorX = 1; factorY = -1; break;
            case RIGHT: factorX = 1; break;
            case LEFT: factorX = -1; break;
            case BOTTOM: factorY = 1; break;
            case TOP: factorY = -1; break;
        }

        float deltaScaleX = factorX * (float)diffX / ((IModuleRenderer)this.resizing).getWidth();
        float deltaScaleY = factorY * (float)diffY / ((IModuleRenderer)this.resizing).getHeight();

        // Use the larger delta to maintain uniform scaling
        float deltaScale = Math.max(deltaScaleX, deltaScaleY);
        // Special case for single-axis dragging to ensure it feels right
        if (factorX != 0 && factorY == 0) deltaScale = deltaScaleX;
        if (factorY != 0 && factorX == 0) deltaScale = deltaScaleY;

        float newScale = this.startScale + deltaScale;
        ModuleConfig.INSTANCE.setScale(this.resizing, newScale);
    }
}
