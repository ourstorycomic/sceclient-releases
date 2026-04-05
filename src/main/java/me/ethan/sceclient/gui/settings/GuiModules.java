package me.ethan.sceclient.gui.settings;

import java.util.stream.Collectors;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import me.ethan.sceclient.gui.*;
import net.minecraft.client.gui.*;
import me.ethan.sceclient.config.*;
import java.io.*;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.gui.utils.GuiUtils;
import me.ethan.sceclient.utils.Animation;
import net.minecraft.client.*;
import net.minecraft.util.*;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;

public class GuiModules extends GuiSceBase {
    private int cardHeight = 95;
    private int cardPadX = 12;
    private int cardPadY = 12;
    private int iconSize = 42;

    private int columns;
    private int cardWidth;

    private Module.Category filterCategory;
    private LinkedHashSet<Module> visibleModules;
    public static int scrollState;
    
    // Animations for Cards and Toggles
    private final Map<Module, Animation> cardAnimations = new ConcurrentHashMap<>();
    private final Map<Module, Animation> toggleAnimations = new ConcurrentHashMap<>();

    public GuiModules(net.minecraft.client.gui.GuiScreen parentScreen, int tabIndex) {
        super(parentScreen);
        this.currentTab = (tabIndex >= 0 && tabIndex <= 2) ? tabIndex : 0;

        if (this.currentTab == 0)
            this.filterCategory = null; // ALL
        else if (this.currentTab == 1)
            this.filterCategory = Module.Category.COMBAT;
        else if (this.currentTab == 2)
            this.filterCategory = Module.Category.RENDER;
    }

    public GuiModules(net.minecraft.client.gui.GuiScreen parentScreen) {
        this(parentScreen, 0);
    }

    @Override
    protected void initContent() {
        this.columns = 3;

        this.cardPadX = (this.contentWidth < 400) ? 6 : 12;
        this.cardPadY = (this.contentWidth < 400) ? 6 : 12;
        this.cardWidth = (this.contentWidth - (this.columns - 1) * this.cardPadX) / this.columns;
        this.cardHeight = (this.contentWidth < 400) ? 75 : 95;
        this.iconSize = (this.contentWidth < 400) ? 28 : 42;

        this.updateSearch();
    }

    private void updateSearch() {
        final String searchTxt = this.search != null ? this.search.getText() : "";
        this.visibleModules = ModuleManager.INSTANCE.modules.stream()
                .filter(m -> {
                    boolean catOk = (this.filterCategory == null) || (m.category == this.filterCategory);
                    boolean srchOk = searchTxt.isEmpty()
                            || Client.getSearchPattern(searchTxt).matcher(m.displayName).find()
                            || m.settings.stream().anyMatch(s -> s != null &&
                                    Client.getSearchPattern(searchTxt).matcher(s.getDescription()).find());
                    return m.isVisible() && catOk && srchOk;
                })
                .collect(Collectors.toCollection(LinkedHashSet::new));

        int scrollbarX = this.startX + this.windowWidth - 6;
        int scrollBottom = this.startY + this.windowHeight - this.padding;
        this.registerScroll(new Scroll(this.visibleModules, this.width, this.height,
                this.contentStartY + 25, scrollBottom,
                this.cardHeight + this.cardPadY,
                scrollbarX, this.columns));
        this.setScrollState(GuiModules.scrollState);
    }

    @Override
    protected void keyTyped(final char typedChar, final int keyCode) throws IOException {
        super.keyTyped(typedChar, keyCode);
        if (this.search != null && this.search.isFocused() && this.mc.currentScreen == this) {
            this.updateSearch();
        }
    }

    @Override
    protected void drawStatic(int mouseX, int mouseY, float partialTicks) {
        Client.titleRenderer2.drawString("MODULES",
                this.contentStartX + 20, this.contentStartY + 5, new Color(200, 200, 200, 255).getRGB());
        GuiUtils.drawRect(this.contentStartX + 10, this.contentStartY + 19, this.contentStartX + this.contentWidth - 10,
                this.contentStartY + 20, new Color(255, 255, 255, 30).getRGB());
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        float deltaTime = 1.0f / Math.max(Minecraft.getDebugFPS(), 1);
        GuiModules.scrollState = this.getScrollState();

        int i = 0;
        for (Module module : this.visibleModules) {
            int cx = this.contentStartX + (i % this.columns) * (this.cardWidth + this.cardPadX);
            int cy = this.contentStartY + 25 + (i / this.columns) * (this.cardHeight + this.cardPadY)
                    - this.getScrollState();

            if (cy + this.cardHeight > this.startY && cy < this.startY + this.windowHeight) {
                drawModuleCard(module, cx, cy, mouseX, mouseY, deltaTime);
            }
            i++;
        }
    }

    private void drawModuleCard(Module module, int x, int y, int mouseX, int mouseY, float deltaTime) {
        int x2 = x + this.cardWidth;
        int y2 = y + this.cardHeight;
        boolean hov = (mouseX >= x && mouseX < x2 && mouseY >= y && mouseY < y2);
        boolean enabled = ModuleConfig.INSTANCE.isEnabled(module);

        Animation cardAnim = cardAnimations.computeIfAbsent(module, m -> new Animation(0.0f, 0.2f));
        cardAnim.setTarget(hov ? 1.0f : 0.0f);
        cardAnim.update(deltaTime);
        float hVal = cardAnim.getValue();

        Animation switchAnim = toggleAnimations.computeIfAbsent(module, m -> new Animation(enabled ? 1.0f : 0.0f, 0.2f));
        switchAnim.setTarget(enabled ? 1.0f : 0.0f);
        switchAnim.update(deltaTime);
        float sVal = switchAnim.getValue();

        int baseR = 255, baseG = 255, baseB = 255;
        Color mcCol = new Color(GuiSceBase.getMainColor(255));
        baseR = (int)(255 - (255 - mcCol.getRed()) * sVal);
        baseG = (int)(255 - (255 - mcCol.getGreen()) * sVal);
        baseB = (int)(255 - (255 - mcCol.getBlue()) * sVal);

        int glowAlpha = (int)((enabled ? (25 + 20 * hVal) : (15 * hVal)));
        if (glowAlpha > 0) {
            int glowColor = new Color(baseR, baseG, baseB, glowAlpha).getRGB();
            GLRectUtils.drawRoundedRect(x - 2, y - 2, x2 + 2, y2 + 2, 9f, glowColor);
        }

        int bgAlpha = (int)(18 + 17 * hVal);
        int bgColor = new Color(baseR, baseG, baseB, bgAlpha).getRGB();
        GLRectUtils.drawRoundedRect(x, y, x2, y2, 8f, bgColor);

        int borderAlpha = (int)((enabled ? (180 + 75 * hVal) : (30 + 30 * hVal)));
        int borderColor = enabled ? GuiSceBase.getMainColor(borderAlpha)
                : new Color(255, 255, 255, borderAlpha).getRGB();
        GLRectUtils.drawRoundedOutline(x, y, x2, y2, 8f, 1f, borderColor);

        int maxTextW = this.cardWidth - 38;
        String rawName = module.displayName.toUpperCase();
        int textColor = new Color((int)(220 + 35 * sVal), (int)(220 + 35 * sVal), (int)(220 + 35 * sVal)).getRGB();

        if (this.cardWidth < 100) {
            String name = Client.textRenderer.trimStringToWidth(rawName, maxTextW);
            if (rawName.length() > name.length()) name += "...";
            Client.textRenderer.drawString(name, x + 8, y + 8, textColor);
        } else {
            String name = Client.titleRenderer.trimStringToWidth(rawName, maxTextW);
            if (rawName.length() > name.length()) name += "...";
            Client.titleRenderer.drawString(name, x + 10, y + 10, textColor);
        }

        if (!module.settings.isEmpty()) {
            int gearX = x2 - 14;
            int gearY = y + 8;
            boolean gearHov = (mouseX >= gearX && mouseX < gearX + 10 && mouseY >= gearY && mouseY < gearY + 10);
            int gearAlpha = (int)((enabled ? (200 + 55 * (gearHov ? 1 : 0)) : (120 + 80 * (gearHov ? 1 : 0))));
            this.mc.fontRendererObj.drawString("\u2699", gearX, gearY, (gearAlpha << 24) | 0xFFFFFF);
        }

        if (module.hasIcon()) {
            this.mc.getTextureManager().bindTexture(module.getIcon());
            int iconX = x + (this.cardWidth - this.iconSize) / 2;
            int iconY = y + (this.cardHeight - this.iconSize) / 2 + 3;

            GlStateManager.enableBlend();
            float iconAlpha = 0.4f + 0.6f * sVal;
            if (hov && !enabled) iconAlpha = 0.6f;
            
            GlStateManager.color(1f, 1f, 1f, iconAlpha);
            Gui.drawModalRectWithCustomSizedTexture(iconX, iconY, 0, 0, this.iconSize, this.iconSize, this.iconSize,
                    this.iconSize);
            GlStateManager.color(1f, 1f, 1f, 1f);
        }

        int th = (this.cardHeight < 80) ? 10 : 14;
        int tw = th * 2 + 4;
        int tx = x2 - tw - 8;
        int ty2 = y2 - th - 8;
        drawToggle(tx, ty2, tw, th, sVal, hov);
    }

    private void drawToggle(int x, int y, int w, int h, float sVal, boolean hov) {
        int trackAlpha = (int)((hov ? 255 : 200) * sVal + (hov ? 60 : 40) * (1.0f - sVal));
        int trackActiveColor = GuiSceBase.getMainColor(trackAlpha);
        int trackInactiveColor = new Color(255, 255, 255, trackAlpha).getRGB();
        
        int track = GuiUtils.getIntermediateColor(trackActiveColor, trackInactiveColor, sVal);
        GLRectUtils.drawRoundedRect(x, y, x + w, y + h, h / 2f, track);
        GLRectUtils.drawRoundedOutline(x, y, x + w, y + h, h / 2f, 0.5f, new Color(255, 255, 255, 30).getRGB());

        int ks = h - 4; // Knob size
        float kxStart = x + 2;
        float kxEnd = x + w - ks - 2;
        float kx = kxStart + (kxEnd - kxStart) * sVal;
        
        GLRectUtils.drawRoundedRect((int)kx, y + 2, (int)kx + ks, y + 2 + ks, ks / 2f, Color.WHITE.getRGB());
    }

    @Override
    protected void mouseClickedContent(int mouseX, int mouseY, int mouseButton) throws IOException {
        int i = 0;
        for (Module module : this.visibleModules) {
            int cardX = this.contentStartX + (i % this.columns) * (this.cardWidth + this.cardPadX);
            int cardY = this.contentStartY + 25 + (i / this.columns) * (this.cardHeight + this.cardPadY)
                    - this.getScrollState();

            if (mouseX >= cardX && mouseX < cardX + this.cardWidth && mouseY >= cardY
                    && mouseY < cardY + this.cardHeight) {
                if (!module.settings.isEmpty()) {
                    int gearX = cardX + this.cardWidth - 14;
                    int gearY = cardY + 8;
                    if (mouseX >= gearX && mouseX < gearX + 12 && mouseY >= gearY && mouseY < gearY + 12) {
                        this.mc.displayGuiScreen(new GuiModuleSettings(module, this));
                        return;
                    }
                }
                ModuleConfig.INSTANCE.setEnabled(module, !ModuleConfig.INSTANCE.isEnabled(module));
                return;
            }
            i++;
        }
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        ModuleConfig.INSTANCE.saveConfig();
    }

    static {
        GuiModules.scrollState = 0;
    }

    public static class Scroll extends GuiScrolling {
        private final Collection<?> list;
        private final int scrollbarX;
        private final int columns;
        private int expandedWidth;

        public Scroll(final Collection<?> list, final int width, final int height,
                final int topIn, final int bottomIn, final int slotHeightIn,
                final int scrollbarX, final int columns) {
            super(Minecraft.getMinecraft(), width, height, topIn, bottomIn, slotHeightIn);
            this.list = (list != null) ? list : new ArrayList<>();
            this.scrollbarX = scrollbarX;
            this.columns = columns;
        }

        public void expandBy(final int expandBy) {
            this.expandedWidth += expandBy;
        }

        @Override
        public int getContentHeight() {
            if (list.isEmpty())
                return 0;
            int rows = (int) Math.ceil((double) list.size() / columns);
            return rows * this.slotHeight + this.expandedWidth + 40; 
        }

        @Override
        public int getScrollBarX() {
            return this.scrollbarX;
        }

        @Override
        public void drawScroll(final int i, final int j) {
            final int maxScroll = this.func_148135_f();
            if (maxScroll > 0) {
                int trackH = this.bottom - this.top;
                int thumbH = MathHelper.clamp_int(trackH * trackH / this.getContentHeight(), 20, trackH - 4);
                thumbH -= (int) Math.min(
                        (this.amountScrolled < 0 ? -this.amountScrolled
                                : (this.amountScrolled > maxScroll ? this.amountScrolled - maxScroll : 0)),
                        thumbH * 0.75);
                int thumbY = Math.min(
                        Math.max((int) (this.getAmountScrolled() * (trackH - thumbH) / maxScroll) + this.top, this.top),
                        this.bottom - thumbH);

                GLRectUtils.drawRoundedRect(this.getScrollBarX(), this.top, this.getScrollBarX() + 4, this.bottom, 2f,
                        new Color(255, 255, 255, 30).getRGB());
                GLRectUtils.drawRoundedRect(this.getScrollBarX(), thumbY, this.getScrollBarX() + 4, thumbY + thumbH, 2f,
                        new Color(255, 255, 255, 180).getRGB());
            }
            this.func_148142_b(this.mouseX, this.mouseY);
        }

        @Override
        public void drawScreen(final int mouseXIn, final int mouseYIn, final float p) {
            super.drawScreen(mouseXIn, mouseYIn, p);
            this.mouseX = mouseXIn;
            this.mouseY = mouseYIn;
        }

        @Override
        protected int getSize() {
            return (int) Math.ceil((double) this.list.size() / this.columns);
        }

        @Override
        protected void elementClicked(int slotIndex, boolean isDoubleClick, int mouseX, int mouseY) {
        }

        @Override
        protected boolean isSelected(int slotIndex) {
            return false;
        }

        @Override
        protected void drawBackground() {
        }

        @Override
        protected void drawSlot(int entryID, int p1, int p2, int p3, int mouseX, int mouseY) {
        }
    }
}
