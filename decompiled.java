/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonParser
 *  me.ethan.sceclient.Client
 */
package me.ethan.sceclient.updater;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import me.ethan.sceclient.Client;

public class UpdateChecker {
    private static final String GITHUB_API = "https://api.github.com/repos/ourstorycomic/sceclient-releases/releases/latest";
    private static final String CURRENT_VERSION = "1.3.4";
    private String latestVersion;
    private String downloadUrl;
    private String changelog;
    private boolean updateAvailable = false;

    public void checkForUpdates() {
        try {
            URL url = new URL(GITHUB_API);
            HttpURLConnection conn = (HttpURLConnection)url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json");
            conn.setRequestProperty("User-Agent", "SCEClient-Updater");
            if (conn.getResponseCode() == 200) {
                String line;
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                reader.close();
                this.parseResponse(response.toString());
            } else {
                Client.warn((Object)"Update check failed: HTTP {} - {}", (Object[])new Object[]{conn.getResponseCode(), conn.getResponseCode() == 404 ? "Repository private or no releases" : "Unknown error"});
            }
            conn.disconnect();
        }
        catch (Exception e) {
            Client.warn((Object)"Could not check for updates: {}", (Object[])new Object[]{e.getMessage()});
        }
    }

    private void parseResponse(String json) {
        try {
            JsonParser parser = new JsonParser();
            JsonObject obj = parser.parse(json).getAsJsonObject();
            this.latestVersion = obj.get("tag_name").getAsString().replace("v", "");
            String string = this.changelog = obj.has("body") ? obj.get("body").getAsString() : "No changelog available";
            if (obj.has("assets") && obj.get("assets").getAsJsonArray().size() > 0) {
                JsonObject asset = obj.get("assets").getAsJsonArray().get(0).getAsJsonObject();
                this.downloadUrl = asset.get("browser_download_url").getAsString();
            }
            this.updateAvailable = this.isNewerVersion(CURRENT_VERSION, this.latestVersion);
            if (this.updateAvailable) {
                Client.info((Object)"Update available: {} -> {}", (Object[])new Object[]{CURRENT_VERSION, this.latestVersion});
            } else {
                Client.info((Object)"Client is up to date ({})", (Object[])new Object[]{CURRENT_VERSION});
            }
        }
        catch (Exception e) {
            Client.error((Object)"Failed to parse update response: {}", (Object[])new Object[]{e.getMessage()});
        }
    }

    private boolean isNewerVersion(String current, String latest) {
        try {
            String[] currentParts = current.split("-")[0].split("\\.");
            String[] latestParts = latest.split("-")[0].split("\\.");
            for (int i = 0; i < Math.max(currentParts.length, latestParts.length); ++i) {
                int latestNum;
                int currentNum = i < currentParts.length ? Integer.parseInt(currentParts[i]) : 0;
                int n = latestNum = i < latestParts.length ? Integer.parseInt(latestParts[i]) : 0;
                if (latestNum > currentNum) {
                    return true;
                }
                if (latestNum >= currentNum) continue;
                return false;
            }
            return false;
        }
        catch (Exception e) {
            return false;
        }
    }

    public boolean isUpdateAvailable() {
        return this.updateAvailable;
    }

    public String getLatestVersion() {
        return this.latestVersion;
    }

    public String getDownloadUrl() {
        return this.downloadUrl;
    }

    public String getChangelog() {
        return this.changelog;
    }

    public static String getCurrentVersion() {
        return CURRENT_VERSION;
    }
}
