package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.utils.*;
import me.ethan.sceclient.config.ModuleConfig;
import java.awt.*;
import net.minecraft.client.gui.*;
import me.ethan.sceclient.gui.utils.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.input.Keyboard; // may be unused but keep for future

public class CrosshairModule extends Module
{
    public static CrosshairModule INSTANCE;
    private final Setting crosshair;
    public final Setting color;
    private final Setting size;
    private final Setting gap;
    private final Setting thickness;
    private final Setting dot;
    private final Setting dotColor;
    private final Setting customEnabled;                // toggle custom drawing
    public final Setting customCellSize;               // size of each block in pattern
    private final Setting hitboxColorEnabled;           // change color when aiming at entity
    private final Setting hitboxColor;                  // color to use for hitbox effect
    public final Setting previewColor;                 // colour used in the embedded editor
    public final Setting showInThird;
    
    // 5x5 pattern - true = filled
    public boolean[][] customPattern = new boolean[5][5];
    
    public CrosshairModule() {
        super("Crosshair", Category.COMBAT);
        new Setting(this, "Style Options");
        this.crosshair = new Setting(this, "Mode").setDefault(0).setRange("Vanilla", "Cross", "Circle", "Arrow", "Custom");
        this.color = new Setting(this, "Color").setDefault(new Color(255, 255, 255, 255).getRGB(), 0);
        this.size = new Setting(this, "Size").setDefault(16).setRange(2, 24, 1);
        this.gap = new Setting(this, "Gap").setDefault(4).setRange(0, 32, 1);
        this.thickness = new Setting(this, "Thickness").setDefault(2.0f).setRange(0.5f, 5.0f, 0.5f);
        new Setting(this, "Dot Options");
        this.dot = new Setting(this, "Dot").setDefault(false);
        this.dotColor = new Setting(this, "Dot Color").setDefault(new Color(255, 255, 255, 255).getRGB(), 0);
        new Setting(this, "Custom Options");
        this.customEnabled = new Setting(this, "Enable Custom").setDefault(false);
        this.customCellSize = new Setting(this, "Custom Cell Size").setDefault(8).setRange(1, 20, 1);
        this.previewColor = new Setting(this, "Editor Color").setDefault(new Color(255,255,255,255).getRGB(), 0);
        new Setting(this, "Hitbox Options");
        this.hitboxColorEnabled = new Setting(this, "Hitbox Color Enabled").setDefault(false);
        this.hitboxColor = new Setting(this, "Hitbox Color").setDefault(new Color(255, 0, 0, 255).getRGB(), 0);
        new Setting(this, "Other");
        this.showInThird = new Setting(this, "Show in third person view").setDefault(false);
        CrosshairModule.INSTANCE = this;
    }
    
    public void render(final GuiIngame gui, final int x, final int y, final int i, final int j) {
        // determine base color and allow hitbox override
        int drawColor = this.color.getColor();
        if (this.hitboxColorEnabled.getBoolean()) {
            MovingObjectPosition ray = Minecraft.getMinecraft().objectMouseOver;
            if (ray != null && ray.entityHit != null) {
                drawColor = this.hitboxColor.getColor();
            }
        }

        final int size = this.size.getInt();
        final int gap = this.gap.getInt();
        float thickness = this.thickness.getFloat();

        // always draw dot first if enabled
        if (this.dot.getBoolean()) {
            GLUtils.drawDot(x - 0.1f, y, 3.0f, this.dotColor.getColor());
        }

        // custom pattern has highest priority if enabled
        if (this.customEnabled.getBoolean()) {
            drawCustomPattern(x, y, drawColor);
        } else {
            switch (this.crosshair.getInt()) {
                case 0: {
                    GuiUtils.setGlColor(drawColor);
                    gui.drawTexturedModalRect(i, j, 0, 0, 16, 16);
                    break;
                }
                case 1: {
                    thickness /= 2.0f;
                    GLUtils.drawFilledRectangle(x - thickness, y - gap - size, x + thickness, y - gap, drawColor, true);
                    GLUtils.drawFilledRectangle(x - thickness, y + gap, x + thickness, y + gap + size, drawColor, true);
                    GLUtils.drawFilledRectangle(x - gap - size, y - thickness, x - gap, y + thickness, drawColor, true);
                    GLUtils.drawFilledRectangle(x + gap, y - thickness, x + gap + size, y + thickness, drawColor, true);
                    break;
                }
                case 2: {
                    GLUtils.drawTorus(x, y, gap, gap + thickness, drawColor, true);
                    break;
                }
                case 3: {
                    GLUtils.drawLines(new float[] { x - size, y + size, x, y, x, y, x + size, y + size }, thickness, drawColor, true);
                    break;
                }
                case 4: {
                    // mode 4 reserved for Custom - handled above but keep for safety
                    drawCustomPattern(x, y, drawColor);
                    break;
                }
            }
        }

        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    /**
     * Draws the 5x5 custom pattern grid centered at the provided coordinates.
     */
    private void drawCustomPattern(int x, int y, int color) {
        int cellSize = this.customCellSize.getInt();
        int halfGrid = 2 * cellSize + cellSize / 2; // 5 cells wide = 5*cellSize
        // iterate 5x5
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 5; col++) {
                if (this.customPattern[row][col]) {
                    int dx = (col - 2) * cellSize;
                    int dy = (row - 2) * cellSize;
                    GLUtils.drawFilledRectangle(x + dx - cellSize/2, y + dy - cellSize/2,
                                                x + dx + cellSize/2, y + dy + cellSize/2,
                                                color, true);
                }
            }
        }
    }

    /**
     * Opens the simple editor screen that allows toggling the 5x5 cells.
     */
    // editor GUI is now embedded directly in module settings; helper method no longer needed
    public void openEditor() {
        // kept for compatibility but no-op
    }
}
