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
        this.mode           = new Setting(this, "Mode").setDefault(0).setRange("Number", "Percentage", "Hearts", "Blocks", "Heartbeat");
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
        // Only Admins can see health through blocks or for invisible players
        boolean isAdmin = me.ethan.sceclient.utils.RoleManager.INSTANCE.isLocalAdmin();
        if (player.isInvisible() && !isAdmin) return;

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

        if (isAdmin) {
            GlStateManager.depthMask(false);
            GlStateManager.disableDepth();
        } else {
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
        }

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

        } else if (modeIdx == 4) {
            // â”€â”€ Heartbeat (EKG) â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
            int width = 70, height = 20;
            int lx = -width / 2;
            float healthPct = Math.max(0, Math.min(1, hp / maxHp));
            
            if (showBg) Gui.drawRect(lx - 2, -10, lx + width + 2, height - 10, bgColor);
            drawHeartbeat3D(mc, lx, 0, width, height, healthPct, player);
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
    private void drawHeartbeat3D(Minecraft mc, int x, int y, int width, int height, float healthPct, EntityPlayer player) {
        long time = System.currentTimeMillis();
        
        // RE Style: Slower heartbeat at low health (1500ms at near death, 600ms at full health)
        long pulsePeriod = (long) (1500 - 900 * healthPct);
        double phase = (time % pulsePeriod) / (double) pulsePeriod;
        
        // Color transition: 1.0 (Green) -> 0.5 (Yellow) -> 0.2 (Red)
        int color;
        if (healthPct >= 0.5f) {
            float f = (healthPct - 0.5f) * 2.0f;
            color = mixColors(0xFFF0F000, 0xFF00FF44, f); // RE Neon Green
        } else if (healthPct >= 0.2f) {
            float f = (healthPct - 0.2f) / 0.3f;
            color = mixColors(0xFFFF0000, 0xFFF0F000, f);
        } else {
            color = 0xFFFF0000;
        }

        GlStateManager.disableTexture2D();
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GlStateManager.enableBlend();
        
        // Draw RE Background Grid (Dark horizontal lines) - ONLY if background is enabled
        if (mc.theWorld != null && HealthIndicatorModule.INSTANCE.showBackground.getBoolean()) {
            GL11.glLineWidth(1.0f);
            GL11.glBegin(GL11.GL_LINES);
            GlStateManager.color(0.0f, 0.3f, 0.0f, 0.3f); // Very subtle dark green
            for (int i = -10; i <= 10; i += 4) {
                 GL11.glVertex2f(x, y + i);
                 GL11.glVertex2f(x + width, y + i);
            }
            GL11.glEnd();
        }

        // Detect hit for strong fluctuation
        // player.hurtTime > 0 indicates recent damage
        float hitIntensity = player.hurtTime > 0 ? (player.hurtTime / 10f) : 0f;

        // Draw Line with Glow (draw twice, thick then thin)
        float r = (color >> 16 & 255) / 255f;
        float g = (color >> 8 & 255) / 255f;
        float b = (color & 255) / 255f;
        
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0) {
                GL11.glLineWidth(3.0f);
                GlStateManager.color(r, g, b, 0.3f); // Glow
            } else {
                GL11.glLineWidth(1.2f);
                GlStateManager.color(r, g, b, 1.0f); // Core
            }
            
            GL11.glBegin(GL11.GL_LINE_STRIP);
            for (int i = 0; i <= width; i++) {
                double scroll = (time / 15.0) % width;
                double localT = (i + scroll) % width;
                double t = localT / (double) width; 
                
                float waveY = 0;
                
                // Add "noise" based on hit intensity
                if (hitIntensity > 0) {
                    waveY += (float) (Math.sin(time * 0.1 + i) * hitIntensity * 5.0);
                }

                // EKG waveform components (refined for more "medical" look)
                waveY += expBump(t, 0.15, 0.002, 1.5); // P
                
                double pulseMult = 1.0 + 0.5 * Math.exp(-Math.pow(phase - 0.27, 2) / 0.01);
                if (hitIntensity > 0.5) pulseMult *= (1.0 + hitIntensity);

                waveY -= expBump(t, 0.25, 0.0005, 8.0 * pulseMult); // Q
                waveY += expBump(t, 0.27, 0.0008, 18.0 * pulseMult); // R
                waveY -= expBump(t, 0.29, 0.0005, 6.0 * pulseMult); // S
                
                waveY += expBump(t, 0.45, 0.01, 3.0); // T
                
                // Clamp waveY to prevent overflowing background rectangle (-9 to 9)
                waveY = Math.max(-9.0f, Math.min(9.0f, waveY));
                
                GL11.glVertex2f(x + i, y + waveY);
            }
            GL11.glEnd();
        }
        
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f); // Re-sync color state correctly
    }

    private float expBump(double t, double center, double sigma2, double amplitude) {
        return (float) (amplitude * Math.exp(-Math.pow(t - center, 2) / sigma2));
    }

    private int mixColors(int c1, int c2, float ratio) {
        int r1 = (c1 >> 16) & 0xff, g1 = (c1 >> 8) & 0xff, b1 = c1 & 0xff;
        int r2 = (c2 >> 16) & 0xff, g2 = (c2 >> 8) & 0xff, b2 = c2 & 0xff;
        int r = (int) (r1 + (r2 - r1) * ratio);
        int g = (int) (g1 + (g2 - g1) * ratio);
        int b = (int) (b1 + (b2 - b1) * ratio);
        return (0xff << 24) | (r << 16) | (g << 8) | b;
    }

    public float resolveHealth(EntityPlayer player) {
        if (!scoreboardBypass.getBoolean()) return player.getHealth();

        Minecraft  mc      = Minecraft.getMinecraft();
        if (mc.theWorld == null) return player.getHealth(); // Fix NPE on Main Menu
        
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
