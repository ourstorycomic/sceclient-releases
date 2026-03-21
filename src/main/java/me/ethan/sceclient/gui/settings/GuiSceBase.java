
package me.ethan.sceclient.gui.settings;

import me.ethan.sceclient.gui.GuiScreen;
import me.ethan.sceclient.gui.elements.ElementTextfield;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.gui.utils.GuiUtils;
import me.ethan.sceclient.gui.utils.blur.BlurShader;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import me.ethan.sceclient.gui.GuiScrolling;
import java.awt.Color;
import java.io.IOException;

/**
 * Base class cho tất cả SCE Client GUIs theo phong cách Glassmorphism.
 * Cung cấp: Window frame mờ với màn chắn blur, Sidebar navigation (Modules,
 * Combat, Render, Cosmetics, Settings),
 * Header (Search bar, Cục EDIT HUD) và content area clipping (scissor).
 */
public abstract class GuiSceBase extends GuiScreen {
    protected final net.minecraft.client.gui.GuiScreen parentScreen;

    protected int startX, startY, windowWidth, windowHeight;
    protected int sidebarWidth = 115;
    protected final int headerHeight = 35;
    protected final int padding = 8;

    protected int contentStartX, contentStartY, contentWidth, contentHeight;

    private ResourceLocation logo;
    protected ElementTextfield search;

    protected int currentTab = -1; // -1 = None, 0 = Modules, 1 = Combat, 2 = Render, 3 = Cosmetics, 4 = Settings
    protected int tabSpacing = 28;

    private static final String[] TAB_LABELS = { "MODULES", "COMBAT", "RENDER", "COSMETICS", "SETTINGS" };

    public GuiSceBase(net.minecraft.client.gui.GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        super.initGui();
        Keyboard.enableRepeatEvents(true);

        // Window size (dynamic responsive margins cho small screens)
        int marginX = (this.width <= 600) ? 10 : 60;
        int marginY = (this.height <= 400) ? 10 : 40;
        this.windowWidth = Math.min(this.width - marginX * 2, 720);
        this.windowHeight = Math.min(this.height - marginY * 2, 440);
        this.startX = this.width / 2 - this.windowWidth / 2;
        this.startY = this.height / 2 - this.windowHeight / 2; // Căn giữa hoàn hảo

        // Co giãn sidebar nếu màn hình quá nhỏ
        this.sidebarWidth = (this.windowWidth < 400) ? 90 : 115;
        this.tabSpacing = (this.windowHeight < 300) ? 22 : 28;

        this.logo = new ResourceLocation("sceclient/icons/logo.png");

        this.contentStartX = this.startX + this.sidebarWidth + this.padding;
        this.contentStartY = this.startY + this.headerHeight + this.padding;
        this.contentWidth = this.windowWidth - this.sidebarWidth - this.padding * 2;
        this.contentHeight = this.windowHeight - this.headerHeight - this.padding * 2;

        this.elements.clear();
        this.components.clear();

        // Edit HUD is on the right, Search Bar is on the left of it
        int searchW = 120;
        int btnW = 86;
        int pad = 12;
        int btnX = this.startX + this.windowWidth - btnW - this.padding;
        int searchX = btnX - searchW - pad;
        int barY = this.startY + (this.headerHeight - 14) / 2;

        String curText = (this.search != null) ? this.search.getText() : "";
        this.search = new ElementTextfield(searchX, barY, searchW, 14, curText, this);
        this.elements.add(this.search);

        BlurShader.INSTANCE.onGuiOpen(5.0f);

        this.initContent();
    }

    /** Override để khởi tạo các element bên trong Content Area */
    protected abstract void initContent();

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // 1. Dark overlay mờ (blur được shader lo ở bg)
        GuiUtils.drawRect(0, 0, this.width, this.height, new Color(0, 0, 0, 110).getRGB());

        // 2. Logo ABOVE the panel (Photo 3 style) - Removed
        // drawTopLogo();

        // 3. Main Window Frame & Sidebar (Background layer)
        drawBasePanel(mouseX, mouseY);

        // 4. Header (Render nền search, nút bấm TRƯỚC khi vẽ text bằng
        // super.drawScreen)
        drawHeader(mouseX, mouseY);

        // Sửa lỗi rò rỉ trạng thái OpenGL khiến Skin Model 3D bị nhìn xuyên thấu
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.disableBlend();

        // 5. Static elements (Titles, separators that shouldn't scroll/clip)
        drawStatic(mouseX, mouseY, partialTicks);

        // Scissor cho Content Area bằng glScissor chuẩn của OpenGL
        final ScaledResolution sr = new ScaledResolution(this.mc);
        int scale = sr.getScaleFactor();

        int scissorX = (this.startX + this.sidebarWidth) * scale;
        int scissorY = this.mc.displayHeight - (this.startY + this.windowHeight) * scale;
        int scissorW = (this.windowWidth - this.sidebarWidth) * scale;
        // Trừ đi 25px ở trên (Title area) để Content không đè lên Title khi scroll
        int scissorH = (this.windowHeight - this.headerHeight - 25) * scale;

        if (this.scroll != null) {
            this.scroll.drawScreen(mouseX, mouseY, partialTicks);
        }

        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(scissorX, scissorY, scissorW, scissorH);

        // 6. Draw Subclass Content Area (Scrolling content)
        drawContent(mouseX, mouseY, partialTicks);

        // Render elements that should be scissored (Scrolling settings)
        this.elements.stream().filter(e -> e.shouldScissor).forEach(e -> {
            e.render(mouseX, mouseY, partialTicks);
        });

        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        // 7. Render header/static components (NOT scissored)
        if (this.search != null)
            this.search.render(mouseX, mouseY, partialTicks);
        this.elements.stream().filter(e -> !e.shouldScissor).forEach(e -> e.render(mouseX, mouseY, partialTicks));
        this.components.forEach(c -> c.render(mouseX, mouseY, partialTicks));
    }

    /** Override để draw nội dung panel chính bên phải (bị limit bởi scissor) */
    protected abstract void drawContent(int mouseX, int mouseY, float partialTicks);

    /** Override để draw các phần cố định (Title, separator) không bị cuộn */
    protected void drawStatic(int mouseX, int mouseY, float partialTicks) {
    }

    /** Window & Sidebar (Nền mờ Glassmorphism) */
    private void drawBasePanel(int mouseX, int mouseY) {
        int x1 = this.startX, y1 = this.startY;
        int x2 = x1 + this.windowWidth, y2 = y1 + this.windowHeight;

        // Vỏ ngoài - Glassmorphism: màu đen cực mỏng (phụ thuộc shader blur để đẹp)
        GLRectUtils.drawRoundedRect(x1, y1, x2, y2, 8f, new Color(15, 15, 18, 160).getRGB());
        // Sidebar Background: Thêm một lớp đen chìm phía dưới các tab để dễ phân biệt
        GLRectUtils.drawRoundedRect(x1, y1 + this.headerHeight, x1 + this.sidebarWidth, y2, 8f,
                new Color(5, 5, 5, 80).getRGB());
        // Viền trắng mỏng (Border sáng)
        GLRectUtils.drawRoundedOutline(x1, y1, x2, y2, 8f, 1f, new Color(255, 255, 255, 45).getRGB());

        // Header Background (Tối hơn xíu tạo độ sâu)
        GLRectUtils.drawRoundedRect(x1, y1, x2, y1 + this.headerHeight, 8f, new Color(10, 10, 12, 190).getRGB());

        // Đường chia ngang Header
        GuiUtils.drawRect(x1, y1 + this.headerHeight, x2, y1 + this.headerHeight + 1,
                new Color(255, 255, 255, 20).getRGB());
        // Đường chia dọc Sidebar
        GuiUtils.drawRect(x1 + this.sidebarWidth, y1 + this.headerHeight, x1 + this.sidebarWidth + 1, y2,
                new Color(255, 255, 255, 20).getRGB());

        // Sidebar Tabs
        int tabAreaY = y1 + this.headerHeight + this.padding + 5;
        for (int i = 0; i < TAB_LABELS.length; i++) {
            String label = TAB_LABELS[i];
            boolean sel = (i == this.currentTab);
            int ty = tabAreaY + i * this.tabSpacing;

            if (sel) {
                // Tab được chọn: Nền bóng Cyan + Cạnh Cyan (Dùng Main Color)
                int mainHigh = getMainColor(200);
                int mainLow = getMainColor(50);
                GLRectUtils.drawRoundedRect(x1 + 6, ty - 2, x1 + this.sidebarWidth - 6, ty + 16, 4f, mainLow);
                GLRectUtils.drawRoundedOutline(x1 + 6, ty - 2, x1 + this.sidebarWidth - 6, ty + 16, 4f, 1f, mainHigh);
                this.mc.fontRendererObj.drawStringWithShadow(label, x1 + 14, ty + 3, getMainColor(255));
            } else {
                boolean hov = (mouseX >= x1 + 6 && mouseX < x1 + this.sidebarWidth - 6 && mouseY >= ty - 2
                        && mouseY < ty + 16);
                int col = hov ? new Color(240, 240, 240).getRGB() : new Color(160, 160, 160).getRGB();
                this.mc.fontRendererObj.drawString(label, x1 + 14, ty + 3, col);
            }
        }

        // Bottom Logo Section (Texture only, no background/glow)
        int iconSize = 48;
        int iconPadding = 12;
        int iconX = x1 + (this.sidebarWidth - iconSize) / 2;
        int iconY = y2 - iconSize - iconPadding;

        // Main logo texture
        this.mc.getTextureManager().bindTexture(this.logo);
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 0.95f); // Sáng rõ để dễ nhận diện
        net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(iconX, iconY, 0, 0, iconSize, iconSize,
                iconSize, iconSize);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.disableBlend();
    }

    private void drawTopLogo() {
        int logoSize = 64;
        int lx = this.width / 2 - logoSize / 2;
        int ly = this.startY - logoSize - 5;

        this.mc.getTextureManager().bindTexture(this.logo);
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 0.9f);
        net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(lx, ly, 0, 0, logoSize, logoSize, logoSize,
                logoSize);

        String subText = "not all can hide";
        this.drawCenteredString(this.mc.fontRendererObj, subText, this.width / 2, ly + logoSize + 2,
                new Color(180, 180, 180, 200).getRGB());
    }

    private void drawHeader(int mouseX, int mouseY) {
        int x1 = this.startX, y1 = this.startY;
        int x2 = x1 + this.windowWidth;

        // Title (Photo 3 style: Thinner font and capitalized)
        this.mc.fontRendererObj.drawStringWithShadow("STRATEGIC COMBAT: EVOLVED", x1 + 14,
                y1 + (this.headerHeight - 8) / 2, new Color(240, 240, 240, 255).getRGB());

        // EDIT HUD Button & Search Bar swap
        int searchW = 120;
        int btnW = 86;
        int padding = 12;

        // Search Bar on LEFT of Edit HUD
        int btnX = x2 - btnW - this.padding;
        int searchX = btnX - searchW - padding;
        int barY = y1 + (this.headerHeight - 16) / 2;

        boolean btnHov = (mouseX >= btnX && mouseX < btnX + btnW && mouseY >= barY && mouseY < barY + 16);
        GLRectUtils.drawRoundedRect(btnX, barY, btnX + btnW, barY + 16, 4f,
                btnHov ? new Color(60, 60, 65, 200).getRGB() : new Color(40, 40, 45, 180).getRGB());
        GLRectUtils.drawRoundedOutline(btnX, barY, btnX + btnW, barY + 16, 4f, 1f,
                btnHov ? Color.WHITE.getRGB() : new Color(255, 255, 255, 80).getRGB());
        this.drawCenteredString(this.mc.fontRendererObj, "EDIT HUD", btnX + btnW / 2, barY + 4,
                btnHov ? Color.WHITE.getRGB() : new Color(220, 220, 225).getRGB());

        // Search Bar (Nền đen kính)
        GLRectUtils.drawRoundedRect(searchX - 2, barY - 2, searchX + searchW + 2, barY + 18, 5f,
                new Color(0, 0, 0, 160).getRGB());
        GLRectUtils.drawRoundedOutline(searchX - 2, barY - 2, searchX + searchW + 2, barY + 18, 5f, 1f,
                new Color(255, 255, 255, 30).getRGB());

        /* Placeholder removed as ElementTextfield handles it */
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        // 0. Handle Scrollbar Jump (Centralized for all sub-GUIs)
        if (this.scroll != null && mouseButton == 0) {
            int sbX = this.scroll.getScrollBarX();
            if (mouseX >= sbX - 5 && mouseX <= sbX + 15 && mouseY >= this.scroll.getTop()
                    && mouseY <= this.scroll.getBottom()) {
                this.scroll.handleJump(mouseX, mouseY);
                return;
            }
        }

        // Handle Sidebar Tab Clicks
        int x1 = this.startX;
        int tabAreaY = this.startY + this.headerHeight + this.padding + 10;
        for (int i = 0; i < TAB_LABELS.length; i++) {
            int ty = tabAreaY + i * this.tabSpacing;
            if (mouseX >= x1 + 6 && mouseX < x1 + this.sidebarWidth - 6 && mouseY >= ty - 2 && mouseY < ty + 16) {
                handleTabClick(i);
                return;
            }
        }

        // Handle EDIT HUD
        int btnW = 86;
        int btnX = this.startX + this.windowWidth - btnW - this.padding;
        int barY = this.startY + (this.headerHeight - 16) / 2;
        if (mouseX >= btnX && mouseX < btnX + btnW && mouseY >= barY && mouseY < barY + 16) {
            this.mc.displayGuiScreen(new GuiHUDEditor(this));
            return;
        }

        mouseClickedContent(mouseX, mouseY, mouseButton);

        for (me.ethan.sceclient.gui.elements.Element e : new java.util.ArrayList<>(this.elements)) {
            if (e.mouseClicked(mouseX, mouseY, mouseButton)) {
                return;
            }
        }

        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    /** Override để bắt event click trên content con */
    protected abstract void mouseClickedContent(int mouseX, int mouseY, int mouseButton) throws IOException;

    private void handleTabClick(int index) {
        if (this.currentTab == index && index < 3)
            return; // Mấy menu chung GuiModules thì ko cần load

        // Reset scroll position when switching categories
        GuiModules.scrollState = 0;

        if (index == 0)
            this.mc.displayGuiScreen(new GuiModules(this.parentScreen, -1)); // All
        else if (index == 1)
            this.mc.displayGuiScreen(new GuiModules(this.parentScreen, 1)); // Combat
        else if (index == 2)
            this.mc.displayGuiScreen(new GuiModules(this.parentScreen, 2)); // Render
        else if (index == 3)
            this.mc.displayGuiScreen(new me.ethan.sceclient.cosmetics.gui.GuiCosmetics(this.parentScreen));
        else if (index == 4)
            this.mc.displayGuiScreen(new GuiSettings(this.parentScreen));
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        Keyboard.enableRepeatEvents(false);
        // Ngắt blur khi đóng menu
        me.ethan.sceclient.gui.utils.blur.BlurShader.INSTANCE.onGuiClose();
    }

    public static int getMainColor(int alpha) {
        int color = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor();
        if (alpha == 255)
            return color;
        Color c = new Color(color);
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha).getRGB();
    }
}
