package me.ethan.sceclient.music;

import com.sedmelluq.discord.lavaplayer.player.AudioPlayer;
import com.sedmelluq.discord.lavaplayer.player.event.AudioEventAdapter;
import com.sedmelluq.discord.lavaplayer.tools.FriendlyException;
import com.sedmelluq.discord.lavaplayer.track.AudioTrack;
import com.sedmelluq.discord.lavaplayer.track.AudioTrackEndReason;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.ArrayList;
import java.util.function.Consumer;

/**
 * Manages the playback queue and automatically advances to the next track
 * when the current one ends via Lavaplayer's event system.
 */
public class TrackScheduler extends AudioEventAdapter {

    private final AudioPlayer player;
    /** The ordered queue of upcoming tracks. */
    public final Queue<AudioTrack> queue;
    /** Optional callback to push status / error messages back to the GUI. */
    private volatile Consumer<String> onStatus;

    public TrackScheduler(AudioPlayer player) {
        this.player = player;
        this.queue  = new ArrayDeque<>();
    }

    /** Register a GUI callback for error / status messages from track events. */
    public void setStatusCallback(Consumer<String> cb) { this.onStatus = cb; }

    private void notify(String msg) {
        System.out.println("[MusicManager] " + msg);
        Consumer<String> cb = onStatus;
        if (cb != null) cb.accept(msg);
    }

    /**
     * Add a track to the queue.  If nothing is currently playing the track
     * starts immediately; otherwise it is appended to the back of the queue.
     */
    public void queue(AudioTrack track) {
        // startTrack returns false when something is already playing → enqueue
        if (!player.startTrack(track, true)) {
            queue.offer(track);
        }
    }

    /**
     * Skip the current track and start the next one from the queue.
     * If the queue is empty the player will go idle.
     */
    public void nextTrack() {
        player.startTrack(queue.poll(), false);
    }

    /**
     * Stop the current track and immediately start {@code next}.
     * Used by {@code MusicManager.skipToQueueItem} to jump to a specific track
     * without removing it from the queue first.
     */
    public void nextTrackDirect(AudioTrack next) {
        player.startTrack(next, false);
    }

    /** Clear entire queue (does NOT stop the currently playing track). */
    public void clearQueue() {
        queue.clear();
    }

    /** Return a snapshot of the queue as an unmodifiable list. */
    public List<AudioTrack> getQueueSnapshot() {
        return Collections.unmodifiableList(new ArrayList<>(queue));
    }

    // ── Lavaplayer event callbacks ──────────────────────────────────────────

    @Override
    public void onTrackEnd(AudioPlayer player, AudioTrack track, AudioTrackEndReason endReason) {
        System.out.println("[MusicManager] Track ended: " + track.getInfo().title + " reason=" + endReason);
        // Only advance when Lavaplayer says another track may follow
        if (endReason.mayStartNext) {
            nextTrack();
        }
    }

    @Override
    public void onTrackException(AudioPlayer player, AudioTrack track, FriendlyException exception) {
        String msg = "Play error: " + exception.getMessage();
        notify(msg);
        System.err.println("[MusicManager] Track exception on '" + track.getInfo().title + "': " + exception.getMessage());
        exception.printStackTrace();
        // Auto-skip to next track on error so the playlist doesn't stop
        nextTrack();
    }

    @Override
    public void onTrackStuck(AudioPlayer player, AudioTrack track, long thresholdMs) {
        notify("Track stuck (" + thresholdMs + "ms), skipping...");
        nextTrack();
    }
}
