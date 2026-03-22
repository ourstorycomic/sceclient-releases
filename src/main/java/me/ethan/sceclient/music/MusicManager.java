package me.ethan.sceclient.music;

import com.sedmelluq.discord.lavaplayer.format.AudioPlayerInputStream;
import com.sedmelluq.discord.lavaplayer.format.StandardAudioDataFormats;
import com.sedmelluq.discord.lavaplayer.player.AudioPlayer;
import com.sedmelluq.discord.lavaplayer.player.AudioPlayerManager;
import com.sedmelluq.discord.lavaplayer.player.DefaultAudioPlayerManager;
import com.sedmelluq.discord.lavaplayer.source.AudioSourceManagers;
import com.sedmelluq.discord.lavaplayer.tools.FriendlyException;
import com.sedmelluq.discord.lavaplayer.track.AudioPlaylist;
import com.sedmelluq.discord.lavaplayer.track.AudioTrack;
import com.sedmelluq.discord.lavaplayer.player.AudioLoadResultHandler;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

/**
 * Singleton audio backend.
 *
 * <p>Wraps Lavaplayer's {@link AudioPlayerManager} + {@link AudioPlayer} and
 * pipes raw PCM frames to a {@link SourceDataLine} so audio comes out of the
 * system speakers — no Discord / JDA dependency required.</p>
 *
 * <p>Default Lavaplayer output: 48 000 Hz, stereo, 16-bit signed, big-endian.
 * The {@link SourceDataLine} is opened with the same parameters.</p>
 *
 * <h3>Usage</h3>
 * <pre>
 *   MusicManager.INSTANCE.loadAndPlay("https://youtu.be/...", msg -> chatLog(msg));
 *   MusicManager.INSTANCE.setVolume(80);
 *   MusicManager.INSTANCE.pause();
 * </pre>
 */
public final class MusicManager {

    /**
     * Global singleton – null until first use.
     * Access via {@link #get()} to ensure lazy initialization.
     * Direct field access is kept for backward compat (GuiMusicPlayer null-checks it).
     */
    public static volatile MusicManager INSTANCE;

    /**
     * Returns the MusicManager singleton, creating it on first call.
     * This defers ALL lavaplayer and native-codec initialization until the
     * user actually opens the music player or plays a track, so LWJGL/OpenAL
     * can fully claim the audio device during MC startup.
     */
    public static synchronized MusicManager get() {
        if (INSTANCE == null) INSTANCE = new MusicManager();
        return INSTANCE;
    }

    // ── Lavaplayer ──────────────────────────────────────────────────────────
    private final AudioPlayerManager playerManager;
    private final AudioPlayer         player;
    public  final TrackScheduler      scheduler;

    // ── PCM audio output (optional — initialised async) ────────────────────────────────
    // Lavaplayer COMMON_PCM_S16_LE: 48 000 Hz, stereo, 16-bit signed little-endian
    // MUST match playerManager.getConfiguration().setOutputFormat(COMMON_PCM_S16_LE)
    private static final AudioFormat PCM_FORMAT =
            new AudioFormat(48_000f, 16, 2, true, false);

    /** 20 ms of 48 kHz stereo s16le = 48000 × 0.02 × 2ch × 2 bytes = 3840 */
    private static final int FRAME_BYTES = 3_840;

    private volatile SourceDataLine outputLine;
    private Thread audioThread;

    /** Last status message produced by the load-result handler. */
    private volatile String statusMessage = "Ready — paste a URL or search term.";

    /**
     * Maps AudioTrack objects → [title, author] resolved by yt-dlp.
     * WeakHashMap so tracks are GC'd after playback ends.
     * Guarded by Collections.synchronizedMap.
     */
    private final Map<AudioTrack, String[]> trackTitles =
            Collections.synchronizedMap(new WeakHashMap<>());

    // ── Spotify Web API (direct, no LavaSrc required) ────────────────────────
    private String[]        spotifyIds;
    private String[]        spotifySecrets;
    private volatile String spotifyToken;
    private volatile long   spotifyTokenExpiry; // ms since epoch (System.currentTimeMillis)

    // ── lifecycle ───────────────────────────────────────────────────────────

    private MusicManager() {
        // ── Lavaplayer setup (pure-Java, never throws) ---------------------------
        playerManager = new DefaultAudioPlayerManager();
        playerManager.setFrameBufferDuration(1_000);
        // Mirror the little-endian format inside Lavaplayer's configuration
        playerManager.getConfiguration()
                .setOutputFormat(StandardAudioDataFormats.COMMON_PCM_S16_LE);
        // Register all remote sources (SoundCloud, HTTP, Bandcamp, etc.)
        // YouTube URLs are handled by yt-dlp before reaching lavaplayer.
        AudioSourceManagers.registerRemoteSources(playerManager);
        AudioSourceManagers.registerLocalSource(playerManager);
        // Try LavaSrc Spotify via reflection; if it fails (Java 11+ bytecode)
        // we fall back to direct Spotify Web API in loadAndPlay().
        registerExtraSources();
        // Pre-load Spotify credentials for the direct API path.
        initSpotifyCredentials();

        player    = playerManager.createPlayer();
        // Fixed: Đã xóa startAudioPumpThread() thừa ở đây
        player.setVolume(me.ethan.sceclient.features.SettingsManager.INSTANCE.bgMusicVolume.getInt());
        scheduler = new TrackScheduler(player);
        player.addListener(scheduler);
        // Wire scheduler events back to statusMessage so errors show in the GUI
        scheduler.setStatusCallback(msg -> statusMessage = msg);

        // NOTE: audio output is opened lazily on first loadAndPlay() call
        // so we do NOT claim the SourceDataLine here — LWJGL/OpenAL must own
        // the audio device first or MC will lose all sound.
    }

    // ── public API ──────────────────────────────────────────────────────────

    /**
     * Load and immediately queue a track (or playlist) from a URL / ytsearch: query.
     *
     * @param identifier URL, local path, or "ytsearch:some query"
     * @param onStatus   optional callback for status messages (may be {@code null})
     */
    public void loadAndPlay(String identifier, Consumer<String> onStatus) {
        String id = identifier.trim();
        // Check if it's a local file first to avoid ytsearch on file paths
        java.io.File localFile = new java.io.File(id);
        boolean isLocal = localFile.exists();
        boolean isPathLike = id.contains("/") || id.contains("\\") || id.contains(".");

        // Wrap bare search terms that have no protocol/prefix and are NOT local files
        if (!isLocal && !isPathLike && !id.startsWith("http") && !id.startsWith("ytsearch:") && !id.startsWith("scsearch:") && !id.startsWith("spsearch:") && !id.startsWith("spotify:")) {
            // default to YouTube search when user types plain words
            id = "ytsearch:" + id;
        }
        statusMessage = "Loading\u2026";
        final String finalId = id;
        // Forward GUI callback into scheduler so exceptions also appear in the GUI
        if (onStatus != null) {
            final Consumer<String> guiCb = onStatus;
            scheduler.setStatusCallback(msg -> { statusMessage = msg; guiCb.accept(msg); });
        }

        // Open the audio output lazily on first use so LWJGL/OpenAL owns the
        // device at MC startup and this only claims it when the user plays music.
        ensureAudioLine();

        // Intercept Spotify URLs/URIs and resolve via Spotify Web API → YouTube
        if (finalId.startsWith("https://open.spotify.com/") || finalId.startsWith("spotify:")) {
            Thread t = new Thread(() -> handleSpotifyUrl(finalId, onStatus), "Spotify-Resolver");
            t.setDaemon(true); t.start();
            return;
        }

        // ── YouTube: use yt-dlp to bypass Innertube 400 errors (2026) ────────
        // youtube-source v2 clients all get HTTP 400 from YouTube's player API
        // since ~early 2026.  yt-dlp resolves direct CDN stream URLs reliably.
        if (isYouTubeIdentifier(finalId)) {
            final Consumer<String> guiCbFinal = onStatus;
            Thread t = new Thread(() -> {
                // ── YouTube playlist URL ──────────────────────────────────────────
                // Build a clean playlist URL (strips v= so enumeration always starts
                // from track 0, fixing "skips first N songs" when pasting a URL with
                // v=XXX&index=N in it).
                if (finalId.contains("list=") && finalId.startsWith("http")) {
                    statusMessage = "Loading playlist\u2026";
                    if (guiCbFinal != null) guiCbFinal.accept(statusMessage);
                    // Sanitize list ID (handles &list=XXX, ?list=XXX, and trailing anchors)
                    String listId = null;
                    String cleanUrl = finalId.replace("?", "&").split("#")[0];
                    for (String seg : cleanUrl.split("&")) {
                        if (seg.startsWith("list=")) { listId = seg.substring(5); break; }
                    }
                    String playlistUrl = (listId != null)
                            ? "https://www.youtube.com/playlist?list=" + listId
                            : finalId;
                    java.util.List<String> urls = YtDlpHelper.getSearchIds(playlistUrl, 50);
                    if (!urls.isEmpty()) {
                        System.out.println("[MusicManager] Playlist enumeration found " + urls.size() + " tracks");
                        statusMessage = "Found " + urls.size() + " tracks\u2026";
                        if (guiCbFinal != null) guiCbFinal.accept(statusMessage);
                        
                        // Track 0: resolve in this thread – guaranteed first in queue
                        System.out.println("[MusicManager] Loading first track: " + urls.get(0));
                        resolveAndQueueSingle(urls.get(0), guiCbFinal);
                        System.out.println("[MusicManager] First track loaded, queue size: " + scheduler.queue.size());
                        
                        // Handle potential resolution/queueing failures per-track
                        if (urls.size() > 1) {
                            System.out.println("[MusicManager] Starting background loader for remaining " + (urls.size() - 1) + " tracks...");
                            final java.util.List<String> rest = new java.util.ArrayList<>(urls.subList(1, urls.size()));
                            Thread loader = new Thread(() -> {
                                try {
                                    System.out.println("[MusicManager] Background loader started for " + rest.size() + " tracks");
                                    int count = 1;
                                    for (String u : rest) {
                                        System.out.println("[MusicManager] Playlist loader: Processing track " + (count + 1) + "/" + urls.size() + ": " + u);
                                        resolveAndQueueSingle(u, guiCbFinal);
                                        System.out.println("[MusicManager] Track " + (count + 1) + " processed, queue size now: " + scheduler.queue.size());
                                        count++;
                                    }
                                    System.out.println("[MusicManager] Playlist loader: All " + rest.size() + " extra tracks processed. Final queue size: " + scheduler.queue.size());
                                } catch (Exception e) {
                                    System.err.println("[MusicManager] Playlist loader thread crashed: " + e);
                                    e.printStackTrace();
                                }
                            }, "YtDlp-PlaylistRest");
                            loader.setDaemon(true);
                            loader.start();
                            System.out.println("[MusicManager] Background loader thread started");
                        }
                        return;
                    } else {
                        // Playlist enumeration thất bại - thử load URL gốc như single track
                        // Nhưng cảnh báo user
                        System.err.println("[MusicManager] Playlist enumeration failed for: " + playlistUrl);
                        statusMessage = "Could not load playlist - loading single track instead";
                        if (guiCbFinal != null) guiCbFinal.accept(statusMessage);
                        // Fall through to single-track download below
                    }
                } else {
                    // Không phải playlist URL, xử lý như single track
                    System.out.println("[MusicManager] Not a playlist URL, loading as single track");
                }

                // Show "Downloading..." immediately so the user sees progress
                statusMessage = "Downloading\u2026";
                if (guiCbFinal != null) guiCbFinal.accept(statusMessage);

                YtDlpHelper.StreamInfo info = YtDlpHelper.resolve(finalId);
                if (info != null) {
                    // Set "Queued: [title]" BEFORE loading so the track's info doesn't overwrite it
                    statusMessage = "Queued: " + info.title;
                    if (guiCbFinal != null) guiCbFinal.accept(statusMessage);
                    // Load from the local temp file — avoids all CDN/DASH/header issues
                    final java.io.File tempFile = new java.io.File(info.tempFilePath);
                    playerManager.loadItem(info.tempFilePath, new AudioLoadResultHandler() {
                        @Override public void trackLoaded(AudioTrack track) {
                            System.out.println("[MusicManager] Track resolved and loading: " + info.title);
                            // Store the yt-dlp title for GUI display (keyed by track object)
                            trackTitles.put(track, new String[]{info.title, info.author});
                            scheduler.queue(track);
                            // Schedule temp file deletion after playback (duration + 30 s buffer)
                            long deletionDelayMs = (info.durationMs > 0 ? info.durationMs : 600_000L) + 30_000L;
                            Thread cleaner = new Thread(() -> {
                                try { Thread.sleep(deletionDelayMs); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                                if (tempFile.exists()) tempFile.delete();
                            }, "YtDlp-TempClean");
                            cleaner.setDaemon(true);
                            cleaner.start();
                        }
                        @Override public void playlistLoaded(AudioPlaylist pl) {
                            if (!pl.getTracks().isEmpty()) {
                                AudioTrack t = pl.getTracks().get(0);
                                trackTitles.put(t, new String[]{info.title, info.author});
                                scheduler.queue(t);
                            }
                        }
                        @Override public void noMatches() {
                            statusMessage = "No stream found for: " + info.title;
                            if (guiCbFinal != null) guiCbFinal.accept(statusMessage);
                            tempFile.delete();
                        }
                        @Override public void loadFailed(FriendlyException e) {
                            statusMessage = "Stream load failed: " + e.getMessage();
                            if (guiCbFinal != null) guiCbFinal.accept(statusMessage);
                            tempFile.delete();
                        }
                    });
                } else {
                    // yt-dlp failed — show error (lavaplayer's built-in YouTube is broken in 2026)
                    statusMessage = YtDlpHelper.isAvailable()
                            ? "YouTube download failed. Try another URL."
                            : "YouTube needs yt-dlp. Get it: github.com/yt-dlp/yt-dlp";
                    if (guiCbFinal != null) guiCbFinal.accept(statusMessage);
                }
            }, "YtDlp-Resolver");
            t.setDaemon(true);
            t.start();
            return;
        }

        playerManager.loadItem(finalId, new MusicLoadResultHandler(scheduler, msg -> {
            statusMessage = msg;
            if (onStatus != null) onStatus.accept(msg);
        }));
    }

    /** Convenience overload without status callback. */
    public void loadAndPlay(String identifier) {
        loadAndPlay(identifier, null);
    }

    /**
     * Resolves a single YouTube URL via yt-dlp, downloads the audio to a temp
     * file, and queues it for playback.
     * <p>Must be called from a background thread — blocks until yt-dlp finishes.</p>
     * <p>Sửa: Thêm đồng bộ với timeout ngắn hơn để tránh blocking lâu</p>
     */
    private void resolveAndQueueSingle(String url, Consumer<String> guiCb) {
        statusMessage = "Downloading\u2026";
        if (guiCb != null) guiCb.accept(statusMessage);

        YtDlpHelper.StreamInfo info = YtDlpHelper.resolve(url);
        if (info != null) {
            statusMessage = "Queued: " + info.title;
            if (guiCb != null) guiCb.accept(statusMessage);
            final java.io.File tempFile = new java.io.File(info.tempFilePath);
            
            // Sử dụng CountDownLatch với timeout ngắn (5s) để tránh blocking lâu
            final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            
            playerManager.loadItem(info.tempFilePath, new AudioLoadResultHandler() {
                @Override public void trackLoaded(AudioTrack track) {
                    try {
                        System.out.println("[MusicManager] Track loaded and queued: " + info.title);
                        trackTitles.put(track, new String[]{info.title, info.author});
                        scheduler.queue(track);
                        long delayMs = (info.durationMs > 0 ? info.durationMs : 600_000L) + 30_000L;
                        Thread cleaner = new Thread(() -> {
                            try { Thread.sleep(delayMs); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                            if (tempFile.exists()) tempFile.delete();
                        }, "YtDlp-TempClean");
                        cleaner.setDaemon(true); cleaner.start();
                    } finally {
                        latch.countDown();
                    }
                }
                @Override public void playlistLoaded(AudioPlaylist pl) {
                    try {
                        if (!pl.getTracks().isEmpty()) {
                            AudioTrack t = pl.getTracks().get(0);
                            System.out.println("[MusicManager] Playlist track loaded and queued: " + info.title);
                            trackTitles.put(t, new String[]{info.title, info.author});
                            scheduler.queue(t);
                        }
                    } finally {
                        latch.countDown();
                    }
                }
                @Override public void noMatches() {
                    try {
                        System.err.println("[MusicManager] No stream found for: " + info.title);
                        statusMessage = "No stream found for: " + info.title;
                        if (guiCb != null) guiCb.accept(statusMessage);
                        tempFile.delete();
                    } finally {
                        latch.countDown();
                    }
                }
                @Override public void loadFailed(FriendlyException e) {
                    try {
                        System.err.println("[MusicManager] Stream load failed: " + info.title + " - " + e.getMessage());
                        statusMessage = "Stream load failed: " + e.getMessage();
                        if (guiCb != null) guiCb.accept(statusMessage);
                        tempFile.delete();
                    } finally {
                        latch.countDown();
                    }
                }
            });
            
            // Đợi track load xong (timeout 5s thay vì 30s)
            try {
                if (!latch.await(5, java.util.concurrent.TimeUnit.SECONDS)) {
                    System.err.println("[MusicManager] Timeout (5s) waiting for track: " + info.title);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("[MusicManager] Interrupted while loading: " + info.title);
            }
        } else {
            System.err.println("[MusicManager] yt-dlp failed to resolve: " + url);
            statusMessage = YtDlpHelper.isAvailable()
                    ? "YouTube download failed. Try another URL."
                    : "YouTube needs yt-dlp. Get it: github.com/yt-dlp/yt-dlp";
            if (guiCb != null) guiCb.accept(statusMessage);
        }
    }

    /**
     * Enumerate up to {@code count} search results for a {@code ytsearch:} query
     * using yt-dlp's fast flat-playlist mode (no audio download), then queue
     * each result track for download and playback.
     * For direct URLs, behaves the same as calling {@link #loadAndPlay} once.
     */
    public void loadAndPlaySearch(String searchQuery, int count, Consumer<String> onStatus) {
        Thread t = new Thread(() -> {
            if (onStatus != null) onStatus.accept("Finding tracks\u2026");
            java.util.List<String> urls = YtDlpHelper.getSearchIds(searchQuery, count);
            if (urls.isEmpty()) {
                loadAndPlay(searchQuery, onStatus);
                return;
            }
            if (onStatus != null) onStatus.accept("Found " + urls.size() + " tracks\u2026");
            // Download track 0 in this thread so it starts playing BEFORE any others
            resolveAndQueueSingle(urls.get(0), onStatus);
            // Queue the rest one by one in a sequential background thread:
            // avoids race conditions where a later track starts playing before track 0
            if (urls.size() > 1) {
                final java.util.List<String> rest =
                        new java.util.ArrayList<>(urls.subList(1, urls.size()));
                Thread loader = new Thread(() -> {
                    for (String u : rest) resolveAndQueueSingle(u, onStatus);
                }, "YtDlp-SearchRest");
                loader.setDaemon(true);
                loader.start();
            }
        }, "YtDlp-SearchLoader");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Queue a collection of identifiers one by one.  Each element may be a URL,
     * a search term (YT/SC/SP), or a playlist link; playlists are expanded by
     * Lavaplayer automatically so all tracks are appended.
     */
    public void loadAndPlay(Iterable<String> identifiers) {
        for (String id : identifiers) {
            loadAndPlay(id);
        }
    }

    /** Resume playback (no-op if already playing). */
    public void play() {
        player.setPaused(false);
        if (outputLine != null) outputLine.start();
    }

    /** Pause playback (no-op if already paused). */
    public void pause() {
        player.setPaused(true);
        if (outputLine != null) outputLine.stop();
    }

    /** Toggle between play and pause states. */
    public void togglePause() {
        boolean nextState = !player.isPaused();
        player.setPaused(nextState);
        if (outputLine != null) {
            if (nextState) outputLine.stop();
            else outputLine.start();
        }
    }

    /** Toggle between play and pause states is handled by GuiMusicPlayer calling player.setPaused directly. */

    /** Skip current track and advance to the next one in queue. */
    public void skip() {
        scheduler.nextTrack();
    }

    /** Stop playback and clear the queue. */
    public void stop() {
        player.stopTrack();
        scheduler.clearQueue();
    }

    /**
     * Jump to a specific item in the queue by its 0-based index.
     * Items before {@code index} are moved to the END of the queue so the user
     * can still access them later (they are not lost).
     * The currently playing track is also appended to the end so it stays reachable.
     *
     * @param index 0 = first item in queue (next song)
     */
    public void skipToQueueItem(int index) {
        // Move the currently-playing track to the back so it stays in the list
        AudioTrack current = player.getPlayingTrack();
        // Move items 0..index-1 to the back of the queue (preserve access)
        for (int i = 0; i < index; i++) {
            AudioTrack moved = scheduler.queue.poll();
            if (moved != null) scheduler.queue.offer(moved);
        }
        // Start the item now at the head (was originally at index)
        AudioTrack next = scheduler.queue.poll();
        if (next != null) {
            // Append currently-playing to the back so it can be re-accessed
            if (current != null) {
                try {
                    // makeClone() so lavaplayer can re-play from the start
                    AudioTrack clone = current.makeClone();
                    String[] meta = trackTitles.get(current);
                    if (meta != null) trackTitles.put(clone, meta);
                    scheduler.queue.offer(clone);
                } catch (Exception ignored) {} // not all tracks support clone
            }
            scheduler.nextTrackDirect(next);
        } else {
            scheduler.nextTrack();
        }
    }

    /**
     * Seek relative to the current position.
     *
     * @param deltaMs positive = forward, negative = rewind
     */
    public void seekRelative(long deltaMs) {
        AudioTrack track = player.getPlayingTrack();
        if (track == null || !track.isSeekable()) return;
        long newPos = track.getPosition() + deltaMs;
        newPos = Math.max(0, Math.min(track.getDuration(), newPos));
        track.setPosition(newPos);
    }

    /**
     * Seek to an absolute position in the current track.
     *
     * @param posMs target position in milliseconds
     */
    public void seekTo(long posMs) {
        AudioTrack track = player.getPlayingTrack();
        if (track == null || !track.isSeekable()) return;
        posMs = Math.max(0, Math.min(track.getDuration(), posMs));
        track.setPosition(posMs);
    }

    /**
     * Set playback volume.
     *
     * @param volume 0–150 (Lavaplayer range; 100 = unity gain)
     */
    public void setVolume(int volume) {
        player.setVolume(Math.max(0, Math.min(150, volume)));
    }

    // ── getters ─────────────────────────────────────────────────────────────

    /** @return whether the audio output device initialised successfully. */
    public boolean isAudioReady()    { return outputLine != null; }

    /** @return current Lavaplayer volume (0–150). */
    public int getVolume() { return player.getVolume(); }

    /** @return {@code true} if the player is currently paused. */
    public boolean isPaused() { return player.isPaused(); }

    /** @return the track currently being played, or {@code null} if idle. */
    public AudioTrack getNowPlaying() { return player.getPlayingTrack(); }

    /** @return the last status string produced by a load operation. */
    public String getStatusMessage() { return statusMessage; }

    /** @return playback progress in [0.0, 1.0], or 0 if nothing is playing. */

    /**
     * Returns the display title for the currently playing track.
     * Prefers the yt-dlp-resolved title (correct song name) over the
     * raw AudioTrackInfo title (which is "Unknown title" for HTTP streams).
     */
    public String getTrackDisplayTitle() {
        AudioTrack t = player.getPlayingTrack();
        if (t == null) return "";
        String[] override = trackTitles.get(t);
        if (override != null && !override[0].isEmpty()) return override[0];
        return t.getInfo().title;
    }

    /** Returns the display title for any queued track (uses trackTitles map if available). */
    public String getTrackDisplayTitle(AudioTrack t) {
        if (t == null) return "";
        String[] override = trackTitles.get(t);
        return (override != null && !override[0].isEmpty()) ? override[0] : t.getInfo().title;
    }

    /**
     * Returns the display author for the currently playing track.
     * Prefers the yt-dlp-resolved uploader name over AudioTrackInfo.author.
     */
    public String getTrackDisplayAuthor() {
        AudioTrack t = player.getPlayingTrack();
        if (t == null) return "";
        String[] override = trackTitles.get(t);
        if (override != null && override.length > 1 && !override[1].isEmpty()) return override[1];
        return t.getInfo().author;
    }

    /** Returns the display author for any queued track (uses trackTitles map if available). */
    public String getTrackDisplayAuthor(AudioTrack t) {
        if (t == null) return "";
        String[] override = trackTitles.get(t);
        return (override != null && override.length > 1 && !override[1].isEmpty())
                ? override[1] : t.getInfo().author;
    }

    /** @return playback progress in [0.0, 1.0], or 0 if nothing is playing. */
    public float getProgress() {
        AudioTrack t = player.getPlayingTrack();
        if (t == null || t.getDuration() <= 0) return 0f;
        return (float) t.getPosition() / t.getDuration();
    }

    /** Formatted "m:ss / m:ss" string, empty when idle. */
    public String getTimeString() {
        AudioTrack t = player.getPlayingTrack();
        if (t == null) return "";
        return formatMs(t.getPosition()) + " / " + formatMs(t.getDuration());
    }

    // ── private helpers ──────────────────────────────────────────────────────

    /**
     * Attempt LavaSrc SpotifySourceManager via reflection.
     * If this succeeds, Spotify URLs are handled natively by LavaSrc.
     * If it fails (class not found, Java version mismatch, constructor change),
     * the direct Spotify Web API path in handleSpotifyUrl() is used instead.
     */
    private void registerExtraSources() {
        // Read Spotify credentials directly from the embedded resource to avoid
        // any dependency on or timing issues with the Settings system.
        String pairs = readSpotifyPairsFromResource();
        // (spotifyPairs setting removed from MusicModule UI; rely on embedded resource only)
        if (pairs == null || pairs.trim().isEmpty()) return;

        String country = "US";
        for (String pair : pairs.split("[,;]\\s*")) {
            String[] parts = pair.split(":", 2);
            if (parts.length != 2) continue;
            String id     = parts[0].trim();
            String secret = parts[1].trim();
            if (id.isEmpty() || secret.isEmpty()) continue;
            try {
                Class<?> cls = Class.forName(
                        "com.github.topi314.lavasrc.spotify.SpotifySourceManager");

                // LavaSrc 4.7.x uses a 5-arg constructor:
                //   SpotifySourceManager(String[] providers, String clientId,
                //       String clientSecret, String countryCode, AudioPlayerManager)
                // Older versions had a 4-arg variant without the providers array.
                // Use getDeclaredConstructors() so we work with either version.
                java.lang.reflect.Constructor<?> best = null;
                for (java.lang.reflect.Constructor<?> c : cls.getDeclaredConstructors()) {
                    int n = c.getParameterCount();
                    // prefer 5-arg, accept 4-arg as fallback
                    if (n == 5) { best = c; break; }
                    if (n == 4) best = c;
                }
                if (best == null) throw new NoSuchMethodException(
                        "No suitable SpotifySourceManager constructor found");

                best.setAccessible(true);
                Object inst;
                if (best.getParameterCount() == 5) {
                    // (String[] providers, String clientId, String clientSecret,
                    //  String countryCode, AudioPlayerManager)
                    inst = best.newInstance(
                            (Object) null,   // providers = null → use defaults
                            id, secret, country, playerManager);
                } else {
                    // (String clientId, String clientSecret, String countryCode,
                    //  AudioPlayerManager)
                    inst = best.newInstance(id, secret, country, playerManager);
                }
                playerManager.registerSourceManager(
                        (com.sedmelluq.discord.lavaplayer.source.AudioSourceManager) inst);
                System.out.println("[MusicManager] Spotify source registered (id=" + id + ")");
                return; // success – stop trying others
            } catch (ClassNotFoundException e) {
                System.err.println("[MusicManager] LavaSrc not on classpath; will use direct Spotify API.");
                return;
            } catch (UnsupportedClassVersionError e) {
                System.err.println("[MusicManager] LavaSrc requires Java 11+; will use direct Spotify API.");
                return;
            } catch (Exception e) {
                System.err.println("[MusicManager] Spotify id=" + id + " failed: " + e);
                // try next pair
            }
        }
    }

    // ── Spotify Web API (direct, no LavaSrc) ─────────────────────────────────

    /** Pre-load credential arrays from sceclient.json for direct Spotify API use. */
    private void initSpotifyCredentials() {
        String pairs = readSpotifyPairsFromResource();
        if (pairs == null || pairs.trim().isEmpty()) return;
        java.util.List<String> ids     = new java.util.ArrayList<>();
        java.util.List<String> secrets = new java.util.ArrayList<>();
        for (String pair : pairs.split("[,;]\\s*")) {
            String[] parts = pair.split(":", 2);
            if (parts.length == 2 && !parts[0].trim().isEmpty() && !parts[1].trim().isEmpty()) {
                ids.add(parts[0].trim()); secrets.add(parts[1].trim());
            }
        }
        spotifyIds     = ids.toArray(new String[0]);
        spotifySecrets = secrets.toArray(new String[0]);
        if (spotifyIds.length > 0)
            System.out.println("[MusicManager] Loaded " + spotifyIds.length + " Spotify credential pairs.");
    }

    /**
     * Obtain a Spotify client-credentials access token, rotating through
     * the available credential pairs.  The token is cached until near-expiry.
     */
    private synchronized String getSpotifyToken() {
        if (spotifyToken != null && System.currentTimeMillis() < spotifyTokenExpiry - 60_000L)
            return spotifyToken;
        if (spotifyIds == null || spotifyIds.length == 0) return null;
        for (int i = 0; i < spotifyIds.length; i++) {
            try {
                String cred = java.util.Base64.getEncoder().encodeToString(
                        (spotifyIds[i] + ":" + spotifySecrets[i])
                                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
                okhttp3.RequestBody body = new okhttp3.FormBody.Builder()
                        .add("grant_type", "client_credentials").build();
                okhttp3.Request req = new okhttp3.Request.Builder()
                        .url("https://accounts.spotify.com/api/token")
                        .addHeader("Authorization", "Basic " + cred)
                        .post(body).build();
                try (okhttp3.Response resp = new okhttp3.OkHttpClient().newCall(req).execute()) {
                    if (resp.isSuccessful() && resp.body() != null) {
                        com.google.gson.JsonObject obj = new com.google.gson.JsonParser()
                                .parse(resp.body().string()).getAsJsonObject();
                        spotifyToken = obj.get("access_token").getAsString();
                        long expiresIn = obj.get("expires_in").getAsLong();
                        spotifyTokenExpiry = System.currentTimeMillis() + expiresIn * 1_000L;
                        return spotifyToken;
                    }
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    /** Parse a Spotify URL/URI, obtain a token, then queue track(s) via YouTube search. */
    private void handleSpotifyUrl(String url, java.util.function.Consumer<String> onStatus) {
        String type, id;
        try {
            if (url.startsWith("spotify:")) {
                String[] p = url.split(":");
                if (p.length < 3) return;
                type = p[1]; id = p[2];
            } else {
                String path = new java.net.URL(url).getPath(); // e.g. /track/4iV5W9uYEdYUVa79Axb7Rh
                String[] p = path.split("/");
                if (p.length < 3) return;
                type = p[1]; id = p[2];
                if (id.contains("?")) id = id.substring(0, id.indexOf('?'));
            }
        } catch (Exception e) {
            if (onStatus != null) onStatus.accept("Spotify: invalid URL");
            return;
        }
        String token = getSpotifyToken();
        if (token == null) {
            if (onStatus != null) onStatus.accept("Spotify: could not obtain access token.");
            return;
        }
        if ("track".equals(type)) {
            String q = spotifyTrackToYtQuery(token, id);
            if (q != null) loadAndPlay(q, onStatus);
            else if (onStatus != null) onStatus.accept("Spotify: track not found.");
        } else if ("playlist".equals(type)) {
            loadSpotifyPlaylist(token, id, onStatus);
        } else if ("album".equals(type)) {
            loadSpotifyAlbum(token, id, onStatus);
        } else {
            if (onStatus != null) onStatus.accept("Spotify: unsupported type: " + type);
        }
    }

    /** Resolve a Spotify track ID to a \"ytsearch:\" query string. */
    private String spotifyTrackToYtQuery(String token, String trackId) {
        try {
            okhttp3.Request req = new okhttp3.Request.Builder()
                    .url("https://api.spotify.com/v1/tracks/" + trackId)
                    .addHeader("Authorization", "Bearer " + token).build();
            try (okhttp3.Response resp = new okhttp3.OkHttpClient().newCall(req).execute()) {
                if (!resp.isSuccessful() || resp.body() == null) return null;
                com.google.gson.JsonObject track = new com.google.gson.JsonParser()
                        .parse(resp.body().string()).getAsJsonObject();
                String name   = track.get("name").getAsString();
                String artist = track.getAsJsonArray("artists").get(0)
                        .getAsJsonObject().get("name").getAsString();
                return "ytsearch:" + artist + " - " + name;
            }
        } catch (Exception e) { return null; }
    }

    /** Queue all tracks in a Spotify playlist via YouTube search. */
    private void loadSpotifyPlaylist(String token, String playlistId,
                                     java.util.function.Consumer<String> onStatus) {
        try {
            int offset = 0, loaded = 0;
            while (true) {
                okhttp3.Request req = new okhttp3.Request.Builder()
                        .url("https://api.spotify.com/v1/playlists/" + playlistId
                                + "/tracks?fields=items(track(name,artists)),next&limit=50&offset=" + offset)
                        .addHeader("Authorization", "Bearer " + token).build();
                try (okhttp3.Response resp = new okhttp3.OkHttpClient().newCall(req).execute()) {
                    if (!resp.isSuccessful() || resp.body() == null) break;
                    com.google.gson.JsonObject page = new com.google.gson.JsonParser()
                            .parse(resp.body().string()).getAsJsonObject();
                    com.google.gson.JsonArray items = page.getAsJsonArray("items");
                    if (items == null || items.size() == 0) break;
                    for (com.google.gson.JsonElement el : items) {
                        com.google.gson.JsonElement te = el.getAsJsonObject().get("track");
                        if (te == null || te.isJsonNull()) continue;
                        com.google.gson.JsonObject t = te.getAsJsonObject();
                        String name   = t.get("name").getAsString();
                        String artist = t.getAsJsonArray("artists").get(0)
                                .getAsJsonObject().get("name").getAsString();
                        loadAndPlay("ytsearch:" + artist + " - " + name, null);
                        loaded++;
                    }
                    com.google.gson.JsonElement next = page.get("next");
                    if (next == null || next.isJsonNull()) break;
                    offset += 50;
                }
            }
            if (onStatus != null) onStatus.accept("Spotify playlist: queued " + loaded + " tracks via YouTube.");
        } catch (Exception e) {
            if (onStatus != null) onStatus.accept("Spotify playlist error: " + e.getMessage());
        }
    }

    /** Queue all tracks in a Spotify album via YouTube search. */
    private void loadSpotifyAlbum(String token, String albumId,
                                   java.util.function.Consumer<String> onStatus) {
        try {
            okhttp3.Request req = new okhttp3.Request.Builder()
                    .url("https://api.spotify.com/v1/albums/" + albumId + "/tracks?limit=50")
                    .addHeader("Authorization", "Bearer " + token).build();
            try (okhttp3.Response resp = new okhttp3.OkHttpClient().newCall(req).execute()) {
                if (!resp.isSuccessful() || resp.body() == null) {
                    if (onStatus != null) onStatus.accept("Spotify: album not found.");
                    return;
                }
                com.google.gson.JsonObject page = new com.google.gson.JsonParser()
                        .parse(resp.body().string()).getAsJsonObject();
                com.google.gson.JsonArray items = page.getAsJsonArray("items");
                int loaded = 0;
                for (com.google.gson.JsonElement el : items) {
                    com.google.gson.JsonObject t = el.getAsJsonObject();
                    String name   = t.get("name").getAsString();
                    String artist = t.getAsJsonArray("artists").get(0)
                            .getAsJsonObject().get("name").getAsString();
                    loadAndPlay("ytsearch:" + artist + " - " + name, null);
                    loaded++;
                }
                if (onStatus != null) onStatus.accept("Spotify album: queued " + loaded + " tracks via YouTube.");
            }
        } catch (Exception e) {
            if (onStatus != null) onStatus.accept("Spotify album error: " + e.getMessage());
        }
    }

    /**
     * Parse the spotifyCredentials array from the embedded /sceclient.json resource
     * and return a comma-separated "id:secret" string, or null if unavailable.
     */
    private String readSpotifyPairsFromResource() {
        try {
            java.io.InputStream in = MusicManager.class.getResourceAsStream("/sceclient.json");
            if (in == null) return null;
            java.util.Scanner sc = new java.util.Scanner(in, "UTF-8").useDelimiter("\\A");
            String content = sc.hasNext() ? sc.next() : "";
            sc.close(); in.close();
            com.google.gson.JsonObject json =
                    new com.google.gson.JsonParser().parse(content).getAsJsonObject();
            if (!json.has("spotifyCredentials")) return null;
            com.google.gson.JsonElement arr = json.get("spotifyCredentials");
            if (!arr.isJsonArray()) return null;
            StringBuilder sb = new StringBuilder();
            for (com.google.gson.JsonElement elem : arr.getAsJsonArray()) {
                if (!elem.isJsonObject()) continue;
                com.google.gson.JsonObject pair = elem.getAsJsonObject();
                if (!pair.has("id") || !pair.has("secret")) continue;
                if (sb.length() > 0) sb.append(",");
                sb.append(pair.get("id").getAsString())
                  .append(":")
                  .append(pair.get("secret").getAsString());
            }
            return sb.length() > 0 ? sb.toString() : null;
        } catch (Exception e) {
            System.err.println("[MusicManager] Could not read sceclient.json: " + e);
            return null;
        }
    }

    /** Open the Java Sound SourceDataLine lazily (only when the user first plays music). */
    private synchronized void ensureAudioLine() {
        if (outputLine != null) return;  // already open
        Thread audioInit = new Thread(() -> {
            try {
                DataLine.Info info = new DataLine.Info(SourceDataLine.class, PCM_FORMAT);
                SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info);
                line.open(PCM_FORMAT, FRAME_BYTES * 4);
                line.start();
                outputLine = line;
                startAudioPumpThread();
            } catch (Throwable t) {
                System.err.println("[MusicManager] Audio unavailable: " + t);
            }
        }, "MusicPlayer-AudioInit");
        audioInit.setDaemon(true);
        audioInit.start();
    }

    private void startAudioPumpThread() {
        if (outputLine == null) return;

        // Use AudioPlayerInputStream for clean, block-free audio delivery.
        // COMMON_PCM_S16_LE matches playerManager outputFormat → no resampling.
        // frameDuration 20 ms keeps latency low while being easy on the CPU.
        final java.io.InputStream stream = AudioPlayerInputStream.createStream(
                player, StandardAudioDataFormats.COMMON_PCM_S16_LE, 20L, false);

        audioThread = new Thread(() -> {
            final byte[] buf = new byte[FRAME_BYTES];
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    int len = stream.read(buf, 0, buf.length);
                    if (len > 0) {
                        outputLine.write(buf, 0, len);
                    } else if (len < 0) {
                        // Stream ended (player destroyed) — stop the pump thread
                        break;
                    } else {
                        // len == 0: no data yet (paused/buffering) — yield CPU
                        Thread.sleep(20);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (java.io.IOException e) {
                    if (Thread.currentThread().isInterrupted()) break;
                    // transient read error — keep going
                } catch (Throwable e) {
                    e.printStackTrace();
                    break;
                }
            }
        }, "MusicPlayer-Audio");
        audioThread.setDaemon(true);
        audioThread.setPriority(Thread.MAX_PRIORITY - 1);
        audioThread.start();
    }

    private static String formatMs(long ms) {
        long totalSec = ms / 1_000;
        long min      = totalSec / 60;
        long sec      = totalSec % 60;
        return String.format("%d:%02d", min, sec);
    }

    /**
     * Stop the audio thread and release the output line.
     * Call this when the Minecraft client is shutting down to prevent hangs.
     */
    public void shutdown() {
        System.out.println("[MusicManager] Shutting down audio system...");
        if (audioThread != null) audioThread.interrupt();
        stop();
        SourceDataLine line = outputLine;
        if (line != null) { 
            try { 
                line.drain(); 
                line.close(); 
            } catch (Throwable ignored) {} 
        }
        playerManager.shutdown();
    }

    /** True for URLs or search queries that should be resolved via yt-dlp. */
    private static boolean isYouTubeIdentifier(String id) {
        String low = id.toLowerCase();
        return low.contains("youtube.com/")
                || low.contains("youtu.be/")
                || low.startsWith("ytsearch:");
    }
}
