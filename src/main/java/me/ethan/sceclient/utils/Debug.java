package me.ethan.sceclient.utils;

import me.ethan.sceclient.Client;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

/**
 * Debug — lightweight in-game debug helper for sce Client.
 *
 * Usage:
 *   Debug.chat("something happened");  // prints to in-game chat + console
 *   Debug.log("quiet log");            // console only
 *
 * Toggle debug mode in-game with F8 (keycode 66) — see Client.onKeyPress().
 * Print all enabled-module state with F9 (keycode 67).
 */
public final class Debug {

    /** Master switch — turned on/off with F8. */
    public static volatile boolean enabled = true;

    /** Prefix shown in chat messages. */
    private static final String PREFIX = EnumChatFormatting.AQUA + "[DEBUG] " + EnumChatFormatting.RESET;

    // ─── Public API ───────────────────────────────────────────────────────────

    /**
     * Send a message to the local player's chat AND log to console.
     * Does nothing if {@link #enabled} is false.
     */
    public static void chat(String msg) {
        if (!enabled) return;
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.thePlayer != null) {
                mc.thePlayer.addChatMessage(new ChatComponentText(PREFIX + msg));
            }
        } catch (Throwable t) { /* never crash the game */ }
        log(msg);
    }

    /**
     * Log to the sce Client console (no in-game chat).
     * Does nothing if {@link #enabled} is false.
     */
    public static void log(String msg) {
        if (!enabled) return;
        Client.LOGGER.info("[Debug] {}", msg);
    }

    /**
     * Like {@link #chat} but only fires once every {@code intervalMs} ms per key.
     * Prevents chat spam for per-tick debug lines.
     */
    public static void chatThrottled(String key, long intervalMs, String msg) {
        if (!enabled) return;
        long now = System.currentTimeMillis();
        Long last = throttleMap.get(key);
        if (last == null || now - last >= intervalMs) {
            throttleMap.put(key, now);
            chat(msg);
        }
    }

    /** Toggle debug mode and notify the player. */
    public static void toggle() {
        enabled = !enabled;
        try {
            Minecraft mc = Minecraft.getMinecraft();
            String status = enabled ? EnumChatFormatting.GREEN + "ON" : EnumChatFormatting.RED + "OFF";
            if (mc != null && mc.thePlayer != null)
                mc.thePlayer.addChatMessage(new ChatComponentText(
                        EnumChatFormatting.AQUA + "[sce Debug] " + status));
        } catch (Throwable ignored) {}
    }

    // ─── Internal ─────────────────────────────────────────────────────────────
    private static final java.util.concurrent.ConcurrentHashMap<String, Long> throttleMap
            = new java.util.concurrent.ConcurrentHashMap<>();

    private Debug() {}
}
