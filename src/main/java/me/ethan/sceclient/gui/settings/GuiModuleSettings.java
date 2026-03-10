package me.ethan.sceclient.gui.settings;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.*;
import java.util.*;
import me.ethan.sceclient.gui.*;
import me.ethan.sceclient.gui.utils.*;
import me.ethan.sceclient.*;
import java.awt.*;
import net.minecraft.client.gui.*;
import org.lwjgl.opengl.*;
import me.ethan.sceclient.config.*;
import me.ethan.sceclient.utils.*;

public class GuiModuleSettings extends SettingsBase
{
    private final Module module;
    private int row;
    private int column;

    // fields for embedded crosshair editor (computed per-frame in drawScreen)
    private int gridLeft;
    private int gridTop;
    private int gridCellSize;

    public GuiModuleSettings(final Module module, final net.minecraft.client.gui.GuiScreen parentScreen) {
        super(parentScreen);
        this.module = module;
    }
    
    @Override
    public void initGui() {
        this.row = 1;
        this.column = 1;
        this.elements.clear();
        this.components.clear();
        this.module.settings.forEach(setting -> {
            if (setting == null) {
                // defensive; skip stray null entries
                return;
            }
            this.addSetting(setting, this.width / 2 - this.getWidth() / 2 + 35, (int)this.getRowHeight(this.row, 20));
            ++this.column;
            if (this.column > 1) {
                this.column = 1;
                ++this.row;
            }
        });
        super.initGui();
        this.registerScroll(new GuiModules.Scroll(this.module.settings, this.width, this.height, this.height / 2 - this.getHeight() / 2 + 20, this.height / 2 + this.getHeight() / 2, 20, this.width / 2 + this.getWidth() / 2 - 4, 1));
        
        // grid placement is computed per-frame in drawScreen
    }
    
    @Override
    public void drawScreen(final int mouseX, final int mouseY, final float partialTicks) {
        this.drawBackground();
        int offset = 0;
        if (this.module.hasIcon()) {
            this.mc.getTextureManager().bindTexture(this.module.getIcon());
            final int b = ((this.module.getTextureIndex() != -1) ? this.module.getTextureIndex() : 24) - 4;
            GuiUtils.drawModalRectWithCustomSizedTexture(this.width / 2 - this.getWidth() / 2 + 25 + (20 - b) / 2, this.height / 2 - this.getHeight() / 2 + (20 - b) / 2, 0.0f, 0.0f, b, b, (float)b, (float)b);
            offset = 16;
        }
        Client.titleRenderer2.drawString(this.module.displayName.toUpperCase(), this.width / 2.0f - this.getWidth() / 2.0f + 30.0f + offset, this.height / 2.0f - this.getHeight() / 2.0f + 5.0f, new Color(200, 200, 200, 200).getRGB());
        GuiUtils.drawRect(this.width / 2 - this.getWidth() / 2 + 18, this.height / 2 - this.getHeight() / 2 + 19, this.width / 2 + this.getWidth() / 2, this.height / 2 - this.getHeight() / 2 + 20, new Color(100, 100, 100, 100).getRGB());
        final ScaledResolution sr = new ScaledResolution(this.mc);
        final int x = (this.width / 2 - this.getWidth() / 2) * sr.getScaleFactor();
        final int y = (this.height / 2 - this.getHeight() / 2 + 1) * sr.getScaleFactor();
        final int xWidth = (this.width / 2 + this.getWidth() / 2) * sr.getScaleFactor() - x;
        final int yHeight = (this.height / 2 + this.getHeight() / 2 - 20) * sr.getScaleFactor() - y;
        this.scissorFunc(sr, x, y, xWidth, yHeight);
        super.drawScreen(mouseX, mouseY, partialTicks);
        GL11.glDisable(3089);
        // Draw crosshair editor grid AFTER scissor is off — anchored to bottom-right corner
        // of the panel so it's always fixed (never scrolls) and stays inside the GUI
        if (this.module instanceof me.ethan.sceclient.features.modules.CrosshairModule) {
            me.ethan.sceclient.features.modules.CrosshairModule cm = (me.ethan.sceclient.features.modules.CrosshairModule)this.module;
            int cell = cm.customCellSize.getInt();
            int total = cell * 5;
            int panelRight  = this.width / 2 + this.getWidth() / 2;
            int panelBottom = this.height / 2 + this.getHeight() / 2;
            this.gridCellSize = cell;
            this.gridLeft = panelRight - total - 12;
            this.gridTop  = panelBottom - total - 22;
            // small label above
            Client.textRenderer.drawString("Custom", this.gridLeft, this.gridTop - Client.textRenderer.FONT_HEIGHT - 2, new java.awt.Color(180, 180, 180, 200).getRGB());
            // outer border
            GuiUtils.drawRect(this.gridLeft - 2, this.gridTop - 2, this.gridLeft + total + 2, this.gridTop + total + 2, new Color(20, 20, 20, 230).getRGB());
            for (int row = 0; row < 5; row++) {
                for (int col = 0; col < 5; col++) {
                    int gx = this.gridLeft + col * cell;
                    int gy = this.gridTop + row * cell;
                    GuiUtils.drawRect(gx + 1, gy + 1, gx + cell - 1, gy + cell - 1, new Color(55, 55, 55, 240).getRGB());
                    if (cm.customPattern[row][col]) {
                        GuiUtils.drawRect(gx + 1, gy + 1, gx + cell - 1, gy + cell - 1, new Color(240, 240, 240, 255).getRGB());
                    }
                    if (mouseX >= gx && mouseX < gx + cell && mouseY >= gy && mouseY < gy + cell) {
                        GuiUtils.drawRect(gx + 1, gy + 1, gx + cell - 1, gy + cell - 1, new Color(255, 255, 255, 40).getRGB());
                    }
                    GuiUtils.drawRect(gx, gy, gx + cell, gy + 1, new Color(0, 0, 0, 200).getRGB());
                    GuiUtils.drawRect(gx, gy + cell - 1, gx + cell, gy + cell, new Color(0, 0, 0, 200).getRGB());
                    GuiUtils.drawRect(gx, gy, gx + 1, gy + cell, new Color(0, 0, 0, 200).getRGB());
                    GuiUtils.drawRect(gx + cell - 1, gy, gx + cell, gy + cell, new Color(0, 0, 0, 200).getRGB());
                }
            }
        }
    }
    
    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        ModuleConfig.INSTANCE.saveConfig();
    }

    @Override
    protected void mouseClicked(final int mouseX, final int mouseY, final int mouseButton) throws java.io.IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (this.module instanceof me.ethan.sceclient.features.modules.CrosshairModule && mouseButton == 0) {
            me.ethan.sceclient.features.modules.CrosshairModule cm = (me.ethan.sceclient.features.modules.CrosshairModule)this.module;
            int cell = cm.customCellSize.getInt();
            int total = cell * 5;
            if (mouseX >= this.gridLeft && mouseX < this.gridLeft + total && mouseY >= this.gridTop && mouseY < this.gridTop + total) {
                int col = (mouseX - this.gridLeft) / cell;
                int row = (mouseY - this.gridTop) / cell;
                if (row < 5 && col < 5) {
                    cm.customPattern[row][col] = !cm.customPattern[row][col];
                }
            }
        }
    }
    
    private double getRowHeight(double row, final int buttonHeight) {
        --row;
        return this.height / 2.0f - this.getHeight() / 2.0f + 25.0f + row * buttonHeight;
    }
}
