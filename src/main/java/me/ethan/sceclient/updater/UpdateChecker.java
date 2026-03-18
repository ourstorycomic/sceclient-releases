package me.ethan.sceclient.updater;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.ethan.sceclient.Client;
import java.io.*;
import java.net.*;
import java.nio.file.*;

/**
 * Kiểm tra phiên bản mới từ GitHub Releases.
 * Hỗ trợ cả public và private repository.
 */
public class UpdateChecker {
    // Repository public chỉ chứa releases (mã nguồn vẫn private)
    private static final String GITHUB_API = "https://api.github.com/repos/ourstorycomic/sceclient-releases/releases/latest";
    private static final String CURRENT_VERSION = "beta-1.0";
    
    // Không cần token cho public repo
    
    private String latestVersion;
    private String downloadUrl;
    private String changelog;
    private boolean updateAvailable = false;
    
    /**
     * Kiểm tra update từ GitHub API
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
            
            // Không cần token cho public repo
            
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
            
            // Tìm file JAR trong assets
            if (obj.has("assets") && obj.get("assets").getAsJsonArray().size() > 0) {
                JsonObject asset = obj.get("assets").getAsJsonArray().get(0).getAsJsonObject();
                downloadUrl = asset.get("browser_download_url").getAsString();
            }
            
            updateAvailable = isNewerVersion(CURRENT_VERSION, latestVersion);
            
            if (updateAvailable) {
                Client.info("Update available: {} -> {}", CURRENT_VERSION, latestVersion);
            } else {
                Client.info("Client is up to date ({})", CURRENT_VERSION);
            }
        } catch (Exception e) {
            Client.error("Failed to parse update response: {}", e.getMessage());
        }
    }
    
    /**
     * So sánh version (hỗ trợ format: 1.2.0, 1.2.0-BETA, etc.)
     */
    private boolean isNewerVersion(String current, String latest) {
        try {
            String[] currentParts = current.split("-")[0].split("\\.");
            String[] latestParts = latest.split("-")[0].split("\\.");
            
            for (int i = 0; i < Math.max(currentParts.length, latestParts.length); i++) {
                int currentNum = i < currentParts.length ? Integer.parseInt(currentParts[i]) : 0;
                int latestNum = i < latestParts.length ? Integer.parseInt(latestParts[i]) : 0;
                
                if (latestNum > currentNum) return true;
                if (latestNum < currentNum) return false;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }
    
    public boolean isUpdateAvailable() {
        return updateAvailable;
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
    
    /**
     * Trả về phiên bản hiện tại mà client đang dùng. Dùng để hiển thị trong GUI.
     */
    public static String getCurrentVersion() {
        return CURRENT_VERSION;
    }
}
