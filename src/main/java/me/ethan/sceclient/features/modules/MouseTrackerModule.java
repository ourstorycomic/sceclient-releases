package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.Client;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.ArrayDeque;

/**
 * Mouse Tracker – HUD pad showing real-time mouse movement as a moving ring
 * with a fading trail.  Idle = small centre dot.
 *
 * Visual style: cut-corner sci-fi panel (bottom-right corner notched) with a
 * two-tone glowing border, consistent with the rest of sce Client's HUD.
 *
 * Delta source:
 *   mc.mouseHelper.deltaX/Y is set by mouseXYChange() every game loop frame
 *   regardless of whether a GUI is open, so we always read it directly.
 *   A null-guard covers the brief window before the first world load.
 */
public class MouseTrackerModule extends IModuleRenderer {
    public static MouseTrackerModule INSTANCE;

    // settings
    public final Setting padWidth;
    public final Setting padHeight;
    public final Setting sensitivity;
    public final Setting returnSpeed;
    public final Setting ringRadius;
    public final Setting trailLength;
    public final Setting padColor;
    public final Setting ringColor;
    public final Setting showCPS;
    public final Setting flipX;
    public final Setting flipY;

    // state
    private float dotX;
    private float dotY;
    private float currentRadius = 0f;
    private float lastAnchorX   = Float.MIN_VALUE;
    private float lastAnchorY   = Float.MIN_VALUE;
    private final ArrayDeque trail = new ArrayDeque();

    private static final int SEGMENTS = 24;
    /** Size of the diagonal notch cut from the bottom-right corner (pixels). */
    private static final float NOTCH = 14f;

    public MouseTrackerModule() {
        super("Mouse Tracker", 16);
        new Setting(this, "Pad");
        this.padWidth   = new Setting(this, "Pad Width")
                .setDefault(90).setRange(40, 180, 2);
        this.padHeight  = new Setting(this, "Pad Height")
                .setDefault(50).setRange(20, 120, 2);
        new Setting(this, "Ring");
        this.ringRadius  = new Setting(this, "Ring Radius")
                .setDefault(7).setRange(3, 20, 1);
        this.trailLength = new Setting(this, "Trail Length")
                .setDefault(20).setRange(5, 60, 1);
        new Setting(this, "Colors");
        this.padColor   = new Setting(this, "Background")
                .setDefault(new Color(0, 0, 0, 130).getRGB(), 0);
        this.ringColor  = new Setting(this, "Ring")
                .setDefault(new Color(255, 255, 255, 220).getRGB(), 0);
        new Setting(this, "Options");
        this.sensitivity = new Setting(this, "Sensitivity")
                .setDefault(0.4f).setRange(0.1f, 3.0f, 0.1f);
        this.returnSpeed = new Setting(this, "Return Speed")
                .setDefault(0.10f).setRange(0.02f, 0.40f, 0.02f);
        this.showCPS     = new Setting(this, "Show CPS").setDefault(true);
        this.flipX       = new Setting(this, "Flip Horizontal").setDefault(false);
        this.flipY       = new Setting(this, "Flip Vertical")  .setDefault(false);

        MouseTrackerModule.INSTANCE = this;

        dotX = padWidth.getInt()  / 2f;
        dotY = padHeight.getInt() / 2f;
    }

    @Override public int getWidth()  { return padWidth.getInt()  + 2; }
    @Override public int getHeight() {
        return padHeight.getInt() + 2 + (showCPS.getBoolean() ? 12 : 0);
    }

    // ── helpers ────────────────────────────────────────────────────────────

    /** Extract normalised RGBA components from a packed int colour. */
    private static float[] rgba(int c) {
        return new float[]{
            ((c >>> 16) & 0xFF) / 255f,
            ((c >>>  8) & 0xFF) / 255f,
            ((c       ) & 0xFF) / 255f,
            ((c >>> 24) & 0xFF) / 255f
        };
    }

    /**
     * Draw a filled polygon with ONE cut corner (bottom-right notch).
     * Vertices in counter-clockwise order:
     *   TL → TR → (BR_top) → (BR_left) → BL → TL
     */
    private static void drawCutCornerFill(float x1, float y1, float x2, float y2,
                                          float notch, float[] col) {
        GL11.glBegin(GL11.GL_POLYGON);
        GL11.glColor4f(col[0], col[1], col[2], col[3]);
        GL11.glVertex2f(x1,          y1);
        GL11.glVertex2f(x2,          y1);
        GL11.glVertex2f(x2,          y2 - notch);
        GL11.glVertex2f(x2 - notch,  y2);
        GL11.glVertex2f(x1,          y2);
        GL11.glEnd();
    }

    /**
     * Draw the outline of the same cut-corner shape as a thin line loop.
     * Supports two alpha multipliers so callers can fake a "glow" by drawing
     * the border twice (once wider, dimmer; once narrow, brighter).
     */
    private static void drawCutCornerBorder(float x1, float y1, float x2, float y2,
                                            float notch, float[] col, float alphaMul) {
        GL11.glBegin(GL11.GL_LINE_LOOP);
        GL11.glColor4f(col[0], col[1], col[2], col[3] * alphaMul);
        GL11.glVertex2f(x1,          y1);
        GL11.glVertex2f(x2,          y1);
        GL11.glVertex2f(x2,          y2 - notch);
        GL11.glVertex2f(x2 - notch,  y2);
        GL11.glVertex2f(x1,          y2);
        GL11.glEnd();
    }

    // ── render ─────────────────────────────────────────────────────────────

    @Override
    public void render(final float anchorX, final float anchorY) {
        float pw   = padWidth.getInt();
        float ph   = padHeight.getInt();
        float sens = sensitivity.getFloat();
        float lerp = returnSpeed.getFloat();
        float maxR = ringRadius.getInt();
        int   tLen = trailLength.getInt();

        // ── 1. Read mouse delta ───────────────────────────────────────────
        // mouseXYChange() is called every game-loop frame and stores the full
        // per-frame LWJGL delta in mc.mouseHelper.deltaX/Y.
        // It fires regardless of whether a GUI is open, so we always read it.
        Minecraft mc = Minecraft.getMinecraft();
        float rawDX = 0f, rawDY = 0f;
        if (mc.mouseHelper != null) {
            rawDX =  mc.mouseHelper.deltaX;
            rawDY = -mc.mouseHelper.deltaY;
        }
        if (flipX.getBoolean()) rawDX = -rawDX;
        if (flipY.getBoolean()) rawDY = -rawDY;

        // ── 2. If the anchor moved the trail must be cleared to avoid jump ─
        if (lastAnchorX != anchorX || lastAnchorY != anchorY) {
            trail.clear();
            lastAnchorX = anchorX;
            lastAnchorY = anchorY;
        }

        // ── 3. Move dot position ──────────────────────────────────────────
        float scaleX = pw / 200f;
        float scaleY = ph / 120f;
        dotX += rawDX * sens * scaleX;
        dotY += rawDY * sens * scaleY;

        // ── 4. Lerp toward centre ─────────────────────────────────────────
        dotX = dotX + lerp * (pw / 2f - dotX);
        dotY = dotY + lerp * (ph / 2f - dotY);

        // ── 5. Clamp to pad bounds ────────────────────────────────────────
        float minEdge = maxR + 1f;
        dotX = Math.max(minEdge, Math.min(pw - minEdge, dotX));
        dotY = Math.max(minEdge, Math.min(ph - minEdge, dotY));

        // ── 6. Ring size follows movement speed ───────────────────────────
        float speed   = (float) Math.sqrt(rawDX * rawDX + rawDY * rawDY);
        float targetR = (speed > 0.5f) ? maxR : 0f;
        float rLerp   = (targetR > currentRadius) ? 0.35f : lerp;
        currentRadius = currentRadius + rLerp * (targetR - currentRadius);

        // ── 7. Update trail ───────────────────────────────────────────────
        trail.addLast(new float[]{anchorX + dotX, anchorY + dotY});
        while (trail.size() > tLen) trail.removeFirst();

        // ── 8. GL setup ───────────────────────────────────────────────────
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableDepth();
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);

        float x1 = anchorX,      y1 = anchorY;
        float x2 = anchorX + pw, y2 = anchorY + ph;

        // ── 9. Background fill ────────────────────────────────────────────
        float[] bg = rgba(padColor.getColor());
        drawCutCornerFill(x1, y1, x2, y2, NOTCH, bg);

        // ── 10. Styled border – outer glow + crisp inner line ─────────────
        float[] rc = rgba(ringColor.getColor());
        // wide soft halo
        GL11.glLineWidth(3.0f);
        drawCutCornerBorder(x1, y1, x2, y2, NOTCH, rc, 0.25f);
        // crisp bright line on top
        GL11.glLineWidth(1.0f);
        drawCutCornerBorder(x1, y1, x2, y2, NOTCH, rc, 0.80f);

        // accent line along the top edge (slightly brighter)
        GL11.glBegin(GL11.GL_LINES);
        GL11.glColor4f(rc[0], rc[1], rc[2], rc[3] * 0.9f);
        GL11.glVertex2f(x1, y1);
        GL11.glVertex2f(x2, y1);
        GL11.glEnd();

        // ── 11. Trail line (alpha fades from 0 at tail to 0.7 at head) ────
        if (trail.size() >= 2) {
            GL11.glLineWidth(1.2f);
            GL11.glBegin(GL11.GL_LINE_STRIP);
            float[][] pts = (float[][]) trail.toArray(new float[0][]);
            for (int i = 0; i < pts.length; i++) {
                float frac = (float) i / (pts.length - 1);
                GL11.glColor4f(rc[0], rc[1], rc[2], rc[3] * frac * 0.70f);
                GL11.glVertex2f(pts[i][0], pts[i][1]);
            }
            GL11.glEnd();
        }

        float cx = anchorX + dotX;
        float cy = anchorY + dotY;

        // ── 12. Ring or idle dot ──────────────────────────────────────────
        if (currentRadius > 0.5f) {
            GL11.glLineWidth(1.4f);
            GL11.glBegin(GL11.GL_LINE_LOOP);
            GL11.glColor4f(rc[0], rc[1], rc[2], rc[3]);
            for (int i = 0; i < SEGMENTS; i++) {
                double a = 2.0 * Math.PI * i / SEGMENTS;
                GL11.glVertex2f(cx + currentRadius * (float) Math.cos(a),
                                cy + currentRadius * (float) Math.sin(a));
            }
            GL11.glEnd();
            // inner fill dot at high speed
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            GL11.glColor4f(rc[0], rc[1], rc[2], rc[3] * 0.25f);
            GL11.glVertex2f(cx, cy);
            for (int i = 0; i <= SEGMENTS; i++) {
                double a = 2.0 * Math.PI * i / SEGMENTS;
                GL11.glVertex2f(cx + currentRadius * (float) Math.cos(a),
                                cy + currentRadius * (float) Math.sin(a));
            }
            GL11.glEnd();
        } else {
            // idle small dot
            float dotR = 2.2f;
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            GL11.glColor4f(rc[0], rc[1], rc[2], rc[3]);
            GL11.glVertex2f(cx, cy);
            for (int i = 0; i <= SEGMENTS; i++) {
                double a = 2.0 * Math.PI * i / SEGMENTS;
                GL11.glVertex2f(cx + dotR * (float) Math.cos(a),
                                cy + dotR * (float) Math.sin(a));
            }
            GL11.glEnd();
        }

        // ── 13. Restore GL state ──────────────────────────────────────────
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GL11.glLineWidth(1f);
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GlStateManager.enableDepth();
        GlStateManager.enableTexture2D();

        // ── 14. Optional CPS label below the pad ─────────────────────────
        if (showCPS.getBoolean()) {
            int lc = Client.left.getCPS();
            int rc2 = Client.right.getCPS();
            String txt = lc + " | " + rc2 + " CPS";
            float tw  = mc.fontRendererObj.getStringWidth(txt);
            mc.fontRendererObj.drawStringWithShadow(txt,
                    anchorX + (pw - tw) / 2f,
                    anchorY + ph + 3f,
                    0xFFFFFFFF);
        }

        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }
}
