package me.ethan.sceclient.gui;

import me.ethan.sceclient.Client;
import me.ethan.sceclient.gui.GuiTacticalMainMenu;
import me.ethan.sceclient.updater.*;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

/**
 * Toast-style update notification – bottom-right corner panel.
 * Does NOT block the parent screen; draws on top of it instead.
 */
public class GuiUpdateNotification extends net.minecraft.client.gui.GuiScreen {

    // ── layout constants ──────────────────────────────────────────────────
    private static final int TOAST_W       = 280;
    private static final int TOAST_H_SMALL = 84;    // idle notification
    private static final int TOAST_H_BIG   = 110;   // downloading
    private static final int MARGIN        = 14;     // gap from screen edge
    private static final int CORNER        = 6;
    private static final int PAD           = 12;

    // ── colors ────────────────────────────────────────────────────────────
    private static final int COL_BG        = 0xE8141414;
    private static final int COL_BORDER    = 0xFF5865F2;
    private static final int COL_BAR_BG   = 0xFF2A2A2A;
    private static final int COL_GRAY      = 0xFFAAAAAA;
    private static final int COL_GREEN     = 0xFF57F287;

    // ── button ids ────────────────────────────────────────────────────────
    private static final int BTN_UPDATE  = 0;
    private static final int BTN_SKIP    = 1;
    private static final int BTN_CANCEL  = 2;
    private static final int BTN_RESTART = 3;

    // ── state ─────────────────────────────────────────────────────────────
    private final net.minecraft.client.gui.GuiScreen parent;
    private final UpdateChecker checker;
    private final UpdateDownloader downloader;
    private GuiTacticalMainMenu tacticalBackdrop;
    private boolean downloading  = false;
    private boolean downloadDone = false;

    // slide-in – controlled by elapsed ms since open
    private long spawnTime = -1;

    public GuiUpdateNotification(GuiScreen parent, UpdateChecker checker) {
        this.parent     = parent;
        this.checker    = checker;
        this.downloader = new UpdateDownloader();
    }

    // ── helpers ───────────────────────────────────────────────────────────

    private int toastH() { return downloading ? TOAST_H_BIG : TOAST_H_SMALL; }

    /** Final (fully-visible) top-left X */
    private int finalX() { return width  - TOAST_W - MARGIN; }

    /** Final (fully-visible) top-left Y */
    private int finalY() { return height - toastH() - MARGIN; }

    /** Animated Y, sliding up from below the screen edge */
    private int animY() {
        long elapsed = System.currentTimeMillis() - spawnTime;
        float t = Math.min(1f, elapsed / 350f);
        // ease-out cubic
        float ease = 1f - (1f - t) * (1f - t) * (1f - t);
        float off = (1f - ease) * (toastH() + MARGIN + 4);
        return (int)(finalY() + off);
    }

    // ── initGui ───────────────────────────────────────────────────────────

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        if (spawnTime < 0) spawnTime = System.currentTimeMillis();

        // Use final (non-animated) positions for button hit boxes
        int tx = finalX();
        int ty = finalY();
        int th = toastH();
        int bh = 16;
        int bw = 80;

        if (downloadDone) {
            buttonList.add(new GuiButton(BTN_RESTART,
                tx + PAD, ty + th - PAD - bh,
                TOAST_W - PAD * 2, bh, "\u25B6  Restart Now"));
        } else if (downloading) {
            buttonList.add(new GuiButton(BTN_CANCEL,
                tx + PAD, ty + th - PAD - bh,
                TOAST_W - PAD * 2, bh, "Cancel"));
        } else {
            buttonList.add(new GuiButton(BTN_UPDATE,
                tx + PAD, ty + th - PAD - bh,
                bw, bh, "Update"));
            buttonList.add(new GuiButton(BTN_SKIP,
                tx + TOAST_W - PAD - bw, ty + th - PAD - bh,
                bw, bh, "Skip"));
        }
    }

    // ── actionPerformed ───────────────────────────────────────────────────

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case BTN_UPDATE:  startDownload(); break;
            case BTN_SKIP:    mc.displayGuiScreen(parent); break;
            case BTN_CANCEL:  downloading = false; downloadDone = false;
                              mc.displayGuiScreen(parent); break;
            case BTN_RESTART: downloader.applyUpdate();
                              downloading = false; downloadDone = false; break;
        }
    }

    // ── download ──────────────────────────────────────────────────────────

    private void startDownload() {
        downloading = true;
        mc.addScheduledTask(this::initGui);

        downloader.downloadUpdate(checker.getDownloadUrl(), new UpdateDownloader.UpdateCallback() {
            @Override public void onProgress(int percent, String status) { /* polled in draw */ }

            @Override
            public void onComplete(java.io.File file) {
                mc.addScheduledTask(() -> { downloadDone = true; initGui(); });
            }

            @Override
            public void onError(String error) {
                mc.addScheduledTask(() -> {
                    Client.error("Update download failed: {}", error);
                    downloading = false;
                    mc.displayGuiScreen(parent);
                });
            }
        });
    }

    // ── drawScreen ────────────────────────────────────────────────────────

    private GuiScreen resolveBackdrop() {
        GuiScreen backdrop = parent;

        // GuiMainMenu is mixin-overridden and can render a stripped fallback.
        // Force tactical menu as the visual backdrop for consistent UX.
        if (backdrop == null || backdrop == this || backdrop instanceof GuiMainMenu) {
            if (tacticalBackdrop == null) {
                // Backdrop-only menu must not re-trigger update popup logic.
                tacticalBackdrop = new GuiTacticalMainMenu(true);
            }
            tacticalBackdrop.setWorldAndResolution(mc, width, height);
            backdrop = tacticalBackdrop;
        }

        return backdrop;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // Draw parent behind us (no dimmed overlay)
        GuiScreen backdrop = resolveBackdrop();
        if (backdrop != null) {
            backdrop.drawScreen(-9999, -9999, partialTicks);
        }

        if (spawnTime < 0) spawnTime = System.currentTimeMillis();

        int tx = finalX();
        int ty = animY();   // animated Y only for visual; buttons use finalY
        int tw = TOAST_W;
        int th = toastH();

        // ── background ────────────────────────────────────────────────────
        drawRoundRect(tx, ty, tx + tw, ty + th, COL_BG);

        // ── accent border on left ─────────────────────────────────────────
        drawRect(tx, ty + CORNER, tx + 3, ty + th - CORNER, COL_BORDER);

        // ── title ─────────────────────────────────────────────────────────
        fontRendererObj.drawStringWithShadow("\u2605 Update Available", tx + PAD + 3, ty + PAD, COL_BORDER);

        // ── version line ──────────────────────────────────────────────────
        String verLine = UpdateChecker.getCurrentVersion() + "  \u2192  " + checker.getLatestVersion();
        fontRendererObj.drawStringWithShadow(verLine, tx + PAD + 3, ty + PAD + 13, COL_GREEN);

        if (downloading) {
            int progress = downloader.getProgress();
            String statusTxt = downloadDone
                ? "Done! Click Restart."
                : downloader.getStatus() + "  " + progress + "%";
            fontRendererObj.drawStringWithShadow(statusTxt, tx + PAD + 3, ty + PAD + 27,
                downloadDone ? COL_GREEN : COL_GRAY);

            // progress bar
            int barX = tx + PAD;
            int barY = ty + PAD + 42;
            int barW = tw - PAD * 2;
            int barH = 5;
            drawRect(barX, barY, barX + barW, barY + barH, COL_BAR_BG);

            int filled = Math.min(barW, (int)(barW * (progress / 100.0)));
            int barColor = downloadDone ? COL_GREEN : COL_BORDER;
            drawRect(barX, barY, barX + filled, barY + barH, barColor);
            // shine
            if (filled > 0) drawRect(barX, barY, barX + filled, barY + 2, 0x22FFFFFF);
        } else {
            fontRendererObj.drawStringWithShadow("A new version is ready to install.",
                tx + PAD + 3, ty + PAD + 27, COL_GRAY);
        }

        // Draw buttons normally (they use finalY for hit boxes, and visual follows)
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    // ── rounded rect helper ───────────────────────────────────────────────

    private void drawRoundRect(int x1, int y1, int x2, int y2, int color) {
        int r = CORNER;
        drawRect(x1 + r, y1,     x2 - r, y2,     color); // center
        drawRect(x1,     y1 + r, x1 + r, y2 - r, color); // left strip
        drawRect(x2 - r, y1 + r, x2,     y2 - r, color); // right strip
        // approximate corners
        drawRect(x1 + r / 2, y1 + 1, x1 + r, y1 + r, color);
        drawRect(x2 - r, y1 + 1, x2 - r / 2, y1 + r, color);
        drawRect(x1 + r / 2, y2 - r, x1 + r, y2 - 1, color);
        drawRect(x2 - r, y2 - r, x2 - r / 2, y2 - 1, color);
    }

    // ── misc ─────────────────────────────────────────────────────────────

    @Override
    public void onGuiClosed() { Keyboard.enableRepeatEvents(false); }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
