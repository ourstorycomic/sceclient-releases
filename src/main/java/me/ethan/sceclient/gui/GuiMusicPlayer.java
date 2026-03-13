package me.ethan.sceclient.gui;

import me.ethan.sceclient.music.MusicManager;
import com.sedmelluq.discord.lavaplayer.track.AudioTrack;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import me.ethan.sceclient.utils.IButtonSize;
import org.lwjgl.input.Keyboard;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Full-featured Music Player GUI.
 *
 * <ul>
 *   <li>URL / Search bar &mdash; paste a YouTube URL or search term, press Enter or Load.</li>
 *   <li>Now Playing &mdash; title, author, progress bar, time string.</li>
 *   <li>Transport controls &mdash; -10s, Play/Pause, Skip, +10s.</li>
 *   <li>Volume control &mdash; Vol- / level display / Vol+.</li>
 *   <li>Queue &mdash; scrollable "Up Next" list below controls; click item to jump.</li>
 * </ul>
 *
 * <p>Panel size adapts to screen resolution: min(460, screenW-20) x min(360, screenH-20).</p>
 */
public class GuiMusicPlayer extends GuiScreen {

    /** Optional parent screen to return to when closed (null = main menu). */
    private final GuiScreen parentScreen;

    public GuiMusicPlayer() { this.parentScreen = null; }
    public GuiMusicPlayer(GuiScreen parent) { this.parentScreen = parent; }
    // -- panel geometry (computed in initGui from screen size) --------------
    private int panelW, panelH;
    /** Left edge of the panel. */
    private int px;
    /** Top edge of the panel. */
    private int py;

    // -- colours ------------------------------------------------------------
    private static final int COL_BG        = new Color( 18,  18,  18, 230).getRGB();
    private static final int COL_PANEL     = new Color( 24,  24,  24, 240).getRGB();
    private static final int COL_ACCENT    = 0xFF1DB954;   // green
    private static final int COL_BTN_BG    = new Color( 30,  30,  30, 230).getRGB();
    private static final int COL_BTN_HOV   = new Color( 50,  50,  50, 240).getRGB();
    private static final int COL_PROGRESS  = 0xFF1DB954;
    private static final int COL_PROG_BG   = new Color( 40,  40,  40, 200).getRGB();
    private static final int COL_TEXT      = 0xFFFFFFFF;
    private static final int COL_SUBTEXT   = 0xFFBBBBBB;
    private static final int COL_STATUS    = 0xFF88FF99;
    private static final int COL_PAUSED    = 0xFFFF7766;
    private static final int COL_QUEUE_HOV = new Color( 45,  45,  45, 180).getRGB();

    // -- button IDs ---------------------------------------------------------
    private static final int BTN_LOAD       = 1;
    private static final int BTN_PLAY_PAUSE = 2;
    private static final int BTN_SKIP       = 3;
    private static final int BTN_REW        = 4;   // -10 s
    private static final int BTN_FFW        = 5;   // +10 s
    private static final int BTN_VOL_DOWN   = 6;
    private static final int BTN_VOL_UP     = 7;

    // -- relative Y offsets inside the panel --------------------------------
    private static final int Y_URL    = 28;    // URL field top
    private static final int Y_STATUS = 50;    // status text
    private static final int Y_NP_TOP = 62;    // now-playing block top
    private static final int Y_LABEL  = 66;    // "Now Playing" label
    private static final int Y_TITLE  = 77;    // track title
    private static final int Y_AUTHOR = 89;    // author / time
    private static final int Y_BAR    = 103;   // progress bar
    private static final int Y_BAR_H  = 5;
    private static final int Y_CTRL   = 122;   // transport control row
    private static final int Y_VOL    = 148;   // volume row
    private static final int Y_QUEUE  = 170;   // queue section starts here

    // -- runtime state ------------------------------------------------------
    private GuiTextField urlField;
    private String       statusLine       = "";
    private boolean      draggingProgress = false;
    private GuiButton    btnPlayPause;

    // -----------------------------------------------------------------------

    @Override
    public void initGui() {
        super.initGui();

        panelW = Math.min(460, width  - 20);
        panelH = Math.min(360, height - 20);
        px     = (width  - panelW) / 2;
        py     = (height - panelH) / 2;

        // URL input (leaves 70 px on the right for [Load])
        int urlW = panelW - 80;
        urlField = new GuiTextField(0, mc.fontRendererObj,
                px + 10, py + Y_URL, urlW, 16);
        urlField.setMaxStringLength(512);
        urlField.setFocused(true);

        // transport controls
        int ctrlY  = py + Y_CTRL;
        int ctrlX0 = px + 12;
        buttonList.add(new GuiButton(BTN_REW,        ctrlX0,       ctrlY, 50, 18, "-10s"));
        btnPlayPause = new GuiButton(BTN_PLAY_PAUSE,  ctrlX0 + 54,  ctrlY, 70, 18, getPlayLabel());
        buttonList.add(btnPlayPause);
        buttonList.add(new GuiButton(BTN_SKIP,       ctrlX0 + 128, ctrlY, 50, 18, "Skip"));
        buttonList.add(new GuiButton(BTN_FFW,        ctrlX0 + 182, ctrlY, 50, 18, "+10s"));

        // volume row
        int volY = py + Y_VOL;
        buttonList.add(new GuiButton(BTN_VOL_DOWN, ctrlX0,      volY, 38, 16, "Vol-"));
        buttonList.add(new GuiButton(BTN_VOL_UP,   ctrlX0 + 98, volY, 38, 16, "Vol+"));

        // Load button next to URL field
        buttonList.add(new GuiButton(BTN_LOAD,
                px + panelW - 68, py + Y_URL - 2, 58, 18, "Load"));
    }

    // -- rendering ----------------------------------------------------------

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // Keep pause/play label in sync every frame
        if (btnPlayPause != null && MusicManager.get() != null) {
            btnPlayPause.displayString = getPlayLabel();
        }

        // Dim world background
        drawRect(0, 0, width, height, 0xAA000000);

        if (MusicManager.get() == null) {
            drawCenteredString(mc.fontRendererObj,
                    "\u00a7cMusic Player unavailable: no audio device found.",
                    width / 2, height / 2, 0xFFFFFF);
            return;
        }

        // Outer panel + accent top border
        drawRect(px, py, px + panelW, py + panelH, COL_PANEL);
        drawRect(px, py, px + panelW, py + 2, COL_ACCENT);

        // Title
        drawCenteredString(mc.fontRendererObj, "\u266B  Music Player",
                px + panelW / 2, py + 9, COL_ACCENT);

        // URL field background
        int urlW = panelW - 80;
        drawRect(urlField.xPosition - 2, urlField.yPosition - 2,
                 urlField.xPosition + urlW + 2,
                 urlField.yPosition + 18, COL_BG);
        urlField.drawTextBox();

        // Status line
        String status;
        if (!MusicManager.get().isAudioReady()) {
            status = "\u00a7eNo audio device \u2014 controls work but no sound";
        } else {
            status = statusLine.isEmpty()
                    ? MusicManager.get().getStatusMessage()
                    : statusLine;
        }
        if (!status.isEmpty()) {
            drawString(mc.fontRendererObj, status, px + 10, py + Y_STATUS, COL_STATUS);
        }

        // Now-playing block (title, author, progress bar)
        drawNowPlayingSection(mouseX, mouseY);

        // Volume label centred between the two volume buttons
        int vol = MusicManager.get().getVolume();
        drawCenteredString(mc.fontRendererObj, "Vol: " + vol,
                px + 12 + 68, py + Y_VOL + 1, COL_TEXT);

        // Queue section below volume row
        drawQueue(mouseX, mouseY);

        // Style + draw buttons
        styleButtons(mouseX, mouseY);
        super.drawScreen(mouseX, mouseY, partialTicks);

        // Close hint (bottom-right)
        String hint = "Press ESC to close";
        drawString(mc.fontRendererObj, hint,
                px + panelW - 10 - mc.fontRendererObj.getStringWidth(hint),
                py + panelH - 9, COL_SUBTEXT);
    }

    // -- sub-renders --------------------------------------------------------

    private void drawNowPlayingSection(int mouseX, int mouseY) {
        float   progress  = MusicManager.get().getProgress();
        boolean isPlaying = MusicManager.get().getNowPlaying() != null;
        boolean isPaused  = MusicManager.get().isPaused();

        // Section background
        drawRect(px + 8, py + Y_NP_TOP, px + panelW - 8, py + Y_NP_TOP + 52, COL_BG);

        // Status label
        int    labelColor = isPlaying ? (isPaused ? COL_PAUSED : COL_ACCENT) : COL_SUBTEXT;
        String npLabel    = isPlaying ? (isPaused ? "|| Paused" : "> Now Playing") : "Nothing Playing";
        drawString(mc.fontRendererObj, npLabel, px + 14, py + Y_LABEL, labelColor);

        if (isPlaying) {
            int maxChars = Math.max(8, (panelW - 30) / 6);
            String title  = truncate(MusicManager.get().getTrackDisplayTitle(),       maxChars);
            String author = "by " + truncate(MusicManager.get().getTrackDisplayAuthor(), maxChars);
            drawString(mc.fontRendererObj, title,  px + 14, py + Y_TITLE,  COL_TEXT);
            drawString(mc.fontRendererObj, author, px + 14, py + Y_AUTHOR, COL_SUBTEXT);

            // Time string right-aligned
            String time = MusicManager.get().getTimeString();
            drawString(mc.fontRendererObj, time,
                    px + panelW - 14 - mc.fontRendererObj.getStringWidth(time),
                    py + Y_AUTHOR, COL_SUBTEXT);
        }

        // Progress bar
        int barX = px + 14;
        int barY = py + Y_BAR;
        int barW = panelW - 28;
        drawRect(barX, barY, barX + barW, barY + Y_BAR_H, COL_PROG_BG);
        if (progress > 0) {
            int fillW = (int)(barW * progress);
            drawRect(barX, barY, barX + fillW, barY + Y_BAR_H, COL_PROGRESS);
            // Scrubber dot
            drawRect(barX + fillW - 2, barY - 1,
                     barX + fillW + 2, barY + Y_BAR_H + 1, COL_TEXT);
        }

        // Hover tooltip on bar
        if (isPlaying && mouseX >= barX && mouseX <= barX + barW
                      && mouseY >= barY - 2 && mouseY <= barY + Y_BAR_H + 2) {
            float hoverPct = (float)(mouseX - barX) / barW;
            long  totalMs  = MusicManager.get().getNowPlaying().getDuration();
            drawString(mc.fontRendererObj, formatMs((long)(totalMs * hoverPct)),
                    mouseX + 4, mouseY - 12, COL_TEXT);
        }
    }

    /** Draws the "Up Next" queue section below the volume row. */
    private void drawQueue(int mouseX, int mouseY) {
        int qx     = px + 8;
        int qy     = py + Y_QUEUE;
        int qw     = panelW - 16;
        int rowH   = 14;
        // Leave 12 px at bottom for the ESC hint
        int availH  = panelH - Y_QUEUE - 14;
        int maxRows = Math.max(1, (availH - 14) / rowH);

        // Thin divider + header
        drawRect(px + 8, qy - 2, px + panelW - 8, qy - 1, 0x44FFFFFF);
        drawString(mc.fontRendererObj, "Up Next", qx + 4, qy + 2, COL_ACCENT);

        List<AudioTrack> queue = new ArrayList<>(MusicManager.get().scheduler.queue);

        int textStartY = qy + 14;

        if (queue.isEmpty()) {
            drawString(mc.fontRendererObj, "Queue empty", qx + 4, textStartY, COL_SUBTEXT);
            return;
        }

        int shown    = Math.min(queue.size(), maxRows);
        int maxChars = Math.max(6, (qw - 30) / 6);

        for (int i = 0; i < shown; i++) {
            AudioTrack qtrack = queue.get(i);
            String label = (i + 1) + ". " + truncate(
                    MusicManager.get().getTrackDisplayTitle(qtrack), maxChars);
            int rowY   = textStartY + i * rowH;
            boolean hovered = mouseX >= qx && mouseX <= qx + qw
                           && mouseY >= rowY && mouseY <= rowY + rowH - 1;
            if (hovered) drawRect(qx, rowY, qx + qw, rowY + rowH - 1, COL_QUEUE_HOV);
            drawString(mc.fontRendererObj, label, qx + 4, rowY + 2,
                    hovered ? COL_ACCENT : COL_SUBTEXT);
        }

        if (queue.size() > maxRows) {
            String more = "+" + (queue.size() - maxRows) + " more";
            drawString(mc.fontRendererObj, more,
                    qx + 4, textStartY + shown * rowH + 2, COL_SUBTEXT);
        }
    }

    /**
     * Paints custom button backgrounds before Minecraft's default
     * button renderer runs (called from drawScreen just before super.drawScreen).
     */
    private void styleButtons(int mouseX, int mouseY) {
        for (Object obj : buttonList) {
            GuiButton btn = (GuiButton) obj;
            if (!btn.visible) continue;
            boolean hovered = btn.isMouseOver();
            int bg = hovered ? COL_BTN_HOV : COL_BTN_BG;
            IButtonSize btnSize = (IButtonSize) btn;
            int bw = btnSize.getButtonWidth();
            int bh = btnSize.getButtonHeight();
            drawRect(btn.xPosition, btn.yPosition,
                     btn.xPosition + bw, btn.yPosition + bh, bg);
            // Thin accent top-border on play/pause
            if (btn.id == BTN_PLAY_PAUSE) {
                drawRect(btn.xPosition, btn.yPosition,
                         btn.xPosition + bw, btn.yPosition + 1, COL_ACCENT);
            }
        }
    }

    // -- button actions -----------------------------------------------------

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case BTN_LOAD:
                loadUrlFromField();
                break;
            case BTN_PLAY_PAUSE:
                MusicManager.get().togglePause();
                // Immediately sync label after toggle
                btnPlayPause.displayString = getPlayLabel();
                break;
            case BTN_SKIP:
                MusicManager.get().skip();
                break;
            case BTN_REW:
                MusicManager.get().seekRelative(-10_000L);
                break;
            case BTN_FFW:
                MusicManager.get().seekRelative(+10_000L);
                break;
            case BTN_VOL_DOWN:
                MusicManager.get().setVolume(MusicManager.get().getVolume() - 10);
                break;
            case BTN_VOL_UP:
                MusicManager.get().setVolume(MusicManager.get().getVolume() + 10);
                break;
        }
    }

    // -- keyboard / mouse ---------------------------------------------------

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parentScreen); // returns to parent, or main menu if null
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            loadUrlFromField();
            return;
        }
        urlField.textboxKeyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        urlField.mouseClicked(mouseX, mouseY, mouseButton);

        // Progress bar scrub
        if (MusicManager.get().getNowPlaying() != null) {
            int barX = px + 14;
            int barY = py + Y_BAR;
            int barW = panelW - 28;
            if (mouseX >= barX && mouseX <= barX + barW
                    && mouseY >= barY - 3 && mouseY <= barY + Y_BAR_H + 3) {
                float pct   = (float)(mouseX - barX) / barW;
                long  total = MusicManager.get().getNowPlaying().getDuration();
                MusicManager.get().seekTo((long)(total * pct));
                draggingProgress = true;
            }
        }

        // Queue item click -> jump to that track
        int qx       = px + 8;
        int qy       = py + Y_QUEUE;
        int qw       = panelW - 16;
        int rowH     = 14;
        int availH   = panelH - Y_QUEUE - 14;
        int maxRows  = Math.max(1, (availH - 14) / rowH);
        int textStartY = qy + 14;

        List<AudioTrack> queue = new ArrayList<>(MusicManager.get().scheduler.queue);
        for (int i = 0; i < Math.min(queue.size(), maxRows); i++) {
            int rowY = textStartY + i * rowH;
            if (mouseX >= qx && mouseX <= qx + qw
                    && mouseY >= rowY && mouseY <= rowY + rowH - 1) {
                MusicManager.get().skipToQueueItem(i);
                break;
            }
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int mouseButton, long timeSince) {
        super.mouseClickMove(mouseX, mouseY, mouseButton, timeSince);
        if (draggingProgress && MusicManager.get().getNowPlaying() != null) {
            int barX  = px + 14;
            int barW  = panelW - 28;
            float pct = Math.max(0f, Math.min(1f, (float)(mouseX - barX) / barW));
            long  total = MusicManager.get().getNowPlaying().getDuration();
            MusicManager.get().seekTo((long)(total * pct));
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        draggingProgress = false;
    }

    // -- utilities ----------------------------------------------------------

    private void loadUrlFromField() {
        String input = urlField.getText().trim();
        if (input.isEmpty()) return;
        String identifier = looksLikeUrl(input) ? input : "ytsearch:" + input;
        MusicManager.get().loadAndPlay(identifier, msg -> statusLine = msg);
        statusLine = "Loading\u2026";
        urlField.setText("");
    }

    private static boolean looksLikeUrl(String s) {
        return s.startsWith("http://") || s.startsWith("https://")
            || s.startsWith("ytsearch:") || s.startsWith("scsearch:");
    }

    private static String getPlayLabel() {
        MusicManager mgr = MusicManager.get();
        return (mgr != null && mgr.isPaused()) ? "Play" : "Pause";
    }

    private static String truncate(String s, int max) {
        if (s == null || max < 1) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "\u2026";
    }

    private static String formatMs(long ms) {
        long sec = ms / 1_000;
        return String.format("%d:%02d", sec / 60, sec % 60);
    }

    // -- GuiScreen contract -------------------------------------------------

    @Override
    public boolean doesGuiPauseGame() {
        return false;   // keep game running while music player is open
    }
}
