package me.ethan.sceclient.features;

import me.ethan.sceclient.utils.*;
import net.minecraft.client.renderer.GlStateManager;
import java.awt.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class SettingsManager extends Module
{
    public static final SettingsManager INSTANCE;
    public final Setting showName;
    public final Setting fixNametagRot;
    public final Setting borderlessWindow;
    public final Setting moveInGui;
    public final Setting generalPerformance;
    public final Setting chunkUpdates;
    public final Setting entityCulling;
    public final Setting maxParticles;
    public final Setting noFireOverlay;
    public final Setting noWeatherParticles;
    public final Setting transparentNametags;
    public final Setting improvedFontRenderer;
    public final Setting mainColor;
    public final Setting buttonFont;
    public final Setting animationKill;
    public final Setting animationKillKeybind;
    public final Setting eloNotify;
    public final Setting showEloInTab;
    public final Setting discordRPC;
    public final Setting discordRPCShowName;
    public final Setting discordRPCShowServer;
    public final Setting bgMusicEnabled;
    public final Setting bgMusicVolume;
    
    public SettingsManager() {
        super("General Settings", -1, false);
        new Setting(this, "General Options");
        this.showName = new Setting(this, "Show name in F5").setDefault(false);
        this.eloNotify = new Setting(this, "Show ELO Change").setDefault(true);
        this.showEloInTab = new Setting(this, "Show ELO (Tab/Nametag)").setDefault(true);
        this.fixNametagRot = new Setting(this, "Fix nametag rotation").setDefault(true);
        this.borderlessWindow = new Setting(this, "Borderless Window").setDefault(false);
        this.moveInGui = new Setting(this, "Move in GUI").setDefault(true);
        new Setting(this, "Performance Options");
        this.generalPerformance = new Setting(this, "Enable...").setDefault(true);
        this.chunkUpdates = new Setting(this, "Lazy Chunk Loading").setDefault(5).setRange("Off (Vanilla)", "Lowest", "Low", "Medium", "High", "Highest");
        this.entityCulling = new Setting(this, "Entity Culling").setDefault(true);
        this.maxParticles = new Setting(this, "Max Particles").setDefault(2).setRange("Minimal", "Reduced", "All");
        this.noFireOverlay = new Setting(this, "No Fire Overlay").setDefault(true);
        this.noWeatherParticles = new Setting(this, "No Weather Particles").setDefault(false);
        this.transparentNametags = new Setting(this, "Transparent Nametags").setDefault(false);
        this.improvedFontRenderer = new Setting(this, "Improved Font Renderer").setDefault(true);
        new Setting(this, "Style");
        this.mainColor = new Setting(this, "Main UI Color").setDefault(new Color(0, 176, 255).getRGB(), 0); // Màu Aqua (0x00B0FF)
        this.buttonFont = new Setting(this, "Custom Button Font").setDefault(true);
        new Setting(this, "Animation Kill");
        this.animationKill = new Setting(this, "Animation Kill").setDefault(true);
        this.animationKillKeybind = new Setting(this, "Anim Kill Keybind").setDefault(new me.ethan.sceclient.utils.KeyBinding(0));
        new Setting(this, "Discord Presence");
        this.discordRPC = new Setting(this, "Discord RPC").setDefault(true);
        this.discordRPCShowName = new Setting(this, "Show IGN on Discord").setDefault(true);
        this.discordRPCShowServer = new Setting(this, "Show Server on Discord").setDefault(true);
        new Setting(this, "Music Options");
        this.bgMusicEnabled = new Setting(this, "Background Music").setDefault(true).onValueChanged(s -> {
            if (!s.getBoolean() && me.ethan.sceclient.music.MusicManager.INSTANCE != null) {
                me.ethan.sceclient.music.MusicManager.INSTANCE.stop();
            }
        });
        this.bgMusicVolume = new Setting(this, "Music Volume").setDefault(80).setRange(0, 150, 1).onValueChanged(s -> {
            if (me.ethan.sceclient.music.MusicManager.INSTANCE != null) {
                me.ethan.sceclient.music.MusicManager.INSTANCE.setVolume(s.getInt());
            }
        });
    }

    // --- Elo Notification Logic ---
    private final List<EloNotification> notifications = new ArrayList<>();

    public void addEloNotification(int change) {
        if (!this.eloNotify.getBoolean()) return;
        synchronized (notifications) {
            notifications.add(new EloNotification(change));
        }
    }

    public void renderEloNotifications(int screenWidth, int screenHeight) {
        if (!this.eloNotify.getBoolean() || notifications.isEmpty()) return;

        long now = System.currentTimeMillis();
        synchronized (notifications) {
            Iterator<EloNotification> it = notifications.iterator();
            int index = 0;
            while (it.hasNext()) {
                EloNotification n = it.next();
                long elapsed = now - n.startTime;

                if (elapsed > 2000) {
                    it.remove();
                    continue;
                }

                float progress = elapsed / 2000f;
                float floatDist = progress * 30f;
                float opacity = progress < 0.2f ? progress * 5f : (progress > 0.8f ? (1f - progress) * 5f : 1f);
                
                int alpha = Math.max(4, (int)(opacity * 255)) << 24;
                int color = (n.change > 0 ? 0x00FF00 : 0xFF0000) | alpha;
                String text = (n.change > 0 ? "+" : "") + n.change + " ELO";

                // Render at a fixed position: Top center, floating up
                float x = screenWidth / 2f - net.minecraft.client.Minecraft.getMinecraft().fontRendererObj.getStringWidth(text) / 2f;
                float y = screenHeight / 4f - floatDist - (index * 12);

                GlStateManager.pushMatrix();
                net.minecraft.client.Minecraft.getMinecraft().fontRendererObj.drawStringWithShadow(text, x, y, color);
                GlStateManager.popMatrix();
                index++;
            }
        }
    }

    private static class EloNotification {
        final int change;
        final long startTime;

        EloNotification(int change) {
            this.change = change;
            this.startTime = System.currentTimeMillis();
        }
    }
    
    static {
        INSTANCE = new SettingsManager();
    }
}
