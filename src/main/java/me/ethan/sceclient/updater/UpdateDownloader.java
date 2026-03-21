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
                status = "Connecting...";
                callback.onProgress(0, status);
                
                URL url = new URL(downloadUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("User-Agent", "SCEClient-Updater");
                
                int fileSize = conn.getContentLength();
                
                // Tạo thư mục updates
                File updateDir = new File(Client.dir, "updates");
                if (!updateDir.exists()) updateDir.mkdirs();
                
                File tempFile = new File(updateDir, "SCEClient-new.jar");
                
                status = "Downloading...";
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
                
                status = "Complete!";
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
            // figure out current jar path; in dev runs the class path points to build/classes
            String currentJar;
            try {
                java.net.URI codeLocation = UpdateDownloader.class.getProtectionDomain()
                        .getCodeSource().getLocation().toURI();
                Client.info("codeLocation URI = {}", codeLocation);
                String spec = codeLocation.getSchemeSpecificPart();
                // strip jar: prefix and trailing !/... if present
                if (spec.startsWith("file:")) spec = spec.substring(5);
                int exclam = spec.indexOf('!');
                if (exclam != -1) {
                    spec = spec.substring(0, exclam);
                }
                spec = java.net.URLDecoder.decode(spec, "UTF-8");
                currentJar = new java.io.File(spec).getAbsolutePath();
                Client.info("currentJar resolved to {}", currentJar);
                // developer fallback: classes directory
                if (currentJar.endsWith("classes") || currentJar.contains("" + File.separator + "build" + File.separator + "classes")) {
                    currentJar = new File(Client.dir, "SCEClient.jar").getAbsolutePath();
                    Client.info("dev mode, switching currentJar to {}", currentJar);
                }
            } catch (Exception uriEx) {
                Client.error("exception obtaining codeLocation", uriEx);
                currentJar = new File(Client.dir, "SCEClient.jar").getAbsolutePath();
            }

            File scriptFile;
            String scriptContent;

            // Tạo script phù hợp với OS
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                scriptFile = new File(Client.dir, "update.bat");
                String mcRoot = Client.dir.getParentFile().getAbsolutePath();
                String versionJar = mcRoot + "\\versions\\SCEClient-1.8.9\\SCEClient-1.8.9.jar";

                scriptContent = String.format(
                    "@echo off\r\n" +
                    "set \"retry=0\"\r\n" +
                    "title SCE Client Atomic Updater v1.8.34\r\n" +
                    "echo Starting update v1.8.34... > update_log.txt\r\n" +
                    "echo. >> update_log.txt\r\n" +
                    "echo [1/4] Force killing Minecraft processes... >> update_log.txt\r\n" +
                    "taskkill /F /IM javaw.exe /T >nul 2>&1\r\n" +
                    "taskkill /F /IM java.exe /T >nul 2>&1\r\n" +
                    "timeout /t 2 /nobreak > nul\r\n" +
                    "echo [2/4] Verifying process exit... >> update_log.txt\r\n" +
                    ":wait_exit\r\n" +
                    "tasklist /FI \"IMAGENAME eq javaw.exe\" 2>NUL | find /I /N \"javaw.exe\">NUL\r\n" +
                    "if \"%%ERRORLEVEL%%\"==\"0\" (set /A retry+=1 & if %%retry%% gtr 10 (goto fail_kill) else (timeout /t 1 /nobreak > nul & goto wait_exit))\r\n" +
                    "echo [3/4] Minecraft closed. Overwriting JARs... >> update_log.txt\r\n" +
                    "echo New JAR: \"%s\" >> update_log.txt\r\n" +
                    "echo Target 1 (Lib): \"%s\" >> update_log.txt\r\n" +
                    "echo Target 2 (Ver): \"%s\" >> update_log.txt\r\n" +
                    ":loop\r\n" +
                    "copy /Y \"%s\" \"%s\" > nul\r\n" +
                    "copy /Y \"%s\" \"%s\" > nul\r\n" +
                    "if %%errorlevel%% equ 0 goto success\r\n" +
                    "set /a retry+=1\r\n" +
                    "echo Retry %%retry%%... >> update_log.txt\r\n" +
                    "if %%retry%% geq 30 goto fail\r\n" +
                    "timeout /t 1 /nobreak > nul\r\n" +
                    "goto loop\r\n" +
                    ":success\r\n" +
                    "echo [4/4] Update SUCCESS! >> update_log.txt\r\n" +
                    "del \"%s\"\r\n" +
                    "echo Done. Restarting Client... >> update_log.txt\r\n" +
                    "goto end\r\n" +
                    ":fail_kill\r\n" +
                    "echo ERROR: Could not close Minecraft. Please close it manually. >> update_log.txt\r\n" +
                    "goto end\r\n" +
                    ":fail\r\n" +
                    "echo ERROR: Update FAILED after retry loop. Check if file is read-only. >> update_log.txt\r\n" +
                    ":end\r\n" +
                    "del \"%%~f0\"\r\n",
                    newJar.getAbsolutePath(),
                    currentJar,
                    versionJar,
                    newJar.getAbsolutePath(),
                    currentJar,
                    newJar.getAbsolutePath(),
                    versionJar,
                    newJar.getAbsolutePath()
                );
            } else {
                scriptFile = new File(Client.dir, "updates/update.sh");
                scriptContent = String.format(
                    "#!/bin/bash\n" +
                    "for i in {1..30}; do\n" +
                    "  if cp -f '%s' '%s'; then\n" +
                    "    break\n" +
                    "  fi\n" +
                    "  sleep 1\n" +
                    "done\n" +
                    "rm -f '%s'\n" +
                    "rm -f \"$0\"\n",
                    newJar.getAbsolutePath(),
                    currentJar,
                    newJar.getAbsolutePath()
                );
                scriptFile.setExecutable(true);
            }
            
            Files.write(scriptFile.toPath(), scriptContent.getBytes());
            
            Client.info("Update script created: {}", scriptFile.getAbsolutePath());
            
        } catch (Exception e) {
            Client.error("Failed to create update script", e);
        }
    }
    
    /**
     * Chạy script update và thoát game
     */
    public void applyUpdate() {
        try {
            File updatesDir = new File(Client.dir, "updates");
            File scriptFile;
            
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                scriptFile = new File(Client.dir, "update.bat");
                
                try {
                    // Log attempt in root exec_log.txt
                    java.io.PrintWriter logWriter = new java.io.PrintWriter(new java.io.FileWriter(new File(Client.dir, "exec_log.txt"), true));
                    logWriter.println("Launching v1.8.34 script at: " + new java.util.Date());
                    logWriter.println("Path: " + scriptFile.getAbsolutePath());
                    logWriter.println("File exists: " + scriptFile.exists());
                    logWriter.close();

                    // RUN SCRIPT: Directly from root Client.dir
                    ProcessBuilder pb = new ProcessBuilder("cmd.exe", "/c", "update.bat");
                    pb.directory(Client.dir);
                    pb.start();
                } catch (Exception e) {
                    Client.error("Failed to launch update script from root: {}", e.getMessage());
                }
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
