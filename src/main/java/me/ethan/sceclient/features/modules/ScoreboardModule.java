package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.config.utils.AnchorPoint;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.gui.settings.GuiHUDEditor;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.scoreboard.*;
import java.awt.Color;
import java.util.*;

/**
 * Scoreboard sidebar customisation.
 */
public class ScoreboardModule extends IModuleRenderer {
    public static ScoreboardModule INSTANCE;

    public final Setting hideSidebar;
    public final Setting hideBackground;
    public final Setting hideNumbers;
    public final Setting backgroundColor;

    private static final int SB_W = 130;
    private static final int SB_H = 100;

    public ScoreboardModule() {
        super("Scoreboard");
        new Setting(this, "Sidebar");
        this.hideSidebar    = new Setting(this, "Hide Sidebar")   .setDefault(false);
        this.hideBackground = new Setting(this, "Hide Background") .setDefault(false);
        this.hideNumbers    = new Setting(this, "Hide Numbers")    .setDefault(false);
        new Setting(this, "Colors");
        this.backgroundColor = new Setting(this, "BG Color")
                .setDefault(new Color(0, 0, 0, 100).getRGB(), 0);
        
        ModuleConfig.INSTANCE.setPosition(this, AnchorPoint.CENTER_RIGHT, -1f, 45f);
        ScoreboardModule.INSTANCE = this;
    }

    @Override
    public int getWidth() {
        if (mc.theWorld == null || mc.theWorld.getScoreboard() == null) return SB_W;
        Scoreboard scoreboard = mc.theWorld.getScoreboard();
        ScoreObjective objective = scoreboard.getObjectiveInDisplaySlot(1);
        if (objective == null) return SB_W;

        Collection<Score> allScores = scoreboard.getSortedScores(objective);
        List<Score> list = new ArrayList<>();
        for (Score s : allScores) {
            String name = s.getPlayerName();
            if (name != null && !name.startsWith("#")) {
                list.add(s);
            }
        }
        
        List<Score> collection = list.size() > 15 
                ? list.subList(list.size() - 15, list.size()) 
                : list;

        int maxWidth = 0;
        try {
            me.ethan.sceclient.Client.ignoreCustomFont = true;
            maxWidth = mc.fontRendererObj.getStringWidth(objective.getDisplayName());
            for (Score score : collection) {
                ScorePlayerTeam team = scoreboard.getPlayersTeam(score.getPlayerName());
                String name = ScorePlayerTeam.formatPlayerName(team, score.getPlayerName());
                int rowW = mc.fontRendererObj.getStringWidth(name + ": " + score.getScorePoints());
                maxWidth = Math.max(maxWidth, rowW);
            }
        } finally {
            me.ethan.sceclient.Client.ignoreCustomFont = false;
        }
        
        return maxWidth + 4;
    }

    @Override
    public int getHeight() {
        if (mc.theWorld == null || mc.theWorld.getScoreboard() == null) return SB_H;
        Scoreboard scoreboard = mc.theWorld.getScoreboard();
        ScoreObjective objective = scoreboard.getObjectiveInDisplaySlot(1);
        if (objective == null) return SB_H;

        Collection<Score> allScores = scoreboard.getSortedScores(objective);
        int count = 0;
        try {
            me.ethan.sceclient.Client.ignoreCustomFont = true;
            for (Score s : allScores) {
                if (s.getPlayerName() != null && !s.getPlayerName().startsWith("#")) {
                    count++;
                }
            }
        } finally {
            me.ethan.sceclient.Client.ignoreCustomFont = false;
        }
        if (count > 15) count = 15;
        
        int fontH = mc.fontRendererObj.FONT_HEIGHT;
        // Match MixinGuiIngame exactly: (collection.size() + 1) lines + small padding
        return (count + 1) * fontH + 4; 
    }

    @Override
    public void render(float x, float y) {
        if (!(mc.currentScreen instanceof GuiHUDEditor)) return;
        int w = getWidth();
        int h = getHeight();
        
        // Draw tight background box
        GLRectUtils.drawRect(x, y, x + w, y + h, new Color(0, 0, 0, 80).getRGB());
        
        // If in-game, render a small preview of the actual content
        if (mc.theWorld != null && mc.theWorld.getScoreboard() != null) {
            Scoreboard scoreboard = mc.theWorld.getScoreboard();
            ScoreObjective objective = scoreboard.getObjectiveInDisplaySlot(1);
            if (objective != null) {
                // We actually don't need to do anything here if the user prefers the placeholder,
                // but let's make the placeholder centered perfectly.
            }
        }
        
        mc.fontRendererObj.drawStringWithShadow("Scoreboard", x + w / 2f - mc.fontRendererObj.getStringWidth("Scoreboard") / 2f, y + h / 2f - 4, 0xFFFFFFFF);
    }
}
