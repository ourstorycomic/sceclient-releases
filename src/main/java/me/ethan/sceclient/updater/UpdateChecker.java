package me.ethan.sceclient.updater;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.ethan.sceclient.Client;
import java.io.*;
import java.net.*;
import java.nio.file.*;

/**
 * Kiá»ƒm tra phiÃªn báº£n má»›i tá»« GitHub Releases.
 * Há»— trá»£ cáº£ public vÃ  private repository.
 */
public class UpdateChecker {
    // Repository public chá»‰ chá»©a releases (mÃ£ nguá»“n váº«n private)
    private static final String GITHUB_API = "https://api.github.com/repos/ourstorycomic/sceclient-releases/releases/latest";
    /** phiÃªn báº£n hiá»‡n táº¡i (Ä‘Æ°á»£c script tá»± Ä‘á»™ng cáº­p nháº­t khi release) */
    private static final String CURRENT_VERSION = "1.9.17";
    /** Used only when MANIFEST Implementation-Version is missing (e.g. some dev runs). */
    private static final String FALLBACK_VERSION = "1.9.14";
    private static volatile String cachedCurrentVersion;
    
    // KhÃ´ng cáº§n token cho public repo
    
    private String latestVersion;
    private String downloadUrl;
    private String changelog;
    private boolean updateAvailable = false;
    private boolean notified        = false;
    
    /**
     * Kiá»ƒm tra update tá»« GitHub API
     */
    public void checkForUpdates() {
        try {
            URL url = new URL(GITHUB_API);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json");
            conn.setRequestProperty("User-Agent", "SCEClient-Updater");
            
            // KhÃ´ng cáº§n token cho public repo
            
            if (conn.getResponseCode() == 200) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                reader.close();
                
                parseResponse(response.toString());
            } else {
                Client.warn("Update check failed: HTTP {} - {}", 
                    conn.getResponseCode(), 
                    conn.getResponseCode() == 404 ? "Repository private or no releases" : "Unknown error");
            }
            conn.disconnect();
        } catch (Exception e) {
            Client.warn("Could not check for updates: {}", e.getMessage());
        }
    }
    
    private void parseResponse(String json) {
        try {
            JsonParser parser = new JsonParser();
            JsonObject obj = parser.parse(json).getAsJsonObject();
            
            latestVersion = obj.get("tag_name").getAsString().replace("v", "");
            changelog = obj.has("body") ? obj.get("body").getAsString() : "No changelog available";
            
            // TÃ¬m Ä‘Ãºng file client JAR trong assets (trÃ¡nh chá»n installer/source nháº§m)
            if (obj.has("assets") && obj.get("assets").getAsJsonArray().size() > 0) {
                com.google.gson.JsonArray assets = obj.get("assets").getAsJsonArray();
                JsonObject fallbackJar = null;

                for (int i = 0; i < assets.size(); i++) {
                    JsonObject asset = assets.get(i).getAsJsonObject();
                    if (!asset.has("name") || !asset.has("browser_download_url")) {
                        continue;
                    }

                    String name = asset.get("name").getAsString();
                    String lower = name.toLowerCase();
                    if (!lower.endsWith(".jar")) {
                        continue;
                    }

                    if (lower.contains("installer") || lower.contains("sources") || lower.contains("javadoc") || lower.contains("tweaker")) {
                        continue;
                    }

                    if (fallbackJar == null) {
                        fallbackJar = asset;
                    }

                    // Prefer client/fat jar naming if available.
                    if (lower.contains("client")) {
                        downloadUrl = asset.get("browser_download_url").getAsString();
                        break;
                    }
                }

                if (downloadUrl == null && fallbackJar != null) {
                    downloadUrl = fallbackJar.get("browser_download_url").getAsString();
                }
            }
            
            String cur = getCurrentVersion();
            updateAvailable = isNewerVersion(cur, latestVersion);
            
            if (updateAvailable) {
                Client.info("Update available: {} -> {}", cur, latestVersion);
            } else {
                Client.info("Client is up to date ({})", cur);
            }
        } catch (Exception e) {
            Client.error("Failed to parse update response: {}", e.getMessage());
        }
    }
    
    /**
     * So sÃ¡nh version (há»— trá»£ format: 1.2.0, 1.2.0-BETA, etc.)
     */
    private boolean isNewerVersion(String current, String latest) {
        if (current == null || latest == null) return false;
        if (current.equals(latest)) return false;

        try {
            // TÃ¡ch pháº§n version chÃ­nh (bá» pháº§n Ä‘uÃ´i -BETA, -1.0, etc. náº¿u cÃ³)
            String currentBase = current.split("-")[0];
            String latestBase = latest.split("-")[0];

            String[] currentParts = currentBase.split("\\.");
            String[] latestParts = latestBase.split("\\.");
            
            for (int i = 0; i < Math.max(currentParts.length, latestParts.length); i++) {
                int currentNum = 0;
                int latestNum = 0;

                try {
                    currentNum = i < currentParts.length ? Integer.parseInt(currentParts[i].replaceAll("[^0-9]", "")) : 0;
                } catch (NumberFormatException e) {
                    // Náº¿u khÃ´ng pháº£i sá»‘, giá»¯ nguyÃªn 0 hoáº·c xá»­ lÃ½ tÃ¹y Ã½
                }

                try {
                    latestNum = i < latestParts.length ? Integer.parseInt(latestParts[i].replaceAll("[^0-9]", "")) : 0;
                } catch (NumberFormatException e) {
                    // Náº¿u khÃ´ng pháº£i sá»‘, giá»¯ nguyÃªn 0
                }
                
                if (latestNum > currentNum) return true;
                if (latestNum < currentNum) return false;
            }

            // Náº¿u pháº§n sá»‘ giá»‘ng nhau, kiá»ƒm tra xem cÃ³ báº£n nÃ o lÃ  beta/alpha khÃ´ng
            // Quy táº¯c: 1.6.0 (final) > 1.6.0-beta (pre-release)
            boolean currentIsPre = current.contains("-");
            boolean latestIsPre = latest.contains("-");

            if (currentIsPre && !latestIsPre) return true; // beta -> final
            if (!currentIsPre && latestIsPre) return false; // final -> beta (khÃ´ng update lÃ¹i)

            // Náº¿u cáº£ hai cÃ¹ng lÃ  beta hoáº·c cÃ¹ng lÃ  final, so sÃ¡nh chuá»—i
            return latest.compareTo(current) > 0;
        } catch (Exception e) {
            // TrÆ°á»ng há»£p lá»—i náº·ng, náº¿u chuá»—i khÃ¡c nhau thÃ¬ cho phÃ©p update (safety fallback)
            return !current.equals(latest);
        }
    }
    
    public boolean isUpdateAvailable() {
        return updateAvailable;
    }

    /**
     * Compatibility setter used by some GUI flows to suppress the toast
     * after users dismiss/skip an available update.
     */
    public void setUpdateAvailable(boolean updateAvailable) {
        this.updateAvailable = updateAvailable;
    }
    
    public String getLatestVersion() {
        return latestVersion;
    }
    
    public String getDownloadUrl() {
        return downloadUrl;
    }
    
    public String getChangelog() {
        return changelog;
    }
    
    public boolean isNotified() {
        return notified;
    }
    
    public void setNotified(boolean notified) {
        this.notified = notified;
    }

    /**
     * Tráº£ vá» phiÃªn báº£n hiá»‡n táº¡i mÃ  client Ä‘ang dÃ¹ng. DÃ¹ng Ä‘á»ƒ hiá»ƒn thá»‹ trong GUI.
     * Láº¥y tá»« MANIFEST (Implementation-Version) cá»§a JAR Ä‘ang cháº¡y â€” trÃ¹ng vá»›i {@code build.gradle version}.
     */
    public static String getCurrentVersion() {
        String c = cachedCurrentVersion;
        if (c != null) {
            return c;
        }
        synchronized (UpdateChecker.class) {
            c = cachedCurrentVersion;
            if (c != null) {
                return c;
            }
            Package pkg = UpdateChecker.class.getPackage();
            String v = pkg != null ? pkg.getImplementationVersion() : null;
            if (v == null || v.isEmpty()) {
                v = FALLBACK_VERSION;
            }
            cachedCurrentVersion = v;
            return v;
        }
    }
}
