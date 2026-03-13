package me.ethan.sceclient.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import me.ethan.sceclient.database.SupabaseSync;
import me.ethan.sceclient.utils.KillTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiMainMenu;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class GuiLeaderboard extends GuiScreen {
    private static final int BUTTON_BACK   = 0;
    private static final int BUTTON_RELOAD = 1;

    /** Cached remote entries: [player_name, kills] */
    private final List<long[]> remoteEntries = new ArrayList<>();
    private final List<String> remoteNames   = new ArrayList<>();
    private boolean loading = false;
    private boolean loaded  = false;

    private int scrollOffset = 0;

    private List<Map.Entry<String, Integer>> localEntries;

    @Override
    public void initGui() {
        this.buttonList.clear();
        this.buttonList.add(new GuiButton(BUTTON_BACK,   this.width / 2 - 105, this.height - 30, 100, 20, "Back"));
        this.buttonList.add(new GuiButton(BUTTON_RELOAD, this.width / 2 + 5,   this.height - 30, 100, 20, "Refresh"));
        localEntries = KillTracker.getLeaderboard();
        startFetch();
    }

    private void startFetch() {
        if (loading) return;
        loading = true;
        loaded  = false;
        new Thread(() -> {
            // Fetch a longer list so the scrollbar is actually useful
            JsonArray rows = SupabaseSync.fetchTopKills(50);
            remoteEntries.clear();
            remoteNames.clear();
            if (rows != null) {
                for (int i = 0; i < rows.size(); i++) {
                    JsonObject row = rows.get(i).getAsJsonObject();
                    remoteNames.add(row.has("player_name") ? row.get("player_name").getAsString() : "?");
                    remoteEntries.add(new long[]{ row.has("kills") ? row.get("kills").getAsLong() : 0 });
                }
            }
            loading = false;
            loaded  = true;
        }, "Leaderboard-Fetch").start();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int panelX = this.width / 2 - 140;
        int panelY = 30;
        int panelW = 280;
        int panelH = 180;

        // Background + subtle border similar to changelog
        this.drawRect(panelX, panelY, panelX + panelW, panelY + panelH, 0xAA000000);
        this.drawRect(panelX, panelY, panelX + panelW, panelY + 1, 0xFF00CCCC);           // top accent
        this.drawRect(panelX, panelY, panelX + 1, panelY + panelH, 0x4400CCCC);           // left
        this.drawRect(panelX + panelW - 1, panelY, panelX + panelW, panelY + panelH, 0x4400CCCC); // right
        this.drawRect(panelX, panelY + panelH - 1, panelX + panelW, panelY + panelH, 0x3300CCCC); // bottom

        String title = "Top Kills";
        int tx = this.width / 2 - (int) me.ethan.sceclient.Client.titleRenderer.getWidth(title) / 2;
        me.ethan.sceclient.Client.titleRenderer.drawString(title, tx, 20, 0xFFFFFFFF);

        int contentTop = panelY + 16;
        int contentBottom = panelY + panelH - 10;
        int rowH = me.ethan.sceclient.Client.textRenderer.FONT_HEIGHT + 4;

        if (loading) {
            String msg = "Loading...";
            int mx = this.width / 2 - (int) me.ethan.sceclient.Client.textRenderer.getWidth(msg) / 2;
            me.ethan.sceclient.Client.textRenderer.drawString(msg, mx, contentTop, 0xFFAAAAAA);
        } else {
            // Decide which dataset to show
            List<String> names;
            List<Long> kills;

            if (loaded && !remoteNames.isEmpty()) {
                names = new ArrayList<>(remoteNames.size());
                kills = new ArrayList<>(remoteEntries.size());
                for (int i = 0; i < remoteNames.size(); i++) {
                    names.add(remoteNames.get(i));
                    kills.add(remoteEntries.get(i)[0]);
                }
            } else if (localEntries != null && !localEntries.isEmpty()) {
                names = new ArrayList<>(localEntries.size());
                kills = new ArrayList<>(localEntries.size());
                for (Map.Entry<String, Integer> e : localEntries) {
                    names.add(e.getKey());
                    kills.add(e.getValue().longValue());
                }
            } else {
                String msg = "No kills recorded yet.";
                int mx = this.width / 2 - (int) me.ethan.sceclient.Client.textRenderer.getWidth(msg) / 2;
                me.ethan.sceclient.Client.textRenderer.drawString(msg, mx, contentTop, 0xFFAAAAAA);
                super.drawScreen(mouseX, mouseY, partialTicks);
                return;
            }

            int total = names.size();
            int visible = Math.max(1, (contentBottom - contentTop) / rowH);
            int maxOffset = Math.max(0, total - visible);
            if (scrollOffset > maxOffset) scrollOffset = maxOffset;

            int start = Math.max(0, Math.min(scrollOffset, maxOffset));
            int end = Math.min(total, start + visible + 1);

            int y = contentTop;
            for (int i = start; i < end; i++) {
                if (y + rowH > contentBottom) break;
                String line = (i + 1) + ". " + names.get(i) + " - " + kills.get(i) + " kills";
                int lx = this.width / 2 - (int) me.ethan.sceclient.Client.textRenderer.getWidth(line) / 2;
                int color = i == 0 ? 0xFFFFD700 : i == 1 ? 0xFFC0C0C0 : i == 2 ? 0xFFCD7F32 : 0xFFFFFFFF;
                me.ethan.sceclient.Client.textRenderer.drawString(line, lx, y, color);
                y += rowH;
            }

            // Scrollbar on the right edge of panel
            if (total > visible) {
                int barAreaTop = contentTop;
                int barAreaBottom = contentBottom;
                int areaH = barAreaBottom - barAreaTop;
                int barH = Math.max(8, areaH * visible / total);
                int barY = barAreaTop + areaH * scrollOffset / Math.max(1, maxOffset);

                // Track
                drawRect(panelX + panelW - 6, barAreaTop, panelX + panelW - 4, barAreaBottom, 0x3300CCCC);
                // Thumb
                drawRect(panelX + panelW - 6, barY, panelX + panelW - 4, barY + barH, 0xFF00CCCC);
            }
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int dWheel = Mouse.getEventDWheel();
        if (dWheel != 0) {
            int direction = Integer.signum(dWheel);
            scrollOffset -= direction; // one row per notch
            if (scrollOffset < 0) scrollOffset = 0;
            // upper clamp handled in drawScreen when data is available
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == BUTTON_BACK) {
            this.mc.displayGuiScreen(new GuiTacticalMainMenu());
        } else if (button.id == BUTTON_RELOAD) {
            localEntries = KillTracker.getLeaderboard();
            startFetch();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            this.mc.displayGuiScreen(new GuiTacticalMainMenu());
        } else {
            super.keyTyped(typedChar, keyCode);
        }
    }
}
