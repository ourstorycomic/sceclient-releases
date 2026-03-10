package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.music.MusicManager;
import me.ethan.sceclient.utils.Setting;

import com.sedmelluq.discord.lavaplayer.track.AudioTrack;

import java.awt.Color;

/**
 * Music Player module.
 *
 * <p><b>HUD</b> – when enabled and "Show HUD" is on, draws a "Now Playing" bar
 * on the in-game overlay using the existing IModuleRenderer pipeline.<br>
 * <b>Full player</b> – press <b>M</b> (default) in-game to open
 * {@link me.ethan.sceclient.gui.GuiMusicPlayer} for search / controls /
 * recommended playlists.</p>
 */
public class MusicModule extends IModuleRenderer {

    /** Global singleton – set in the constructor by the reflection-based ModuleManager. */
    public static MusicModule INSTANCE;

    // ── settings ────────────────────────────────────────────────────────────
    public final Setting showHUD;
    public final Setting hudBackground;
    public final Setting hudBgColor;
    public final Setting hudTextColor;
    public final Setting showProgress;   // show a thin progress bar under the text
    public final Setting openKey;        // keybind to open the full player GUI

    // ── cached render dimensions (required by IModuleRenderer contract) ──────
    private int cachedWidth  = 120;
    private int cachedHeight = 10;

    // ── dummy text shown in the HUD editor when nothing is playing ───────────
    private static final String DUMMY_TITLE  = "Lofi Chill Beats";
    private static final String DUMMY_AUTHOR = "ChillHop Music";

    // ────────────────────────────────────────────────────────────────────────

    public MusicModule() {
        super("Music Player");
        INSTANCE = this;

        new Setting(this, "HUD Options");
        this.showHUD       = new Setting(this, "Show HUD").setDefault(true);
        this.hudBackground = new Setting(this, "Background").setDefault(true);
        this.hudBgColor    = new Setting(this, "BG Color")
                                .setDefault(new Color(0, 0, 0, 140).getRGB(), 0);
        this.hudTextColor  = new Setting(this, "Text Color")
                                .setDefault(new Color(255, 255, 255).getRGB(), 0);
        this.showProgress  = new Setting(this, "Progress Bar").setDefault(true);

        new Setting(this, "Player Key");
        this.openKey = new Setting(this, "Open Key").setDefault(new me.ethan.sceclient.utils.KeyBinding(50));  // LWJGL2 KEY_M = 50
    }

    // ── IModuleRenderer contract ─────────────────────────────────────────────

    @Override
    public int getWidth()  { return cachedWidth;  }

    @Override
    public int getHeight() { return cachedHeight; }

    @Override
    public void render(float x, float y) {
        if (!showHUD.getBoolean()) {
            cachedWidth  = 0;
            cachedHeight = 0;
            return;
        }

        // ── gather data --------------------------------------------------
        MusicManager mgr = MusicManager.INSTANCE;
        AudioTrack track = (mgr != null) ? mgr.getNowPlaying() : null;

        final String line1;  // "Now Playing: Title"
        final String line2;  // "by Author  |  0:12 / 3:45"
        final float  progress;

        if (track != null && mgr != null) {
            String title  = truncate(mgr.getTrackDisplayTitle(), 36);
            String author = truncate(mgr.getTrackDisplayAuthor(), 24);
            line1    = "\u266B  " + title;
            line2    = "by " + author + "   " + mgr.getTimeString();
            progress = mgr.getProgress();
        } else {
            // HUD editor dummy / nothing playing
            line1    = "\u266B  " + DUMMY_TITLE;
            line2    = "by " + DUMMY_AUTHOR;
            progress = 0.5f;
        }

        final int pauseTag = (mgr != null && mgr.isPaused()) ? 0xFFFF5555 : hudTextColor.getColor();

        // ── measure text -------------------------------------------------
        int w1 = mc.fontRendererObj.getStringWidth(line1);
        int w2 = mc.fontRendererObj.getStringWidth(line2);
        int fh = mc.fontRendererObj.FONT_HEIGHT;

        cachedWidth  = Math.max(w1, w2) + 8;
        cachedHeight = fh * 2 + 5 + (showProgress.getBoolean() ? 3 : 0);

        // ── background --------------------------------------------------
        if (hudBackground.getBoolean()) {
            GLRectUtils.drawRect(x - 4, y - 2,
                                 x + cachedWidth - 4, y + cachedHeight + 1,
                                 hudBgColor.getColor());
        }

        // ── text lines ---------------------------------------------------
        mc.fontRendererObj.drawString(line1, x, y,         pauseTag,          true);
        mc.fontRendererObj.drawString(line2, x, y + fh + 3, hudTextColor.getColor(), false);

        // ── progress bar -------------------------------------------------
        if (showProgress.getBoolean() && progress >= 0) {
            float barY    = y + fh * 2 + 4;
            float barW    = cachedWidth - 8f;
            // track background
            GLRectUtils.drawRect(x, barY, x + barW, barY + 2, 0x66FFFFFF);
            // fill
            GLRectUtils.drawRect(x, barY, x + barW * progress, barY + 2, hudTextColor.getColor());
        }
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    /** Truncate a string to {@code maxChars} characters (appends "…" when cut). */
    private static String truncate(String s, int maxChars) {
        if (s == null) return "";
        return s.length() <= maxChars ? s : s.substring(0, maxChars - 1) + "\u2026";
    }
}
