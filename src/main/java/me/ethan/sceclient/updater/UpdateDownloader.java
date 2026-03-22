package me.ethan.sceclient.updater;

import me.ethan.sceclient.Client;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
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
            String currentJar = resolveInstalledClientJar();

            File scriptFile;
            String scriptContent;
            String src = quoteForScript(newJar.getAbsolutePath());
            String dst = quoteForScript(currentJar);

            // Tạo script phù hợp với OS
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                scriptFile = new File(Client.dir, "updates/update.bat");
                scriptContent =
                    "@echo off\r\n" +
                    "set \"LOG=%~dp0update-log.txt\"\r\n" +
                    "echo SCEClient updater > \"%LOG%\"\r\n" +
                    "echo src=\"" + src + "\" >> \"%LOG%\"\r\n" +
                    "echo dst=\"" + dst + "\" >> \"%LOG%\"\r\n" +
                    "set \"retry=0\"\r\n" +
                    ":loop\r\n" +
                    "timeout /t 1 /nobreak > nul\r\n" +
                    "copy /Y \"" + src + "\" \"" + dst + "\" >> \"%LOG%\" 2>&1\r\n" +
                    "echo err=%errorlevel% >> \"%LOG%\"\r\n" +
                    "if %errorlevel% equ 0 goto success\r\n" +
                    "set /a retry+=1\r\n" +
                    "if %retry% geq 30 goto fail\r\n" +
                    "goto loop\r\n" +
                    ":success\r\n" +
                    "del \"" + src + "\"\r\n" +
                    ":fail\r\n" +
                    "del \"%~f0\"\r\n";
            } else {
                scriptFile = new File(Client.dir, "updates/update.sh");
                scriptContent =
                    "#!/bin/bash\n" +
                    "for i in {1..30}; do\n" +
                    "  if cp -f '" + src + "' '" + dst + "'; then\n" +
                    "    break\n" +
                    "  fi\n" +
                    "  sleep 1\n" +
                    "done\n" +
                    "rm -f '" + src + "'\n" +
                    "rm -f \"$0\"\n";
                scriptFile.setExecutable(true);
            }
            
            Files.write(scriptFile.toPath(), scriptContent.getBytes(StandardCharsets.UTF_8));
            
            Client.info("Update script created: {}", scriptFile.getAbsolutePath());
            
        } catch (Exception e) {
            Client.error("Failed to create update script", e);
        }
    }

    private String resolveInstalledClientJar() {
        File mcRoot = Client.dir.getParentFile();
        File fallback = new File(mcRoot,
                "libraries/me/ethan/sceclient/sceclient-client/1.8.8/sceclient-client-1.8.8.jar");

        try {
            java.security.CodeSource cs = UpdateDownloader.class.getProtectionDomain().getCodeSource();
            if (cs != null && cs.getLocation() != null) {
                URL url = cs.getLocation();
                Client.info("Updater codeSource URL = {}", url);
                File resolved = urlToJarFile(url);
                if (resolved != null && resolved.isFile()) {
                    String abs = resolved.getAbsolutePath();
                    String norm = abs.toLowerCase().replace('\\', '/');
                    if (norm.contains("sceclient-client") || norm.contains("/me/ethan/sceclient/")) {
                        Client.info("Updater: resolved running jar -> {}", abs);
                        return abs;
                    }
                    Client.warn("Updater: code source jar unexpected path: {}", abs);
                }
            }
        } catch (Exception e) {
            Client.error("Failed to resolve client jar from code source", e);
        }

        File libRoot = new File(mcRoot, "libraries/me/ethan/sceclient/sceclient-client");
        File scanned = findNewestClientJar(libRoot);
        if (scanned != null) {
            Client.info("Updater: using library folder jar -> {}", scanned.getAbsolutePath());
            return scanned.getAbsolutePath();
        }

        Client.warn("Updater: fallback jar path -> {}", fallback.getAbsolutePath());
        return fallback.getAbsolutePath();
    }

    private static File urlToJarFile(URL url) throws IOException {
        if (url == null) {
            return null;
        }
        if ("jar".equalsIgnoreCase(url.getProtocol())) {
            URLConnection conn = url.openConnection();
            if (conn instanceof JarURLConnection) {
                return new File(((JarURLConnection) conn).getJarFile().getName());
            }
        }
        try {
            return new File(url.toURI());
        } catch (Exception e) {
            String p = url.getPath();
            if (p == null) {
                return null;
            }
            try {
                return new File(URLDecoder.decode(p, "UTF-8"));
            } catch (UnsupportedEncodingException ex) {
                return new File(p);
            }
        }
    }

    /** Any sceclient-client-*.jar under libraries/.../sceclient-client/&lt;version&gt;/ */
    private static File findNewestClientJar(File libRoot) {
        if (libRoot == null || !libRoot.isDirectory()) {
            return null;
        }
        File[] verDirs = libRoot.listFiles();
        if (verDirs == null) {
            return null;
        }
        File best = null;
        long bestTime = -1L;
        for (File verDir : verDirs) {
            if (!verDir.isDirectory()) {
                continue;
            }
            File[] jars = verDir.listFiles((dir, name) -> {
                String n = name.toLowerCase();
                return n.endsWith(".jar") && n.startsWith("sceclient-client");
            });
            if (jars == null) {
                continue;
            }
            for (File j : jars) {
                long t = j.lastModified();
                if (best == null || t >= bestTime) {
                    best = j;
                    bestTime = t;
                }
            }
        }
        return best;
    }

    private String quoteForScript(String value) {
        return value.replace("\"", "\\\"");
    }
    
    /**
     * Chạy script update và thoát game
     */
    public void applyUpdate() {
        try {
            File scriptFile;
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                scriptFile = new File(Client.dir, "updates/update.bat");
                // Never use: start <word> <path> — Windows tries to RUN <word> as an exe ("cannot find SCEClientUpdate").
                // Spawn cmd running the batch; batch loops until the game exits and the JAR is unlocked.
                new ProcessBuilder(
                        "cmd.exe",
                        "/c",
                        "call",
                        scriptFile.getAbsolutePath()
                )
                        .directory(scriptFile.getParentFile())
                        .start();
            } else {
                scriptFile = new File(Client.dir, "updates/update.sh");
                new ProcessBuilder("sh", scriptFile.getAbsolutePath())
                        .directory(scriptFile.getParentFile())
                        .start();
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
