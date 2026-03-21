package me.ethan.sceclient.gui.settings;

import java.util.stream.Collectors;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.*;
import java.util.*;
import me.ethan.sceclient.gui.*;
import net.minecraft.client.gui.*;
import me.ethan.sceclient.config.*;
import java.io.*;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.gui.utils.GuiUtils;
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
        // Cột (Luôn luôn cố định 3 cột)
        this.columns = 3;

        // Dynamic scaling based on width
        this.cardPadX = (this.contentWidth < 400) ? 6 : 12;
        this.cardPadY = (this.contentWidth < 400) ? 6 : 12;
        this.cardWidth = (this.contentWidth - (this.columns - 1) * this.cardPadX) / this.columns;
        this.cardHeight = (this.contentWidth < 400) ? 75 : 95;
        this.iconSize = (this.contentWidth < 400) ? 28 : 42;

        this.updateSearch();
    }

    private void updateSearch() {
        // Lọc Modules theo Category & Search
        final String searchTxt = this.search != null ? this.search.getText() : "";
        this.visibleModules = ModuleManager.INSTANCE.modules.stream()
                .filter(m -> {
                    boolean catOk = (this.filterCategory == null) || (m.category == this.filterCategory);
                    boolean srchOk = searchTxt.isEmpty()
                            || Client.getSearchPattern(searchTxt).matcher(m.displayName).find()
                            || m.settings.stream().anyMatch(s -> s != null &&
                                    Client.getSearchPattern(searchTxt).matcher(s.getDescription()).find());
                    return catOk && srchOk;
                })
                .collect(Collectors.toCollection(LinkedHashSet::new));

        // Setup Scrollbar (cục trượt nằm mút bên phải contentArea)
        int scrollbarX = this.startX + this.windowWidth - 6;
        int scrollBottom = this.startY + this.windowHeight - this.padding;
        this.registerScroll(new Scroll(this.visibleModules, this.width, this.height,
                this.contentStartY + 25, scrollBottom, // Offset scroll start to account for title area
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
        // Title area consistent with Settings
        Client.titleRenderer2.drawString("MODULES",
                this.contentStartX + 20, this.contentStartY + 5, new Color(200, 200, 200, 255).getRGB());
        GuiUtils.drawRect(this.contentStartX + 10, this.contentStartY + 19, this.contentStartX + this.contentWidth - 10,
                this.contentStartY + 20, new Color(255, 255, 255, 30).getRGB());
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        GuiModules.scrollState = this.getScrollState();

        int i = 0;
        for (Module module : this.visibleModules) {
            int cx = this.contentStartX + (i % this.columns) * (this.cardWidth + this.cardPadX);
            // Dịch cy xuống 25px để clear title và line, tương tự Settings screen
            int cy = this.contentStartY + 25 + (i / this.columns) * (this.cardHeight + this.cardPadY)
                    - this.getScrollState();

            // Xén bớt cho nhẹ, tránh vẽ ngoài screen
            if (cy + this.cardHeight > this.startY && cy < this.startY + this.windowHeight) {
                drawModuleCard(module, cx, cy, mouseX, mouseY);
            }
            i++;
        }
    }

    private void drawModuleCard(Module module, int x, int y, int mouseX, int mouseY) {
        int x2 = x + this.cardWidth;
        int y2 = y + this.cardHeight;
        boolean hov = (mouseX >= x && mouseX < x2 && mouseY >= y && mouseY < y2);
        boolean enabled = ModuleConfig.INSTANCE.isEnabled(module);

        // Tích hợp màu Main Color nếu module được bật
        int baseR = 255, baseG = 255, baseB = 255;
        if (enabled) {
            Color mcCol = new Color(GuiSceBase.getMainColor(255));
            baseR = mcCol.getRed();
            baseG = mcCol.getGreen();
            baseB = mcCol.getBlue();
        }

        // Vẽ shadow mờ (Glow) tăng chiều sâu
        if (enabled || hov) {
            int glowAlpha = enabled ? (hov ? 45 : 25) : 15;
            int glowColor = new Color(baseR, baseG, baseB, glowAlpha).getRGB();
            GLRectUtils.drawRoundedRect(x - 2, y - 2, x2 + 2, y2 + 2, 9f, glowColor);
        }

        // Glassmorphism Card Bg
        int bgAlpha = hov ? 35 : 18;
        int bgColor = new Color(baseR, baseG, baseB, bgAlpha).getRGB();
        GLRectUtils.drawRoundedRect(x, y, x2, y2, 8f, bgColor);

        // Border sáng hơn khi hover
        int borderColor = enabled ? GuiSceBase.getMainColor(hov ? 255 : 180)
                : new Color(255, 255, 255, hov ? 60 : 30).getRGB();
        GLRectUtils.drawRoundedOutline(x, y, x2, y2, 8f, 1f, borderColor);

        // Tên Module (Truncate with "..." if too long)
        int maxTextW = this.cardWidth - 38;
        String rawName = module.displayName.toUpperCase();
        int textColor = enabled ? Color.WHITE.getRGB() : new Color(220, 220, 220).getRGB();

        if (this.cardWidth < 100) {
            String name = Client.textRenderer.trimStringToWidth(rawName, maxTextW);
            if (rawName.length() > name.length())
                name += "...";
            Client.textRenderer.drawString(name, x + 8, y + 8, textColor);
        } else {
            String name = Client.titleRenderer.trimStringToWidth(rawName, maxTextW);
            if (rawName.length() > name.length())
                name += "...";
            Client.titleRenderer.drawString(name, x + 10, y + 10, textColor);
        }

        // Bánh răng Settings (Top Right)
        if (!module.settings.isEmpty()) {
            int gearX = x2 - 14;
            int gearY = y + 8;
            boolean gearHov = (mouseX >= gearX && mouseX < gearX + 10 && mouseY >= gearY && mouseY < gearY + 10);
            this.mc.fontRendererObj.drawString("\u2699", gearX, gearY, gearHov ? Color.WHITE.getRGB()
                    : (enabled ? new Color(255, 255, 255, 200).getRGB() : new Color(200, 200, 200, 120).getRGB()));
        }

        // Module Icon (Căn GIỮA card)
        if (module.hasIcon()) {
            this.mc.getTextureManager().bindTexture(module.getIcon());
            int iconX = x + (this.cardWidth - this.iconSize) / 2;
            int iconY = y + (this.cardHeight - this.iconSize) / 2 + 3;

            GlStateManager.enableBlend();
            GlStateManager.color(1f, 1f, 1f, enabled ? 1.0f : (hov ? 0.6f : 0.4f));
            Gui.drawModalRectWithCustomSizedTexture(iconX, iconY, 0, 0, this.iconSize, this.iconSize, this.iconSize,
                    this.iconSize);
            GlStateManager.color(1f, 1f, 1f, 1f);
        }

        // Nút Gạt Switch Toggle (Bottom Right)
        int th = (this.cardHeight < 80) ? 10 : 14;
        int tw = th * 2 + 4;
        int tx = x2 - tw - 8;
        int ty2 = y2 - th - 8;
        drawToggle(tx, ty2, tw, th, enabled, hov);
    }

    private void drawToggle(int x, int y, int w, int h, boolean enabled, boolean hov) {
        int trackAlpha = enabled ? (hov ? 255 : 200) : (hov ? 60 : 40);
        int track = enabled ? GuiSceBase.getMainColor(trackAlpha) : new Color(255, 255, 255, trackAlpha).getRGB();
        GLRectUtils.drawRoundedRect(x, y, x + w, y + h, h / 2f, track);

        // Thêm viền mỏng cho track để nhìn sắc nét hơn
        GLRectUtils.drawRoundedOutline(x, y, x + w, y + h, h / 2f, 0.5f, new Color(255, 255, 255, 30).getRGB());

        int ks = h - 4; // Cục Knob bên trong
        int kx = enabled ? (x + w - ks - 2) : (x + 2);
        GLRectUtils.drawRoundedRect(kx, y + 2, kx + ks, y + 2 + ks, ks / 2f, Color.WHITE.getRGB());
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
                // Gear Icon click
                if (!module.settings.isEmpty()) {
                    int gearX = cardX + this.cardWidth - 14;
                    int gearY = cardY + 8;
                    if (mouseX >= gearX && mouseX < gearX + 12 && mouseY >= gearY && mouseY < gearY + 12) {
                        this.mc.displayGuiScreen(new GuiModuleSettings(module, this));
                        return;
                    }
                }
                // Toggle / Card Click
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

    // Dùng chung cấu trúc scroll của settings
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
            return rows * this.slotHeight + this.expandedWidth + 40; // Extra padding at bottom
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

                // Track
                GLRectUtils.drawRoundedRect(this.getScrollBarX(), this.top, this.getScrollBarX() + 4, this.bottom, 2f,
                        new Color(255, 255, 255, 30).getRGB());
                // Thumb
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
