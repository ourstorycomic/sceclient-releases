package me.ethan.sceclient.updater;

import me.ethan.sceclient.Client;
import java.io.*;
import java.net.*;
import java.nio.file.*;

/**
 * Download và cài đặt update tự động
 */
public class UpdateDownloader {
    private volatile int progress = 0;
    private volatile boolean downloading = false;
    private volatile String status = "";
    
    /**
     * Download file JAR mới và chuẩn bị cài đặt
     */
    public void downloadUpdate(String downloadUrl, UpdateCallback callback) {
        if (downloading) {
            callback.onError("Download đang chạy");
            return;
        }
        
        new Thread(() -> {
            downloading = true;
            progress = 0;
            
            try {
                status = "Đang kết nối...";
                callback.onProgress(0, status);
                
                URL url = new URL(downloadUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("User-Agent", "SCEClient-Updater");
                
                int fileSize = conn.getContentLength();
                
                // Tạo thư mục updates
                File updateDir = new File(Client.dir, "updates");
                if (!updateDir.exists()) updateDir.mkdirs();
                
                File tempFile = new File(updateDir, "SCEClient-new.jar");
                
                status = "Đang tải xuống...";
                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(tempFile)) {
                    
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    long totalRead = 0;
                    
                    while ((bytesRead = in.read(buffer)) != -1) {
                        out.write(buffer, 0, bytesRead);
                        totalRead += bytesRead;
                        
                        if (fileSize > 0) {
                            progress = (int) ((totalRead * 100) / fileSize);
                            callback.onProgress(progress, status);
                        }
                    }
                }
                
                status = "Hoàn tất!";
                progress = 100;
                callback.onProgress(100, status);
                
                // Tạo script để thay thế file khi restart
                createUpdateScript(tempFile);
                
                callback.onComplete(tempFile);
                
            } catch (Exception e) {
                Client.error("Download failed: {}", e.getMessage());
                callback.onError("Lỗi: " + e.getMessage());
            } finally {
                downloading = false;
            }
        }, "Update-Downloader").start();
    }
    
    /**
     * Tạo script để update khi restart Minecraft
     */
    private void createUpdateScript(File newJar) {
        try {
            // Lấy đường dẫn JAR hiện tại
            String currentJar = UpdateDownloader.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI().getPath();
            
            File scriptFile;
            String scriptContent;
            
            // Tạo script phù hợp với OS
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                scriptFile = new File(Client.dir, "updates/update.bat");
                scriptContent = String.format(
                    "@echo off\n" +
                    "timeout /t 2 /nobreak > nul\n" +
                    "copy /Y \"%s\" \"%s\"\n" +
                    "del \"%s\"\n" +
                    "del \"%%~f0\"\n",
                    newJar.getAbsolutePath(),
                    currentJar,
                    newJar.getAbsolutePath()
                );
            } else {
                scriptFile = new File(Client.dir, "updates/update.sh");
                scriptContent = String.format(
                    "#!/bin/bash\n" +
                    "sleep 2\n" +
                    "cp -f '%s' '%s'\n" +
                    "rm -f '%s'\n" +
                    "rm -f '$0'\n",
                    newJar.getAbsolutePath(),
                    currentJar,
                    newJar.getAbsolutePath()
                );
                scriptFile.setExecutable(true);
            }
            
            Files.write(scriptFile.toPath(), scriptContent.getBytes());
            
            Client.info("Update script created: {}", scriptFile.getAbsolutePath());
            
        } catch (Exception e) {
            Client.error("Failed to create update script: {}", e.getMessage());
        }
    }
    
    /**
     * Chạy script update và thoát game
     */
    public void applyUpdate() {
        try {
            File scriptFile;
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                scriptFile = new File(Client.dir, "updates/update.bat");
                Runtime.getRuntime().exec("cmd /c start \"\" \"" + scriptFile.getAbsolutePath() + "\"");
            } else {
                scriptFile = new File(Client.dir, "updates/update.sh");
                Runtime.getRuntime().exec(new String[]{"sh", scriptFile.getAbsolutePath()});
            }
            
            // Thoát Minecraft để script có thể thay thế file
            System.exit(0);
            
        } catch (Exception e) {
            Client.error("Failed to apply update: {}", e.getMessage());
        }
    }
    
    public int getProgress() {
        return progress;
    }
    
    public boolean isDownloading() {
        return downloading;
    }
    
    public String getStatus() {
        return status;
    }
    
    public interface UpdateCallback {
        void onProgress(int percent, String status);
        void onComplete(File file);
        void onError(String error);
    }
}
