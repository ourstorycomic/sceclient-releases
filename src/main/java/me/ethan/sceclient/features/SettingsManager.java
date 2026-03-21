package me.ethan.sceclient.features;

import me.ethan.sceclient.utils.*;
import java.awt.*;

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
    }
    
    static {
        INSTANCE = new SettingsManager();
    }
}
