package me.ethan.sceclient.utils;

import me.ethan.sceclient.database.SupabaseSync;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;

import java.io.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Simple client‑side kill tracker used to build a local leaderboard and
 * calculate the player's rank tier.  Data is persisted to disk so kills
 * survive restarts.
 */
public final class KillTracker {
    private static final Map<String, Integer> kills = new HashMap<>();
    private static final File SAVE_FILE = new File(
            Minecraft.getMinecraft().mcDataDir, "sceclient_kills.txt");

    static {
        load();
    }

    private KillTracker() {}

    /**
     * Record that the local user has killed someone.  The victim name is
     * currently ignored beyond being available for future extensions;
     * we just increment the total kill count for the current session user.
     */
    public static synchronized void recordKill(String victimName) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        Session session = mc.getSession();
        if (session == null) return;

        String user = session.getUsername();
        if (user == null) return;

        kills.put(user, kills.getOrDefault(user, 0) + 1);
        save();
        // Push updated total to Supabase leaderboard async
        String uuid = session.getProfile() != null ? session.getProfile().getId().toString() : user;
        SupabaseSync.pushKills(uuid, user, kills.get(user));
    }

    /**
     * Called for every chat message.  Detects BedWars kill messages in both
     * Vietnamese (Hypixel VN) and English and records a kill when the local
     * player is the killer.
     *
     * Supported patterns (§-codes stripped before matching):
     *   VN  : "{victim} đã bị giết bởi {killer}."
     *   VN  : "{victim} đã bị đẩy xuống void bởi {killer}."
     *   VN  : "{victim} đã bị đẩy {...} bởi {killer}."        (any push type)
     *   VN  : "... bởi {killer}. FINAL KILL!"
     *   EN  : "{victim} was killed by {killer}."
     *   EN  : "{victim} was shot by {killer}."
     *   EN  : "{victim} was slain by {killer}."
     *   EN  : "{victim} fell off ... by {killer}."
     *   EN  : "... by {killer}. FINAL KILL!"
     */
    public static void onChatMessage(String rawMessage) {
        if (rawMessage == null || rawMessage.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getSession() == null) return;
        String me = mc.getSession().getUsername();
        if (me == null || me.isEmpty()) return;

        // Strip Minecraft colour/format codes (§X)
        String msg = rawMessage.replaceAll("§[0-9a-fklmnorA-FKLMNOR]", "").trim();

        // Vietnamese: "bởi {killer}" patterns
        boolean matchesVN  = msg.contains(" bởi " + me + ".")
                          || msg.contains(" bởi " + me + " ");
        // English: "by {killer}" patterns
        boolean matchesEN  = msg.contains(" by " + me + ".")
                          || msg.contains(" by " + me + " ");

        if (matchesVN || matchesEN) {
            // Derive a rough victim name from the start of the message.
            String victim = extractVictim(msg);
            recordKill(victim);
        }
    }

    /** Best-effort extraction of the victim name (first word segment before " đã" or " was"). */
    private static String extractVictim(String msg) {
        int idx = msg.indexOf(" đã ");
        if (idx < 0) idx = msg.indexOf(" was ");
        if (idx < 0) idx = msg.indexOf(" ");
        return idx > 0 ? msg.substring(0, idx) : "Unknown";
    }

    /** Returns the total kills recorded for the given user (0 if none). */
    public static synchronized int getKills(String user) {
        return kills.getOrDefault(user, 0);
    }

    /**
     * Returns a list of leaderboard entries sorted by kill count
     * descending.  The list is a live snapshot and may be re‑queried
     * repeatedly without side effects.
     */
    public static synchronized List<Map.Entry<String, Integer>> getLeaderboard() {
        return kills.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .collect(Collectors.toList());
    }

    /**
     * Computes the rank string for the supplied user according to the
     * thresholds defined in {@link #RANKS}.
     */
    public static String getRank(String user) {
        int total = getKills(user);
        String rank = "Unranked";
        for (RankEntry entry : RANKS) {
            if (total >= entry.kills) {
                rank = entry.name;
            } else {
                break;
            }
        }
        return rank;
    }

    private static void save() {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(SAVE_FILE))) {
            for (Map.Entry<String, Integer> e : kills.entrySet()) {
                bw.write(e.getKey() + ":" + e.getValue());
                bw.newLine();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void load() {
        if (!SAVE_FILE.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(SAVE_FILE))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(":", 2);
                if (parts.length == 2) {
                    try {
                        kills.put(parts[0], Integer.parseInt(parts[1]));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static class RankEntry {
        final String name;
        final int kills;

        RankEntry(String name, int kills) {
            this.name = name;
            this.kills = kills;
        }
    }

    // thresholds taken from the table provided by the user; the order
    // matters (ascending).
    private static final RankEntry[] RANKS = new RankEntry[]{
            new RankEntry("Unranked", 0),
            new RankEntry("Bronze III", 50),
            new RankEntry("Bronze II", 100),
            new RankEntry("Bronze I", 200),
            new RankEntry("Silver III", 350),
            new RankEntry("Silver II", 550),
            new RankEntry("Silver I", 800),
            new RankEntry("Gold III", 1100),
            new RankEntry("Gold II", 1500),
            new RankEntry("Gold I", 2000),
            new RankEntry("Platinum III", 2700),
            new RankEntry("Platinum II", 3600),
            new RankEntry("Platinum I", 4700),
            new RankEntry("Diamond III", 6000),
            new RankEntry("Diamond II", 7500),
            new RankEntry("Diamond I", 9200),
            new RankEntry("Master", 11000),
            new RankEntry("Grandmaster", 13000),
            // Challenger is reserved for top 1% and not based on kill count.
    };
}
