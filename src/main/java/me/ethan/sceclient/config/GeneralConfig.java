package me.ethan.sceclient.config;

import me.ethan.sceclient.config.utils.*;
import java.io.*;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.utils.*;
import java.util.*;
import me.ethan.sceclient.*;
import me.ethan.sceclient.database.SupabaseClient;
import com.google.gson.*;

public class GeneralConfig extends Config
{
    public static final GeneralConfig INSTANCE;
    
    public GeneralConfig() {
        super("general", "json", 0.1);
    }
    
    @Override
    public void saveConfig() {
        this.createStructure();
        final JsonObject configFileJson = new JsonObject();
        configFileJson.addProperty("version", (Number)this.version);
        try {
            final BufferedWriter writer = new BufferedWriter(new FileWriter(this.configFile));
            try {
                for (final Setting setting : SettingsManager.INSTANCE.settings) {
                    if (!setting.hasValue()) {
                        continue;
                    }
                    SettingWrapper.addSettingKey(configFileJson, setting, setting.getObject());
                }
                writer.write(new GsonBuilder().setPrettyPrinting().create().toJson(new JsonParser().parse(configFileJson.toString())));
            }
            finally {
                if (Collections.singletonList(writer).get(0) != null) {
                    writer.close();
                }
            }
        }
        catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @Override
    public void loadConfig() {
        this.createStructure();
        final JsonObject configFileJson = this.loadJsonFile(this.configFile);
        this.getNonNull(configFileJson, "version", jsonElement -> Client.info("Detected " + this.name + " version: " + jsonElement.getAsDouble() + " => " + this.version, new Object[0]));
        for (final Setting setting : SettingsManager.INSTANCE.settings) {
            if (!setting.hasValue()) {
                continue;
            }
            this.getNonNull(configFileJson, setting.getKey(), jsonElement -> SettingWrapper.setValue(setting, jsonElement));
        }
    }

    /**
     * Load API keys from a classpath resource (embedded JSON file).
     * Silently ignored if the resource does not exist or cannot be parsed.
     */
    public void loadConfigFromResource(String resourcePath) {
        try {
            java.io.InputStream in = GeneralConfig.class.getResourceAsStream(resourcePath);
            if (in == null) return;
            java.util.Scanner scanner = new java.util.Scanner(in, "UTF-8").useDelimiter("\\A");
            String content = scanner.hasNext() ? scanner.next() : "";
            scanner.close();
            in.close();
            JsonObject root = new JsonParser().parse(content).getAsJsonObject();
            mergePrimitiveJson(root);
            SupabaseClient.getInstance().init(root);
        } catch (Exception e) {
            Client.info("Could not load resource config " + resourcePath + ": " + e, new Object[0]);
        }
    }

    /**
     * Fetch a remote JSON file and merge its primitive fields into settings.
     * Silently ignored if the request fails or the JSON is malformed.
     */
    public void loadConfigFromUrl(String urlString) {
        try {
            java.net.URL url = new java.net.URL(urlString);
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setRequestProperty("User-Agent", "SceClient/1.0");
            if (conn.getResponseCode() != 200) { conn.disconnect(); return; }
            java.util.Scanner scanner = new java.util.Scanner(conn.getInputStream(), "UTF-8").useDelimiter("\\A");
            String content = scanner.hasNext() ? scanner.next() : "";
            scanner.close();
            conn.disconnect();
            if (content.isEmpty()) return;
            com.google.gson.JsonElement el = new JsonParser().parse(content);
            if (!el.isJsonObject()) return;
            mergePrimitiveJson(el.getAsJsonObject());
        } catch (Exception e) {
            Client.info("Could not load config URL " + urlString + ": " + e, new Object[0]);
        }
    }

    /**
     * Merge all JSON primitive fields into matching Settings.
     * Also handles the {@code spotifyCredentials} array format:
     * <pre>[ {"id": "...", "secret": "..."}, ... ]</pre>
     */
    private void mergePrimitiveJson(JsonObject json) {
        if (json == null) return;

        // ── spotifyCredentials array: stored in sceclient.json, read at runtime
        // by MusicManager.readSpotifyPairsFromResource(); no module setting needed.

        // ── merge remaining primitive fields into all module settings ─────────
        // Iterate JSON entries case-insensitively against every module's settings.
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if (!entry.getValue().isJsonPrimitive()) continue;
            String jsonKey = entry.getKey();
            outer:
            for (me.ethan.sceclient.features.Module module :
                    me.ethan.sceclient.features.ModuleManager.INSTANCE.modules) {
                for (final Setting setting : module.settings) {
                    if (setting.hasValue() && jsonKey.equalsIgnoreCase(setting.getKey())) {
                        SettingWrapper.setValue(setting, entry.getValue());
                        break outer;
                    }
                }
            }
        }
    }

    static {
        INSTANCE = new GeneralConfig();
    }
}
