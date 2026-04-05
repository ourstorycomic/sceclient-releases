package me.ethan.sceclient.database;

import com.google.gson.*;
import me.ethan.sceclient.Client;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Lightweight Supabase REST client.
 *
 * Credentials are read from /sceclient.json at runtime:
 *   "supabase": { "url": "...", "anonKey": "..." }
 *
 * Usage:
 *   SupabaseClient db = SupabaseClient.getInstance();
 *   JsonArray rows   = db.select("leaderboard", "player_name,kills&order=kills.desc&limit=10");
 *   db.upsert("cosmetics", json, "player_uuid");
 */
public class SupabaseClient {

    private static SupabaseClient INSTANCE;

    private String url;
    private String anonKey;
    private boolean ready = false;

    private static final int TIMEOUT_MS = 6000;

    private SupabaseClient() {}

    public static SupabaseClient getInstance() {
        if (INSTANCE == null) INSTANCE = new SupabaseClient();
        return INSTANCE;
    }

    /**
     * Load credentials from a parsed sceclient.json root object.
     * Called by GeneralConfig after reading the embedded resource.
     */
    public void init(JsonObject root) {
        try {
            JsonObject sb = root.getAsJsonObject("supabase");
            if (sb == null) return;
            url    = sb.get("url").getAsString().replaceAll("/+$", "");
            anonKey = sb.get("anonKey").getAsString();
            ready  = true;
            Client.info("[Supabase] Initialized — {}", url);
        } catch (Exception e) {
            Client.warn("[Supabase] Failed to init: {}", e.getMessage());
        }
    }

    public boolean isReady() { return ready; }

    public String getUrl() { return url; }

    public String getAnonKey() { return anonKey; }

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * SELECT rows from a table.
     *
     * @param table   table name
     * @param query   PostgREST query string, e.g. "player_name,kills&order=kills.desc&limit=10"
     * @return JsonArray of rows, or null on failure
     */
    public JsonArray select(String table, String query) {
        if (!ready) return null;
        try {
            String endpoint = url + "/rest/v1/" + table + "?select=" + query;
            String response = get(endpoint);
            if (response == null) return null;
            JsonElement el = new JsonParser().parse(response);
            return el.isJsonArray() ? el.getAsJsonArray() : null;
        } catch (Exception e) {
            Client.warn("[Supabase] select error: {}", e.getMessage());
            return null;
        }
    }

    /**
     * INSERT or UPDATE a row (upsert).
     *
     * @param table      table name
     * @param body       JSON object to insert/update
     * @param onConflict column name to resolve conflicts on (e.g. "player_uuid")
     * @return true on success
     */
    public boolean upsert(String table, JsonObject body, String onConflict) {
        if (!ready) return false;
        try {
            String endpoint = url + "/rest/v1/" + table + "?on_conflict=" + onConflict;
            int code = post(endpoint, body.toString(), "POST",
                    new String[]{"Prefer", "resolution=merge-duplicates"});
            return code == 201 || code == 204 || code == 200;
        } catch (Exception e) {
            Client.warn("[Supabase] upsert error: {}", e.getMessage());
            return false;
        }
    }

    /**
     * INSERT a row only if no row with the same {@code onConflict} column value
     * already exists. Existing rows are left completely untouched.
     *
     * Use this for "first-time registration" writes where you must not
     * overwrite data the user has already saved.
     *
     * @param table      table name
     * @param body       JSON object to insert
     * @param onConflict column name to check for conflict (must have UNIQUE constraint)
     * @return true on success (201 = inserted, 200 = already existed, both OK)
     */
    public boolean insertIgnore(String table, JsonObject body, String onConflict) {
        if (!ready) return false;
        try {
            String endpoint = url + "/rest/v1/" + table + "?on_conflict=" + onConflict;
            int code = post(endpoint, body.toString(), "POST",
                    new String[]{"Prefer", "resolution=ignore-duplicates"});
            return code == 201 || code == 200;
        } catch (Exception e) {
            Client.warn("[Supabase] insertIgnore error: {}", e.getMessage());
            return false;
        }
    }

    /**
     * DELETE rows from a table.
     *
     * @param table table name
     * @param query filtering query, e.g. "player_uuid=eq.SCEClientUser"
     * @return true on success
     */
    public boolean delete(String table, String query) {
        if (!ready) return false;
        try {
            String endpoint = url + "/rest/v1/" + table + "?" + query;
            int code = post(endpoint, null, "DELETE");
            return code >= 200 && code < 300;
        } catch (Exception e) {
            Client.warn("[Supabase] delete error: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Call a Supabase Edge Function.
     *
     * @param functionName  function slug (e.g. "update-stats")
     * @param body          JSON body
     * @return response body string, or null on failure
     */
    public String callFunction(String functionName, JsonObject body) {
        if (!ready) return null;
        try {
            String endpoint = url + "/functions/v1/" + functionName;
            HttpURLConnection conn = openConnection(endpoint, "POST");
            if (body != null) writeBody(conn, body.toString());
            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                return readStream(conn.getInputStream());
            } else {
                Client.warn("[Supabase] function {} returned {}", functionName, code);
                return null;
            }
        } catch (Exception e) {
            Client.warn("[Supabase] function error: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Get the total row count of a table.
     *
     * @param table table name
     * @param query filtering query (optional)
     * @return total count, or -1 on failure
     */
    public int fetchCount(String table, String query) {
        if (!ready) return -1;
        try {
            String endpoint = url + "/rest/v1/" + table + "?select=player_uuid&limit=1";
            if (query != null && !query.isEmpty()) endpoint += "&" + query;
            
            HttpURLConnection conn = openConnection(endpoint, "GET");
            conn.setRequestProperty("Prefer", "count=exact");
            int code = conn.getResponseCode();
            if (code == 200 || code == 206) {
                String range = conn.getHeaderField("Content-Range");
                if (range != null && range.contains("/")) {
                    String countStr = range.substring(range.lastIndexOf("/") + 1).trim();
                    try {
                        return Integer.parseInt(countStr);
                    } catch (NumberFormatException nfe) {
                        return -1;
                    }
                }
            }
        } catch (Exception e) {
            Client.warn("[Supabase] fetchCount error: {}", e.getMessage());
        }
        return -1;
    }

    // ── HTTP helpers ──────────────────────────────────────────────────────────

    private String get(String endpoint) throws Exception {
        HttpURLConnection conn = openConnection(endpoint, "GET");
        conn.setRequestProperty("Range", "0-49"); // limit to 50 rows by default
        int code = conn.getResponseCode();
        if (code >= 200 && code < 300) return readStream(conn.getInputStream());
        
        // Log Error Body for easier diagnostics
        String err = readStream(conn.getErrorStream());
        Client.warn("[Supabase] GET {} Error {}: {}", endpoint, code, (err == null || err.isEmpty()) ? "No error details" : err);
        return null;
    }

    /** Returns HTTP response code. */
    private int post(String endpoint, String json, String method, String[]... extraHeaders)
            throws Exception {
        HttpURLConnection conn = openConnection(endpoint, method);
        for (String[] h : extraHeaders) if (h.length == 2) conn.setRequestProperty(h[0], h[1]);
        writeBody(conn, json);
        
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            String err = readStream(conn.getErrorStream());
            Client.warn("[Supabase] {} {} Error {}: {}", method, endpoint, code, (err == null || err.isEmpty()) ? "No error details" : err);
        }
        return code;
    }

    private HttpURLConnection openConnection(String endpoint, String method) throws Exception {
        URL u = new URL(endpoint);
        HttpURLConnection conn = (HttpURLConnection) u.openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(TIMEOUT_MS);
        conn.setReadTimeout(TIMEOUT_MS);
        conn.setRequestProperty("apikey", anonKey);
        conn.setRequestProperty("Authorization", "Bearer " + anonKey);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Accept", "application/json");
        return conn;
    }

    private static void writeBody(HttpURLConnection conn, String json) throws Exception {
        conn.setDoOutput(true);
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        conn.setRequestProperty("Content-Length", String.valueOf(bytes.length));
        try (OutputStream os = conn.getOutputStream()) { os.write(bytes); }
    }

    private static String readStream(InputStream is) throws Exception {
        if (is == null) return null;
        try (Scanner sc = new Scanner(is, "UTF-8").useDelimiter("\\A")) {
            return sc.hasNext() ? sc.next() : "";
        }
    }
}
