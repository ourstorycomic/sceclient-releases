package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.ArrayDeque;

/**
 * Mouse Stroke — draws a fading streak following recent mouse cursor movement.
 *
 * Tracks the last {@code length} cursor positions (in scaled screen space) and
 * renders them as a GL_LINE_STRIP with alpha fading from oldest to newest, giving
 * a satisfying "ink trail" effect during rapid mouse motion.
 *
 * The HUD anchor position (x, y) is unused — the trail is always drawn at the
 * real cursor position.
 */
public class MouseStrokeModule extends IModuleRenderer {
    public static MouseStrokeModule INSTANCE;

    public final Setting length;
    public final Setting color;
    public final Setting thickness;

    /** Ring buffer of [scaledX, scaledY] cursor snapshots; index 0 = oldest. */
    private final ArrayDeque trail = new ArrayDeque();

    public MouseStrokeModule() {
        super("Mouse Stroke");
        new Setting(this, "Trail Options");
        this.length    = new Setting(this, "Length").setDefault(30).setRange(5, 80, 1);
        this.color     = new Setting(this, "Color").setDefault(new Color(0, 255, 255, 220).getRGB(), 0);
        this.thickness = new Setting(this, "Thickness").setDefault(1.5f).setRange(0.5f, 4.0f, 0.5f);
        MouseStrokeModule.INSTANCE = this;
    }

    // IModuleRenderer doesn't need a real bounding box for this module.
    @Override public int getWidth()  { return 0; }
    @Override public int getHeight() { return 0; }

    /** Last mode (inGame vs GUI): used to clear trail on mode switch. */
    private boolean wasInGame = false;
    /** Last rendered yaw/pitch — to compute per-frame mouse-look delta. */
    private float lastYaw = 0f, lastPitch = 0f;
    /** Accumulated screen-space offset from crosshair centre (scaled pixels). */
    private float trailOffsetX = 0f, trailOffsetY = 0f;

    @Override
    public void render(final float ignored_x, final float ignored_y) {
        // ── 1. Sample & push current cursor position ───────────────────────
        ScaledResolution sr = new ScaledResolution(mc);
        int sw = sr.getScaledWidth();
        int sh = sr.getScaledHeight();

        boolean inGame = mc.currentScreen == null && mc.thePlayer != null;

        // Clear trail on mode switch to avoid teleport jump
        if (inGame != wasInGame) {
            trail.clear();
            wasInGame = inGame;
        }

        float curX, curY;
        if (inGame) {
            // Mouse.getDX/DY() returns 0 here because Minecraft's MouseHelper already consumed
            // the LWJGL delta earlier in the same game loop tick. Instead derive the mouse
            // movement from the player's view rotation delta, which is updated at the same time.
            float yaw   = mc.thePlayer.rotationYaw;
            float pitch = mc.thePlayer.rotationPitch;
            float dYaw   = yaw   - lastYaw;
            float dPitch = pitch - lastPitch;
            lastYaw   = yaw;
            lastPitch = pitch;

            // Scale: at default Minecraft sensitivity a 90° turn is roughly 1/4 of the screen.
            // pixPerDeg converts degrees of view rotation to scaled-pixel offset.
            float pixPerDeg = sw / 140f;
            trailOffsetX += dYaw   * pixPerDeg;
            trailOffsetY += dPitch * pixPerDeg;

            // Clamp inside half-screen radius
            trailOffsetX = Math.max(-sw * 0.45f, Math.min(sw * 0.45f, trailOffsetX));
            trailOffsetY = Math.max(-sh * 0.45f, Math.min(sh * 0.45f, trailOffsetY));

            // Slow exponential decay so the tail contracts when not moving
            trailOffsetX *= 0.88f;
            trailOffsetY *= 0.88f;

            curX = sw / 2f + trailOffsetX;
            curY = sh / 2f + trailOffsetY;
        } else {
            lastYaw       = mc.thePlayer != null ? mc.thePlayer.rotationYaw   : 0f;
            lastPitch     = mc.thePlayer != null ? mc.thePlayer.rotationPitch : 0f;
            trailOffsetX  = 0f;
            trailOffsetY  = 0f;
            curX = (float) Mouse.getX() * sw / mc.displayWidth;
            curY = sh - (float) Mouse.getY() * sh / mc.displayHeight;
        }

        trail.addLast(new float[]{curX, curY});

        int maxLen = Math.max(2, length.getInt());
        while (trail.size() > maxLen) trail.pollFirst();

        if (trail.size() < 2) return;

        // ── 2. Render as GL_LINE_STRIP with alpha gradient ───────────────────
        int baseColor = color.getColor();
        float baseA = ((baseColor >> 24) & 0xFF) / 255f;
        float baseR = ((baseColor >> 16) & 0xFF) / 255f;
        float baseG = ((baseColor >>  8) & 0xFF) / 255f;
        float baseB = ((baseColor       ) & 0xFF) / 255f;

        org.lwjgl.opengl.GL11.glPushMatrix();
        net.minecraft.client.renderer.GlStateManager.disableTexture2D();
        net.minecraft.client.renderer.GlStateManager.enableBlend();
        net.minecraft.client.renderer.GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        net.minecraft.client.renderer.GlStateManager.disableAlpha();
        net.minecraft.client.renderer.GlStateManager.shadeModel(GL11.GL_SMOOTH);

        GL11.glLineWidth(thickness.getFloat());
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);

        float[][] pts = (float[][]) trail.toArray(new float[0][]);
        int n = pts.length;

        GL11.glBegin(GL11.GL_LINE_STRIP);
        for (int i = 0; i < n; i++) {
            // Alpha increases from 0 (oldest) to baseA (newest)
            float alpha = baseA * (float) i / (n - 1);
            GL11.glColor4f(baseR, baseG, baseB, alpha);
            GL11.glVertex2f(pts[i][0], pts[i][1]);
        }
        GL11.glEnd();

        // Tip dot for crisp newest point
        if (n >= 1) {
            GL11.glPointSize(thickness.getFloat() * 2f);
            GL11.glBegin(GL11.GL_POINTS);
            GL11.glColor4f(baseR, baseG, baseB, baseA);
            GL11.glVertex2f(pts[n - 1][0], pts[n - 1][1]);
            GL11.glEnd();
        }

        GL11.glColor4f(1f, 1f, 1f, 1f);
        GL11.glLineWidth(1f);
        GL11.glPointSize(1f);
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        net.minecraft.client.renderer.GlStateManager.shadeModel(GL11.GL_FLAT);
        net.minecraft.client.renderer.GlStateManager.enableAlpha();
        net.minecraft.client.renderer.GlStateManager.disableBlend();
        net.minecraft.client.renderer.GlStateManager.enableTexture2D();
        GL11.glPopMatrix();
    }
}
