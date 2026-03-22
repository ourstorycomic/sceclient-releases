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
import java.awt.geom.Point2D;

public class GuiHUDEditor extends GuiScreen
{
    private static GuiHUDEditor instance;
    private Module dragging;
    private Module resizing;
    private ElementLocation.HoverZone resizingZone = ElementLocation.HoverZone.NONE;
    private ElementLocation resizingElement;
    private float startScale;
    private int boxStartX;
    private int boxStartY;
    private int transformMouseStartX;
    private int transformMouseStartY;
    public static Module lastDragging;
    private int offsetX;
    private int offsetY;
    private ScaledResolution sr;
    private final net.minecraft.client.gui.GuiScreen parentScreen;
    
    // Multi-select persistence
    private boolean isDragSelecting = false;
    private final Set<Module> selectedModules = new HashSet<>();
    private final Map<Module, Float> selectedStartScales = new HashMap<>();
    private final Map<Module, Point2D.Float> selectedStartPositions = new HashMap<>();
    
    private final ResourceLocation logoLocation = new ResourceLocation("sceclient/icons/logo.png");
    
    public GuiHUDEditor(final net.minecraft.client.gui.GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        instance = this;
    }

    public static boolean isBusy() {
        return instance != null && (instance.dragging != null || instance.resizing != null || instance.isDragSelecting);
    }

    public static boolean isDragSelecting() {
        return instance != null && instance.isDragSelecting;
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

                    // If we click a module that IS NOT selected, we should clear others (unless maybe shift is down, but keep it simple)
                    if (!this.selectedModules.contains(module)) {
                        this.selectedModules.clear();
                        this.selectedModules.add(module);
                    }

                    if (el.currentZone != ElementLocation.HoverZone.CENTER && el.currentZone != ElementLocation.HoverZone.NONE) {
                        this.resizing = module;
                        this.resizingZone = el.currentZone;
                        this.resizingElement = el;
                        el.setActiveZone(el.currentZone);
                        this.startScale = ModuleConfig.INSTANCE.getScale(module);
                        this.transformMouseStartX = (int)(Mouse.getX() / this.sr.getScaleFactor());
                        this.transformMouseStartY = (int)((this.mc.displayHeight - Mouse.getY()) / this.sr.getScaleFactor());
                        
                        this.selectedStartScales.clear();
                        for (Module m : this.selectedModules) {
                            this.selectedStartScales.put(m, ModuleConfig.INSTANCE.getScale(m));
                        }
                    } else if (el.currentZone == ElementLocation.HoverZone.CENTER) {
                        this.dragging = module;
                        // Use accurate mouse coordinates from ElementLocation hover check
                        this.transformMouseStartX = (int)(Mouse.getX() / this.sr.getScaleFactor());
                        this.transformMouseStartY = (int)((this.mc.displayHeight - Mouse.getY()) / this.sr.getScaleFactor());
                        
                        this.selectedStartPositions.clear();
                        for (Module m : this.selectedModules) {
                            this.selectedStartPositions.put(m, new Point2D.Float(ModuleConfig.INSTANCE.getPosition(m).getX(), ModuleConfig.INSTANCE.getPosition(m).getY()));
                        }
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
        if (Mouse.isButtonDown(0) && this.boxStartX != 0 && this.boxStartY != 0
                && (Math.abs(mouseX - this.boxStartX) > 2 || Math.abs(mouseY - this.boxStartY) > 2)) {
            this.isDragSelecting = true;
            GuiUtils.drawRect(this.boxStartX, this.boxStartY, mouseX, mouseY, new Color(150, 150, 150, 100).getRGB());
            GLRectUtils.drawRectOutline(Math.min(this.boxStartX, mouseX), Math.min(this.boxStartY, mouseY), Math.max(this.boxStartX, mouseX), Math.max(this.boxStartY, mouseY), new Color(150, 150, 150, 150).getRGB());
        }
        super.drawScreen(mouseX, mouseY, partialTicks);

        // === Vẽ highlight SAU khi render các module để không bị che ===
        for (final Element e : this.elements) {
            if (e instanceof ElementLocation) {
                ElementLocation el = (ElementLocation)e;
                if (!this.selectedModules.contains(el.getModule())) continue;
                float x = el.getRenderX();
                float y = el.getRenderY();
                int w = el.getRenderW();
                int h = el.getRenderH();
                GLRectUtils.drawRectOutline(x - 2, y - 2, x + w + 2, y + h + 2, new Color(0, 255, 255, 200).getRGB());
            }
        }

        // Preview realtime: highlight module đang nằm trong vùng kéo
        if (this.isDragSelecting) {
            int bx1 = Math.min(this.boxStartX, mouseX);
            int by1 = Math.min(this.boxStartY, mouseY);
            int bx2 = Math.max(this.boxStartX, mouseX);
            int by2 = Math.max(this.boxStartY, mouseY);
            for (final Element e : this.elements) {
                if (e instanceof ElementLocation) {
                    ElementLocation el = (ElementLocation)e;
                    Module m = el.getModule();
                    int width = el.getRenderW();
                    int height = el.getRenderH();
                    float mx = el.getRenderX();
                    float my = el.getRenderY();
                    if (mx < bx2 && mx + width > bx1 && my < by2 && my + height > by1) {
                        GLRectUtils.drawRectOutline(mx - 2, my - 2, mx + width + 2, my + height + 2, new Color(0, 255, 200, 150).getRGB());
                    }
                }
            }
        }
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
        // Chỉ bắt đầu box selection nếu KHÔNG hover vào bất kỳ module nào
        boolean hoveringAny = this.elements.stream()
            .filter(e -> e instanceof ElementLocation)
            .anyMatch(e -> e.hovered);
        if (!hoveringAny) {
            this.boxStartX = mouseX;
            this.boxStartY = mouseY;
            this.isDragSelecting = false; // sẽ thành true khi kéo
        }
    }
    
    @Override
    protected void mouseReleased(final int mouseX, final int mouseY, final int state) {
        super.mouseReleased(mouseX, mouseY, state);
        
        // Chỉ chạy logic box selection nếu KHÔNG đang drag hoặc resize module nào
        if (this.dragging == null && this.resizing == null && this.boxStartX != 0 && this.boxStartY != 0) {
            int x1 = Math.min(this.boxStartX, mouseX);
            int y1 = Math.min(this.boxStartY, mouseY);
            int x2 = Math.max(this.boxStartX, mouseX);
            int y2 = Math.max(this.boxStartY, mouseY);

            if (Math.abs(x2 - x1) > 2 || Math.abs(y2 - y1) > 2) {
                this.selectedModules.clear();
                for (final Element e : this.elements) {
                    if (e instanceof ElementLocation) {
                        ElementLocation el = (ElementLocation)e;
                        float scale = ModuleConfig.INSTANCE.getScale(el.getModule());
                        int rawW = ((IModuleRenderer)el.getModule()).getWidth();
                        int rawH = ((IModuleRenderer)el.getModule()).getHeight();
                        int width = (int)(rawW * scale);
                        int height = (int)(rawH * scale);
                        float mx = BoxUtils.getBoxOffX(el.getModule(), (int)ModuleConfig.INSTANCE.getActualX(el.getModule()), width);
                        float my = BoxUtils.getBoxOffY(el.getModule(), (int)ModuleConfig.INSTANCE.getActualY(el.getModule()), height);

                        if (mx < x2 && mx + width > x1 && my < y2 && my + height > y1) {
                            this.selectedModules.add(el.getModule());
                        }
                    }
                }
            } else if (!this.isDragSelecting) {
                // Chỉ huỷ select nếu là click đơn, không phải drag
                this.selectedModules.clear();
            }
        }

        this.boxStartX = 0;
        this.boxStartY = 0;
        this.isDragSelecting = false;
        this.transformMouseStartX = 0;
        this.transformMouseStartY = 0;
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
        if (this.dragging == null || this.transformMouseStartX == 0) return;

        float dx = mouseX - this.transformMouseStartX;
        float dy = mouseY - this.transformMouseStartY;

        for (Module m : this.selectedModules) {
            Point2D.Float start = this.selectedStartPositions.get(m);
            if (start != null) {
                ModuleConfig.INSTANCE.setPosition(m, ModuleConfig.INSTANCE.getPosition(m).getAnchorPoint(), start.x + dx, start.y + dy);
            }
        }
    }

    private void updateModuleScale(final int mouseX, final int mouseY) {
        if (this.resizing == null || this.resizingZone == ElementLocation.HoverZone.NONE || this.transformMouseStartX == 0) return;

        int diffX = mouseX - this.transformMouseStartX;
        int diffY = mouseY - this.transformMouseStartY;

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

        if (this.selectedModules.contains(this.resizing)) {
            for (Module m : this.selectedModules) {
                Float startVal = this.selectedStartScales.get(m);
                if (startVal != null) {
                    ModuleConfig.INSTANCE.setScale(m, startVal + deltaScale);
                }
            }
        } else {
            float newScale = this.startScale + deltaScale;
            ModuleConfig.INSTANCE.setScale(this.resizing, newScale);
        }
    }
}
