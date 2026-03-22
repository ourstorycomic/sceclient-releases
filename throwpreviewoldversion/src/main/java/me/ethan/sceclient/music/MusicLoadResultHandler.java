package me.ethan.sceclient.music;

import com.sedmelluq.discord.lavaplayer.player.AudioLoadResultHandler;
import com.sedmelluq.discord.lavaplayer.tools.FriendlyException;
import com.sedmelluq.discord.lavaplayer.track.AudioPlaylist;
import com.sedmelluq.discord.lavaplayer.track.AudioTrack;

import java.util.function.Consumer;

/**
 * Handles the result of {@link com.sedmelluq.discord.lavaplayer.player.AudioPlayerManager#loadItem}.
 * Queues individual tracks / every track in a playlist, and exposes an optional
 * status-message callback so the GUI can display feedback ("Queued 12 tracks", etc.).
 */
public class MusicLoadResultHandler implements AudioLoadResultHandler {

    private final TrackScheduler scheduler;
    /** Optional callback — receives a human-readable status string. */
    private final Consumer<String> onStatus;

    public MusicLoadResultHandler(TrackScheduler scheduler, Consumer<String> onStatus) {
        this.scheduler = scheduler;
        this.onStatus  = onStatus;
    }

    public MusicLoadResultHandler(TrackScheduler scheduler) {
        this(scheduler, null);
    }

    // ── AudioLoadResultHandler ──────────────────────────────────────────────

    @Override
    public void trackLoaded(AudioTrack track) {
        scheduler.queue(track);
        notify("Queued: " + track.getInfo().title);
    }

    @Override
    public void playlistLoaded(AudioPlaylist playlist) {
        // If the source returned a "search result" playlist, just take the top match
        if (playlist.isSearchResult()) {
            AudioTrack top = playlist.getTracks().get(0);
            scheduler.queue(top);
            notify("Queued: " + top.getInfo().title);
        } else {
            for (AudioTrack track : playlist.getTracks()) {
                scheduler.queue(track);
            }
            notify("Queued " + playlist.getTracks().size() + " tracks from: " + playlist.getName());
        }
    }

    @Override
    public void noMatches() {
        notify("No matches found.");
    }

    @Override
    public void loadFailed(FriendlyException exception) {
        notify("Load failed: " + exception.getMessage());
        exception.printStackTrace();
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    private void notify(String msg) {
        if (onStatus != null) onStatus.accept(msg);
    }
}
