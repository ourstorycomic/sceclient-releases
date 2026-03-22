package me.ethan.sceclient.updater;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.ethan.sceclient.Client;
import java.io.*;
import java.net.*;

/**
 * Update checker sử dụng Cloudflare R2 (miễn phí 10GB)
 * Hoặc bất kỳ hosting nào khác
 */
public class CloudflareUpdateChecker {
    // URL tới file JSON chứa thông tin version mới nhất
    private static final String VERSION_CHECK_URL = "https://your-domain.com/sceclient/version.json";
    // URL base để download file JAR
    private static final String DOWNLOAD_BASE_URL = "https://your-domain.com/sceclient/releases/";
    private static final String CURRENT_VERSION = "1.2.0-BETA";
    
    private String latestVersion;
    private String downloadUrl;
    private String changelog;
    private boolean updateAvailable = false;
    
    /**
     * Kiểm tra update từ hosting riêng
     */
    public void checkForUpdates() {
        try {
            URL url = new URL(VERSION_CHECK_URL);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setRequestProperty("User-Agent", "SCEClient-Updater");
            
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
                Client.warn("Update check failed: HTTP {}", conn.getResponseCode());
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
            
            latestVersion = obj.get("version").getAsString();
            changelog = obj.has("changelog") ? obj.get("changelog").getAsString() : "No changelog available";
            
            // Tạo download URL
            String fileName = obj.has("filename") ? obj.get("filename").getAsString() : 
                             "SCEClient-" + latestVersion + ".jar";
            downloadUrl = DOWNLOAD_BASE_URL + fileName;
            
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
    
    public boolean isUpdateAvailable() { return updateAvailable; }
    public String getLatestVersion() { return latestVersion; }
    public String getDownloadUrl() { return downloadUrl; }
    public String getChangelog() { return changelog; }
}

/*
Ví dụ file version.json cần upload lên hosting:
{
    "version": "1.2.1",
    "filename": "SCEClient-1.2.1.jar",
    "changelog": "- Sửa lỗi crash\n- Thêm tính năng mới\n- Cải thiện hiệu suất",
    "release_date": "2026-03-12",
    "download_size": "15.2 MB",
    "minecraft_version": "1.8.9"
}
*/