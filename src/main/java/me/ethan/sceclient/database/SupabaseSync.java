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
                // 1. Identity Healing: Search if we have a better ID for this name already
                if (Client.cachedUuid == null && (playerUuid == null || !playerUuid.contains("-"))) {
                    JsonArray rows = SupabaseClient.getInstance().select("leaderboard", "player_uuid&player_name=eq." + playerName + "&limit=5");
                    if (rows != null) {
                        for (int i=0; i<rows.size(); i++) {
                            String f = rows.get(i).getAsJsonObject().get("player_uuid").getAsString();
                            if (f.contains("-")) {
                                Client.cachedUuid = f;
                                Client.info("[Identity] Healed local ID to {} on startup", f);
                                break;
                            }
                        }
                    }
                }
                
                String nUuid = normalizeUuid(playerUuid);
                JsonObject body = new JsonObject();
                body.addProperty("player_uuid", nUuid);
                body.addProperty("player_name", playerName);
                body.addProperty("cloth",    "None");
                body.addProperty("vest",     "None");
                body.addProperty("mask",     "None");
                body.addProperty("backpack", "None");
                body.addProperty("animation", "None");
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
        String nUuid = normalizeUuid(playerUuid);
        POOL.submit(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("player_uuid", nUuid);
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
        String nUuid = normalizeUuid(playerUuid);
        try {
            JsonArray rows = SupabaseClient.getInstance().select(
                    "cosmetics",
                    "flag_id,cloth,vest,mask,backpack,animation&player_uuid=eq." + nUuid + "&limit=1");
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
        String nUuid = normalizeUuid(playerUuid);
        POOL.submit(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("player_uuid", nUuid);
                body.addProperty("player_name", playerName);
                body.addProperty("elo", elo);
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
                // Using 'elo,role' from user schema
                return SupabaseClient.getInstance().select(
                        "leaderboard",
                        "player_uuid,player_name,elo,role&order=elo.desc&limit=" + limit);
        } catch (Exception e) {
            Client.warn("[SupabaseSync] fetchTopKills error: {}", e.getMessage());
            return null;
        }
    }

    public static JsonObject fetchFullProfile(String uuid, String fallbackName) {
        if (!SupabaseClient.getInstance().isReady()) return null;
        String nUuid = normalizeUuid(uuid);
        try {
            JsonObject profile = new JsonObject();
            JsonObject statsObj = null;
            JsonObject cosObj = null;

            // 1. PRIMARY SEARCH: Attempt to find data using normalized 36-char UUID
            if (nUuid.contains("-")) {
                JsonArray sRows = SupabaseClient.getInstance().select("leaderboard", 
                        "player_uuid,player_name,elo,role&player_uuid=eq." + nUuid + "&limit=1");
                if (sRows != null && sRows.size() > 0) statsObj = sRows.get(0).getAsJsonObject();
                
                JsonArray cRows = SupabaseClient.getInstance().select("cosmetics", 
                        "bio,banner_id,flag_id,cloth,vest,mask,backpack,animation,player_uuid&player_uuid=eq." + nUuid + "&limit=1");
                if (cRows != null && cRows.size() > 0) cosObj = cRows.get(0).getAsJsonObject();
            }

            // 2. HEALING FALLBACK: If split rows exist (Bio vs Cosmetics), search by Name and MERGE them
            if (fallbackName != null && !fallbackName.isEmpty()) {
                JsonArray sCands = SupabaseClient.getInstance().select("leaderboard", 
                        "player_uuid,player_name,elo,role&player_name=eq." + fallbackName + "&limit=5");
                JsonArray cCands = SupabaseClient.getInstance().select("cosmetics", 
                        "bio,banner_id,flag_id,cloth,vest,mask,backpack,animation,player_uuid,player_name&player_name=eq." + fallbackName + "&limit=5");

                // Aggregator for Stats
                if (statsObj == null && sCands != null && sCands.size() > 0) {
                    statsObj = sCands.get(0).getAsJsonObject();
                    for (int i = 0; i < sCands.size(); i++) {
                        JsonObject c = sCands.get(i).getAsJsonObject();
                        if (c.has("player_uuid") && c.get("player_uuid").getAsString().contains("-")) {
                            statsObj = c; break;
                        }
                    }
                }

                // 2.2 Aggregator for Cosmetics (MERGE Rows: Only if they are linked)
                if (cCands != null && cCands.size() > 0) {
                    if (cosObj == null) cosObj = new JsonObject();
                    
                    // IF we already have a UUID-based cosm row, ONLY pick up rows that match that same UUID
                    String baseUuid = cosObj.has("player_uuid") ? cosObj.get("player_uuid").getAsString() : null;

                    for (int i = 0; i < cCands.size(); i++) {
                        JsonObject c = cCands.get(i).getAsJsonObject();
                        String cU = c.has("player_uuid") ? c.get("player_uuid").getAsString() : "";
                        
                        boolean isGeneric = cU.isEmpty() || !cU.contains("-");
                        boolean isExactMatch = baseUuid != null && cU.equals(baseUuid);
                        
                        // Merge logic: either it's an exact match, or the candidate is a legacy 'generic' row
                        if (baseUuid == null || isExactMatch || isGeneric) {
                            copyMissingProps(c, cosObj);
                        }
                    }
                }
            }

            if (statsObj != null) {
                profile.add("stats", statsObj);
                if (!profile.has("found_uuid") && statsObj.has("player_uuid")) 
                    profile.addProperty("found_uuid", statsObj.get("player_uuid").getAsString());
            }
            if (cosObj != null && cosObj.entrySet().size() > 0) {
                profile.add("cosmetics", cosObj);
                if (!profile.has("found_uuid") && cosObj.has("player_uuid")) 
                    profile.addProperty("found_uuid", cosObj.get("player_uuid").getAsString());
            }

            if (profile.has("found_uuid")) {
                String fU = profile.get("found_uuid").getAsString();
                if (fU.contains("-") && fU.length() > 20) {
                    // CRITICAL: Only lock identity if this profile belongs to the LOCAL PLAYER
                    String myN = net.minecraft.client.Minecraft.getMinecraft().getSession().getUsername();
                    if (fallbackName != null && fallbackName.equalsIgnoreCase(myN)) {
                        me.ethan.sceclient.Client.cachedUuid = fU;
                        me.ethan.sceclient.Client.info("[Identity] Global Sync: Locked official ID for {} -> {}", fallbackName, fU);
                        
                        // 4. PURGE ZOMBIE ROWS: Only for yourself
                        POOL.submit(() -> purgeLegacyRow(fallbackName, fU));
                    }
                }
            }

            return (profile.has("stats") || profile.has("cosmetics")) ? profile : null;
        } catch (Exception e) {
            Client.warn("[SupabaseSync] fetchFullProfile critical error: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Consolidates a legacy name-based row into a real dashed UUID row, then deletes the legacy row.
     */
    private static void purgeLegacyRow(String legacyName, String officialUuid) {
        try {
            // 1. Fetch any data from the generic name row
            JsonArray lStats = SupabaseClient.getInstance().select("leaderboard", "elo,role&player_uuid=eq." + legacyName);
            JsonArray lCos   = SupabaseClient.getInstance().select("cosmetics", "bio,banner_id,flag_id,cloth,vest,mask,backpack,animation&player_uuid=eq." + legacyName);
            
            if ((lStats != null && lStats.size() > 0) || (lCos != null && lCos.size() > 0)) {
                Client.info("[Identity] Purging legacy row for {}...", legacyName);
                
                // 2. Push data to official row (Supabase upsert with conflict on player_uuid)
                if (lStats != null && lStats.size() > 0) {
                    JsonObject sObj = lStats.get(0).getAsJsonObject();
                    sObj.addProperty("player_uuid", officialUuid);
                    SupabaseClient.getInstance().upsert("leaderboard", sObj, "player_uuid");
                }
                if (lCos != null && lCos.size() > 0) {
                    JsonObject cObj = lCos.get(0).getAsJsonObject();
                    cObj.addProperty("player_uuid", officialUuid);
                    SupabaseClient.getInstance().upsert("cosmetics", cObj, "player_uuid");
                }
                
                // 3. DELETE the zombie row
                SupabaseClient.getInstance().delete("leaderboard", "player_uuid=eq." + legacyName);
                SupabaseClient.getInstance().delete("cosmetics", "player_uuid=eq." + legacyName);
                Client.info("[Identity] Purge complete. {} is now fully verified.", legacyName);
            }
        } catch (Exception e) {
            Client.warn("[Identity] Purge failed: {}", e.getMessage());
        }
    }

    private static void copyMissingProps(JsonObject src, JsonObject dest) {
        for (java.util.Map.Entry<String, com.google.gson.JsonElement> entry : src.entrySet()) {
            boolean isMissing = !dest.has(entry.getKey()) || dest.get(entry.getKey()).isJsonNull();
            
            if (!isMissing && dest.get(entry.getKey()).isJsonPrimitive()) {
                String val = dest.get(entry.getKey()).getAsString();
                if (val == null || val.isEmpty() || val.equals("None")) {
                    isMissing = true;
                }
            }

            if (isMissing && src.has(entry.getKey()) && !src.get(entry.getKey()).isJsonNull()) {
                dest.add(entry.getKey(), entry.getValue());
            }
        }
    }

    /**
     * Update player profile (Bio + Banner selection) asynchronously.
     */
    public static void pushProfileUpdate(String playerUuid, String playerName, String bio, String bannerId, String flagId) {
        if (!SupabaseClient.getInstance().isReady()) return;
        String nUuid = normalizeUuid(playerUuid);
        POOL.submit(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("player_uuid", nUuid);
                body.addProperty("player_name", playerName);
                body.addProperty("bio", bio);
                body.addProperty("banner_id", bannerId);
                body.addProperty("flag_id", flagId);
                SupabaseClient.getInstance().upsert("cosmetics", body, "player_uuid");
            } catch (Exception e) {
                Client.warn("[SupabaseSync] pushProfileUpdate error: {}", e.getMessage());
            }
        });
    }

    // ── Client Network (Global Sync) ──────────────────────────────────────────
    
    public static void updatePresence(String playerUuid, String playerName, String serverIp, int animMode) {
        if (!SupabaseClient.getInstance().isReady()) return;
        String nUuid = normalizeUuid(playerUuid);
        POOL.submit(() -> {
            try {
                java.util.TimeZone tz = java.util.TimeZone.getTimeZone("UTC");
                java.text.DateFormat df = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
                df.setTimeZone(tz);
                String now = df.format(new java.util.Date());
                JsonObject body = new JsonObject();
                body.addProperty("player_uuid", nUuid);
                body.addProperty("player_name", playerName);
                body.addProperty("server_ip", serverIp);
                body.addProperty("anim_mode", animMode);
                body.addProperty("updated_at", now);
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

    public static JsonArray fetchRolesAndElo(String uuidListString) {
        if (!SupabaseClient.getInstance().isReady()) return null;
        try {
            return SupabaseClient.getInstance().select("leaderboard", "player_uuid,elo,role&player_uuid=in.(" + uuidListString + ")");
        } catch (Exception e) {
            Client.warn("[SupabaseSync] fetchRolesAndElo error: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Fetch the total number of active players in the client network.
     * Returns -1 on failure.
     */
    public static int fetchTotalActivePlayers(String query) {
        if (!SupabaseClient.getInstance().isReady()) return -1;
        return SupabaseClient.getInstance().fetchCount("client_network", query);
    }

    public static String normalizeUuid(String uuid) {
        if (uuid == null) return "unknown";
        if (Client.cachedUuid != null && !uuid.contains("-")) {
             return Client.cachedUuid;
        }
        if (uuid.length() == 32) return uuid.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
        return uuid;
    }
}
