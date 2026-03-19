package me.ethan.sceclient.utils;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;

import java.io.*;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Persists multiple saved accounts to  <mcDataDir>/sce Client/accounts.json.
 *
 * Each entry carries enough data to silently restore a session:
 *  – Microsoft accounts use the stored MS refresh_token to get a fresh MC access token.
 *  – Offline accounts just need a username + UUID.
 */
public class AccountStorage {

    public static final String TYPE_MICROSOFT = "microsoft";
    public static final String TYPE_OFFLINE   = "offline";

    private static AccountStorage instance;

    public static synchronized AccountStorage getInstance() {
        if (instance == null) instance = new AccountStorage();
        return instance;
    }

    // -------------------------------------------------------------------------

    public static class SavedAccount {
        public String type;
        public String username;
        public String uuid;
        public String accessToken;    // current MC token (MS) or "0" (offline)
        public String refreshToken;   // MS refresh token; null for offline

        public SavedAccount() {}

        public SavedAccount(String type, String username, String uuid,
                            String accessToken, String refreshToken) {
            this.type         = type;
            this.username     = username;
            this.uuid         = uuid;
            this.accessToken  = accessToken;
            this.refreshToken = refreshToken;
        }
    }

    // -------------------------------------------------------------------------

    private final List<SavedAccount> accounts = new ArrayList<>();
    private String activeUuid = null;

    private AccountStorage() { load(); }

    public List<SavedAccount> getAccounts() {
        return Collections.unmodifiableList(accounts);
    }

    public String getActiveUuid() { return activeUuid; }

    /** Add or update by UUID; marks account as active. */
    public synchronized void addOrUpdateAccount(String type, String username,
                                                String uuid, String accessToken,
                                                String refreshToken) {
        accounts.removeIf(a -> a.uuid.equals(uuid));
        accounts.add(new SavedAccount(type, username, uuid, accessToken, refreshToken));
        activeUuid = uuid;
        save();
    }

    public synchronized void removeAccount(String uuid) {
        accounts.removeIf(a -> a.uuid.equals(uuid));
        if (uuid.equals(activeUuid)) activeUuid = null;
        save();
    }

    public synchronized void setActive(String uuid) {
        this.activeUuid = uuid;
        save();
    }

    /** Update tokens after a silent refresh. */
    public synchronized void updateTokens(String uuid, String accessToken, String refreshToken) {
        for (SavedAccount acc : accounts) {
            if (acc.uuid.equals(uuid)) {
                acc.accessToken  = accessToken;
                acc.refreshToken = refreshToken;
                break;
            }
        }
        save();
    }

    // -------------------------------------------------------------------------
    // Persistence
    // -------------------------------------------------------------------------

    private File getStorageFile() {
        File dir = new File(Minecraft.getMinecraft().mcDataDir, "SCEClient-1.8.9");
        dir.mkdirs();
        return new File(dir, "accounts.json");
    }

    private synchronized void load() {
        File f = getStorageFile();
        if (!f.exists()) return;
        try (Reader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
            JsonObject root = new JsonParser().parse(r).getAsJsonObject();
            activeUuid = root.has("activeAccount") ? root.get("activeAccount").getAsString() : null;
            if (root.has("accounts")) {
                for (JsonElement el : root.getAsJsonArray("accounts")) {
                    JsonObject a = el.getAsJsonObject();
                    accounts.add(new SavedAccount(
                            a.get("type").getAsString(),
                            a.get("username").getAsString(),
                            a.get("uuid").getAsString(),
                            a.has("accessToken")  ? a.get("accessToken").getAsString()  : "0",
                            a.has("refreshToken") ? a.get("refreshToken").getAsString() : null
                    ));
                }
            }
        } catch (Exception ignored) {}
    }

    public synchronized void save() {
        try (Writer w = new OutputStreamWriter(
                new FileOutputStream(getStorageFile()), StandardCharsets.UTF_8)) {
            JsonObject root = new JsonObject();
            if (activeUuid != null) root.addProperty("activeAccount", activeUuid);
            JsonArray arr = new JsonArray();
            for (SavedAccount acc : accounts) {
                JsonObject a = new JsonObject();
                a.addProperty("type",        acc.type);
                a.addProperty("username",    acc.username);
                a.addProperty("uuid",        acc.uuid);
                a.addProperty("accessToken", acc.accessToken != null ? acc.accessToken : "0");
                if (acc.refreshToken != null) a.addProperty("refreshToken", acc.refreshToken);
                arr.add(a);
            }
            root.add("accounts", arr);
            new GsonBuilder().setPrettyPrinting().create().toJson(root, w);
        } catch (Exception ignored) {}
    }

    // -------------------------------------------------------------------------
    // Session helper (reflection – Minecraft.session is private final)
    // -------------------------------------------------------------------------

    public static void applySession(Session session) {
        try {
            Field f;
            try {
                f = Minecraft.class.getDeclaredField("session");
            } catch (NoSuchFieldException e) {
                // Fallback to obfuscated name in 1.8.9
                f = Minecraft.class.getDeclaredField("field_71449_j");
            }
            f.setAccessible(true);
            f.set(Minecraft.getMinecraft(), session);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
