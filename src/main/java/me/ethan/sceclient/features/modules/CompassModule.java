package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

/**
 * CompassModule
 * =============
 * Fortnite / Lunar-style horizontal compass HUD bar.
 *
 * <ul>
 *   <li>Shows ±90° of compass centred on the player's facing direction.</li>
 *   <li>Cardinal (N/E/S/W) labels + intercardinal tick marks.</li>
 *   <li>A bright accent triangle always points to the current bearing.</li>
 *   <li>Left and right edges fade out with an alpha gradient.</li>
 * </ul>
 *
 * Draggable via the HUD Editor like every other IModuleRenderer.
 */
public class CompassModule extends IModuleRenderer {

    public static CompassModule INSTANCE;

    // ── Settings ─────────────────────────────────────────────────────────────
    public final Setting barWidth;
    public final Setting barHeight;
    public final Setting accentColor;
    public final Setting showDegrees;

    public CompassModule() {
        super("Compass");
        INSTANCE = this;

        new Setting(this, "Compass Options");
        this.barWidth    = new Setting(this, "Bar Width").setDefault(240).setRange(120, 480, 20);
        this.barHeight   = new Setting(this, "Bar Height").setDefault(20).setRange(14, 32, 2);
        this.accentColor = new Setting(this, "Accent Color")
                               .setDefault(new Color(255, 80, 80).getRGB(), 0);
        this.showDegrees = new Setting(this, "Show Degrees").setDefault(true);
    }

    @Override public int getWidth()  { return barWidth.getInt(); }
    @Override public int getHeight() { return barHeight.getInt() + 16; }

    // ── Main render ───────────────────────────────────────────────────────────

    @Override
    public void render(float ox, float oy) {
        if (mc.thePlayer == null) return;

        float W    = barWidth.getInt();
        float H    = barHeight.getInt();
        float midX = ox + W / 2.0f;

        // Convert MC yaw → compass bearing (0=N, 90=E, 180=S, 270=W)
        float yaw     = ((mc.thePlayer.rotationYaw % 360f) + 360f) % 360f;
        int   bearing = (int)(((yaw + 180f) % 360f + 360f) % 360f);  // 0–359

        int accent = accentColor.getColor();
        float aR = ((accent >> 16) & 0xFF) / 255.0f;
        float aG = ((accent >> 8)  & 0xFF) / 255.0f;
        float aB = ((accent)       & 0xFF) / 255.0f;

        float pxPerDeg = W / 180.0f;  // ±90° visible → W pixels total

        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

        // ── Background bar ────────────────────────────────────────────────────
        GL11.glColor4f(0.0f, 0.0f, 0.0f, 0.65f);
        fillRect(ox, oy, ox + W, oy + H);

        // ── Tick marks + Cardinal labels ──────────────────────────────────────
        for (int degOff = -90; degOff <= 90; degOff++) {
            int wb = ((bearing + degOff) % 360 + 360) % 360;  // 0–359

            boolean isCardinal       = (wb % 90 == 0);
            boolean isIntercardinal  = (wb % 45 == 0);
            boolean isMajor          = (wb % 15 == 0);
            boolean isMinor          = (wb %  5 == 0);

            if (!isCardinal && !isIntercardinal && !isMajor && !isMinor) continue;

            float sx = midX + degOff * pxPerDeg;
            // Edge fade: full alpha at center, 30% at ±90°
            float edgeFade = 1.0f - Math.abs((float) degOff) / 90.0f * 0.70f;

            float tickH, tickAlpha, tickR, tickG, tickB;
            if (isCardinal) {
                tickH = H * 0.75f; tickAlpha = 0.95f * edgeFade;
                tickR = 1.0f; tickG = 1.0f; tickB = 1.0f;
            } else if (isIntercardinal) {
                tickH = H * 0.55f; tickAlpha = 0.70f * edgeFade;
                tickR = 0.8f; tickG = 0.8f; tickB = 0.8f;
            } else if (isMajor) {
                tickH = H * 0.35f; tickAlpha = 0.45f * edgeFade;
                tickR = 0.6f; tickG = 0.6f; tickB = 0.6f;
            } else {
                tickH = H * 0.22f; tickAlpha = 0.25f * edgeFade;
                tickR = 0.45f; tickG = 0.45f; tickB = 0.45f;
            }

            GL11.glColor4f(tickR, tickG, tickB, tickAlpha);
            GL11.glLineWidth(isCardinal ? 1.5f : 0.8f);
            GL11.glBegin(GL11.GL_LINES);
            GL11.glVertex2f(sx, oy + H - tickH);
            GL11.glVertex2f(sx, oy + H);
            GL11.glEnd();

            // Cardinal label (N red, others white)
            if (isCardinal) {
                String lbl = cardinalLabel(wb);
                boolean isN = lbl.equals("N");
                GlStateManager.enableTexture2D();
                int labelColor = 0xFF000000
                    | ((int)((isN ? aR : 1.0f) * 255) << 16)
                    | ((int)((isN ? aG : 1.0f) * 255) <<  8)
                    | ((int)((isN ? aB : 1.0f) * 255));
                mc.fontRendererObj.drawString(
                    lbl,
                    sx - mc.fontRendererObj.getStringWidth(lbl) / 2.0f,
                    oy + 2f,
                    labelColor, false);
                GlStateManager.disableTexture2D();
            }
        }

        // ── Centre triangle (accent pointer) ─────────────────────────────────
        GL11.glColor4f(aR, aG, aB, 1.0f);
        GL11.glBegin(GL11.GL_TRIANGLES);
        GL11.glVertex2f(midX - 4.5f, oy + H + 2f);
        GL11.glVertex2f(midX + 4.5f, oy + H + 2f);
        GL11.glVertex2f(midX,        oy + H + 8f);
        GL11.glEnd();

        // ── Centre indicator line on the bar ─────────────────────────────────
        GL11.glColor4f(aR, aG, aB, 0.85f);
        GL11.glLineWidth(1.5f);
        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex2f(midX, oy);
        GL11.glVertex2f(midX, oy + H);
        GL11.glEnd();

        // ── Degree text ───────────────────────────────────────────────────────
        if (showDegrees.getBoolean()) {
            String degStr = bearing + "°";
            GlStateManager.enableTexture2D();
            mc.fontRendererObj.drawString(
                degStr,
                midX - mc.fontRendererObj.getStringWidth(degStr) / 2.0f,
                oy + H + 9f,
                accent | 0xFF000000, true);
            GlStateManager.disableTexture2D();
        }

        // ── Left / right fade-out gradient ────────────────────────────────────
        GlStateManager.disableTexture2D();
        fadeGradient(ox,          oy, ox + 30f, oy + H, true);   // left
        fadeGradient(ox + W - 30f, oy, ox + W,  oy + H, false);  // right

        // ── Restore ───────────────────────────────────────────────────────────
        GL11.glLineWidth(1f);
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static String cardinalLabel(int wb) {
        switch (wb) {
            case   0: return "N";
            case  90: return "E";
            case 180: return "S";
            case 270: return "W";
            default:  return "";
        }
    }

    private static void fillRect(float x1, float y1, float x2, float y2) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(x1, y1); GL11.glVertex2f(x2, y1);
        GL11.glVertex2f(x2, y2); GL11.glVertex2f(x1, y2);
        GL11.glEnd();
    }

    /** Horizontal fade: one edge solid black, other edge transparent. */
    private static void fadeGradient(float x1, float y1, float x2, float y2,
                                      boolean solidOnLeft) {
        float a0 = solidOnLeft ? 0.65f : 0.0f;
        float a1 = solidOnLeft ? 0.0f  : 0.65f;
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glColor4f(0f, 0f, 0f, a0); GL11.glVertex2f(x1, y1);
        GL11.glColor4f(0f, 0f, 0f, a1); GL11.glVertex2f(x2, y1);
        GL11.glColor4f(0f, 0f, 0f, a1); GL11.glVertex2f(x2, y2);
        GL11.glColor4f(0f, 0f, 0f, a0); GL11.glVertex2f(x1, y2);
        GL11.glEnd();
    }
}
