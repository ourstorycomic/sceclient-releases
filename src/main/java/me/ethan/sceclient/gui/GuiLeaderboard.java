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
    private final List<String> remoteUuids   = new ArrayList<>();
    private boolean loading = false;
    private boolean loaded  = false;
    private final List<String> filteredUuids = new ArrayList<>();
    private final List<String> filteredNames = new ArrayList<>();

    private int scrollOffset = 0;

    private List<Map.Entry<String, Integer>> localEntries;

    private net.minecraft.client.gui.GuiTextField searchField;
    private String myRankText = "Loading...";

    @Override
    public void initGui() {
        this.buttonList.clear();
        
        int totalH = 245;
        int startY = Math.max(5, this.height / 2 - totalH / 2);
        int buttonY = startY + 220;
        
        this.buttonList.add(new GuiButton(BUTTON_BACK,   this.width / 2 - 105, buttonY, 100, 20, "Back"));
        this.buttonList.add(new GuiButton(BUTTON_RELOAD, this.width / 2 + 5,   buttonY, 100, 20, "Refresh"));
        localEntries = KillTracker.getLeaderboard();

        int panelW = 280;
        int panelX = this.width / 2 - panelW / 2;
        this.searchField = new net.minecraft.client.gui.GuiTextField(2, this.mc.fontRendererObj, panelX, startY + 15, panelW, 16);
        this.searchField.setMaxStringLength(50);
        this.searchField.setFocused(true);

        updateMyRank();
        if (!loaded) startFetch();
    }

    private void updateMyRank() {
        if (this.mc == null || this.mc.getSession() == null) return;
        String myName = this.mc.getSession().getUsername();
        int myElo = KillTracker.getElo(myName);
        int rank = -1;

        if (loaded && !remoteNames.isEmpty()) {
            for (int i = 0; i < remoteNames.size(); i++) {
                if (remoteNames.get(i).equalsIgnoreCase(myName)) {
                    rank = i + 1;
                    myElo = (int) remoteEntries.get(i)[0];
                    break;
                }
            }
        } else if (localEntries != null) {
            for (int i = 0; i < localEntries.size(); i++) {
                if (localEntries.get(i).getKey().equalsIgnoreCase(myName)) {
                    rank = i + 1;
                    myElo = localEntries.get(i).getValue();
                    break;
                }
            }
        }

        String rankStr = me.ethan.sceclient.utils.KillTracker.getRank(myName);
        if (rank != -1) {
            myRankText = "Your Rank: #" + rank + " - " + myElo + " ELO (" + rankStr + ")";
        } else {
            myRankText = "Your Rank: Unranked - " + myElo + " ELO (" + rankStr + ")";
        }
    }

    private void startFetch() {
        if (loading) return;
        loading = true;
        new Thread(() -> {
            JsonArray rows = SupabaseSync.fetchTopKills(50);
            if (rows != null) {
                List<long[]> eB = new ArrayList<>();
                List<String> nB = new ArrayList<>();
                List<String> uB = new ArrayList<>();
                for (int i = 0; i < rows.size(); i++) {
                    JsonObject row = rows.get(i).getAsJsonObject();
                    nB.add(row.has("player_name") ? row.get("player_name").getAsString() : "?");
                    uB.add(row.has("player_uuid") ? row.get("player_uuid").getAsString() : "");
                    eB.add(new long[]{ row.has("elo") ? row.get("elo").getAsLong() : 1000 });
                }
                
                // Atomic Swap
                synchronized(remoteNames) {
                    remoteEntries.clear(); 
                    remoteNames.clear(); 
                    remoteUuids.clear();
                    
                    remoteEntries.addAll(eB);
                    remoteNames.addAll(nB);
                    remoteUuids.addAll(uB);
                }
            }
            loading = false;
            loaded  = true;
            Minecraft.getMinecraft().addScheduledTask(this::updateMyRank);
        }, "Leaderboard-Fetch").start();
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (this.searchField != null) this.searchField.updateCursorCounter();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        int totalH = 245;
        int startY = Math.max(5, this.height / 2 - totalH / 2);
        int panelX = this.width / 2 - 140;
        int panelY = startY + 36;
        int panelW = 280;
        int panelH = 150;

        String title = "Top ELO Ratings";
        int tx = this.width / 2 - (int) me.ethan.sceclient.Client.titleRenderer.getWidth(title) / 2;
        me.ethan.sceclient.Client.titleRenderer.drawString(title, tx, startY, 0xFFFFFFFF);

        if (this.searchField != null) {
            this.searchField.drawTextBox();
            if (this.searchField.getText().isEmpty() && !this.searchField.isFocused()) {
                this.mc.fontRendererObj.drawStringWithShadow("Search player...", panelX + 4, startY + 19, 0x888888);
            }
        }

        int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor() & 0x00FFFFFF;
        // Background + subtle border similar to changelog
        this.drawRect(panelX, panelY, panelX + panelW, panelY + panelH, 0xAA000000);
        this.drawRect(panelX, panelY, panelX + panelW, panelY + 1, 0xFF000000 | theme);           // top accent
        this.drawRect(panelX, panelY, panelX + 1, panelY + panelH, 0x44000000 | theme);           // left
        this.drawRect(panelX + panelW - 1, panelY, panelX + panelW, panelY + panelH, 0x44000000 | theme); // right
        this.drawRect(panelX, panelY + panelH - 1, panelX + panelW, panelY + panelH, 0x33000000 | theme); // bottom

        int contentTop = panelY + 8;
        int contentBottom = panelY + panelH - 8;
        int rowH = me.ethan.sceclient.Client.textRenderer.FONT_HEIGHT + 4;

        if (loading) {
            String msg = "Loading...";
            int mx = this.width / 2 - (int) me.ethan.sceclient.Client.textRenderer.getWidth(msg) / 2;
            me.ethan.sceclient.Client.textRenderer.drawString(msg, mx, contentTop, 0xFFAAAAAA);
        } else {
            // Decide which dataset to show
            List<String> names = new ArrayList<>();
            List<Long> kills = new ArrayList<>();
            List<Integer> originalRanks = new ArrayList<>();
            filteredUuids.clear();
            filteredNames.clear();

            String searchText = (this.searchField != null) ? this.searchField.getText() : "";
            java.util.regex.Pattern pattern = searchText.isEmpty() ? null : me.ethan.sceclient.Client.getSearchPattern(searchText);

            if (loaded) {
                // If we successfully fetched from Supabase, ONLY show those results (Strict Mode)
                for (int i = 0; i < remoteNames.size(); i++) {
                    String name = remoteNames.get(i);
                    if (pattern == null || pattern.matcher(name).find()) {
                        names.add(name);
                        kills.add(remoteEntries.get(i)[0]);
                        originalRanks.add(i + 1);
                        filteredUuids.add(remoteUuids.get(i));
                        filteredNames.add(name);
                    }
                }
            } else if (localEntries != null && !localEntries.isEmpty()) {
                // Only show local fallback if we haven't successfully loaded from Cloud yet
                for (int i = 0; i < localEntries.size(); i++) {
                    Map.Entry<String, Integer> e = localEntries.get(i);
                    if (pattern == null || pattern.matcher(e.getKey()).find()) {
                        names.add(e.getKey());
                        kills.add(e.getValue().longValue());
                        originalRanks.add(i + 1);
                        if (e.getKey().equals(mc.getSession().getUsername())) {
                            filteredUuids.add(mc.getSession().getPlayerID());
                        } else {
                            filteredUuids.add(e.getKey()); 
                        }
                        filteredNames.add(e.getKey());
                    }
                }
            }

            if (names.isEmpty()) {
                String msg = searchText.isEmpty() ? (loaded ? "No ranks recorded yet." : "No kills recorded yet.") : "No matches found.";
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
                
                int realRank = originalRanks.get(i);
                
                String rankName = me.ethan.sceclient.utils.elo.RankTier.getTierByElo(kills.get(i).intValue()).getName();
                String line = realRank + ". [" + rankName + "] " + names.get(i) + " - " + kills.get(i) + " ELO";
                int lx = this.width / 2 - (int) me.ethan.sceclient.Client.textRenderer.getWidth(line) / 2;
                int color = realRank == 1 ? 0xFFFFD700 : realRank == 2 ? 0xFFC0C0C0 : realRank == 3 ? 0xFFCD7F32 : 0xFFFFFFFF;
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
            drawRect(panelX + panelW - 6, barAreaTop, panelX + panelW - 4, barAreaBottom, 0x33000000 | theme);
                // Thumb
            drawRect(panelX + panelW - 6, barY, panelX + panelW - 4, barY + barH, 0xFF000000 | theme);
            }
        }

        // Vẽ Panel Your Rank
        int ry = panelY + panelH + 8;
        this.drawRect(panelX, ry, panelX + panelW, ry + 22, 0xAA000000);
        this.drawRect(panelX, ry, panelX + panelW, ry + 1, 0xFF000000 | theme);
        this.drawRect(panelX, ry, panelX + 1, ry + 22, 0x44000000 | theme);
        this.drawRect(panelX + panelW - 1, ry, panelX + panelW, ry + 22, 0x44000000 | theme);
        this.drawRect(panelX, ry + 21, panelX + panelW, ry + 22, 0x33000000 | theme);

        int mxRank = this.width / 2 - (int) me.ethan.sceclient.Client.textRenderer.getWidth(myRankText) / 2;
        me.ethan.sceclient.Client.textRenderer.drawString(myRankText, mxRank, ry + 7, 0xFFFFFFFF);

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
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (this.searchField != null) this.searchField.mouseClicked(mouseX, mouseY, mouseButton);

        int totalH = 245;
        int startY = Math.max(5, this.height / 2 - totalH / 2);
        int panelX = this.width / 2 - 140;
        int panelY = startY + 36;
        int panelW = 280;
        int panelH = 150;

        if (mouseX >= panelX && mouseX <= panelX + panelW && mouseY >= panelY && mouseY <= panelY + panelH) {
            int rowH = me.ethan.sceclient.Client.textRenderer.FONT_HEIGHT + 4;
            int relY = mouseY - (panelY + 8);
            if (relY >= 0) {
                int clickedIndex = scrollOffset + (relY / rowH);
                if (clickedIndex < filteredUuids.size()) {
                    String uuid = filteredUuids.get(clickedIndex);
                    String name = filteredNames.get(clickedIndex);
                    if (uuid != null && !uuid.isEmpty()) {
                        this.mc.displayGuiScreen(new GuiProfile((net.minecraft.client.gui.GuiScreen)this, uuid, name));
                    }
                }
            }
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == BUTTON_BACK) {
            this.mc.displayGuiScreen(new GuiTacticalMainMenu());
        } else if (button.id == BUTTON_RELOAD) {
            localEntries = KillTracker.getLeaderboard();
            loaded = false; // Force reload
            startFetch();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (this.searchField != null && this.searchField.isFocused()) {
            if (keyCode == 1) { // Phím ESC để tắt
                this.mc.displayGuiScreen(new GuiTacticalMainMenu());
                return;
            }
            String oldText = this.searchField.getText();
            this.searchField.textboxKeyTyped(typedChar, keyCode);
            if (!this.searchField.getText().equals(oldText)) {
                this.scrollOffset = 0;
            }
            return;
        }
        if (keyCode == 1) {
            this.mc.displayGuiScreen(new GuiTacticalMainMenu());
        } else {
            super.keyTyped(typedChar, keyCode);
        }
    }
}
