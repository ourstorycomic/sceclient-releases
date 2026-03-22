package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.config.utils.AnchorPoint;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.gui.settings.GuiHUDEditor;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.utils.Setting;
import java.awt.Color;

/**
 * Scoreboard sidebar customisation.
 * Extends IModuleRenderer so it appears in the HUD Editor and can be
 * dragged freely, just like FPS / CPS modules.
 *
 * Settings:
 *  • Hide Sidebar   – cancel the entire renderScoreboard call.
 *  • Hide Background – suppress the dark rect behind each entry / the title.
 *  • Hide Numbers   – suppress the score integers (keep player names).
 *  • BG Color       – override the background rect colour (respects alpha).
 *  • Scale          – render the sidebar at a custom scale.
 */
public class ScoreboardModule extends IModuleRenderer {
    public static ScoreboardModule INSTANCE;

    public final Setting hideSidebar;
    public final Setting hideBackground;
    public final Setting hideNumbers;
    public final Setting backgroundColor;
    public final Setting scale;

    // Placeholder size shown in the HUD editor.
    private static final int SB_W = 130;
    private static final int SB_H = 100;

    public ScoreboardModule() {
        super("Scoreboard");
        new Setting(this, "Sidebar");
        this.hideSidebar    = new Setting(this, "Hide Sidebar")   .setDefault(false);
        this.hideBackground = new Setting(this, "Hide Background") .setDefault(false);
        this.hideNumbers    = new Setting(this, "Hide Numbers")    .setDefault(false);
        new Setting(this, "Colors");
        this.backgroundColor = new Setting(this, "BG Color")
                .setDefault(new Color(0, 0, 0, 100).getRGB(), 0);
        new Setting(this, "Size");
        this.scale = new Setting(this, "Scale").setDefault(1.0f).setRange(0.5f, 2.0f, 0.05f);
        // Default: CENTER_RIGHT, matching vanilla scoreboard position.
        // actualX = scaledWidth - 1 (vanilla rightX), actualY = scaledHeight/2 + 45
        // (45 ≈ totalH/3 for a typical 15-entry scoreboard with font-height 9).
        ModuleConfig.INSTANCE.setPosition(this, AnchorPoint.CENTER_RIGHT, -1f, 45f);
        ScoreboardModule.INSTANCE = this;
    }

    @Override public int getWidth()  { return SB_W; }
    @Override public int getHeight() { return SB_H; }

    @Override
    public void render(float x, float y) {
        if (!(mc.currentScreen instanceof GuiHUDEditor)) return;
        GLRectUtils.drawRect(x, y, x + SB_W, y + SB_H, new Color(0, 0, 0, 80).getRGB());
        mc.fontRendererObj.drawStringWithShadow("Scoreboard", x + 4, y + SB_H / 2f - 4, 0xFFFFFFFF);
    }
}
