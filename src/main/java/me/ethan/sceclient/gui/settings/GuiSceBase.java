package me.ethan.sceclient.gui.settings;

import me.ethan.sceclient.gui.GuiScreen;
import me.ethan.sceclient.gui.elements.ElementTextfield;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.gui.utils.GuiUtils;
import me.ethan.sceclient.gui.utils.blur.BlurShader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import me.ethan.sceclient.utils.Animation;
import java.awt.Color;
import java.io.IOException;

/**
 * Base class for all SCE Client GUIs with Glassmorphism style.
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
    private final Animation[] tabAnims = new Animation[TAB_LABELS.length];
    private final Animation editHudAnim = new Animation(0.0f, 0.2f);

    public GuiSceBase(net.minecraft.client.gui.GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        for (int i = 0; i < tabAnims.length; i++) {
            tabAnims[i] = new Animation(0.0f, 0.2f);
        }
    }

    @Override
    public void initGui() {
        super.initGui();
        Keyboard.enableRepeatEvents(true);

        int marginX = (this.width <= 600) ? 10 : 60;
        int marginY = (this.height <= 400) ? 10 : 40;
        this.windowWidth = Math.min(this.width - marginX * 2, 720);
        this.windowHeight = Math.min(this.height - marginY * 2, 440);
        this.startX = this.width / 2 - this.windowWidth / 2;
        this.startY = this.height / 2 - this.windowHeight / 2;

        this.sidebarWidth = (this.windowWidth < 400) ? 90 : 115;
        this.tabSpacing = (this.windowHeight < 300) ? 22 : 28;

        this.logo = new ResourceLocation("sceclient/icons/logo.png");

        this.contentStartX = this.startX + this.sidebarWidth + this.padding;
        this.contentStartY = this.startY + this.headerHeight + this.padding;
        this.contentWidth = this.windowWidth - this.sidebarWidth - this.padding * 2;
        this.contentHeight = this.windowHeight - this.headerHeight - this.padding * 2;

        this.elements.clear();
        this.components.clear();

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

    protected abstract void initContent();

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float deltaTime = 1.0f / Math.max(Minecraft.getDebugFPS(), 1);

        // UpdateAnimations
        int x1 = this.startX;
        int tabAreaY = this.startY + this.headerHeight + this.padding + 5;
        for (int i = 0; i < tabAnims.length; i++) {
            int ty = tabAreaY + i * this.tabSpacing;
            boolean hov = (i != this.currentTab) && (mouseX >= x1 + 6 && mouseX < x1 + this.sidebarWidth - 6 && mouseY >= ty - 2 && mouseY < ty + 16);
            tabAnims[i].setTarget(hov ? 1.0f : 0.0f);
            tabAnims[i].update(deltaTime);
        }

        int btnW = 86;
        int btnX = this.startX + this.windowWidth - btnW - this.padding;
        int barY = this.startY + (this.headerHeight - 16) / 2;
        boolean btnHov = (mouseX >= btnX && mouseX < btnX + btnW && mouseY >= barY && mouseY < barY + 16);
        editHudAnim.setTarget(btnHov ? 1.0f : 0.0f);
        editHudAnim.update(deltaTime);

        // 1. Dark overlay
        GuiUtils.drawRect(0, 0, this.width, this.height, new Color(0, 0, 0, 110).getRGB());

        // 3. Main Window Frame & Sidebar
        drawBasePanel(mouseX, mouseY);

        // 4. Header
        drawHeader(mouseX, mouseY);

        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.disableBlend();

        // 5. Static elements
        drawStatic(mouseX, mouseY, partialTicks);

        final ScaledResolution sr = new ScaledResolution(this.mc);
        int scale = sr.getScaleFactor();

        int scissorX = (this.startX + this.sidebarWidth) * scale;
        int scissorY = this.mc.displayHeight - (this.startY + this.windowHeight) * scale;
        int scissorW = (this.windowWidth - this.sidebarWidth) * scale;
        int scissorH = (this.windowHeight - this.headerHeight - 25) * scale;

        if (this.scroll != null) {
            this.scroll.drawScreen(mouseX, mouseY, partialTicks);
        }

        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(scissorX, scissorY, scissorW, scissorH);

        // 6. Draw Subclass Content Area
        drawContent(mouseX, mouseY, partialTicks);

        this.elements.stream().filter(e -> e.shouldScissor).forEach(e -> {
            e.render(mouseX, mouseY, partialTicks);
        });

        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        // 7. Render header/static components
        if (this.search != null)
            this.search.render(mouseX, mouseY, partialTicks);
        this.elements.stream().filter(e -> !e.shouldScissor).forEach(e -> e.render(mouseX, mouseY, partialTicks));
        this.components.forEach(c -> c.render(mouseX, mouseY, partialTicks));
    }

    protected abstract void drawContent(int mouseX, int mouseY, float partialTicks);

    protected void drawStatic(int mouseX, int mouseY, float partialTicks) {
    }

    private void drawBasePanel(int mouseX, int mouseY) {
        int x1 = this.startX, y1 = this.startY;
        int x2 = x1 + this.windowWidth, y2 = y1 + this.windowHeight;

        GLRectUtils.drawRoundedRect(x1, y1, x2, y2, 8f, new Color(15, 15, 18, 160).getRGB());
        GLRectUtils.drawRoundedRect(x1, y1 + this.headerHeight, x1 + this.sidebarWidth, y2, 8f,
                new Color(5, 5, 5, 80).getRGB());
        GLRectUtils.drawRoundedOutline(x1, y1, x2, y2, 8f, 1f, new Color(255, 255, 255, 45).getRGB());

        GLRectUtils.drawRoundedRect(x1, y1, x2, y1 + this.headerHeight, 8f, new Color(10, 10, 12, 190).getRGB());

        GuiUtils.drawRect(x1, y1 + this.headerHeight, x2, y1 + this.headerHeight + 1,
                new Color(255, 255, 255, 20).getRGB());
        GuiUtils.drawRect(x1 + this.sidebarWidth, y1 + this.headerHeight, x1 + this.sidebarWidth + 1, y2,
                new Color(255, 255, 255, 20).getRGB());

        // Sidebar Tabs
        int tabAreaY = y1 + this.headerHeight + this.padding + 5;
        for (int i = 0; i < TAB_LABELS.length; i++) {
            String label = TAB_LABELS[i];
            boolean sel = (i == this.currentTab);
            int ty = tabAreaY + i * this.tabSpacing;
            float anim = tabAnims[i].getValue();

            if (sel) {
                int mainHigh = getMainColor(200);
                int mainLow = getMainColor(50);
                GLRectUtils.drawRoundedRect(x1 + 6, ty - 2, x1 + this.sidebarWidth - 6, ty + 16, 4f, mainLow);
                GLRectUtils.drawRoundedOutline(x1 + 6, ty - 2, x1 + this.sidebarWidth - 6, ty + 16, 4f, 1f, mainHigh);
                this.mc.fontRendererObj.drawStringWithShadow(label, x1 + 14, ty + 3, getMainColor(255));
            } else {
                // Hover effect using animation
                if (anim > 0.01f) {
                    int bgCol = new Color(255, 255, 255, (int)(25 * anim)).getRGB();
                    GLRectUtils.drawRoundedRect(x1 + 6, ty - 2, x1 + this.sidebarWidth - 6, ty + 16, 4f, bgCol);
                }
                
                int greyVal = (int)(160 + (80 * anim));
                int col = (255 << 24) | (greyVal << 16) | (greyVal << 8) | greyVal;
                this.mc.fontRendererObj.drawString(label, x1 + 14, ty + 3, col);
            }
        }

        int iconSize = 48;
        int iconPadding = 12;
        int iconX = x1 + (this.sidebarWidth - iconSize) / 2;
        int iconY = y2 - iconSize - iconPadding;

        this.mc.getTextureManager().bindTexture(this.logo);
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 0.95f);
        net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(iconX, iconY, 0, 0, iconSize, iconSize,
                iconSize, iconSize);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.disableBlend();
    }

    private void drawHeader(int mouseX, int mouseY) {
        int x1 = this.startX, y1 = this.startY;
        int x2 = x1 + this.windowWidth;

        this.mc.fontRendererObj.drawStringWithShadow("STRATEGIC COMBAT: EVOLVED", x1 + 14,
                y1 + (this.headerHeight - 8) / 2, new Color(240, 240, 240, 255).getRGB());

        int searchW = 120;
        int btnW = 86;
        int padding = 12;

        int btnX = x2 - btnW - this.padding;
        int searchX = btnX - searchW - padding;
        int barY = y1 + (this.headerHeight - 16) / 2;
        
        float hovVal = editHudAnim.getValue();

        // EDIT HUD Button with animation
        int bgAlpha = (int)(180 + (20 * hovVal));
        int edgeAlpha = (int)(80 + (175 * hovVal));
        int greyShade = (int)(40 + (20 * hovVal));
        
        GLRectUtils.drawRoundedRect(btnX, barY, btnX + btnW, barY + 16, 4f, new Color(greyShade, greyShade, greyShade + 5, bgAlpha).getRGB());
        GLRectUtils.drawRoundedOutline(btnX, barY, btnX + btnW, barY + 16, 4f, 1f, new Color(255, 255, 255, edgeAlpha).getRGB());
        
        int txtCol = (255 << 24) | ( (int)(220 + 35 * hovVal) << 16) | ( (int)(220 + 35 * hovVal) << 8) | (int)(225 + 30 * hovVal);
        this.drawCenteredString(this.mc.fontRendererObj, "EDIT HUD", btnX + btnW / 2, barY + 4, txtCol);

        // Search Bar
        GLRectUtils.drawRoundedRect(searchX - 2, barY - 2, searchX + searchW + 2, barY + 18, 5f,
                new Color(0, 0, 0, 160).getRGB());
        GLRectUtils.drawRoundedOutline(searchX - 2, barY - 2, searchX + searchW + 2, barY + 18, 5f, 1f,
                new Color(255, 255, 255, 30).getRGB());
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (this.scroll != null && mouseButton == 0) {
            int sbX = this.scroll.getScrollBarX();
            if (mouseX >= sbX - 5 && mouseX <= sbX + 15 && mouseY >= this.scroll.getTop()
                    && mouseY <= this.scroll.getBottom()) {
                this.scroll.handleJump(mouseX, mouseY);
                return;
            }
        }

        int x1 = this.startX;
        int tabAreaY = this.startY + this.headerHeight + this.padding + 10;
        for (int i = 0; i < TAB_LABELS.length; i++) {
            int ty = tabAreaY + i * this.tabSpacing;
            if (mouseX >= x1 + 6 && mouseX < x1 + this.sidebarWidth - 6 && mouseY >= ty - 2 && mouseY < ty + 16) {
                handleTabClick(i);
                return;
            }
        }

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

    protected abstract void mouseClickedContent(int mouseX, int mouseY, int mouseButton) throws IOException;

    private void handleTabClick(int index) {
        if (this.currentTab == index && index < 3)
            return;

        GuiModules.scrollState = 0;

        if (index == 0)
            this.mc.displayGuiScreen(new GuiModules(this.parentScreen, -1));
        else if (index == 1)
            this.mc.displayGuiScreen(new GuiModules(this.parentScreen, 1));
        else if (index == 2)
            this.mc.displayGuiScreen(new GuiModules(this.parentScreen, 2));
        else if (index == 3)
            this.mc.displayGuiScreen(new me.ethan.sceclient.cosmetics.gui.GuiCosmetics(this.parentScreen));
        else if (index == 4)
            this.mc.displayGuiScreen(new GuiSettings(this.parentScreen));
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        Keyboard.enableRepeatEvents(false);
        me.ethan.sceclient.gui.utils.blur.BlurShader.INSTANCE.onGuiClose();
    }

    public static int getMainColor(int alpha) {
        int color = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor();
        if (alpha == 255)
            return color;
        Color c = new Color(color);
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha).getRGB();
    }

    public void drawToolTip(String text, int x, int y) {
        int width = this.mc.fontRendererObj.getStringWidth(text) + 6;
        int height = 12;
        GuiUtils.drawRect(x + 5, y + 5, x + 5 + width, y + 5 + height, new Color(0, 0, 0, 180).getRGB());
        this.mc.fontRendererObj.drawString(text, x + 8, y + 7, 0xFFFFFFFF);
    }
}
