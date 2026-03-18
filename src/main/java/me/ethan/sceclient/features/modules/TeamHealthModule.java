package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.gui.settings.GuiHUDEditor;
import me.ethan.sceclient.gui.utils.FontUtils;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * Team Health HUD â€” shows teammates' health from the BW scoreboard/tablist.
 *
 * Team detection: reads the Â§X color prefix of per-player display names in the
 * tab-list. Players with the same leading Â§X color as the local player are
 * considered teammates.
 *
 * HP source: the number shown next to the ping icon in the tab-list comes from
 * a ScoreObjective in display slot 0 (below name). We read that value.
 * Fallback: if no such objective exists, we display "?" with an empty bar.
 */
public class TeamHealthModule extends IModuleRenderer {

    public static TeamHealthModule INSTANCE;

    private final Setting shadow;
    private final Setting showSelf;
    private final Setting barWidth;
    private final Setting entryHeight;
    private final Setting background;
    private final Setting backgroundColor;
    private final Setting healthyColor;
    private final Setting warnColor;
    private final Setting criticalColor;

    private int cachedWidth  = 100;
    private int cachedHeight = 40;

    private static final int NAME_W  = 70;
    private static final int GAP     = 4;
    private static final int HEAD_GAP = 2;  // gap between head icon and name column

    /** True once the server sends the game-start signal in chat. Reset on world unload. */
    public static volatile boolean inGame = false;

    /**
     * Called by MixinGuiNewChat on every chat message.
     * Detects BedWars game-start cue “Trận đấu sẽ bắt đầu sau 1 giây!”
     */
    public static void onChatMessage(String msg) {
        if (msg != null && msg.contains("Trận đấu sẽ bắt đầu sau")) {
            inGame = true;
        }
    }

    /** Reset inGame flag when the player leaves the world. */
    public static void onWorldUnload() {
        inGame = false;
    }

    // Simple data carrier for a teammate entry
    private static class Entry {
        String name;
        int hp;
        int maxHp;
        Entry(String name, int hp, int maxHp) {
            this.name = name; this.hp = hp; this.maxHp = maxHp;
        }
    }

    public TeamHealthModule() {
        super("Team Health", 12);
        new Setting(this, "Display");
        this.shadow          = new Setting(this, "Text Shadow").setDefault(false);
        this.showSelf        = new Setting(this, "Show Self").setDefault(false);
        this.background      = new Setting(this, "Background").setDefault(true);
        this.backgroundColor = new Setting(this, "bg color")
                .setDefault(new Color(0, 0, 0, 80).getRGB(), 0);
        new Setting(this, "Layout");
        this.barWidth      = new Setting(this, "Bar Width").setDefault(60).setRange(20, 120, 5);
        this.entryHeight   = new Setting(this, "Entry Height").setDefault(10).setRange(8, 18, 1);
        new Setting(this, "Colors");
        this.healthyColor  = new Setting(this, "Healthy Color")
                .setDefault(new Color(80, 200, 80).getRGB(), 0);
        this.warnColor     = new Setting(this, "Warn Color")
                .setDefault(new Color(220, 200, 50).getRGB(), 0);
        this.criticalColor = new Setting(this, "Critical Color")
                .setDefault(new Color(220, 60, 60).getRGB(), 0);
        TeamHealthModule.INSTANCE = this;
    }

    @Override public int getWidth()  { return cachedWidth; }
    @Override public int getHeight() { return cachedHeight; }

    @Override
    public void render(float ox, float oy) {
        if (mc.thePlayer == null || mc.theWorld == null) return;
        List<Entry> entries = buildEntries();
        if (entries.isEmpty() && !(mc.currentScreen instanceof GuiHUDEditor)) return;
        if (entries.isEmpty()) { renderDummy(ox, oy); return; }
        renderEntries(entries, ox, oy);
    }

    @Override
    public void renderDummy(float ox, float oy) {
        List<Entry> dummy = new ArrayList<>();
        dummy.add(new Entry("Player1", 17, 20));
        dummy.add(new Entry("Player2",  9, 20));
        dummy.add(new Entry("Player3",  3, 20));
        renderEntries(dummy, ox, oy);
    }

    // â”€â”€ Data building â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private List<Entry> buildEntries() {
        List<Entry> out = new ArrayList<>();
        if (mc.getNetHandler() == null) return out;

        String myPrefix = getTabColorPrefix(mc.thePlayer.getName());

        // Only active inside a BedWars game: require a team color AND the sidebar
        // scoreboard must contain BW-specific keywords (kills / final kills).
        // In lobbies the sidebar never shows these lines, so the HUD stays hidden.
        if (myPrefix == null || myPrefix.isEmpty()) return out;
        if (!isInBedWarsGame()) return out;

        Scoreboard sb = mc.theWorld.getScoreboard();

        // Find the ScoreObjective used for the tablist value column (display slot 0 = list)
        ScoreObjective listObj = sb.getObjectiveInDisplaySlot(0);

        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            String pName = info.getGameProfile().getName();
            if (pName.equals(mc.thePlayer.getName()) && !showSelf.getBoolean()) continue;

            // Filter by team color prefix (guaranteed non-null at this point)
            String theirPrefix = getTabColorPrefix(pName);
            if (!myPrefix.equals(theirPrefix)) continue;

            // Read HP from scoreboard objective (the number shown before ping icon)
            int hp = 0, maxHp = 20;
            if (listObj != null) {
                try {
                    Score score = sb.getValueFromObjective(pName, listObj);
                    hp = score.getScorePoints();
                    maxHp = Math.max(hp, 20); // BW max is normally 20 but can be higher with buffs
                } catch (Exception ignored) {}
            }

            out.add(new Entry(pName, hp, maxHp));
        }
        return out;
    }

    // â”€â”€ Rendering â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private void renderEntries(List<Entry> entries, float ox, float oy) {
        int bw  = barWidth.getInt();
        int eh  = entryHeight.getInt();
        int headSz = Math.max(6, eh - 2);    // head icon size in pixels
        int pad = 3;
        int totalW = headSz + HEAD_GAP + NAME_W + GAP + bw + 28 + pad * 2; // +28 for hp number
        int totalH = eh * entries.size() + pad * 2;

        if (background.getBoolean()) {
            GLRectUtils.drawRect(ox, oy, ox + totalW, oy + totalH,
                    backgroundColor.getColorObject().getColor());
        }

        float tx = ox + pad;
        float ty = oy + pad;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            float pct = (e.maxHp > 0) ? (float) e.hp / e.maxHp : 0f;
            renderEntry(tx, ty + i * eh, e.name, pct, e.hp, e.maxHp, bw, headSz);
        }

        cachedWidth  = totalW;
        cachedHeight = totalH;
    }

    private void renderEntry(float x, float y, String name, float pct, int hp, int maxHp, int bw, int headSz) {
        int eh   = entryHeight.getInt();
        int barH = Math.max(3, eh - 4);

        // Draw player skin head icon
        renderPlayerHead(x, y + (eh - headSz) / 2f, headSz, name);
        float nameX = x + headSz + HEAD_GAP;

        // Truncate name if too wide
        String displayName = name;
        if (mc.fontRendererObj.getStringWidth(displayName) > NAME_W) {
            while (mc.fontRendererObj.getStringWidth(displayName + "..") > NAME_W && displayName.length() > 1)
                displayName = displayName.substring(0, displayName.length() - 1);
            displayName += "..";
        }

        FontUtils.drawString(displayName, nameX, y + (eh - 8) / 2f,
                new Color(230, 230, 230).getRGB(), shadow.getBoolean());

        float bx = nameX + NAME_W + GAP;
        float by = y + (eh - barH) / 2f;
        GLRectUtils.drawRect(bx, by, bx + bw, by + barH, new Color(40, 40, 40, 180).getRGB());

        float fillW = bw * Math.max(0f, Math.min(1f, pct));
        int barColor = pct > 0.6f ? healthyColor.getColorObject().getColor()
                     : pct > 0.3f ? warnColor.getColorObject().getColor()
                     :              criticalColor.getColorObject().getColor();
        if (fillW > 0) GLRectUtils.drawRect(bx, by, bx + fillW, by + barH, barColor);

        // HP number right of bar
        String hpStr = hp + "";
        FontUtils.drawString(hpStr, bx + bw + 3, y + (eh - 8) / 2f,
                pct > 0.6f ? new Color(100, 220, 100).getRGB()
              : pct > 0.3f ? new Color(220, 210, 60).getRGB()
              :               new Color(220, 80, 80).getRGB(),
                shadow.getBoolean());
    }

    // ── Skin head rendering ───────────────────────────────────────────────────────

    private void renderPlayerHead(float x, float y, int size, String name) {
        net.minecraft.util.ResourceLocation skin = null;
        if (mc.theWorld != null) {
            net.minecraft.entity.Entity e = mc.theWorld.getPlayerEntityByName(name);
            if (e instanceof net.minecraft.client.entity.AbstractClientPlayer) {
                skin = ((net.minecraft.client.entity.AbstractClientPlayer) e).getLocationSkin();
            }
        }
        if (skin == null) {
            skin = new net.minecraft.util.ResourceLocation("textures/entity/steve.png");
        }
        mc.getTextureManager().bindTexture(skin);
        net.minecraft.client.renderer.GlStateManager.enableBlend();
        net.minecraft.client.renderer.GlStateManager.color(1f, 1f, 1f, 1f);
        // Face layer: u=8..16, v=8..16 on a 64x64 skin atlas
        drawTexRect(x, y, x + size, y + size, 8f/64f, 8f/64f, 16f/64f, 16f/64f);
        // Helmet overlay: u=40..48, v=8..16
        drawTexRect(x, y, x + size, y + size, 40f/64f, 8f/64f, 48f/64f, 16f/64f);
        net.minecraft.client.renderer.GlStateManager.disableBlend();
    }

    private static void drawTexRect(float x1, float y1, float x2, float y2,
                                     float u1, float v1, float u2, float v2) {
        net.minecraft.client.renderer.Tessellator t = net.minecraft.client.renderer.Tessellator.getInstance();
        net.minecraft.client.renderer.WorldRenderer wr = t.getWorldRenderer();
        wr.begin(7, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION_TEX);
        wr.pos(x1, y2, 0).tex(u1, v2).endVertex();
        wr.pos(x2, y2, 0).tex(u2, v2).endVertex();
        wr.pos(x2, y1, 0).tex(u2, v1).endVertex();
        wr.pos(x1, y1, 0).tex(u1, v1).endVertex();
        t.draw();
    }

    /**
     * Returns true when the sidebar scoreboard looks like an active BedWars game.
     *
     * Detection strategy (in priority order):
     *  1. If the sidebar title contains "bed" or "bedwars" AND at least one
     *     stat line contains a BW keyword → in-game.
     *  2. Bail out immediately if any line contains "lobby" / "waiting" / "queue".
     *  3. If no sidebar exists at all, fall back to the inGame flag set by
     *     chat message detection (game-start countdown chat line).
     *
     * BW keywords recognised: kills, final, giường, bed (as stat, not title).
     * All matching is done on stripped, lower-cased text to handle colour codes,
     * capitalisation differences, and mixed Vietnamese/English scoreboards.
     */
    private boolean isInBedWarsGame() {
        if (mc.theWorld == null) return false;
        Scoreboard sb = mc.theWorld.getScoreboard();
        if (sb == null) return inGame;
        ScoreObjective sidebar = sb.getObjectiveInDisplaySlot(1);
        if (sidebar == null) return inGame;

        // Strip the sidebar title
        String titleRaw = sidebar.getDisplayName() != null ? sidebar.getDisplayName() : "";
        String title = titleRaw.replaceAll("\u00a7[0-9a-fklmnorA-FKLMNOR]", "").toLowerCase();
        boolean titleIsBW = title.contains("bed");

        boolean foundBwStat = false;
        for (Score score : sb.getSortedScores(sidebar)) {
            String rawName = score.getPlayerName();
            if (rawName == null) continue;
            // Reconstruct the actual visible sidebar text:
            // BW servers use fake player names (e.g. "\u00a7r#3") and put the real
            // content in the team prefix/suffix. score.getPlayerName() alone gives
            // only the internal fake name, not what the player sees.
            net.minecraft.scoreboard.Team team = sb.getPlayersTeam(rawName);
            String visibleRaw = net.minecraft.scoreboard.ScorePlayerTeam
                    .formatPlayerName(team, rawName);
            String plain = visibleRaw.replaceAll("\u00a7[0-9a-fklmnorA-FKLMNOR]", "").toLowerCase().trim();
            // Lobby-specific lines seen on 3fmc.com lobby scoreboard.
            // These are definitive signals that we are NOT in a BedWars game.
            if (plain.contains("lobby") || plain.contains("waiting") || plain.contains("queue")
                    || plain.contains("online:") || plain.contains("coins:")
                    || plain.contains("level:") || plain.contains("points:")
                    || plain.contains("exp:")) {
                inGame = false;
                return false;
            }
            // Recognise English and Vietnamese BW stat lines
            if (plain.contains("kills") || plain.contains("final")
                    || plain.contains("gi\u01b0\u1eddng") || plain.contains("gi\u01b0\u01a1ng")
                    || plain.contains("ph\u00e1") || plain.contains("bed:")) {
                foundBwStat = true;
            }
        }

        // Also scan the displayed score values via the sidebar objective name
        // for servers that put stat names in the objective rather than player slots.
        if (!foundBwStat) {
            String objName = sidebar.getName() != null ? sidebar.getName().toLowerCase() : "";
            if (objName.contains("kill") || objName.contains("bed")) foundBwStat = true;
        }

        if (titleIsBW && foundBwStat) return true;
        // Fallback: title not "bed" but we found stat keywords — likely still in-game
        if (foundBwStat) return true;
        // Scoreboard has no BW game stats. This could mean:
        //  a) We are in the lobby (scoreboard has lobby-specific lines like Online/Coins/Level)
        //  b) The game scoreboard is still loading (brief transition state)
        // Strategy: only reset inGame when we see DEFINITIVE lobby indicators.
        // Falling back to inGame (without resetting it) for ambiguous cases is safe
        // because the earlier team-colour check in buildEntries() will also return empty
        // if no team colour prefix is found (which is the case in lobbies).
        return inGame;
    }

    /** Returns the leading §X color code of a player's tab-list display name. */
    private String getTabColorPrefix(String name) {
        if (mc.getNetHandler() == null) return null;
        NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(name);
        if (info == null) return null;
        net.minecraft.util.IChatComponent display = info.getDisplayName();
        String formatted = display != null ? display.getFormattedText()
                : net.minecraft.scoreboard.ScorePlayerTeam.formatPlayerName(
                        info.getPlayerTeam(),
                        info.getGameProfile().getName());
        if (formatted != null) {
            // Tìm phần prefix nằm ngay trước tên thật của người chơi
            int nameIdx = formatted.indexOf(name);
            String prefixPart = nameIdx >= 0 ? formatted.substring(0, nameIdx) : formatted;
            String lastColor = null;
            
            // Quét để lấy mã màu (chỉ màu sắc, bỏ qua các định dạng như in đậm l, m, n, r)
            for (int i = 0; i < prefixPart.length() - 1; i++) {
                if (prefixPart.charAt(i) == '\u00a7') {
                    char c = prefixPart.charAt(i + 1);
                    if ("0123456789abcdefABCDEF".indexOf(c) != -1) {
                        lastColor = "\u00a7" + c;
                    }
                }
            }
            if (lastColor != null) {
                return lastColor;
            }
            
            // Fallback: Tìm mã màu đầu tiên trong toàn bộ chuỗi nếu prefix trống
            for (int i = 0; i < formatted.length() - 1; i++) {
                if (formatted.charAt(i) == '\u00a7') {
                    char c = formatted.charAt(i + 1);
                    if ("0123456789abcdefABCDEF".indexOf(c) != -1) {
                        return "\u00a7" + c;
                    }
                }
            }
        }
        return null;
    }
}
