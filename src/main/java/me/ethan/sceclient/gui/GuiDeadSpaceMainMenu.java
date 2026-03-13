package me.ethan.sceclient.gui;

import me.ethan.sceclient.Client;
import me.ethan.sceclient.gui.utils.HolographicRenderer;
import me.ethan.sceclient.gui.utils.GuiUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * GuiDeadSpaceMainMenu
 *
 * Replaces the vanilla main menu with a Dead Space–style holographic UI.
 *
 * ┌─────────────────── LAYOUT ────────────────────────────────────────────┐
 * │                                                                        │
 * │   [BACKGROUND TEXTURE]                                                 │
 * │                                                                        │
 * │          ╔══════════════════════════════╗   ← main panel (tilted)     │
 * │          ║  sce CLIENT  1.8.9         ║                              │
 * │          ║  ────────────────────────    ║                              │
 * │          ║  > SINGLEPLAYER              ║                              │
 * │          ║    MULTIPLAYER               ║                              │
 * │          ║    OPTIONS                   ║                              │
 * │          ║    QUIT                      ║                              │
 * │          ╚══════════════════════════════╝                              │
 * └────────────────────────────────────────────────────────────────────────┘
 *
 * OpenGL matrix structure
 * ─────────────────────────────────────────────────────────────────────────
 *   glTranslatef(cx, cy, 0)       → move origin to panel centre
 *   glRotatef(tiltX, 1, 0, 0)    → X-axis tilt  (lean panel backward)
 *   glRotatef(tiltY, 0, 1, 0)    → Y-axis twist  (slight side lean)
 *   [draw panel centred at 0,0]
 *
 * Button hover is tracked via raw mouse position un-projected back into
 * panel-local space using the same tilt angles in reverse (approximate).
 */
public class GuiDeadSpaceMainMenu extends net.minecraft.client.gui.GuiScreen
        implements GuiYesNoCallback {

    // ── Geometry constants ────────────────────────────────────────────────
    private static final float PANEL_W    = 220f;
    private static final float PANEL_H    = 210f;
    private static final float TILT_X     = 20f;   // degrees X-axis lean
    private static final float TILT_Y     = -3f;   // degrees Y-axis twist
    private static final float FLOAT_AMP  = 4f;    // hover float amplitude (px)

    private static final float BTN_H      = 22f;
    private static final float BTN_PAD_X  = 16f;
    private static final float BTN_GAP    = 6f;

    // ── Menu button definitions ───────────────────────────────────────────
    private static final String[] BTN_LABELS = {
            "SINGLEPLAYER",
            "MULTIPLAYER",
            "OPTIONS",
            "QUIT"
    };

    /** Per-button animated hover value (0..1). */
    private final float[] hoverAnim = new float[BTN_LABELS.length];

    /** Tilt-corrected mouse position inside the panel (approximate). */
    private float localMouseX;
    private float localMouseY;

    // ── Fade-in ───────────────────────────────────────────────────────────
    private float fadeIn = 0f;

    @Override
    public void initGui() {
        // nothing to add — we draw everything manually
    }

    // ─────────────────────────────────────────────────────────────────────
    //  Rendering
    // ─────────────────────────────────────────────────────────────────────

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // ── fade-in counter ───────────────────────────────────────────────
        if (fadeIn < 1f) fadeIn = Math.min(1f, fadeIn + 0.025f);

        float cx = width  / 2f + 30f;   // pivot slightly right of centre
        float cy = height / 2f + 10f;

        // ── floating offset (hover animation) ────────────────────────────
        float floatOffset = (float) Math.sin(System.currentTimeMillis() / 1800.0 * Math.PI * 2)
                            * FLOAT_AMP;

        // ── approximate inverse-project mouse into panel-local coords ─────
        //  We approximate by un-applying the translation only (good enough
        //  for hit-testing at moderate tilt angles).
        localMouseX = mouseX - cx;
        localMouseY = mouseY - cy - floatOffset;

        // ── draw background texture ───────────────────────────────────────
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, fadeIn);
        mc.getTextureManager().bindTexture(Client.BACKGROUND);
        GuiUtils.drawModalRectWithCustomSizedTexture(0, 0, width, height, width, height, width, height);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();

        // ── draw holographic panel ────────────────────────────────────────
        HolographicRenderer.beginHolographicPanel(cx, cy, TILT_X, TILT_Y, floatOffset);
        GL11.glScalef(fadeIn, fadeIn, 1f);  // scale-in on open

        float hw = PANEL_W / 2f;
        float hh = PANEL_H / 2f;

        // outer glow ring (behind everything)
        float pulse = HolographicRenderer.pulse(2200f);
        int ringAlpha = (int) (0x18 + 0x18 * pulse);
        HolographicRenderer.drawQuadOutline(-hw - 12, -hh - 12, hw + 12, hh + 12,
                (ringAlpha << 24) | 0x0000E5FF);
        HolographicRenderer.drawQuadOutline(-hw - 6, -hh - 6, hw + 6, hh + 6,
                ((ringAlpha * 2) << 24) | 0x0000E5FF);

        // main panel body (background + borders + scanlines + chevrons)
        HolographicRenderer.drawPanel(-hw, -hh, hw, hh);

        // ── title area ────────────────────────────────────────────────────
        float titleY = -hh + 14f;
        HolographicRenderer.drawGlowText(fontRendererObj,
                "sce CLIENT",
                -hw + BTN_PAD_X, titleY,
                HolographicRenderer.COL_TEXT_TITLE, false);

        // version tag (smaller, dimmer)
        float verX = hw - BTN_PAD_X - fontRendererObj.getStringWidth("1.8.9") - 2;
        HolographicRenderer.drawGlowText(fontRendererObj, "1.8.9",
                verX, titleY + 2,
                HolographicRenderer.COL_CYAN_DIM, false);

        // horizontal divider under title
        HolographicRenderer.drawDivider(-hw + BTN_PAD_X, titleY + 14f, hw - BTN_PAD_X);

        // ── buttons ───────────────────────────────────────────────────────
        float btnW = PANEL_W - BTN_PAD_X * 2;
        float btnX1 = -hw + BTN_PAD_X;
        float btnX2 = btnX1 + btnW;
        float btnStartY = -hh + 42f;

        for (int i = 0; i < BTN_LABELS.length; i++) {
            float by1 = btnStartY + i * (BTN_H + BTN_GAP);
            float by2 = by1 + BTN_H;

            // update hover animation
            boolean hovered = isButtonHovered(btnX1, by1, btnX2, by2);
            hoverAnim[i] = lerp(hoverAnim[i], hovered ? 1f : 0f, 0.15f);

            // draw button background
            HolographicRenderer.drawButtonPanel(btnX1, by1, btnX2, by2, hoverAnim[i]);

            // cursor triangle (➤) before hovered item
            if (hoverAnim[i] > 0.05f) {
                int triAlpha = (int)(0xFF * hoverAnim[i]);
                float triX = btnX1 + 4f;
                float triY = by1 + BTN_H / 2f - 3f;
                drawTriangle(triX, triY, 5f, (triAlpha << 24) | 0x0000E5FF);
            }

            // label text
            float labelX = btnX1 + 14f;
            float labelY = by1 + (BTN_H - 8) / 2f;
            int textAlpha = (int)(0x99 + 0x66 * hoverAnim[i]);
            int textColor = (textAlpha << 24) | 0x00B0E8FF;
            HolographicRenderer.drawGlowText(fontRendererObj, BTN_LABELS[i],
                    labelX, labelY, textColor, false);
        }

        // ── copyright line ────────────────────────────────────────────────
        float copY = hh - 13f;
        HolographicRenderer.drawGlowText(fontRendererObj,
                "sce Client  \u00a77\u00a7o//  by ethan",
                -hw + BTN_PAD_X, copY,
                0x44007AA3, false);

        HolographicRenderer.endHolographicPanel();

        // ── vanilla button list (needed for key handling) ─────────────────
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    // ─────────────────────────────────────────────────────────────────────
    //  Input
    // ─────────────────────────────────────────────────────────────────────

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) return;

        float cx = width  / 2f + 30f;
        float cy = height / 2f + 10f;
        float floatOffset = (float) Math.sin(System.currentTimeMillis() / 1800.0 * Math.PI * 2) * FLOAT_AMP;

        localMouseX = mouseX - cx;
        localMouseY = mouseY - cy - floatOffset;

        float hw = PANEL_W / 2f;
        float hh = PANEL_H / 2f;
        float btnW = PANEL_W - BTN_PAD_X * 2;
        float btnX1 = -hw + BTN_PAD_X;
        float btnX2 = btnX1 + btnW;
        float btnStartY = -hh + 42f;

        for (int i = 0; i < BTN_LABELS.length; i++) {
            float by1 = btnStartY + i * (BTN_H + BTN_GAP);
            float by2 = by1 + BTN_H;
            if (isButtonHovered(btnX1, by1, btnX2, by2)) {
                actionPerformed(i);
                return;
            }
        }

        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    /** Routes button index to vanilla actions. */
    private void actionPerformed(int index) {
        switch (index) {
            case 0: mc.displayGuiScreen(new GuiSelectWorld(this)); break;
            case 1: mc.displayGuiScreen(new GuiCustomMultiplayer(this)); break;
            case 2: mc.displayGuiScreen(new GuiOptions(this, mc.gameSettings)); break;
            case 3: mc.shutdown(); break;
        }
    }

    @Override
    public void confirmClicked(boolean result, int id) {}

    @Override
    public boolean doesGuiPauseGame() { return false; }

    // ─────────────────────────────────────────────────────────────────────
    //  Helpers
    // ─────────────────────────────────────────────────────────────────────

    /** Hit-test using panel-local mouse coordinates. */
    private boolean isButtonHovered(float x1, float y1, float x2, float y2) {
        return localMouseX >= x1 && localMouseX <= x2
                && localMouseY >= y1 && localMouseY <= y2;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /**
     * Draws a right-pointing filled triangle (cursor indicator).
     * Origin is at the top-left corner of the bounding box.
     */
    private static void drawTriangle(float x, float y, float size, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8)  & 0xFF) / 255f;
        float b = ((argb)        & 0xFF) / 255f;

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glColor4f(r, g, b, a);
        GL11.glBegin(GL11.GL_TRIANGLES);
        GL11.glVertex2f(x,          y);
        GL11.glVertex2f(x,          y + size * 2f);
        GL11.glVertex2f(x + size,   y + size);
        GL11.glEnd();
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }
}
