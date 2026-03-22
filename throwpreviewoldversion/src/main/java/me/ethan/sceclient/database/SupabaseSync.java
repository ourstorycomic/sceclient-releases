package me.ethan.sceclient.database;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import me.ethan.sceclient.Client;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Thin async wrapper around SupabaseClient for cosmetics and leaderboard sync.
 * All writes run on a single daemon thread so the game thread is never blocked.
 *
 * Tables required in Supabase (see README / SQL below):
 *   cosmetics  (player_uuid PK, player_name, cloth, vest, mask, backpack, updated_at)
 *   leaderboard(player_uuid PK, player_name, elo, updated_at)
 *
 * RLS policies needed (run in Supabase SQL Editor):
 *   -- cosmetics
 *   alter table cosmetics  enable row level security;
 *   create policy "read"   on cosmetics  for select using (true);
 *   create policy "write"  on cosmetics  for insert with check (true);
 *   create policy "update" on cosmetics  for update using (true);
 *   -- leaderboard
 *   alter table leaderboard enable row level security;
 *   create policy "read"   on leaderboard for select using (true);
 *   create policy "write"  on leaderboard for insert with check (true);
 *   create policy "update" on leaderboard for update using (true);
 */
public final class SupabaseSync {

    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Supabase-Sync");
        t.setDaemon(true);
        return t;
    });

    private SupabaseSync() {}

    // ── Cosmetics ─────────────────────────────────────────────────────────────

    /**
     * Register this player in the cosmetics table on first join.
     * Uses INSERT with ignore-duplicates so existing cosmetic choices are
     * NEVER overwritten — this only creates the row if it doesn't exist yet.
     */
    public static void registerPlayer(String playerUuid, String playerName) {
        if (!SupabaseClient.getInstance().isReady()) return;
        POOL.submit(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("player_uuid", playerUuid);
                body.addProperty("player_name", playerName);
                body.addProperty("cloth",    "None");
                body.addProperty("vest",     "None");
                body.addProperty("mask",     "None");
                body.addProperty("backpack", "None");
                body.addProperty("animation", "None");
                // insertIgnore = only creates the row on first join.
                // If the player already has a row (with cosmetics they chose),
                // this call does nothing — their data is preserved.
                SupabaseClient.getInstance().insertIgnore("cosmetics", body, "player_uuid");
            } catch (Exception e) {
                Client.warn("[SupabaseSync] registerPlayer error: {}", e.getMessage());
            }
        });
    }

    /**
     * Persist this player's cosmetic selection to Supabase asynchronously.
     * Called from {@code CosmeticManager.onCosmeticsChanged()}.
     */
    public static void pushCosmetics(String playerUuid, String playerName,
                                     String cloth, String vest, String mask, String backpack, String animation) {
        if (!SupabaseClient.getInstance().isReady()) return;
        POOL.submit(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("player_uuid", playerUuid);
                body.addProperty("player_name", playerName);
                body.addProperty("cloth",    cloth);
                body.addProperty("vest",     vest);
                body.addProperty("mask",     mask);
                body.addProperty("backpack", backpack);
                body.addProperty("animation", animation);
                SupabaseClient.getInstance().upsert("cosmetics", body, "player_uuid");
            } catch (Exception e) {
                Client.warn("[SupabaseSync] pushCosmetics error: {}", e.getMessage());
            }
        });
    }

    /**
     * Fetch another player's cosmetics from Supabase by UUID.
     * Returns null if not found or Supabase unavailable.
     * Runs synchronously — call from a background thread.
     */
    public static JsonObject fetchCosmetics(String playerUuid) {
        if (!SupabaseClient.getInstance().isReady()) return null;
        try {
            JsonArray rows = SupabaseClient.getInstance().select(
                    "cosmetics",
                    "cloth,vest,mask,backpack,animation&player_uuid=eq." + playerUuid + "&limit=1");
            if (rows != null && rows.size() > 0) return rows.get(0).getAsJsonObject();
        } catch (Exception e) {
            Client.warn("[SupabaseSync] fetchCosmetics error: {}", e.getMessage());
        }
        return null;
    }

    // ── Leaderboard ───────────────────────────────────────────────────────────

    /**
     * Upsert kill count for a player asynchronously.
     * Called from {@code KillTracker.recordKill()} after updating local state.
     */
    public static void pushKills(String playerUuid, String playerName, int elo) {
        if (!SupabaseClient.getInstance().isReady()) return;
        POOL.submit(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("player_uuid", playerUuid);
                body.addProperty("player_name", playerName);
                body.addProperty("elo", elo);
                // deaths column exists in table — default 0, not tracked client-side yet
                SupabaseClient.getInstance().upsert("leaderboard", body, "player_uuid");
            } catch (Exception e) {
                Client.warn("[SupabaseSync] pushKills error: {}", e.getMessage());
            }
        });
    }

    /**
     * Fetch top-N leaderboard rows sorted by kills descending.
     * Returns null on failure; call from a background thread.
     *
     * Each JsonObject in the returned array has: player_name (String), elo (int).
     */
    public static JsonArray fetchTopKills(int limit) {
        if (!SupabaseClient.getInstance().isReady()) return null;
        try {
            return SupabaseClient.getInstance().select(
                    "leaderboard",
                    "player_name,elo,deaths&order=elo.desc&limit=" + limit);
        } catch (Exception e) {
            Client.warn("[SupabaseSync] fetchTopKills error: {}", e.getMessage());
            return null;
        }
    }

    // ── Client Network (Global Sync) ──────────────────────────────────────────
    
    public static void updatePresence(String playerUuid, String playerName, String serverIp, int animMode) {
        if (!SupabaseClient.getInstance().isReady()) return;
        POOL.submit(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("player_uuid", playerUuid);
                body.addProperty("player_name", playerName);
                body.addProperty("server_ip", serverIp);
                body.addProperty("anim_mode", animMode);
                // Cập nhật thông tin Server hiện tại của người chơi
                SupabaseClient.getInstance().upsert("client_network", body, "player_uuid");
            } catch (Exception e) {}
        });
    }
    
    public static JsonArray fetchNetwork(String serverIp) {
        if (!SupabaseClient.getInstance().isReady()) return null;
        try {
            // Tải danh sách UUID, Tên và Animation Mode
            return SupabaseClient.getInstance().select("client_network", "player_uuid,player_name,anim_mode&server_ip=eq." + serverIp);
        } catch (Exception e) {
            return null;
        }
    }
}
