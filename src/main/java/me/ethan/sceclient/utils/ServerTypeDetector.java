package me.ethan.sceclient.utils;

/**
 * Simple detector that inspects incoming chat messages and tags the server
 * type (pvp/bedwars) based on keywords.  Used by UI logic or other features
 * that need to know what the player is doing.
 */
public final class ServerTypeDetector {
    public enum ServerType { UNKNOWN, PVP, BEDWARS, OTHER }

    private static ServerType current = ServerType.UNKNOWN;

    private ServerTypeDetector() {}

    public static void onMessage(String msg) {
        if (msg == null) return;
        String lower = msg.toLowerCase();
        if (lower.contains("bedwars") || lower.contains("bed wars")) {
            current = ServerType.BEDWARS;
            return;
        }
        if (lower.contains("pvp") || lower.contains("duel") || lower.contains("vs")) {
            // crude check: avoid catching things like "vsauce" by requiring space around vs
            if (lower.matches(".*\bvs\b.*") || lower.contains("pvp") || lower.contains("duel")) {
                current = ServerType.PVP;
                return;
            }
        }
        // leave unchanged for other messages
    }

    public static ServerType getServerType() {
        return current;
    }

    public static void reset() {
        current = ServerType.UNKNOWN;
    }
}
