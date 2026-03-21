package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/**
 * NightVisionModule
 * =================
 * DayZ / tactical-game style night-vision goggles.
 *
 * <h3>Usage</h3>
 * Press <b>N</b> (default) in-game to toggle the goggles on / off.
 * The keybind key code is configurable in the module settings (LWJGL int).
 *
 * <h3>Behaviour</h3>
 * <ul>
 *   <li>Applies an infinite night-vision potion effect while active.</li>
 *   <li>On toggle: a bright green static burst + horizontal scan-glitch lines play
 *       for ~400 ms (simulates the goggle power-up / power-down).</li>
 *   <li>While active: a subtle green vignette + scanline grid sits over the screen.</li>
 *   <li>A glowing green border frames the screen at full intensity.</li>
 * </ul>
 *
 * Rendering is hooked through {@code MixinGuiIngame#onNightVision}.
 */
public class NightVisionModule extends Module {

    public static NightVisionModule INSTANCE;

    // ── Settings ─────────────────────────────────────────────────────────────
    /** LWJGL keycode for the toggle key — default 49 = KEY_N. */
    public final Setting toggleKey;

    // ── Runtime state ─────────────────────────────────────────────────────────
    private boolean nvActive      = false;
    private boolean prevKeyDown   = false;
    private long    toggleTimeMs  = 0L;   // when the last toggle occurred
    private long    lastPotionMs  = 0L;   // last time we refreshed the potion

    /** Milliseconds for the goggle flip-on / flip-off animation. */
    private static final long ANIM_MS = 850L;
    private static final net.minecraft.util.ResourceLocation GOGGLES_OVERLAY =
            new net.minecraft.util.ResourceLocation("minecraft", "sceclient/gui/goggles_overlay.png");

    private static final Random RAND = new Random();

    public NightVisionModule() {
        super("Night Vision", Category.RENDER);
        INSTANCE = this;

        new Setting(this, "NVG Options");
        // 49 = Keyboard.KEY_N in LWJGL 2 used by MC 1.8.9
        this.toggleKey = new Setting(this, "Toggle Key (LWJGL code)")
                .setDefault(49).setRange(0, 255, 1);
    }

    // ── Called every frame from MixinGuiIngame ────────────────────────────────

    /**
     * Must be invoked from a {@code @Inject(renderGameOverlay)} method.
     * Handles keybind edge detection, potion management, and overlay drawing.
     */
    public void onRenderOverlay(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) return;
        if (!ModuleConfig.INSTANCE.isEnabled(this)) return;

        // ── Keybind edge detection (only trigger on press, not hold) ──────────
        // Only allow toggle when no GUI is open (in-game only)
        int  key         = toggleKey.getInt();
        boolean curDown  = (key > 0) && Keyboard.isKeyDown(key);
        boolean canToggle = mc.currentScreen == null; // Only toggle when no GUI/menu/chat is open
        if (curDown && !prevKeyDown && canToggle) {
            nvActive     = !nvActive;
            toggleTimeMs = System.currentTimeMillis();
        }
        prevKeyDown = curDown;

        long now     = System.currentTimeMillis();
        long elapsed = now - toggleTimeMs;

        // ── Potion management ─────────────────────────────────────────────────
        if (nvActive) {
            // Refresh every 2 s so the effect never expires mid-game
            if (now - lastPotionMs > 2000L) {
                mc.thePlayer.addPotionEffect(new PotionEffect(Potion.nightVision.id, 400, 0));
                lastPotionMs = now;
            }
        } else {
            // Remove immediately when turned off (only on the first frame after toggle)
            if (elapsed < 80L) {
                mc.thePlayer.removePotionEffect(Potion.nightVision.id);
            }
        }

        // ── Animation progress ────────────────────────────────────────────────
        // animT = 0→1 for power-on, reversed for power-off.
        float animT  = Math.min(1.0f, elapsed / (float) ANIM_MS);
        float prog   = nvActive ? easeInOutCubic(animT) : 1.0f - easeInOutCubic(animT);

        // Nothing to draw once fully off and animation complete
        if (!nvActive && animT >= 1.0f) return;

        ScaledResolution sr = new ScaledResolution(mc);
        int sw = sr.getScaledWidth();
        int sh = sr.getScaledHeight();

        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableDepth();

        // ── Static / glitch burst at the moment of toggle ─────────────────────
        if (elapsed < 420L) {
            float  burstT   = 1.0f - (elapsed / 420.0f);            // 1→0
            float  na       = burstT * 0.50f;                        // noise alpha

            // Scattered noise pixels
            GL11.glPointSize(2.2f);
            GL11.glBegin(GL11.GL_POINTS);
            int pts = (int)(900 * burstT);
            for (int i = 0; i < pts; i++) {
                float px        = RAND.nextFloat() * sw;
                float py        = RAND.nextFloat() * sh;
                float intensity = 0.35f + RAND.nextFloat() * 0.65f;
                GL11.glColor4f(0.0f, intensity, 0.0f, na);
                GL11.glVertex2f(px, py);
            }
            GL11.glEnd();
            GL11.glPointSize(1.0f);

            // Horizontal scan-glitch bars (random positions, short-lived)
            int bars = (int)(5 * burstT) + 1;
            GL11.glLineWidth(2.5f);
            GL11.glBegin(GL11.GL_LINES);
            for (int b = 0; b < bars; b++) {
                float by    = RAND.nextFloat() * sh;
                float barA  = burstT * 0.65f;
                float brite = 0.5f + RAND.nextFloat() * 0.5f;
                GL11.glColor4f(0.0f, brite, 0.0f, barA);
                GL11.glVertex2f(0f,  by);
                GL11.glVertex2f(sw,  by);
            }
            GL11.glEnd();
        }

        // ── Scanline grid (horizontal lines every 3 px) ───────────────────────
        float scanAlpha = 0.10f * prog;
        GL11.glLineWidth(1.0f);
        GL11.glColor4f(0.0f, 0.50f, 0.0f, scanAlpha);
        GL11.glBegin(GL11.GL_LINES);
        for (int y = 0; y < sh; y += 3) {
            GL11.glVertex2f(0f, y);
            GL11.glVertex2f(sw, y);
        }
        GL11.glEnd();

        // ── Goggles overlay image ─────────────────────────────────────────────
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, prog);
        mc.getTextureManager().bindTexture(GOGGLES_OVERLAY);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0f, 1f); GL11.glVertex2f(0f, sh);
        GL11.glTexCoord2f(1f, 1f); GL11.glVertex2f(sw, sh);
        GL11.glTexCoord2f(1f, 0f); GL11.glVertex2f(sw, 0f);
        GL11.glTexCoord2f(0f, 0f); GL11.glVertex2f(0f, 0f);
        GL11.glEnd();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.disableTexture2D();

        // ── Green corner vignette ─────────────────────────────────────────────
        drawVignette(sw, sh, prog);

        // ── Outer glow border ─────────────────────────────────────────────────
        float borderA = 0.55f * prog;
        GL11.glLineWidth(3.0f);
        GL11.glColor4f(0.08f, 0.95f, 0.08f, borderA);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        GL11.glVertex2f(1f,      1f);
        GL11.glVertex2f(sw - 1f, 1f);
        GL11.glVertex2f(sw - 1f, sh - 1f);
        GL11.glVertex2f(1f,      sh - 1f);
        GL11.glEnd();
        // Inner softer border
        GL11.glLineWidth(1.5f);
        GL11.glColor4f(0.1f, 0.8f, 0.1f, borderA * 0.45f);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        GL11.glVertex2f(4f,      4f);
        GL11.glVertex2f(sw - 4f, 4f);
        GL11.glVertex2f(sw - 4f, sh - 4f);
        GL11.glVertex2f(4f,      sh - 4f);
        GL11.glEnd();

        // ── Status indicator (top-right corner) ──────────────────────────────
        GlStateManager.enableTexture2D();
        String status = nvActive ? "NVG ON" : "NVG OFF";
        int statusColor = nvActive
            ? (0xFF000000 | (int)(0.2f * 255) << 16 | (int)(0.9f * 255) << 8 | (int)(0.2f * 255))
            : (0xFF000000 | (int)(0.8f * 255) << 16 | (int)(0.2f * 255) << 8 | (int)(0.2f * 255));
        int tw = mc.fontRendererObj.getStringWidth(status);
        mc.fontRendererObj.drawString(status, sw - tw - 6, 6, statusColor, true);
        GlStateManager.disableTexture2D();

        // ── Restore ───────────────────────────────────────────────────────────
        GL11.glLineWidth(1f);
        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Draws four gradient quads from each edge toward the centre,
     * creating a dark-green vignette ring around the screen.
     */
    private static void drawVignette(int sw, int sh, float prog) {
        float maxA = 0.72f * prog;
        float mX   = 0.38f;   // fraction from each edge that fades in
        float mY   = 0.38f;

        GL11.glBegin(GL11.GL_QUADS);

        // Top band
        GL11.glColor4f(0f, 0.12f, 0f, maxA);
        GL11.glVertex2f(0,  0);
        GL11.glVertex2f(sw, 0);
        GL11.glColor4f(0f, 0.04f, 0f, 0f);
        GL11.glVertex2f(sw, sh * mY);
        GL11.glVertex2f(0,  sh * mY);

        // Bottom band
        GL11.glColor4f(0f, 0.04f, 0f, 0f);
        GL11.glVertex2f(0,  sh * (1 - mY));
        GL11.glVertex2f(sw, sh * (1 - mY));
        GL11.glColor4f(0f, 0.12f, 0f, maxA);
        GL11.glVertex2f(sw, sh);
        GL11.glVertex2f(0,  sh);

        // Left band
        GL11.glColor4f(0f, 0.12f, 0f, maxA);
        GL11.glVertex2f(0,         0);
        GL11.glColor4f(0f, 0.04f, 0f, 0f);
        GL11.glVertex2f(sw * mX,   0);
        GL11.glVertex2f(sw * mX,   sh);
        GL11.glColor4f(0f, 0.12f, 0f, maxA);
        GL11.glVertex2f(0,         sh);

        // Right band
        GL11.glColor4f(0f, 0.04f, 0f, 0f);
        GL11.glVertex2f(sw * (1 - mX), 0);
        GL11.glColor4f(0f, 0.12f, 0f, maxA);
        GL11.glVertex2f(sw,             0);
        GL11.glVertex2f(sw,             sh);
        GL11.glColor4f(0f, 0.04f, 0f, 0f);
        GL11.glVertex2f(sw * (1 - mX), sh);

        GL11.glEnd();
    }

    /** Smooth ease-in-out cubic: t ∈ [0,1] → [0,1]. */
    private static float easeInOutCubic(float t) {
        return t < 0.5f ? 4 * t * t * t : 1.0f - (float) Math.pow(-2 * t + 2, 3) / 2.0f;
    }
}
