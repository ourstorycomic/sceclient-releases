package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.SettingsManager;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import net.minecraft.client.renderer.GlStateManager;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Elo Notify Module — displays floating ELO change notifications (+/- XX) on the HUD.
 */
public class EloNotifyModule extends IModuleRenderer {

    public static EloNotifyModule INSTANCE;

    private final List<EloNotification> notifications = new ArrayList<>();

    public EloNotifyModule() {
        super("Elo Notify", 14);
        EloNotifyModule.INSTANCE = this;
    }

    public static void addNotification(int change) {
        if (INSTANCE == null) return;
        INSTANCE.notifications.add(new EloNotification(change));
    }

    @Override
    public int getWidth() {
        return 40;
    }

    @Override
    public int getHeight() {
        return 20;
    }

    @Override
    public void render(float ox, float oy) {
        if (notifications.isEmpty() || !SettingsManager.INSTANCE.eloNotify.getBoolean()) return;

        long now = System.currentTimeMillis();
        Iterator<EloNotification> it = notifications.iterator();

        while (it.hasNext()) {
            EloNotification n = it.next();
            long elapsed = now - n.startTime;

            if (elapsed > 2000) { // Duration: 2 seconds
                it.remove();
                continue;
            }

            // Animation logic
            float progress = elapsed / 2000f;
            float floatDist = progress * 20f; // Floats up 20 pixels
            float opacity = 1.0f;
            if (progress > 0.5f) {
                opacity = 1.0f - (progress - 0.5f) * 2.0f; // Fade out in the last 1 second
            }

            // Ensure alpha is at least 1 to avoid FontRenderer aggressive auto-correction,
            // but still effectively invisible.
            int alpha = Math.max(1, (int)(opacity * 255)) << 24;
            int color = (n.change > 0 ? 0x00FF00 : 0xFF0000) | alpha;
            String text = (n.change > 0 ? "+" : "") + n.change;

            GlStateManager.pushMatrix();
            mc.fontRendererObj.drawStringWithShadow(text, ox, oy - floatDist, color);
            GlStateManager.popMatrix();
        }
    }

    @Override
    public void renderDummy(float x, float y) {
        mc.fontRendererObj.drawStringWithShadow("+15", x, y, 0xFF00FF00);
    }

    private static class EloNotification {
        final int change;
        final long startTime;

        EloNotification(int change) {
            this.change = change;
            this.startTime = System.currentTimeMillis();
        }
    }
}
