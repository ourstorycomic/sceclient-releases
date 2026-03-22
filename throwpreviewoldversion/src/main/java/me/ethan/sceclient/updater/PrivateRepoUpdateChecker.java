package me.ethan.sceclient.updater;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.ethan.sceclient.Client;
import java.io.*;
import java.net.*;
import java.util.Base64;

/**
 * Update checker cho private repository sử dụng GitHub Token
 * LưU Ý: Token có thể bị reverse engineer, chỉ dùng token với quyền tối thiểu
 */
public class PrivateRepoUpdateChecker {
    // Token chỉ có quyền đọc releases của repo này
    // Tạo tại: https://github.com/settings/tokens
    // Quyền cần: repo -> public_repo (nếu chỉ cần đọc releases)
    private static final String GITHUB_TOKEN = "ghp_xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx";
    private static final String GITHUB_API = "https://api.github.com/repos/YOUR_USERNAME/YOUR_PRIVATE_REPO/releases/latest";
    private static final String CURRENT_VERSION = "1.2.0-BETA";
    
    private String latestVersion;
    private String downloadUrl;
    private String changelog;
    private boolean updateAvailable = false;
    
    /**
     * Kiểm tra update từ private repository
     */
    public void checkForUpdates() {
        try {
            URL url = new URL(GITHUB_API);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            
            // Thêm authorization header
            conn.setRequestProperty("Authorization", "token " + GITHUB_TOKEN);
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json");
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
                Client.warn("Private repo update check failed: HTTP {}", conn.getResponseCode());
                if (conn.getResponseCode() == 401) {
                    Client.warn("GitHub token invalid or expired");
                }
            }
            conn.disconnect();
        } catch (Exception e) {
            Client.warn("Could not check for updates from private repo: {}", e.getMessage());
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
                downloadUrl = asset.get("url").getAsString(); // API URL, cần token để download
            }
            
            updateAvailable = isNewerVersion(CURRENT_VERSION, latestVersion);
            
            if (updateAvailable) {
                Client.info("Update available: {} -> {}", CURRENT_VERSION, latestVersion);
            } else {
                Client.info("Client is up to date ({})", CURRENT_VERSION);
            }
        } catch (Exception e) {
            Client.error("Failed to parse private repo update response: {}", e.getMessage());
        }
    }
    
    /**
     * Download file từ private repo asset
     */
    public void downloadPrivateAsset(String assetUrl, UpdateDownloader.UpdateCallback callback) {
        new Thread(() -> {
            try {
                URL url = new URL(assetUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("Authorization", "token " + GITHUB_TOKEN);
                conn.setRequestProperty("Accept", "application/octet-stream");
                conn.setRequestProperty("User-Agent", "SCEClient-Updater");
                
                // Follow redirects để lấy file thực
                conn.setInstanceFollowRedirects(true);
                
                if (conn.getResponseCode() == 200) {
                    int fileSize = conn.getContentLength();
                    
                    File updateDir = new File(Client.dir, "updates");
                    if (!updateDir.exists()) updateDir.mkdirs();
                    
                    File tempFile = new File(updateDir, "SCEClient-new.jar");
                    
                    try (InputStream in = conn.getInputStream();
                         FileOutputStream out = new FileOutputStream(tempFile)) {
                        
                        byte[] buffer = new byte[8192];
                        int bytesRead;
                        long totalRead = 0;
                        
                        while ((bytesRead = in.read(buffer)) != -1) {
                            out.write(buffer, 0, bytesRead);
                            totalRead += bytesRead;
                            
                            if (fileSize > 0) {
                                int progress = (int) ((totalRead * 100) / fileSize);
                                callback.onProgress(progress, "Đang tải xuống...");
                            }
                        }
                    }
                    
                    callback.onComplete(tempFile);
                } else {
                    callback.onError("Không thể tải file: HTTP " + conn.getResponseCode());
                }
                
            } catch (Exception e) {
                callback.onError("Lỗi tải file: " + e.getMessage());
            }
        }, "Private-Asset-Downloader").start();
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