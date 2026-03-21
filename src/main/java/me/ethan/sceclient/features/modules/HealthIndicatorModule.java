package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

public class HealthIndicatorModule extends Module {
    public static HealthIndicatorModule INSTANCE;

    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");

    /** 0 = NUMBER, 1 = PERCENTAGE, 2 = HEARTS, 3 = BLOCKS */
    public final Setting mode;
    public final Setting size;
    public final Setting showBackground;
    public final Setting scoreboardBypass;
    public final Setting textColor;

    public HealthIndicatorModule() {
        super("Health Indicator", Category.COMBAT);
        new Setting(this, "Display");
        this.mode           = new Setting(this, "Mode").setDefault(0).setRange("Number", "Percentage", "Hearts", "Blocks");
        this.size           = new Setting(this, "Size").setDefault(1.0f).setRange(0.5f, 2.0f, 0.1f);
        this.showBackground = new Setting(this, "Background").setDefault(true);
        this.textColor      = new Setting(this, "Text Color").setDefault(new Color(255, 255, 255).getRGB(), 0);
        new Setting(this, "Compatibility");
        this.scoreboardBypass = new Setting(this, "Scoreboard Bypass").setDefault(true);
        HealthIndicatorModule.INSTANCE = this;
    }

    /**
     * Kept so MixinGuiIngame.renderHealthIndicator still compiles â€” health is now
     * drawn in 3D by renderHealth3D() called from MixinRenderPlayer.
     */
    public void onRenderOverlay(ScaledResolution sr) { /* health is now rendered in 3D */ }

    // â”€â”€ 3-D billboard health rendering â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    /**
     * Draws the health bar in 3-D world space as a billboard (always faces camera,
     * fixed angular size regardless of distance â€” exactly like vanilla name tags).
     *
     * Called from MixinRenderPlayer at RETURN of doRender, while the entity's GL
     * matrix has already been restored.  x/y/z are the entity's camera-relative
     * world coordinates (same args doRender received).
     */
    public void renderHealth3D(Minecraft mc, EntityPlayer player,
                                double x, double y, double z,
                                float hp, float maxHp, float absorb,
                                RenderManager renderManager) {
        int modeIdx = mode.getInt();
        float s     = size.getFloat();
        // f2 = world-units per pixel (same constant as vanilla nametags Ã— size setting)
        float f2    = 0.016666668f * 1.6f * s;

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + player.height + 1.3f, z);
        GL11.glNormal3f(0.0f, 1.0f, 0.0f);
        GlStateManager.rotate(-renderManager.playerViewY, 0.0f, 1.0f, 0.0f);
        GlStateManager.rotate( renderManager.playerViewX, 1.0f, 0.0f, 0.0f);
        GlStateManager.scale(-f2, -f2, f2);
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        boolean showBg = showBackground.getBoolean();
        int bgColor    = 0x70000000;

        if (modeIdx == 2) {
            // â”€â”€ Hearts â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
            int maxHearts = Math.max(1, (int) Math.ceil(maxHp / 2f));
            int absHearts = (int) Math.ceil(absorb / 2f);
            int totalW    = (maxHearts + absHearts) * 9;
            int lx        = -totalW / 2;

            if (showBg) Gui.drawRect(lx - 2, -2, lx + totalW + 2, 11, bgColor);
            drawHearts3D(mc, lx, 0, hp, maxHp, absorb);

        } else if (modeIdx == 3) {
            // â”€â”€ Blocks â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
            int blocks = 10, blockW = 7, blockH = 7, gap = 1;
            int totalW = blocks * (blockW + gap) - gap;
            int lx     = -totalW / 2;
            float frac = Math.max(0, Math.min(1, hp / maxHp));
            int filled = Math.round(frac * blocks);
            int fillColor = frac > 0.6f ? 0xFFFFFFFF : (frac > 0.3f ? 0xFFFFAA00 : 0xFFFF3333);

            if (showBg) Gui.drawRect(lx - 2, -2, lx + totalW + 2, blockH + 2, bgColor);
            for (int i = 0; i < blocks; i++) {
                int bx = lx + i * (blockW + gap);
                Gui.drawRect(bx, 0, bx + blockW, blockH, i < filled ? fillColor : 0x80404040);
            }

        } else {
            // â”€â”€ Number / Percentage â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
            String text = modeIdx == 1
                    ? String.format("%.0f%%", (hp / maxHp) * 100f)
                    : String.format("%.1f \u2764", hp);
            int textW = mc.fontRendererObj.getStringWidth(text);
            int lx    = -textW / 2;
            int color = textColor.getColor();

            if (showBg) Gui.drawRect(lx - 2, -1, lx + textW + 2, mc.fontRendererObj.FONT_HEIGHT + 1, bgColor);
            mc.fontRendererObj.drawStringWithShadow(text, lx, 0, color);
        }

        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    // â”€â”€ Heart texture rendering (3-D billboard context) â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private void drawHearts3D(Minecraft mc, int sx, int sy,
                               float health, float maxHealth, float absorb) {
        int maxHearts = Math.max(1, (int) Math.ceil(maxHealth / 2f));
        int absHearts = (int) Math.ceil(absorb / 2f);
        int curHp     = Math.round(health);
        int absHp     = Math.round(absorb);

        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
        mc.getTextureManager().bindTexture(ICONS);
        Gui gui = mc.ingameGUI;

        // Empty containers
        for (int i = 0; i < maxHearts; i++)
            gui.drawTexturedModalRect(sx + i * 9, sy, 16, 0, 9, 9);
        // Filled red hearts
        for (int i = 0; i < maxHearts; i++) {
            int hp2 = curHp - i * 2;
            if (hp2 >= 2)      gui.drawTexturedModalRect(sx + i * 9, sy, 52, 0, 9, 9);
            else if (hp2 == 1) gui.drawTexturedModalRect(sx + i * 9, sy, 61, 0, 9, 9);
        }
        // Absorption hearts (golden tint)
        if (absHearts > 0) {
            GlStateManager.color(1f, 0.85f, 0f, 1f);
            for (int i = 0; i < absHearts; i++)
                gui.drawTexturedModalRect(sx + (maxHearts + i) * 9, sy, 16, 0, 9, 9);
            for (int i = 0; i < absHearts; i++) {
                int hp2 = absHp - i * 2;
                if (hp2 >= 2)      gui.drawTexturedModalRect(sx + (maxHearts + i) * 9, sy, 52, 0, 9, 9);
                else if (hp2 == 1) gui.drawTexturedModalRect(sx + (maxHearts + i) * 9, sy, 61, 0, 9, 9);
            }
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    // â”€â”€ Health resolution (scoreboard bypass) â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    /**
     * Returns the best available health value for a player.
     * Priority: "health" criteria â†’ below-name slot (slot 2) â†’ sidebar (slot 1)
     * â†’ any plausible objective â†’ entity.getHealth() fallback.
     */
    public float resolveHealth(EntityPlayer player) {
        if (!scoreboardBypass.getBoolean()) return player.getHealth();

        Minecraft  mc      = Minecraft.getMinecraft();
        Scoreboard board   = mc.theWorld.getScoreboard();
        String     name    = player.getName();
        float      maxHp   = player.getMaxHealth();
        float      spoofed = player.getHealth();

        for (ScoreObjective obj : board.getScoreObjectives()) {
            if ("health".equals(obj.getCriteria().getName())
                    && board.entityHasObjective(name, obj)) {
                float val = board.getValueFromObjective(name, obj).getScorePoints();
                if (val > 0f && val <= maxHp) return val;
            }
        }

        ScoreObjective belowName = board.getObjectiveInDisplaySlot(2);
        if (belowName != null && board.entityHasObjective(name, belowName)) {
            float val = board.getValueFromObjective(name, belowName).getScorePoints();
            if (val > 0f && val <= maxHp) return val;
        }

        ScoreObjective sidebar = board.getObjectiveInDisplaySlot(1);
        if (sidebar != null && board.entityHasObjective(name, sidebar)) {
            float val = board.getValueFromObjective(name, sidebar).getScorePoints();
            if (val > 0f && val <= maxHp && val != spoofed) return val;
        }

        for (ScoreObjective obj : board.getScoreObjectives()) {
            if (board.entityHasObjective(name, obj)) {
                float val = board.getValueFromObjective(name, obj).getScorePoints();
                if (val > 1f && val <= maxHp && val != spoofed) return val;
            }
        }

        return spoofed;
    }
}
