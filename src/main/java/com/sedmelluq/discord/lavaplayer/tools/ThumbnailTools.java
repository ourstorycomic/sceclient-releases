package com.sedmelluq.discord.lavaplayer.tools;

/**
 * Stub for the ThumbnailTools class from the arbjerg lavaplayer fork.
 *
 * <p>The original class does not exist in com.sedmelluq:lavaplayer:1.3.77 but
 * is referenced by dev.lavalink.youtube:v2 (youtube-source) clients when
 * building AudioTrackInfo objects.  This stub satisfies the runtime dependency
 * while still returning a usable thumbnail URL constructed from the video ID.</p>
 */
public final class ThumbnailTools {

    private ThumbnailTools() {}

    /**
     * Returns the best-effort thumbnail URL for a YouTube video.
     * Uses the standard YouTube image CDN with the maxresdefault quality level.
     *
     * @param videoData raw JSON data for the video (unused in stub)
     * @param videoId   the YouTube video ID
     * @return a YouTube thumbnail URL, never null
     */
    public static String getYouTubeThumbnail(JsonBrowser videoData, String videoId) {
        if (videoId == null || videoId.isEmpty()) return "";
        return "https://img.youtube.com/vi/" + videoId + "/maxresdefault.jpg";
    }
}
