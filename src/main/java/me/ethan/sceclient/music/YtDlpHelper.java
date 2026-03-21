package me.ethan.sceclient.music;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

/**
 * Resolves YouTube URLs (and search queries) to direct audio-stream URLs
 * by delegating to yt-dlp.  This bypasses Innertube API 400 errors that
 * affect every youtube-source v2 client without OAuth in 2026.
 *
 * <p>yt-dlp is an external tool and must be installed on the user's PC.
 * Common locations that are checked automatically:
 * <ul>
 *   <li>yt-dlp (in PATH)</li>
 *   <li>%USERPROFILE%\AppData\Local\Programs\yt-dlp\yt-dlp.exe</li>
 *   <li>%APPDATA%\yt-dlp\yt-dlp.exe</li>
 *   <li>./yt-dlp.exe  (Minecraft run directory)</li>
 * </ul>
 */
public final class YtDlpHelper {

    /** Cached resolved path; null if not yet searched. */
    private static volatile String cachedPath = null;
    /** Set to true once we have searched and confirmed yt-dlp is absent. */
    private static volatile boolean notFound   = false;
    /**
     * Limits concurrent yt-dlp download processes to 2 so the PC's RAM and
     * bandwidth aren't saturated when a playlist queues many tracks at once.
     */
    static final java.util.concurrent.Semaphore DOWNLOAD_SEM =
            new java.util.concurrent.Semaphore(2, true);

    private YtDlpHelper() {}

    // ── public API ───────────────────────────────────────────────────────────

    /** @return true if yt-dlp is available on this system. */
    public static boolean isAvailable() {
        return findYtDlp() != null;
    }

    /**
     * Fast ID enumeration: runs yt-dlp with {@code --flat-playlist --print id}
     * (no audio download) and returns up to {@code count} YouTube watch URLs.
     *
     * @param searchQuery  a {@code ytsearch:QUERY} string or a playlist URL
     * @param count        max number of results to return
     * @return list of {@code https://www.youtube.com/watch?v=ID} URLs
     */
    public static java.util.List<String> getSearchIds(String searchQuery, int count) {
        String exe = findYtDlp();
        if (exe == null) return java.util.Collections.emptyList();

        // Map "ytsearch:QUERY" → "ytsearch{count}:QUERY"
        String query = searchQuery.startsWith("ytsearch:")
                ? "ytsearch" + count + ":" + searchQuery.substring("ytsearch:".length())
                : searchQuery;

        java.util.List<String> urls = new java.util.ArrayList<>();
        try {
            // Thử với --print url để lấy full URLs thay vì chỉ IDs
            ProcessBuilder pb = new ProcessBuilder(
                    exe,
                    "--flat-playlist",
                    "--no-warnings",
                    "--quiet",
                    "--print", "url",
                    "--playlist-end", String.valueOf(count),
                    query);
            pb.redirectErrorStream(false);
            Process p = pb.start();

            // drain stderr
            final Process proc = p;
            Thread stderrDrain = new Thread(() -> {
                try (InputStream es = proc.getErrorStream()) {
                    byte[] buf = new byte[512]; while (es.read(buf) != -1) {}
                } catch (IOException ignored) {}
            }, "yt-dlp-ids-stderr");
            stderrDrain.setDaemon(true);
            stderrDrain.start();

            java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream(), "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                System.out.println("[YtDlpHelper] Output line: " + line);
                if (!line.isEmpty() && line.startsWith("http")) {
                    urls.add(line);
                    if (urls.size() >= count) break;
                }
            }
            int exit = p.waitFor();
            System.out.println("[YtDlpHelper] Exit code: " + exit + ", found " + urls.size() + " URLs.");
            
            // Nếu không tìm được gì, thử lại với --print id
            if (urls.isEmpty() && exit != 0) {
                System.out.println("[YtDlpHelper] Retrying with --print id...");
                urls = getSearchIdsWithId(exe, query, count);
            }
        } catch (Exception e) {
            System.err.println("[MusicManager] getSearchIds error: " + e);
            e.printStackTrace();
        }
        System.out.println("[MusicManager] getSearchIds: found " + urls.size() + " results for: " + searchQuery);
        return urls;
    }
    
    private static java.util.List<String> getSearchIdsWithId(String exe, String query, int count) {
        java.util.List<String> urls = new java.util.ArrayList<>();
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    exe,
                    "--flat-playlist",
                    "--no-warnings",
                    "--quiet",
                    "--print", "id",
                    "--playlist-end", String.valueOf(count),
                    query);
            pb.redirectErrorStream(false);
            Process p = pb.start();

            final Process proc = p;
            Thread stderrDrain = new Thread(() -> {
                try (InputStream es = proc.getErrorStream()) {
                    byte[] buf = new byte[512]; while (es.read(buf) != -1) {}
                } catch (IOException ignored) {}
            }, "yt-dlp-ids-stderr");
            stderrDrain.setDaemon(true);
            stderrDrain.start();

            java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream(), "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                System.out.println("[YtDlpHelper] ID output: " + line);
                if (!line.isEmpty() && line.length() >= 10 && !line.contains(" ")) {
                    urls.add("https://www.youtube.com/watch?v=" + line);
                    if (urls.size() >= count) break;
                }
            }
            int exit = p.waitFor();
            System.out.println("[YtDlpHelper] ID method exit code: " + exit + ", found " + urls.size() + " IDs.");
        } catch (Exception e) {
            System.err.println("[YtDlpHelper] getSearchIdsWithId error: " + e);
        }
        return urls;
    }

    /**
     * Resolve a YouTube URL or {@code ytsearch:} query by downloading the audio
     * to a temp file, which lavaplayer then plays locally.
     *
     * <p>This avoids all CDN URL issues (DASH segments, signed URL expiry, missing
     * headers) that cause {@code "Something broke when playing the track."} when
     * lavaplayer tries to stream a raw YouTube CDN URL.</p>
     *
     * @param identifier  YouTube URL or {@code ytsearch:QUERY}
     * @return {@link StreamInfo} on success, {@code null} on failure / not installed
     */
    public static StreamInfo resolve(String identifier) {
        String exe = findYtDlp();
        if (exe == null) return null;

        // Remap "ytsearch:..." → "ytsearch1:..." (single result)
        String query = identifier.startsWith("ytsearch:")
                ? "ytsearch1:" + identifier.substring("ytsearch:".length())
                : identifier;

        // Limit concurrent downloads to avoid saturating RAM and bandwidth
        try { DOWNLOAD_SEM.acquire(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return null; }
        try {
            // Temp directory for audio files
            File tempDir = new File(System.getProperty("java.io.tmpdir"), "ytdlp_mc");
            tempDir.mkdirs();

            // Use a timestamp + hash so concurrent requests don't collide
            long ts = System.currentTimeMillis();
            int hash = identifier.hashCode() & 0xFFFF;
            // Output template: ytdlp_mc/track_TS_HASH.%(ext)s  (yt-dlp chooses the extension)
            String outTemplate = new File(tempDir, "track_" + ts + "_" + hash + ".%(ext)s").getAbsolutePath();

            // Single yt-dlp invocation:
            //   -f bestaudio    → download best audio stream directly (NO ffmpeg required)
            //   --no-part       → write direct to output file (no .part temp)
            //   --print lines   → title/uploader/duration printed BEFORE download starts
            //   --print after_move:filepath → actual output path printed AFTER download
            ProcessBuilder pb = new ProcessBuilder(
                    exe,
                    "--no-playlist",
                    "--no-warnings",
                    "--quiet",
                    "--no-cache-dir",               // don't write to yt-dlp cache (saves RAM/disk)
                    "--concurrent-fragments", "3",  // download 3 fragments in parallel (faster)
                    "-f", "bestaudio[ext=m4a]/bestaudio[ext=webm]/bestaudio[ext=opus]/bestaudio",
                    "--no-part",
                    "-o", outTemplate,
                    "--print", "%(title)s",
                    "--print", "%(uploader)s",
                    "--print", "%(duration)s",
                    "--print", "after_move:filepath",
                    query);
            pb.redirectErrorStream(false);

            Process p = pb.start();

            // Capture stderr in a background thread (Java 8 compatible)
            final Process proc = p;
            final StringBuilder stderrBuf = new StringBuilder();
            Thread stderrDrain = new Thread(() -> {
                try (BufferedReader er = new BufferedReader(
                        new InputStreamReader(proc.getErrorStream(), "UTF-8"))) {
                    String line;
                    while ((line = er.readLine()) != null) {
                        stderrBuf.append(line).append('\n');
                    }
                } catch (IOException ignored) {}
            }, "yt-dlp-stderr");
            stderrDrain.setDaemon(true);
            stderrDrain.start();

            // Read stdout lines
            String title    = "Unknown title";
            String author   = "Unknown";
            long   durMs    = -1L;
            String filePath = null;

            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), "UTF-8"))) {
                String line1 = r.readLine();
                String line2 = r.readLine();
                String line3 = r.readLine();
                String line4 = r.readLine();

                if (line1 != null && !line1.isEmpty()) title  = line1.trim();
                if (line2 != null && !line2.isEmpty()) author = line2.trim();
                if (line3 != null && !line3.trim().isEmpty()) {
                    try { durMs = (long)(Double.parseDouble(line3.trim()) * 1000L); }
                    catch (NumberFormatException ignored) {}
                }
                if (line4 != null && !line4.trim().isEmpty()) filePath = line4.trim();
            }

            p.waitFor();

            if (p.exitValue() != 0) {
                stderrDrain.join(1000); // wait briefly for stderr to be fully read
                System.err.println("[MusicManager] yt-dlp exited with " + p.exitValue() + " for: " + query);
                if (stderrBuf.length() > 0) System.err.println("[MusicManager] yt-dlp stderr: " + stderrBuf.toString().trim());
                return null;
            }

            // If "after_move:filepath" wasn't printed (older yt-dlp), scan the temp dir
            if (filePath == null || filePath.isEmpty()) {
                final long tsF = ts;
                File[] matches = tempDir.listFiles(f ->
                        f.getName().startsWith("track_" + tsF + ".") && f.length() > 0);
                if (matches != null && matches.length > 0) filePath = matches[0].getAbsolutePath();
            }

            if (filePath == null || !new File(filePath).exists()) {
                System.err.println("[MusicManager] yt-dlp download produced no file for: " + query);
                return null;
            }

            // Convert Windows path to file:/// URI that lavaplayer accepts
            String fileUri = "file:///" + filePath.replace('\\', '/');
            System.out.println("[MusicManager] yt-dlp downloaded: " + title
                    + " → " + new File(filePath).getName()
                    + " (" + new File(filePath).length() / 1024 + " KB)");
            return new StreamInfo(fileUri, title, author, durMs, filePath);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            System.err.println("[MusicManager] yt-dlp error: " + e);
            e.printStackTrace();
            return null;
        } finally {
            DOWNLOAD_SEM.release();
        }
    }

    // ── private ──────────────────────────────────────────────────────────────

    private static String findYtDlp() {
        if (cachedPath != null) return cachedPath;
        if (notFound)           return null;

        String[] candidates = {
                "yt-dlp",       // in PATH (Linux/macOS or Windows with PATH set)
                "yt-dlp.exe",   // Windows executable in PATH
                System.getProperty("user.home") + "\\AppData\\Local\\Programs\\yt-dlp\\yt-dlp.exe",
                System.getenv("APPDATA") != null
                        ? System.getenv("APPDATA") + "\\yt-dlp\\yt-dlp.exe" : "",
                ".\\yt-dlp.exe",    // Minecraft run directory
                "C:\\yt-dlp\\yt-dlp.exe",
        };

        for (String candidate : candidates) {
            if (candidate == null || candidate.isEmpty()) continue;
            try {
                // Quick version check — exits with 0 on success
                ProcessBuilder pb = new ProcessBuilder(candidate, "--version");
                pb.redirectErrorStream(true);
                Process p = pb.start();
                p.getInputStream().close();
                p.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
                if (p.exitValue() == 0) {
                    cachedPath = candidate;
                    System.out.println("[MusicManager] yt-dlp found at: " + candidate);
                    return cachedPath;
                }
            } catch (Exception ignored) {
                // candidate not found or not executable — try next
            }
        }

        // ── Auto-download yt-dlp.exe to %APPDATA%\yt-dlp\ ──────────────────
        System.out.println("[MusicManager] yt-dlp not found — attempting auto-download...");
        String localPath = autoDownloadYtDlp();
        if (localPath != null) {
            cachedPath = localPath;
            return cachedPath;
        }

        notFound = true;
        System.err.println("[MusicManager] yt-dlp auto-download failed. " +
                "Download manually from https://github.com/yt-dlp/yt-dlp/releases");
        return null;
    }

    /**
     * Download yt-dlp.exe from GitHub releases to %APPDATA%\yt-dlp\yt-dlp.exe.
     * @return path to the downloaded executable, or null on failure.
     */
    private static String autoDownloadYtDlp() {
        String appData = System.getenv("APPDATA");
        if (appData == null) appData = System.getProperty("user.home") + "\\AppData\\Roaming";

        File dir = new File(appData, "yt-dlp");
        File exe = new File(dir, "yt-dlp.exe");

        // If already downloaded but escaped our earlier candidate check (edge case), just use it
        if (exe.exists() && exe.length() > 1_000_000L) {
            System.out.println("[MusicManager] yt-dlp already at: " + exe.getAbsolutePath());
            return exe.getAbsolutePath();
        }

        try {
            dir.mkdirs();
            String url = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe";
            System.out.println("[MusicManager] Downloading yt-dlp from " + url + " ...");

            java.net.URL src = new java.net.URL(url);
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) src.openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(30_000);
            conn.setReadTimeout(120_000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            int code = conn.getResponseCode();
            if (code != 200) {
                System.err.println("[MusicManager] yt-dlp download HTTP " + code);
                return null;
            }

            try (java.io.InputStream in = conn.getInputStream();
                 java.io.FileOutputStream out = new java.io.FileOutputStream(exe)) {
                byte[] buf = new byte[65536];
                long total = 0; int n;
                while ((n = in.read(buf)) != -1) { out.write(buf, 0, n); total += n; }
                System.out.printf("[MusicManager] yt-dlp downloaded (%.1f MB) to %s%n",
                        total / 1048576.0, exe.getAbsolutePath());
            }
            exe.setExecutable(true);

            // Verify it runs
            ProcessBuilder pb = new ProcessBuilder(exe.getAbsolutePath(), "--version");
            pb.redirectErrorStream(true);
            Process p = pb.start();
            p.getInputStream().close();
            p.waitFor(10, java.util.concurrent.TimeUnit.SECONDS);
            if (p.exitValue() == 0) {
                System.out.println("[MusicManager] yt-dlp auto-download successful!");
                return exe.getAbsolutePath();
            } else {
                System.err.println("[MusicManager] yt-dlp downloaded but failed to run (exit=" + p.exitValue() + ")");
                return null;
            }
        } catch (Exception e) {
            System.err.println("[MusicManager] yt-dlp download error: " + e);
            return null;
        }
    }

    // ── data ─────────────────────────────────────────────────────────────────

    /** Result from a successful yt-dlp resolution. */
    public static final class StreamInfo {
        /** file:/// URI pointing to the local temp audio file. */
        public final String url;
        /** Track title from YouTube. */
        public final String title;
        /** Uploader / channel name. */
        public final String author;
        /** Track duration in milliseconds, or {@code -1} if unknown. */
        public final long   durationMs;
        /** Absolute path to the temp file on disk (for cleanup after playback). */
        public final String tempFilePath;

        public StreamInfo(String url, String title, String author, long durationMs, String tempFilePath) {
            this.url          = url;
            this.title        = title;
            this.author       = author;
            this.durationMs   = durationMs;
            this.tempFilePath = tempFilePath;
        }
    }
}
