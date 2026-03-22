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
    /** Used only when MANIFEST Implementation-Version is missing (e.g. some dev runs). */
    private static final String FALLBACK_VERSION = "1.9.0";
    private static volatile String cachedCurrentVersion;
    
    // Không cần token cho public repo
    
    private String latestVersion;
    private String downloadUrl;
    private String changelog;
    private boolean updateAvailable = false;
    private boolean notified        = false;
    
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
            
            // Tìm đúng file client JAR trong assets (tránh chọn installer/source nhầm)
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
     * So sánh version (hỗ trợ format: 1.2.0, 1.2.0-BETA, etc.)
     */
    private boolean isNewerVersion(String current, String latest) {
        if (current == null || latest == null) return false;
        if (current.equals(latest)) return false;

        try {
            // Tách phần version chính (bỏ phần đuôi -BETA, -1.0, etc. nếu có)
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
                    // Nếu không phải số, giữ nguyên 0 hoặc xử lý tùy ý
                }

                try {
                    latestNum = i < latestParts.length ? Integer.parseInt(latestParts[i].replaceAll("[^0-9]", "")) : 0;
                } catch (NumberFormatException e) {
                    // Nếu không phải số, giữ nguyên 0
                }
                
                if (latestNum > currentNum) return true;
                if (latestNum < currentNum) return false;
            }

            // Nếu phần số giống nhau, kiểm tra xem có bản nào là beta/alpha không
            // Quy tắc: 1.6.0 (final) > 1.6.0-beta (pre-release)
            boolean currentIsPre = current.contains("-");
            boolean latestIsPre = latest.contains("-");

            if (currentIsPre && !latestIsPre) return true; // beta -> final
            if (!currentIsPre && latestIsPre) return false; // final -> beta (không update lùi)

            // Nếu cả hai cùng là beta hoặc cùng là final, so sánh chuỗi
            return latest.compareTo(current) > 0;
        } catch (Exception e) {
            // Trường hợp lỗi nặng, nếu chuỗi khác nhau thì cho phép update (safety fallback)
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
     * Trả về phiên bản hiện tại mà client đang dùng. Dùng để hiển thị trong GUI.
     * Lấy từ MANIFEST (Implementation-Version) của JAR đang chạy — trùng với {@code build.gradle version}.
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
