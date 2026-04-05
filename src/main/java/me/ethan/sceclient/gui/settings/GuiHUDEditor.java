package me.ethan.sceclient.gui.settings;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.gui.GuiScreen;
import net.minecraft.client.gui.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.GlStateManager;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.config.*;
import org.lwjgl.input.*;
import me.ethan.sceclient.features.modules.utils.*;
import me.ethan.sceclient.utils.*;
import me.ethan.sceclient.gui.elements.*;
import java.util.*;
import java.util.List;
import java.util.ArrayList;
import java.awt.*;
import me.ethan.sceclient.config.utils.AnchorPoint;
import me.ethan.sceclient.gui.utils.*;
import net.minecraft.util.ResourceLocation;
import java.io.*;
import java.awt.geom.Point2D;

public class GuiHUDEditor extends GuiScreen {
    private static GuiHUDEditor instance;
    private Module dragging;
    private Module resizing;
    private ElementLocation.HoverZone resizingZone = ElementLocation.HoverZone.NONE;
    private ElementLocation resizingElement;
    private int boxStartX;
    private int boxStartY;
    private int transformMouseStartX;
    private int transformMouseStartY;
    public static Module lastDragging;
    private ScaledResolution sr;
    private final net.minecraft.client.gui.GuiScreen parentScreen;

    // Multi-select persistence
    private boolean isDragSelecting = false;
    private final Set<Module> selectedModules = new HashSet<>();
    private final Map<Module, Float> selectedStartScales = new HashMap<>();
    private final Map<Module, Point2D.Float> selectedStartPositions = new HashMap<>();
    private final List<Float> snappedXLines = new ArrayList<>();
    private final List<Float> snappedYLines = new ArrayList<>();

    // Undo Support & Interaction Logic
    private boolean hasMoved = false;
    private double resizeMouseStartDist = 0;
    private final Stack<List<ModuleState>> undoStack = new Stack<>();

    private static class ModuleState {
        final Module module;
        final float x, y, scale;
        final AnchorPoint anchor;
        final boolean enabled;

        ModuleState(Module module) {
            this.module = module;
            this.x = ModuleConfig.INSTANCE.getPosition(module).getX();
            this.y = ModuleConfig.INSTANCE.getPosition(module).getY();
            this.anchor = ModuleConfig.INSTANCE.getPosition(module).getAnchorPoint();
            this.scale = ModuleConfig.INSTANCE.getScale(module);
            this.enabled = ModuleConfig.INSTANCE.isEnabled(module);
        }

        void restore() {
            ModuleConfig.INSTANCE.setPosition(module, anchor, x, y);
            ModuleConfig.INSTANCE.setScale(module, scale);
            ModuleConfig.INSTANCE.setEnabled(module, enabled);
        }
    }

    private void saveUndoState() {
        if (this.selectedModules.isEmpty()) return;
        List<ModuleState> states = new ArrayList<>();
        for (Module m : this.selectedModules) {
            states.add(new ModuleState(m));
        }
        this.undoStack.push(states);
        if (this.undoStack.size() > 50) this.undoStack.remove(0);
    }

    private final ResourceLocation ICON_COSMETIC = new ResourceLocation("sceclient/icons/cosmetic.png");
    private final ResourceLocation ICON_LEAVE = new ResourceLocation("sceclient/icons/leave.png");
    private boolean dirty = false;
    
    public void markDirty() {
        this.dirty = true;
    }

    public GuiHUDEditor(final net.minecraft.client.gui.GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        instance = this;
    }

    public static GuiHUDEditor getInstance() {
        return instance;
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
                    ElementLocation el = (ElementLocation) element;

                    // If we click a module that IS NOT selected, we should clear others (unless
                    // maybe shift is down, but keep it simple)
                    if (!this.selectedModules.contains(module)) {
                        this.selectedModules.clear();
                        this.selectedModules.add(module);
                    }

                    if (el.currentZone != ElementLocation.HoverZone.CENTER
                            && el.currentZone != ElementLocation.HoverZone.NONE) {
                        this.saveUndoState();
                        this.resizing = module;
                        this.resizingZone = el.currentZone;
                        this.resizingElement = el;
                        el.setActiveZone(el.currentZone);
                        this.transformMouseStartX = (int) (Mouse.getX() / this.sr.getScaleFactor());
                        this.transformMouseStartY = (int) ((this.mc.displayHeight - Mouse.getY())
                                / this.sr.getScaleFactor());
                        
                        this.hasMoved = false;
                        
                        // Calculate initial distance for scaling
                        double pinnedX, pinnedY;
                        float sc = ModuleConfig.INSTANCE.getScale(module);
                        float w = ((IModuleRenderer)module).getWidth() * sc;
                        float h = ((IModuleRenderer)module).getHeight() * sc;
                        float ax = ModuleConfig.INSTANCE.getActualX(module);
                        float ay = ModuleConfig.INSTANCE.getActualY(module);
                        float vx = BoxUtils.getBoxOffX(module, (int)ax, (int)w);
                        float vy = BoxUtils.getBoxOffY(module, (int)ay, (int)h);
                        switch (el.currentZone) {
                            case TOP_LEFT:     pinnedX = vx + w; pinnedY = vy + h; break;
                            case TOP_RIGHT:    pinnedX = vx;     pinnedY = vy + h; break;
                            case BOTTOM_LEFT:  pinnedX = vx + w; pinnedY = vy;     break;
                            case BOTTOM_RIGHT:
                            default:           pinnedX = vx;     pinnedY = vy;     break;
                        }
                        this.resizeMouseStartDist = Point2D.distance(pinnedX, pinnedY, this.transformMouseStartX, this.transformMouseStartY);

                        this.selectedStartScales.clear();
                        this.selectedStartPositions.clear(); // for position correction during resize
                        for (Module m : this.selectedModules) {
                            this.selectedStartScales.put(m, ModuleConfig.INSTANCE.getScale(m));
                            this.selectedStartPositions.put(m, new Point2D.Float(ModuleConfig.INSTANCE.getPosition(m).getX(), ModuleConfig.INSTANCE.getPosition(m).getY()));
                        }
                    } else if (el.currentZone == ElementLocation.HoverZone.CENTER) {
                        this.saveUndoState();
                        this.dragging = module;
                        this.hasMoved = false;
                        // Use accurate mouse coordinates from ElementLocation hover check
                        this.transformMouseStartX = (int) (Mouse.getX() / this.sr.getScaleFactor());
                        this.transformMouseStartY = (int) ((this.mc.displayHeight - Mouse.getY())
                                / this.sr.getScaleFactor());

                        this.selectedStartPositions.clear();
                        for (Module m : this.selectedModules) {
                            this.selectedStartPositions.put(m,
                                    new Point2D.Float(ModuleConfig.INSTANCE.getPosition(m).getX(),
                                            ModuleConfig.INSTANCE.getPosition(m).getY()));
                        }
                    }
                }));
            }
        }

        this.components.clear();
        this.buttonList.clear();
    }

    @Override
    public void drawScreen(final int mouseX, final int mouseY, final float partialTicks) {
        if (this.dirty) {
            this.initGui();
            this.dirty = false;
        }

        // --- Start Snapping Guides Rendering ---
        if (!this.snappedXLines.isEmpty() || !this.snappedYLines.isEmpty()) {
            int guideColor = new Color(0, 255, 255, 100).getRGB(); // Cyan Photoshop-style
            for (float x : this.snappedXLines) {
                GuiUtils.drawRect(x - 0.5f, 0, x + 0.5f, this.height, guideColor);
            }
            for (float y : this.snappedYLines) {
                GuiUtils.drawRect(0, y - 0.5f, this.width, y + 0.5f, guideColor);
            }
        }
        // --- End Snapping Guides Rendering ---

        // Draw centered logo (Mờ mờ để ko rối)
        int logoSize = 100;
        GlStateManager.enableBlend();
        // High-Contrast Logo (Bolder presence)
        GlStateManager.color(1f, 1f, 1f, 0.85f);
        
        // --- CRASH FIX: Safe UUID Parsing ---
        String rawId = mc.getSession().getPlayerID();
        java.util.UUID parsedUuid = null;
        if (rawId.length() >= 32) {
            try {
                parsedUuid = java.util.UUID.fromString(rawId.replaceFirst("(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)", "$1-$2-$3-$4-$5"));
            } catch (Exception e) {}
        }
        if (parsedUuid == null) {
            // Fallback for Dev/Custom names: Use a consistent fake UUID based on name
            parsedUuid = java.util.UUID.nameUUIDFromBytes(rawId.getBytes());
        }
        
        this.mc.getTextureManager().bindTexture(RoleManager.INSTANCE.getLogo(parsedUuid));
        net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(
                this.width / 2 - logoSize / 2,
                this.height / 2 - logoSize / 2 - 10,
                0, 0, logoSize, logoSize, logoSize, logoSize);
        GlStateManager.color(1f, 1f, 1f, 1f);

        // --- LUNAR-STYLE MODULAR HUB (3 SEPARATE BOXES) ---
        int boxH = 34, gap = 8;
        int sideW = 34, centerW = 100;
        int totalHubW = sideW * 2 + centerW + gap * 2;
        int hubX = this.width / 2 - totalHubW / 2;
        int hubY = this.height / 2 + 40; // Closer to the central logo for better ERGONOMICS
        
        int glassBg = 0x33000000; // Subtle glass
        int glassBrd = 0x66FFFFFF; // Thin white border
        
        // 1. COSMETICS (Left)
        boolean cosHov = mouseX >= hubX && mouseX <= hubX + sideW && mouseY >= hubY && mouseY <= hubY + boxH;
        renderLunarBox(hubX, hubY, sideW, boxH, cosHov, glassBg, glassBrd, ICON_COSMETIC, null);
        
        // 2. MODS (Center - Wider for Tactical Text)
        boolean modHov = mouseX >= hubX + sideW + gap && mouseX <= hubX + sideW + gap + centerW && mouseY >= hubY && mouseY <= hubY + boxH;
        renderLunarBox(hubX + sideW + gap, hubY, centerW, boxH, modHov, glassBg, glassBrd, null, "MODS");
        
        // 3. LEAVE (Right)
        boolean leaveHov = mouseX >= hubX + sideW + centerW + gap * 2 && mouseX <= hubX + totalHubW && mouseY >= hubY && mouseY <= hubY + boxH;
        renderLunarBox(hubX + sideW + centerW + gap * 2, hubY, sideW, boxH, leaveHov, glassBg, glassBrd, ICON_LEAVE, null);
        
        // TOOLTIPS
        if (cosHov) drawCenteredString(mc.fontRendererObj, "\u00a7bCosmetics", width/2, hubY - 15, -1);
        if (modHov) drawCenteredString(mc.fontRendererObj, "\u00a7eHUD Mods", width/2, hubY - 15, -1);
        if (leaveHov) drawCenteredString(mc.fontRendererObj, "\u00a7cReturn to Game", width/2, hubY - 15, -1);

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
            GLRectUtils.drawRectOutline(Math.min(this.boxStartX, mouseX), Math.min(this.boxStartY, mouseY),
                    Math.max(this.boxStartX, mouseX), Math.max(this.boxStartY, mouseY),
                    new Color(150, 150, 150, 150).getRGB());
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        
        if (this.isDragSelecting || this.dragging != null || !this.selectedModules.isEmpty()) {
            for (final Element e : this.elements) {
                if (e instanceof ElementLocation) {
                    ElementLocation el = (ElementLocation) e;
                    if (!this.selectedModules.contains(el.getModule()))
                        continue;
                    float x = el.getRenderX();
                    float y = el.getRenderY();
                    int w = el.getRenderW();
                    int h = el.getRenderH();
                    
                    // Draw a 3-layer glow effect
                    for (int i = 1; i <= 3; i++) {
                        int alpha = 200 - (i * 50);
                        GLRectUtils.drawRectOutline(x - i, y - i, x + w + i, y + h + i, new Color(0, 255, 255, alpha).getRGB());
                    }
                }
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
                    ElementLocation el = (ElementLocation) e;
                    Module m = el.getModule();
                    int width = el.getRenderW();
                    int height = el.getRenderH();
                    float mx = el.getRenderX();
                    float my = el.getRenderY();
                    if (mx < bx2 && mx + width > bx1 && my < by2 && my + height > by1) {
                        GLRectUtils.drawRectOutline(mx - 2, my - 2, mx + width + 2, my + height + 2,
                                new Color(0, 255, 200, 150).getRGB());
                    }
                }
            }
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        super.actionPerformed(button);
    }
    
    private void renderLunarBox(int x, int y, int w, int h, boolean hov, int col, int brd, ResourceLocation ico, String txt) {
        // High-Quality Glass background (Very subtle as requested)
        drawRect(x, y, x + w, y + h, hov ? 0x66000000 : col);
        
        // White border that glows on hover
        GLRectUtils.drawRectOutline(x, y, x + w, y + h, hov ? 0xAAFFFFFF : brd);
        
        if (txt != null) {
            // Tactical white text
            drawCenteredString(mc.fontRendererObj, txt, x + w/2, y + (h-8)/2, 0xFFFFFFFF);
        } else if (ico != null) {
            int iS = 20;
            mc.getTextureManager().bindTexture(ico);
            GlStateManager.color(1, 1, 1, hov ? 1f : 0.85f); // Icons are clearer too
            GlStateManager.enableBlend();
            GuiUtils.drawModalRectWithCustomSizedTexture(x + (w-iS)/2, y + (h-iS)/2, 0, 0, iS, iS, iS, iS);
        }
    }

    @Override
    protected void keyTyped(final char typedChar, final int keyCode) throws IOException {
        super.keyTyped(typedChar, keyCode);

        // Undo (Ctrl + Z)
        if (keyCode == Keyboard.KEY_Z && isCtrlKeyDown()) {
            if (!this.undoStack.isEmpty()) {
                List<ModuleState> states = this.undoStack.pop();
                for (ModuleState s : states) s.restore();
            }
            return;
        }

        // Removal (Backspace / Delete)
        if (keyCode == Keyboard.KEY_BACK || keyCode == Keyboard.KEY_DELETE) {
            if (!this.selectedModules.isEmpty()) {
                saveUndoState();
                for (Module m : new ArrayList<>(this.selectedModules)) {
                    ModuleConfig.INSTANCE.setEnabled(m, false);
                }
                this.selectedModules.clear();
                this.markDirty();
            }
            return;
        }

        if (GuiHUDEditor.lastDragging != null) {
            float xOffset = 0.0f;
            float yOffset = 0.0f;
            switch (keyCode) {
                case 203: {
                    --xOffset;
                    break;
                }
                case 205: {
                    ++xOffset;
                    break;
                }
                case 200: {
                    --yOffset;
                    break;
                }
                case 208: {
                    ++yOffset;
                    break;
                }
            }
            final float x = ModuleConfig.INSTANCE.getPosition(GuiHUDEditor.lastDragging).getX() + xOffset;
            final float y = ModuleConfig.INSTANCE.getPosition(GuiHUDEditor.lastDragging).getY() + yOffset;
            ModuleConfig.INSTANCE.setPosition(GuiHUDEditor.lastDragging,
                    ModuleConfig.INSTANCE.getPosition(GuiHUDEditor.lastDragging).getAnchorPoint(), x, y);
        }
    }

    @Override
    protected void mouseClicked(final int mouseX, final int mouseY, final int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);

        // --- MODULAR BAR CLICKS ---
        int boxH = 34, gap = 8;
        int sideW = 34, centerW = 100;
        int totalHubW = sideW * 2 + centerW + gap * 2;
        int hubX = this.width / 2 - totalHubW / 2;
        int hubY = this.height / 2 + 40;

        if (mouseY >= hubY && mouseY <= hubY + boxH) {
            if (mouseX >= hubX && mouseX <= hubX + sideW) {
                this.mc.displayGuiScreen(new me.ethan.sceclient.cosmetics.gui.GuiCosmetics(this.parentScreen));
            } else if (mouseX >= hubX + sideW + gap && mouseX <= hubX + sideW + gap + centerW) {
                this.mc.displayGuiScreen(new GuiModules(this.parentScreen, -1));
            } else if (mouseX >= hubX + sideW + centerW + gap * 2 && mouseX <= hubX + totalHubW) {
                this.mc.displayGuiScreen(null); // Return to game
            }
        }

        // Chỉ bắt đầu box selection nếu KHÔNG hover vào bất kỳ module nào
        boolean hoveringAny = this.elements.stream()
                .filter(e -> e instanceof ElementLocation)
                .anyMatch(e -> e.hovered);
        if (!hoveringAny) {
            this.boxStartX = mouseX;
            this.boxStartY = mouseY;
            this.isDragSelecting = false; // sẽ thành true khi kéo
        } else if (mouseButton == 1) {
            // Right-click to reset scale (failsafe)
            for (Element e : this.elements) {
                if (e instanceof ElementLocation && e.hovered) {
                    Module m = ((ElementLocation)e).getModule();
                    ModuleConfig.INSTANCE.setScale(m, 1.0f);
                    this.markDirty();
                    break;
                }
            }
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
                        ElementLocation el = (ElementLocation) e;
                        float scale = ModuleConfig.INSTANCE.getScale(el.getModule());
                        int rawW = ((IModuleRenderer) el.getModule()).getWidth();
                        int rawH = ((IModuleRenderer) el.getModule()).getHeight();
                        int width = (int) (rawW * scale);
                        int height = (int) (rawH * scale);
                        float mx = BoxUtils.getBoxOffX(el.getModule(),
                                (int) ModuleConfig.INSTANCE.getActualX(el.getModule()), width);
                        float my = BoxUtils.getBoxOffY(el.getModule(),
                                (int) ModuleConfig.INSTANCE.getActualY(el.getModule()), height);

                        if (mx < x2 && mx + width > x1 && my < y2 && my + height > y1) {
                            this.selectedModules.add(el.getModule());
                        }
                    }
                }
            } else if (!this.isDragSelecting && !this.hasMoved) {
                // Chỉ huỷ select nếu là click đơn VÀO KHOẢNG KHÔNG (không hover module nào)
                ElementLocation hoveredEl = null;
                for (Element e : this.elements) {
                    if (e instanceof ElementLocation && e.hovered) {
                        hoveredEl = (ElementLocation) e;
                        break;
                    }
                }

                if (hoveredEl == null) {
                    this.selectedModules.clear();
                } else {
                    // Nếu click vào 1 module ĐÃ được chọn mà không di chuyển -> chỉ giữ lại module đó (deselect others)
                    Module mod = hoveredEl.getModule();
                    if (this.selectedModules.contains(mod) && this.selectedModules.size() > 1) {
                        this.selectedModules.clear();
                        this.selectedModules.add(mod);
                    }
                }
            }
        }
        
        // Handle case where we clicked a module (dragging != null) but didn't actually move it
        if (this.dragging != null && !this.hasMoved && !this.isDragSelecting) {
            if (this.selectedModules.size() > 1) {
                this.selectedModules.clear();
                this.selectedModules.add(this.dragging);
            }
        }

        if (this.dragging != null || this.resizing != null) {
            this.updateModulePosition(mouseX, mouseY);
            this.updateModuleScale(mouseX, mouseY);
            
            for (Module m : (this.resizing != null ? Collections.singleton(this.resizing) : this.selectedModules)) {
                ModuleConfig.INSTANCE.setClosestAnchorPoint(m);
            }
        }

        this.boxStartX = 0;
        this.boxStartY = 0;
        this.isDragSelecting = false;
        this.transformMouseStartX = 0;
        this.transformMouseStartY = 0;
        this.dragging = null;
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
        if (this.dragging == null || this.transformMouseStartX == 0)
            return;

        float dx = mouseX - this.transformMouseStartX;
        float dy = mouseY - this.transformMouseStartY;
        
        if (Math.abs(dx) > 0.1f || Math.abs(dy) > 0.1f) {
            this.hasMoved = true;
        }

        this.snappedXLines.clear();
        this.snappedYLines.clear();

        // We only calculate snapping for the primary dragged module (the one clicked)
        // to keep logic sane and performance high.
        final Module lead = this.dragging;
        final Point2D.Float leadStart = this.selectedStartPositions.get(lead);
        if (leadStart == null) return;

        float targetX = leadStart.x + dx;
        float targetY = leadStart.y + dy;

        // Snapping logic
        final float snapThreshold = 4.0f;
        final ScaledResolution sr = new ScaledResolution(this.mc);
        final int screenW = sr.getScaledWidth();
        final int screenH = sr.getScaledHeight();

        // Calculate positions relative to lead and apply to all selected
        // We'll calculate the 'clamped and snapped' dx, dy based on the lead module
        float finalDx = dx;
        float finalDy = dy;

        // 1. Collect potential snap targets (other modules + screen centers)
        List<Float> targetXs = new ArrayList<>();
        List<Float> targetYs = new ArrayList<>();
        targetXs.add(0f); targetXs.add(screenW / 2f); targetXs.add((float)screenW);
        targetYs.add(0f); targetYs.add(screenH / 2f); targetYs.add((float)screenH);

        for (Module m : ModuleManager.INSTANCE.modules) {
            if (m.isRender() && ModuleConfig.INSTANCE.isEnabled(m) && !this.selectedModules.contains(m)) {
                float mx = ModuleConfig.INSTANCE.getActualX(m);
                float my = ModuleConfig.INSTANCE.getActualY(m);
                float mw = ((IModuleRenderer)m).getWidth() * ModuleConfig.INSTANCE.getScale(m);
                float mh = ((IModuleRenderer)m).getHeight() * ModuleConfig.INSTANCE.getScale(m);
                
                // Adjust mx, my using BoxUtils to get true visual bounds
                float vMinX = BoxUtils.getBoxOffX(m, (int)mx, (int)mw);
                float vMinY = BoxUtils.getBoxOffY(m, (int)my, (int)mh);
                
                targetXs.add(vMinX); targetXs.add(vMinX + mw / 2f); targetXs.add(vMinX + mw);
                targetYs.add(vMinY); targetYs.add(vMinY + mh / 2f); targetYs.add(vMinY + mh);
            }
        }

        // 2. Identify lead module's potential Snap Lines
        float leadW = ((IModuleRenderer)lead).getWidth() * ModuleConfig.INSTANCE.getScale(lead);
        float leadH = ((IModuleRenderer)lead).getHeight() * ModuleConfig.INSTANCE.getScale(lead);
        AnchorPoint anchor = ModuleConfig.INSTANCE.getPosition(lead).getAnchorPoint();
        float anchorX = anchor.getX(screenW);
        float anchorY = anchor.getY(screenH);
        
        // current visual position without snapping
        float curActualX = anchorX + targetX;
        float curActualY = anchorY + targetY;
        float vMinX = BoxUtils.getBoxOffX(lead, curActualX, (int)leadW);
        float vMinY = BoxUtils.getBoxOffY(lead, curActualY, (int)leadH);

        float bestDx = Float.MAX_VALUE;
        float[] leadXLines = { vMinX, vMinX + leadW / 2f, vMinX + leadW };
        
        for (float leadLine : leadXLines) {
            for (float targetLine : targetXs) {
                if (Math.abs(leadLine - targetLine) < snapThreshold) {
                    float delta = targetLine - leadLine;
                    if (Math.abs(delta) < Math.abs(bestDx)) {
                        bestDx = delta;
                        this.snappedXLines.clear();
                        this.snappedXLines.add(targetLine);
                    } else if (Math.abs(delta) == Math.abs(bestDx)) {
                        this.snappedXLines.add(targetLine);
                    }
                }
            }
        }
        if (bestDx != Float.MAX_VALUE) finalDx += bestDx;

        float bestDy = Float.MAX_VALUE;
        float[] leadYLines = { vMinY, vMinY + leadH / 2f, vMinY + leadH };
        
        for (float leadLine : leadYLines) {
            for (float targetLine : targetYs) {
                if (Math.abs(leadLine - targetLine) < snapThreshold) {
                    float delta = targetLine - leadLine;
                    if (Math.abs(delta) < Math.abs(bestDy)) {
                        bestDy = delta;
                        this.snappedYLines.clear();
                        this.snappedYLines.add(targetLine);
                    } else if (Math.abs(delta) == Math.abs(bestDy)) {
                        this.snappedYLines.add(targetLine);
                    }
                }
            }
        }
        if (bestDy != Float.MAX_VALUE) finalDy += bestDy;

        // 3. Boundary Clamping (Final adjustment)
        // Check ALL selected modules for boundary violations
        float minGroupX = Float.MAX_VALUE, maxGroupX = -Float.MAX_VALUE;
        float minGroupY = Float.MAX_VALUE, maxGroupY = -Float.MAX_VALUE;

        for (Module m : this.selectedModules) {
            Point2D.Float start = this.selectedStartPositions.get(m);
            float mw = ((IModuleRenderer)m).getWidth() * ModuleConfig.INSTANCE.getScale(m);
            float mh = ((IModuleRenderer)m).getHeight() * ModuleConfig.INSTANCE.getScale(m);
            AnchorPoint ma = ModuleConfig.INSTANCE.getPosition(m).getAnchorPoint();
            float ax = ma.getX(screenW) + (start.x + finalDx);
            float ay = ma.getY(screenH) + (start.y + finalDy);
            float vx = BoxUtils.getBoxOffX(m, (int)ax, (int)mw);
            float vy = BoxUtils.getBoxOffY(m, (int)ay, (int)mh);
            
            minGroupX = Math.min(minGroupX, vx);
            maxGroupX = Math.max(maxGroupX, vx + mw);
            minGroupY = Math.min(minGroupY, vy);
            maxGroupY = Math.max(maxGroupY, vy + mh);
        }

        if (minGroupX < 0) finalDx -= minGroupX;
        if (maxGroupX > screenW) finalDx -= (maxGroupX - screenW);
        if (minGroupY < 0) finalDy -= minGroupY;
        if (maxGroupY > screenH) finalDy -= (maxGroupY - screenH);

        // Apply final changes
        for (Module m : this.selectedModules) {
            Point2D.Float start = this.selectedStartPositions.get(m);
            if (start != null) {
                ModuleConfig.INSTANCE.setPosition(m, ModuleConfig.INSTANCE.getPosition(m).getAnchorPoint(),
                        start.x + finalDx, start.y + finalDy);
            }
        }
    }

    private void updateModuleScale(final int mouseX, final int mouseY) {
        if (this.resizing == null || this.resizingZone == ElementLocation.HoverZone.NONE
                || this.resizeMouseStartDist <= 0)
            return;

        this.hasMoved = true;
        
        final Module m = this.resizing;
        final float oldScale = this.selectedStartScales.get(m);
        final Point2D.Float startPos = this.selectedStartPositions.get(m);
        if (startPos == null) return;

        int rawW = ((IModuleRenderer)m).getWidth();
        int rawH = ((IModuleRenderer)m).getHeight();
        
        ScaledResolution sr = new ScaledResolution(this.mc);
        AnchorPoint anchor = ModuleConfig.INSTANCE.getPosition(m).getAnchorPoint();
        float anchorX = anchor.getX(sr.getScaledWidth());
        float anchorY = anchor.getY(sr.getScaledHeight());
        float startActualX = anchorX + startPos.x;
        float startActualY = anchorY + startPos.y;
        
        float startW = rawW * oldScale;
        float startH = rawH * oldScale;
        float vMinX = BoxUtils.getBoxOffX(m, (int)startActualX, (int)startW);
        float vMinY = BoxUtils.getBoxOffY(m, (int)startActualY, (int)startH);
        float vMaxX = vMinX + startW;
        float vMaxY = vMinY + startH;

        float pinnedX, pinnedY;
        switch (this.resizingZone) {
            case TOP_LEFT:     pinnedX = vMaxX; pinnedY = vMaxY; break;
            case TOP_RIGHT:    pinnedX = vMinX; pinnedY = vMaxY; break;
            case BOTTOM_LEFT:  pinnedX = vMaxX; pinnedY = vMinY; break;
            case BOTTOM_RIGHT:
            default:           pinnedX = vMinX; pinnedY = vMinY; break;
        }

        double distNow = Point2D.distance(pinnedX, pinnedY, mouseX, mouseY);
        float scaleRatio = (float)(distNow / this.resizeMouseStartDist);
        
        if (scaleRatio > 0) {
            float newScale = scaleRatio * oldScale;
            newScale = Math.max(0.3f, Math.min(2.5f, newScale));
            
            // Apply to group
            for (Module mod : this.selectedModules) {
                Float sVal = this.selectedStartScales.get(mod);
                if (sVal != null) {
                    float groupNewScale = scaleRatio * sVal;
                    groupNewScale = Math.max(0.3f, Math.min(2.5f, groupNewScale));
                    ModuleConfig.INSTANCE.setScale(mod, groupNewScale);
                }
            }
            
            // Re-calculate position for the lead module to keep pinned corner locked
            float finalScale = ModuleConfig.INSTANCE.getScale(m);
            float newW = rawW * finalScale;
            float newH = rawH * finalScale;
            float nVX, nVY;
            switch (this.resizingZone) {
                case TOP_LEFT:     nVX = pinnedX - newW; nVY = pinnedY - newH; break;
                case TOP_RIGHT:    nVX = pinnedX;        nVY = pinnedY - newH; break;
                case BOTTOM_LEFT:  nVX = pinnedX - newW; nVY = pinnedY;        break;
                case BOTTOM_RIGHT:
                default:           nVX = pinnedX;        nVY = pinnedY;        break;
            }
            float nActualX = nVX + BoxUtils.getOffsetX(m, (int)newW);
            float nActualY = nVY + BoxUtils.getOffsetY(m, (int)newH);
            ModuleConfig.INSTANCE.setPosition(m, anchor, nActualX - anchorX, nActualY - anchorY);
        }
    }
}
