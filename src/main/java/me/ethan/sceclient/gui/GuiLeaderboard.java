package me.ethan.sceclient.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import me.ethan.sceclient.database.SupabaseSync;
import me.ethan.sceclient.utils.KillTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiMainMenu;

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
            JsonArray rows = SupabaseSync.fetchTopKills(10);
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
        int panelX = this.width / 2 - 120;
        int panelY = 30;
        int panelW = 240;
        int panelH = 160;
        this.drawRect(panelX, panelY, panelX + panelW, panelY + panelH, 0xCC000000);

        String title = "Top Kills";
        int tx = this.width / 2 - (int) me.ethan.sceclient.Client.titleRenderer.getWidth(title) / 2;
        me.ethan.sceclient.Client.titleRenderer.drawString(title, tx, 20, 0xFFFFFFFF);

        int y = panelY + 14;

        if (loading) {
            String msg = "Loading...";
            int mx = this.width / 2 - (int) me.ethan.sceclient.Client.textRenderer.getWidth(msg) / 2;
            me.ethan.sceclient.Client.textRenderer.drawString(msg, mx, y, 0xFFAAAAAA);
        } else if (loaded && !remoteNames.isEmpty()) {
            // Show remote Supabase leaderboard
            int max = Math.min(remoteNames.size(), 10);
            for (int i = 0; i < max; i++) {
                String line = (i + 1) + ". " + remoteNames.get(i) + " - " + remoteEntries.get(i)[0] + " kills";
                int lx = this.width / 2 - (int) me.ethan.sceclient.Client.textRenderer.getWidth(line) / 2;
                int color = i == 0 ? 0xFFFFD700 : i == 1 ? 0xFFC0C0C0 : i == 2 ? 0xFFCD7F32 : 0xFFFFFFFF;
                me.ethan.sceclient.Client.textRenderer.drawString(line, lx, y, color);
                y += me.ethan.sceclient.Client.textRenderer.FONT_HEIGHT + 4;
            }
        } else {
            // Fallback to local
            if (localEntries == null || localEntries.isEmpty()) {
                String msg = "No kills recorded yet.";
                int mx = this.width / 2 - (int) me.ethan.sceclient.Client.textRenderer.getWidth(msg) / 2;
                me.ethan.sceclient.Client.textRenderer.drawString(msg, mx, y, 0xFFAAAAAA);
            } else {
                int max = Math.min(localEntries.size(), 10);
                for (int i = 0; i < max; i++) {
                    Map.Entry<String, Integer> e = localEntries.get(i);
                    String line = (i + 1) + ". " + e.getKey() + " - " + e.getValue() + " kills";
                    int lx = this.width / 2 - (int) me.ethan.sceclient.Client.textRenderer.getWidth(line) / 2;
                    int color = i == 0 ? 0xFFFFD700 : i == 1 ? 0xFFC0C0C0 : i == 2 ? 0xFFCD7F32 : 0xFFFFFFFF;
                    me.ethan.sceclient.Client.textRenderer.drawString(line, lx, y, color);
                    y += me.ethan.sceclient.Client.textRenderer.FONT_HEIGHT + 4;
                }
            }
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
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
