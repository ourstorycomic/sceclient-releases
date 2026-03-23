package me.ethan.sceclient.gui;

import me.ethan.sceclient.Client;
import me.ethan.sceclient.updater.UpdateChecker;
import me.ethan.sceclient.gui.utils.TacticalBackgroundHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Simple scrollable viewer that shows the latest changelog
 * fetched from GitHub Releases (via {@link UpdateChecker}).
 */
public class GuiChangelogScreen extends GuiScreen {

    private final GuiScreen parent;
    private List<String> lines = new ArrayList<>();
    private String rawChangelog = null;
    private String status = "Loading changelog from GitHub...";
    private int scrollOffset = 0;
    private boolean startedFetch = false;

    public GuiChangelogScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();

        int bw = 80;
        int bh = 20;
        int y = this.height - 30;
        this.buttonList.add(new GuiButton(0, this.width / 2 - bw / 2, y, bw, bh, "Done"));

        // If we already have text, keep it; otherwise kick off fetch.
        // Re-wrap text if we have it, in case window was resized
        if (rawChangelog != null) {
            applyRawChangelog(rawChangelog);
        } else if (!startedFetch) {
            startedFetch = true;
            fetchChangelogAsync();
        }
    }

    private void fetchChangelogAsync() {
        new Thread(() -> {
            try {
                // Fetch multiple releases so we can show changelog history
                String json = fetchReleasesJson();
                final String raw = (json != null) ? buildCombinedChangelog(json) : null;

                final Minecraft mc = Minecraft.getMinecraft();
                mc.addScheduledTask(() -> applyRawChangelog(raw));
            } catch (Exception e) {
                final String msg = "Failed to load changelog: " + e.getMessage();
                Minecraft.getMinecraft().addScheduledTask(() -> {
                    status = msg;
                    lines.clear();
                    scrollOffset = 0;
                });
            }
        }, "Changelog-Fetch").start();
    }
    
    /**
     * Call GitHub API to get the latest releases JSON (multiple entries).
     */
    private String fetchReleasesJson() {
        // Same repo as UpdateChecker but ask for multiple releases
        final String api = "https://api.github.com/repos/ourstorycomic/sceclient-releases/releases?per_page=20";
        HttpURLConnection conn = null;
        try {
            URL url = new URL(api);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json");
            conn.setRequestProperty("User-Agent", "SCEClient-Changelog");

            if (conn.getResponseCode() != 200) {
                Client.warn("Changelog fetch failed: HTTP {}", conn.getResponseCode());
                return null;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            reader.close();
            return sb.toString();
        } catch (Exception e) {
            Client.warn("Changelog fetch error: {}", e.getMessage());
            return null;
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Exception ignored) {}
            }
        }
    }

    /**
     * Parse GitHub releases JSON and assemble a human-readable multi-version changelog.
     */
    private String buildCombinedChangelog(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JsonParser parser = new JsonParser();
            JsonElement root = parser.parse(json);
            if (!root.isJsonArray()) return null;

            JsonArray arr = root.getAsJsonArray();
            if (arr.size() == 0) return null;

            StringBuilder out = new StringBuilder();
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject obj = el.getAsJsonObject();
                String tag = obj.has("tag_name") ? obj.get("tag_name").getAsString() : "unknown";
                String name = obj.has("name") ? obj.get("name").getAsString() : tag;
                String date = obj.has("published_at") ? obj.get("published_at").getAsString() : "";
                // keep only YYYY-MM-DD from ISO date
                if (date.length() >= 10) date = date.substring(0, 10);

                String header = String.format("%s (%s) - %s", tag, name, date.isEmpty() ? "unknown date" : date);
                out.append(header).append("\n");
                // Separator length capped so it doesn't overflow on small screens
                out.append(repeat("-", Math.min(25, Math.max(10, header.length())))).append("\n");

                String body = obj.has("body") ? obj.get("body").getAsString() : "No notes for this release.";
                out.append(body.trim()).append("\n\n");
            }
            return out.toString().trim();
        } catch (Exception e) {
            Client.warn("Changelog parse error: {}", e.getMessage());
            return null;
        }
    }

    private String repeat(String s, int count) {
        StringBuilder sb = new StringBuilder(s.length() * count);
        for (int i = 0; i < count; i++) sb.append(s);
        return sb.toString();
    }

    private void applyRawChangelog(String raw) {
        this.rawChangelog = raw;
        this.status = null;
        this.lines.clear();
        // Don't reset scrollOffset here so the user stays where they were on resize

        if (raw == null || raw.trim().isEmpty()) {
            this.status = "No changelog available.";
            return;
        }

        // Panel width is (right - left) = width - 80, we keep 6 px padding each side
        int maxWidth = this.width - 92;
        String[] rawLines = raw.replace("\r", "").split("\n");
        for (String l : rawLines) {
            if (l.trim().isEmpty()) {
                this.lines.add("");
            } else {
                this.lines.addAll(this.fontRendererObj.listFormattedStringToWidth(l, maxWidth));
            }
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) {
            this.mc.displayGuiScreen(parent);
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int dWheel = Mouse.getEventDWheel();
        if (dWheel != 0 && !lines.isEmpty()) {
            int visible = getVisibleLineCount();
            int maxOffset = Math.max(0, lines.size() - visible);
            scrollOffset -= Integer.signum(dWheel) * 3;
            if (scrollOffset < 0) scrollOffset = 0;
            if (scrollOffset > maxOffset) scrollOffset = maxOffset;
        }
    }

    private int getVisibleLineCount() {
        int top = 40;
        int bottom = this.height - 50;
        int lineH = this.fontRendererObj.FONT_HEIGHT + 2;
        return Math.max(1, (bottom - top) / lineH);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        // ESC to go back
        if (keyCode == 1) {
            this.mc.displayGuiScreen(parent);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        TacticalBackgroundHelper.drawBackground(this.mc, this.width, this.height);

        int left = 40;
        int right = this.width - 40;
        int top = 40;
        int bottom = this.height - 50;

        // Panel background
        int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor() & 0x00FFFFFF;
        drawRect(left, top, right, bottom, 0xAA000000);
        drawRect(left, top, right, top + 1, 0xFF000000 | theme);

        String title = "Changelog - SCEClient " + UpdateChecker.getCurrentVersion();
        this.fontRendererObj.drawStringWithShadow(title,
                this.width / 2 - this.fontRendererObj.getStringWidth(title) / 2,
                top - 12, 0xFFFFFF);

        int y = top + 6;
        int lineH = this.fontRendererObj.FONT_HEIGHT + 2;

        if (status != null) {
            this.fontRendererObj.drawStringWithShadow(status, left + 6, y, 0xAAAAAA);
        } else {
            int visible = getVisibleLineCount();
            int start = Math.max(0, Math.min(scrollOffset, Math.max(0, lines.size() - visible)));
            int end = Math.min(lines.size(), start + visible + 2);
            
            // Scissor Test to prevent text from drawing outside the panel (e.g. during resize)
            ScaledResolution sr = new ScaledResolution(this.mc);
            int sf = sr.getScaleFactor();
            // Scissor uses screen coordinates (bottom-left 0,0)
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(left * sf, (this.height - bottom) * sf, (right - left) * sf, (bottom - top) * sf);
            
            for (int i = start; i < end; i++) {
                this.fontRendererObj.drawString(lines.get(i), left + 6, y, 0xDDDDDD);
                y += lineH;
            }
            
            GL11.glDisable(GL11.GL_SCISSOR_TEST);

            // Scrollbar on the right side of the panel
            if (lines.size() > visible) {
                int barAreaTop = top + 4;
                int barAreaBottom = bottom - 4;
                int areaH = barAreaBottom - barAreaTop;
                int maxOffset = Math.max(1, lines.size() - visible);
                int barH = Math.max(8, areaH * visible / lines.size());
                int barY = barAreaTop + areaH * scrollOffset / maxOffset;

                // Track
            drawRect(right - 4, barAreaTop, right - 2, barAreaBottom, 0x33000000 | theme);
                // Thumb
            drawRect(right - 4, barY, right - 2, barY + barH, 0xFF000000 | theme);
            }
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

}
