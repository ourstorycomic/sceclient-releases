package me.ethan.sceclient.gui.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * HolographicRenderer — Dead Space style 3D holographic UI utilities.
 *
 * Coordinate system used by all draw methods:
 *   - Call beginHolographicPanel() to push + configure the GL matrix.
 *   - All draw calls inside operate in PANEL-LOCAL coordinates (0,0 = top-left).
 *   - Call endHolographicPanel() to restore state.
 *
 * Color palette  (ARGB):
 *   CYAN_BRIGHT   0xFF00E5FF
 *   CYAN_DIM      0x8000B4D4
 *   PANEL_BG      0x99000D1A
 *   BORDER        0xFF007AA3
 */
public final class HolographicRenderer {

    // ── Palette ──────────────────────────────────────────────────────────────
    public static final int COL_CYAN_BRIGHT = 0xFF00FFFF;  // pure bright cyan #00FFFF
    public static final int COL_CYAN_DIM    = 0x8000CCDD;
    public static final int COL_PANEL_BG    = 0xCC000810;  // very dark navy, more opaque
    public static final int COL_BORDER      = 0xFF009AAA;  // deep teal border
    public static final int COL_TEXT_TITLE  = 0xFF00FFFF;  // pure cyan
    public static final int COL_TEXT_BODY   = 0xCCAAEEFF;

    // ── Animation state ───────────────────────────────────────────────────────
    /** Returns a 0..1 pulsing value driven by real time, period = periodMs ms. */
    public static float pulse(float periodMs) {
        return (float)(Math.sin(System.currentTimeMillis() / periodMs * Math.PI * 2.0) * 0.5 + 0.5);
    }

    /** Returns a 0..1 sawtooth scan value (used for scanlines moving downward). */
    public static float scanOffset(float periodMs) {
        return (float)((System.currentTimeMillis() % (long) periodMs) / periodMs);
    }

    // ── Matrix helpers ────────────────────────────────────────────────────────

    /**
     * Pushes a GL matrix that tilts the rendering plane into 3-D Dead-Space
     * perspective, centred at (cx, cy) in screen space.
     *
     * @param cx          screen centre-X of the panel
     * @param cy          screen centre-Y of the panel
     * @param tiltXDeg    forward-tilt around X axis (try 18–25°)
     * @param tiltYDeg    side-tilt  around Y axis (try -4–4°)
     * @param floatOffset vertical float offset driven by pulse() for hover anim
     */
    public static void beginHolographicPanel(float cx, float cy,
                                              float tiltXDeg, float tiltYDeg,
                                              float floatOffset) {
        GlStateManager.pushMatrix();
        // Disable depth so 2D quads/text in this 3D matrix never Z-fight
        GlStateManager.disableDepth();
        GL11.glDepthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableAlpha();

        // Move origin to panel centre
        GL11.glTranslatef(cx, cy + floatOffset, 0f);

        // Apply Y tilt first (slight side lean)
        GL11.glRotatef(tiltYDeg, 0f, 1f, 0f);
        // Apply X tilt (the main Dead-Space "leaning back" effect)
        GL11.glRotatef(tiltXDeg, 1f, 0f, 0f);
    }

    /** Restores the GL matrix state set by beginHolographicPanel. */
    public static void endHolographicPanel() {
        GlStateManager.enableAlpha();
        GlStateManager.disableBlend();
        GL11.glDepthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.popMatrix();
    }

    // ── Panel drawing ─────────────────────────────────────────────────────────

    /**
     * Draws a full holographic panel:
     *   1. dark translucent background fill
     *   2. cyan gradient top/bottom border glow
     *   3. outer glow halo (multi-pass expanded quads)
     *   4. scanline overlay
     *   5. corner chevrons
     *
     * Panel is drawn centred at (0,0); pass left = -w/2, top = -h/2.
     */
    public static void drawPanel(float left, float top, float right, float bottom) {
        float w = right - left;
        float h = bottom - top;

        // 1 — dark background
        drawQuad(left, top, right, bottom, COL_PANEL_BG);

        // 2 — top edge bright line
        drawQuad(left, top, right, top + 1f, COL_CYAN_BRIGHT);
        // bottom edge
        drawQuad(left, bottom - 1f, right, bottom, 0x55007AA3);

        // 3 — outer glow (6 expanding passes, alpha decreases)
        for (int i = 1; i <= 6; i++) {
            float e = i * 1.8f;
            int alpha = (int)(0x22 * (1f - i / 7f));
            int color = (alpha << 24) | 0x0000FFFF;  // pure cyan glow
            drawQuadOutline(left - e, top - e, right + e, bottom + e, color);
        }

        // 4 — corner chevrons (no scanlines — avoids z-fighting with module text)
        float cs = 8f; // chevron size
        drawCornerChevron(left, top, cs, true,  true);
        drawCornerChevron(right, top, cs, false, true);
        drawCornerChevron(left, bottom, cs, true, false);
        drawCornerChevron(right, bottom, cs, false, false);
    }

    /**
     * Draws a thinner "button" panel with a hover highlight.
     * @param hoverFraction 0..1 interpolated highlight (driven by mouse proximity)
     */
    public static void drawButtonPanel(float left, float top, float right, float bottom,
                                        float hoverFraction) {
        // Base bg — blend between dim and bright based on hover
        int bgAlpha = (int)(0x55 + 0x55 * hoverFraction);
        drawQuad(left, top, right, bottom, (bgAlpha << 24) | 0x00111E30);

        // Side accent bar (left)
        int accentAlpha = (int)(0x88 + 0x77 * hoverFraction);
        drawQuad(left, top, left + 2f, bottom, (accentAlpha << 24) | 0x0000FFFF);

        // Top border
        drawQuad(left, top, right, top + 0.75f, COL_BORDER);

        // Hover gradient overlay
        if (hoverFraction > 0f) {
            int overlayAlpha = (int)(0x22 * hoverFraction);
            drawGradientQuad(left, top, right, bottom,
                    (overlayAlpha << 24) | 0x0000FFFF,
                    (0),
                    (overlayAlpha << 24) | 0x0000FFFF,
                    0);
        }

        // Corner chevrons (small)
        drawCornerChevron(left, top, 5f, true, true);
        drawCornerChevron(right, bottom, 5f, false, false);
    }

    // ── Text ──────────────────────────────────────────────────────────────────

    /**
     * Draws glowing holographic text.  Renders the string several times with
     * decreasing alpha and increasing offset to simulate a glow bloom.
     */
    public static void drawGlowText(FontRenderer fr, String text,
                                     float x, float y, int textColor,
                                     boolean shadow) {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        // Glow passes — draw expanded versions with low alpha
        int baseA = (textColor >>> 24) & 0xFF;
        for (int i = 3; i >= 1; i--) {
            int glowAlpha = (int)(baseA * 0.12f * (4 - i) / 3f);
            int glowColor  = (glowAlpha << 24) | (textColor & 0x00FFFFFF);
            for (int dx = -i; dx <= i; dx++) {
                for (int dy = -i; dy <= i; dy++) {
                    if (dx == 0 && dy == 0) continue;
                    fr.drawString(text, x + dx, y + dy, glowColor, false);
                }
            }
        }

        // Main text
        fr.drawString(text, x, y, textColor, shadow);
        GlStateManager.disableBlend();
    }

    // ── Primitives ────────────────────────────────────────────────────────────

    /** Fills a quad with a flat ARGB colour. */
    public static void drawQuad(float x1, float y1, float x2, float y2, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8)  & 0xFF) / 255f;
        float b = ((argb)        & 0xFF) / 255f;

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glColor4f(r, g, b, a);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(x1, y1);
        GL11.glVertex2f(x2, y1);
        GL11.glVertex2f(x2, y2);
        GL11.glVertex2f(x1, y2);
        GL11.glEnd();
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
    }

    /** Draws the outline (4 thin quads) of a rectangle. */
    public static void drawQuadOutline(float x1, float y1, float x2, float y2, int argb) {
        drawQuad(x1, y1, x2, y1 + 0.5f, argb); // top
        drawQuad(x1, y2 - 0.5f, x2, y2, argb); // bottom
        drawQuad(x1, y1, x1 + 0.5f, y2, argb); // left
        drawQuad(x2 - 0.5f, y1, x2, y2, argb); // right
    }

    /** Four-corner gradient quad (ARGB, each corner). */
    public static void drawGradientQuad(float x1, float y1, float x2, float y2,
                                          int cTL, int cTR, int cBL, int cBR) {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);

        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(x1, y1, 0).color((cTL>>16)&0xFF,(cTL>>8)&0xFF,cTL&0xFF,(cTL>>>24)&0xFF).endVertex();
        wr.pos(x2, y1, 0).color((cTR>>16)&0xFF,(cTR>>8)&0xFF,cTR&0xFF,(cTR>>>24)&0xFF).endVertex();
        wr.pos(x2, y2, 0).color((cBR>>16)&0xFF,(cBR>>8)&0xFF,cBR&0xFF,(cBR>>>24)&0xFF).endVertex();
        wr.pos(x1, y2, 0).color((cBL>>16)&0xFF,(cBL>>8)&0xFF,cBL&0xFF,(cBL>>>24)&0xFF).endVertex();
        tess.draw();

        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
    }

    /**
     * Draws horizontally moving scanlines inside a rect area.
     * Each scanline is a 1px tall strip rendered every 3px.
     */
    public static void drawScanlines(float x1, float y1, float x2, float y2, int lineColor) {
        float scan = scanOffset(3000f);   // full cycle 3 s
        float offset = scan * 3f;         // shift by up to 3 px
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        float a = ((lineColor >>> 24) & 0xFF) / 255f;
        float r = ((lineColor >>> 16) & 0xFF) / 255f;
        float g = ((lineColor >>> 8)  & 0xFF) / 255f;
        float b = ((lineColor)        & 0xFF) / 255f;

        GL11.glColor4f(r, g, b, a);
        GL11.glBegin(GL11.GL_LINES);
        for (float y = y1 - offset; y < y2; y += 3f) {
            if (y < y1) continue;
            GL11.glVertex2f(x1, y);
            GL11.glVertex2f(x2, y);
        }
        GL11.glEnd();
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    /**
     * Draws a corner chevron ("L" shape) bracket at the given corner.
     * @param cornerX / cornerY  corner position in panel-local space
     * @param size               arm length in pixels
     * @param leftSide           true = left edge, false = right edge
     * @param topSide            true = top edge, false = bottom edge
     */
    public static void drawCornerChevron(float cornerX, float cornerY, float size,
                                          boolean leftSide, boolean topSide) {
        float hSign = leftSide ? 1f : -1f;   // horizontal direction toward centre
        float vSign = topSide  ? 1f : -1f;   // vertical direction toward centre

        // Horizontal arm
        drawQuad(cornerX, cornerY, cornerX + hSign * size, cornerY + vSign * 1.5f, COL_CYAN_BRIGHT);
        // Vertical arm
        drawQuad(cornerX, cornerY, cornerX + hSign * 1.5f, cornerY + vSign * size, COL_CYAN_BRIGHT);
    }

    // ── Divider ───────────────────────────────────────────────────────────────

    /** Horizontal gradient divider line (bright centre, fades to transparent). */
    public static void drawDivider(float x1, float y, float x2) {
        float cx = (x1 + x2) / 2f;
        drawGradientQuad(x1, y, cx,  y + 1f, 0x00007AA3, COL_CYAN_BRIGHT, 0x00007AA3, COL_CYAN_BRIGHT);
        drawGradientQuad(cx,  y, x2, y + 1f, COL_CYAN_BRIGHT, 0x00007AA3, COL_CYAN_BRIGHT, 0x00007AA3);
    }

    private HolographicRenderer() {}
}
