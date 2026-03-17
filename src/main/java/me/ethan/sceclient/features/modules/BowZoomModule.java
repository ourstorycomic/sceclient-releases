package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.*;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * Bow Zoom — smooth FOV reduction when C is held OR a bow is actively drawn.
 *
 * The actual FOV intercept lives in MixinEntityRenderer#modifyFov.
 * This module stores the current smooth FOV factor and handles the scroll-wheel
 * magnification change.
 */
public class BowZoomModule extends Module {
    public static BowZoomModule INSTANCE;

    public final Setting keybind;
    /** Zoom level: 1 = 1× (no zoom), higher = more zoom (smaller FOV divisor). */
    public final Setting zoomSpeed;
    public final Setting bowZoom;
    public final Setting smoothness;

    /** Current interpolated FOV multiplier (1 = normal, towards 0 = zoomed). */
    public float currentFovMult = 1.0f;
    /** Base zoom factor driven by scroll wheel. 0 = no zoom, 1+ = zoomed in. */
    public float scrollFactor = 0.0f;

    // State tracking for mode transitions
    private boolean wasZooming = false;
    private boolean wasKeyZoom = false;

    public BowZoomModule() {
        super("Zoom", Module.Category.UTILITY);
        new Setting(this, "Zoom Options");
        this.keybind    = new Setting(this, "Keybind", "zoom.keybind")
                .setDefault(new KeyBinding(org.lwjgl.input.Keyboard.KEY_C));
        this.zoomSpeed  = new Setting(this, "Zoom Speed").setDefault(8).setRange(2, 20, 1);
        this.bowZoom    = new Setting(this, "Bow Zoom").setDefault(true);
        this.smoothness = new Setting(this, "Smoothness").setDefault(0.15f).setRange(0.05f, 1.0f, 0.05f);
        BowZoomModule.INSTANCE = this;
    }

    /** True when the user is actively zooming (key held OR bow drawn). */
    public boolean isZooming() {
        if (!ModuleConfig.INSTANCE.isEnabled(this)) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return false;
        // Use LWJGL hardware poll so opening/closing GUIs never causes a
        // missed key-up event that leaves the zoom permanently active.
        boolean keyHeld = isKeyPhysicallyDown();
        boolean bowDrawn = bowZoom.getBoolean()
                && mc.thePlayer.getItemInUse() != null
                && mc.thePlayer.getItemInUse().getItem() instanceof net.minecraft.item.ItemBow;
        return keyHeld || bowDrawn;
    }

    /** Hardware-level key poll — never gets stuck after GUI transitions. */
    private boolean isKeyPhysicallyDown() {
        Object obj = this.keybind.getObject();
        if (!(obj instanceof KeyBinding)) return false;
        int kc = ((KeyBinding) obj).getKeyCode();
        if (kc <= 0) return false;
        // Also require in-game focus: don't zoom while a GUI is open.
        Minecraft mc = Minecraft.getMinecraft();
        if (!mc.inGameHasFocus) return false;
        return Keyboard.isKeyDown(kc);
    }

    /**
     * Called every render tick from MixinEntityRenderer. Updates scroll factor + FOV.
     * Entry/exit transitions are lerped (smooth); scroll wheel changes snap instantly.
     * Mouse turning is always normal — smoothCamera is forced off in the mixin.
     */
    public void tick(float partialTicks) {
        if (!ModuleConfig.INSTANCE.isEnabled(this)) {
            currentFovMult = lerp(currentFovMult, 1.0f, smoothness.getFloat());
            scrollFactor   = 0f;
            wasZooming     = false;
            wasKeyZoom     = false;
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        boolean keyHeld = isKeyPhysicallyDown();
        boolean bowDrawn = bowZoom.getBoolean()
                && mc.thePlayer != null
                && mc.thePlayer.getItemInUse() != null
                && mc.thePlayer.getItemInUse().getItem() instanceof net.minecraft.item.ItemBow;
        boolean zooming  = keyHeld || bowDrawn;
        boolean bowOnly  = bowDrawn && !keyHeld;

        if (zooming) {
            if (!wasZooming) {
                // Fresh entry: key zoom starts at 1.0; bow-only snaps to no-zoom instantly
                if (keyHeld) {
                    scrollFactor = 1.0f;
                } else {
                    scrollFactor = 0.0f;
                    currentFovMult = 1.0f; // snap — no carry-over from previous zoom
                }
            } else if (keyHeld && !wasKeyZoom) {
                // C pressed while bow already drawn
                scrollFactor = Math.max(scrollFactor, 1.0f);
            } else if (!keyHeld && wasKeyZoom) {
                // C released while bow still drawn: snap back to no-zoom bow mode
                scrollFactor = 0.0f;
                currentFovMult = 1.0f;
            }

            int dWheel    = Mouse.getDWheel();
            float minScroll = bowOnly ? 0f : 0.5f;
            if (dWheel > 0) scrollFactor = Math.min(scrollFactor + 0.5f, 30f);
            else if (dWheel < 0) scrollFactor = Math.max(scrollFactor - 0.5f, minScroll);

            float target = (scrollFactor == 0f)
                    ? 1.0f
                    : 1f / (1f + scrollFactor * (zoomSpeed.getInt() - 1) / 9f);
            // Scroll snaps instantly so each step feels crisp;
            // zoom entry and exit lerp smoothly so there's no jarring jump.
            if (dWheel != 0) {
                currentFovMult = target;
            } else {
                currentFovMult = lerp(currentFovMult, target, smoothness.getFloat());
            }
        } else {
            scrollFactor   = 0f;
            currentFovMult = lerp(currentFovMult, 1.0f, smoothness.getFloat());
        }

        wasZooming = zooming;
        wasKeyZoom = keyHeld;
    }

    private static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }
}
