package me.ethan.sceclient.gui.settings;

import me.ethan.sceclient.gui.GuiScreen;
import net.minecraft.client.Minecraft;
import java.io.IOException;
import java.awt.Color;
import me.ethan.sceclient.features.modules.CrosshairModule;
import me.ethan.sceclient.gui.utils.GuiUtils;

/**
 * Simple 5x5 grid editor for the custom crosshair pattern.
 * Clicking a cell toggles it on/off, the pattern is saved
 * directly into the CrosshairModule.
 */
public class GuiCrosshairEditor extends GuiScreen {
    private final CrosshairModule module;
    private int cellSize;
    private int gridLeft;
    private int gridTop;

    public GuiCrosshairEditor(CrosshairModule module) {
        this.module = module;
    }

    @Override
    public void initGui() {
        super.initGui();
        this.cellSize = module.customCellSize.getInt();
        // center the grid on screen
        int total = cellSize * 5;
        this.gridLeft = (this.width - total) / 2;
        this.gridTop = (this.height - total) / 2;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // semi-transparent background
        GuiUtils.drawRect(0, 0, this.width, this.height, new Color(0, 0, 0, 150).getRGB());
        // draw grid
        int total = cellSize * 5;
        GuiUtils.drawRect(this.gridLeft - 2, this.gridTop - 2, this.gridLeft + total + 2, this.gridTop + total + 2, new Color(20, 20, 20, 230).getRGB());
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 5; col++) {
                int x = this.gridLeft + col * cellSize;
                int y = this.gridTop + row * cellSize;
                // cell background: dark grey
                GuiUtils.drawRect(x + 1, y + 1, x + cellSize - 1, y + cellSize - 1, new Color(55, 55, 55, 240).getRGB());
                if (module.customPattern[row][col]) {
                    // fill entire cell interior with bright white
                    GuiUtils.drawRect(x + 1, y + 1, x + cellSize - 1, y + cellSize - 1, new Color(240, 240, 240, 255).getRGB());
                }
                // hover highlight
                if (mouseX >= x && mouseX < x + cellSize && mouseY >= y && mouseY < y + cellSize) {
                    GuiUtils.drawRect(x + 1, y + 1, x + cellSize - 1, y + cellSize - 1, new Color(255, 255, 255, 40).getRGB());
                }
                // 1-px cell border
                GuiUtils.drawRect(x, y, x + cellSize, y + 1, new Color(0, 0, 0, 200).getRGB());
                GuiUtils.drawRect(x, y + cellSize - 1, x + cellSize, y + cellSize, new Color(0, 0, 0, 200).getRGB());
                GuiUtils.drawRect(x, y, x + 1, y + cellSize, new Color(0, 0, 0, 200).getRGB());
                GuiUtils.drawRect(x + cellSize - 1, y, x + cellSize, y + cellSize, new Color(0, 0, 0, 200).getRGB());
            }
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton == 0) {
            // check grid
            int relX = mouseX - this.gridLeft;
            int relY = mouseY - this.gridTop;
            if (relX >= 0 && relY >= 0) {
                int col = relX / cellSize;
                int row = relY / cellSize;
                if (row < 5 && col < 5) {
                    module.customPattern[row][col] = !module.customPattern[row][col];
                }
            }
        }
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        // nothing extra needed; module pattern is already updated
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
