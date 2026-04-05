package me.ethan.sceclient.utils;

import me.ethan.sceclient.database.SupabaseSync;
import me.ethan.sceclient.features.tacticalkill.TacticalKillManager;
import me.ethan.sceclient.utils.elo.EloManager;
import me.ethan.sceclient.utils.elo.RankTier;
import me.ethan.sceclient.utils.SceClientDetector;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;
import net.minecraft.entity.Entity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Simple client‑side kill tracker used to build a local leaderboard and
 * calculate the player's rank tier.  Data is persisted to disk so kills
 * survive restarts.
 */
public final class KillTracker {
    private static final Logger LOGGER = LogManager.getLogger("SCEClient");
    private static final Map<String, Integer> eloMap = new HashMap<>();
    private static final File SAVE_FILE = new File(
            Minecraft.getMinecraft().mcDataDir, "sceclient_elo.txt");

    static {
        load();
    }

    private KillTracker() {}

    /**
     * Record that the local user has killed someone.  The victim name is
     * currently ignored beyond being available for future extensions;
     * we now calculate ELO changes based on the new EloManager.
     */
    public static synchronized void recordKill(String victimName, net.minecraft.entity.player.EntityPlayer victimPlayer) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        Session session = mc.getSession();
        if (session == null) return;

        String user = session.getUsername();
        if (user == null) return;

        int myElo = getElo(user);
        int victimElo = 1000; // Default cold start
        boolean isClientUser = false;
        
        if (victimPlayer != null) {
            isClientUser = SceClientDetector.INSTANCE.isDetected(victimPlayer);
            // Cố gắng lấy ELO của victim nếu họ đã từng tham chiến
            victimElo = getElo(victimPlayer.getName());
        }
        
        // Mặc định combat là hợp lệ do được phân tích từ tin nhắn chat
        boolean isValidCombat = true; 

        EloManager.EloResult result = EloManager.INSTANCE.processKill(
                mc.thePlayer, victimPlayer, myElo, victimElo, isClientUser, isValidCombat
        );
        
        if (result.killerEloChange != 0) {
            eloMap.put(user, myElo + result.killerEloChange);
            me.ethan.sceclient.features.SettingsManager.INSTANCE.addEloNotification(result.killerEloChange);
        }
        if (result.victimEloChange != 0 && victimPlayer != null) {
            eloMap.put(victimPlayer.getName(), victimElo + result.victimEloChange);
        }

        save();
        
        // Push updated total to Supabase leaderboard async
        // FIX: Use SupabaseSync.normalizeUuid to ensure Row 1 is updated, not Row 2 (Name)
        String uuid = SupabaseSync.normalizeUuid(mc.getSession().getPlayerID());
        SupabaseSync.pushKills(uuid, user, eloMap.get(user)); 
    }

    /**
     * Update local ELO from Supabase profile fetch.
     */
    public static synchronized void updateEloFromCloud(String user, int elo) {
        if (user == null || user.isEmpty()) return;
        int current = getElo(user);
        if (elo != current) {
            eloMap.put(user, elo);
            save();
            LOGGER.info("[EloSync] Updated local ELO for {} to {} (from cloud)", user, elo);
        }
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
        
        // Debug
        LOGGER.info("[TacticalKill] Raw: " + rawMessage);
        LOGGER.info("[TacticalKill] Clean: " + msg);
        LOGGER.info("[TacticalKill] My name: " + me);

        String victimName = null;
        String killerName = null;

        int byIndexVN = msg.indexOf(" bởi ");
        int daBiIndex = msg.indexOf(" đã bị ");
        if (byIndexVN > daBiIndex && daBiIndex > 0) {
            victimName = msg.substring(0, daBiIndex).trim();
            int endIdx = msg.indexOf(".", byIndexVN);
            if (endIdx == -1) endIdx = msg.indexOf("!", byIndexVN);
            if (endIdx == -1) endIdx = msg.length();
            killerName = msg.substring(byIndexVN + 5, endIdx).trim();
        } else {
            int byIndexEN = msg.indexOf(" by ");
            int wasIndex = msg.indexOf(" was ");
            if (byIndexEN > wasIndex && wasIndex > 0) {
                victimName = msg.substring(0, wasIndex).trim();
                int endIdx = msg.indexOf(".", byIndexEN);
                if (endIdx == -1) endIdx = msg.indexOf("!", byIndexEN);
                if (endIdx == -1) endIdx = msg.indexOf(" ", byIndexEN + 4);
                if (endIdx == -1) endIdx = msg.length();
                killerName = msg.substring(byIndexEN + 4, endIdx).trim();
            }
        }

        if (killerName != null && victimName != null) {
            LOGGER.info("[TacticalKill] Extracted Killer: " + killerName + ", Victim: " + victimName);
            
            net.minecraft.entity.player.EntityPlayer victimEntity = null;
            net.minecraft.entity.player.EntityPlayer killerEntity = null;
            if (mc.theWorld != null) {
                for (net.minecraft.entity.player.EntityPlayer p : mc.theWorld.playerEntities) {
                    if (p.getName().equalsIgnoreCase(victimName)) {
                        victimEntity = p;
                    }
                    if (p.getName().equalsIgnoreCase(killerName)) {
                        killerEntity = p;
                    }
                }
            }
            
            if (killerName.equalsIgnoreCase(me)) {
                recordKill(victimName, victimEntity);
            }
            
            if (killerEntity != null) {
                TacticalKillManager.INSTANCE.triggerKillAnimation(killerEntity, victimEntity, victimName);
            }
        }
    }


    /** Returns the total ELO recorded for the given user (1000 if none). */
    public static synchronized int getElo(String user) {
        return eloMap.getOrDefault(user, 1000);
    }

    /**
     * Returns a list of leaderboard entries sorted by ELO
     * descending.  The list is a live snapshot and may be re‑queried
     * repeatedly without side effects.
     */
    public static synchronized List<Map.Entry<String, Integer>> getLeaderboard() {
        return eloMap.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .collect(Collectors.toList());
    }

    /**
     * Computes the rank string for the supplied user according to the
     * thresholds defined in {@link #RANKS}.
     */
    public static String getRank(String user) {
        int elo = getElo(user);
        return RankTier.getTierByElo(elo).getName();
    }

    private static void save() {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(SAVE_FILE))) {
            for (Map.Entry<String, Integer> e : eloMap.entrySet()) {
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
                        eloMap.put(parts[0], Integer.parseInt(parts[1]));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
