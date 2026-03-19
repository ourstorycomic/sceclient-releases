package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.utils.Setting;
import me.ethan.sceclient.voice.VoiceAudioManager;
import me.ethan.sceclient.voice.VoiceNetworkHandler;
import org.lwjgl.input.Keyboard;

/**
 * Main module for Proximity Voice Chat (Command Center Radio).
 * Handles Push-to-Talk and configuration.
 */
public class ProximityVoiceModule extends IModuleRenderer {

    public static ProximityVoiceModule INSTANCE;

    public final Setting pttKey;
    public final Setting radioFx;
    public final Setting distortion;
    
    public final Setting vivoxEndpoint;
    public final Setting vivoxDomain;
    public final Setting vivoxIssuer;
    
    public ProximityVoiceModule() {
        super("Proximity Voice", 0x2299FF);
        
        new Setting(this, "General");
        this.pttKey     = new Setting(this, "PTT Key").setDefault(Keyboard.KEY_V);
        this.radioFx    = new Setting(this, "Radio Effects").setDefault(true);
        this.distortion = new Setting(this, "Distortion").setDefault(0.2f).setRange(0.0f, 1.0f, 0.05f);
        
        new Setting(this, "Vivox Config");
        this.vivoxEndpoint = new Setting(this, "API Endpoint").setDefault("https://unity.vivox.com/api/v2");
        this.vivoxDomain   = new Setting(this, "Domain").setDefault("v99-example.vivox.com");
        this.vivoxIssuer   = new Setting(this, "Issuer").setDefault("issuer-name");
        
        INSTANCE = this;
    }

    @Override
    public void onUpdate() {
        if (mc.thePlayer == null) return;
        
        // Ensure Vivox is initialized
        VivoxManager.get().init();

        // Handle Room/Channel Joining (Hash of IP + Scoreboard)
        long roomId = getCurrentRoomId();
        String channelName = "sip:confctl-g-" + vivoxDomain.getString() + ".room-" + roomId + "@" + vivoxDomain.getString();
        
        // TODO: Only join if channel changed or not connected
        // VivoxManager.get().joinChannel(channelName);

        // Handle Push-to-Talk (Vivox Capture)
        boolean pressed = Keyboard.isKeyDown(pttKey.getInt());
        // VivoxManager.get().setMuted(!pressed);
    }

    private long getCurrentRoomId() {
        if (mc.theWorld == null) return 0;
        String ip = mc.getCurrentServerData() != null ? mc.getCurrentServerData().serverIP : "local";
        String lobby = "none";
        try {
            net.minecraft.scoreboard.Scoreboard sb = mc.theWorld.getScoreboard();
            net.minecraft.scoreboard.ScoreObjective obj = sb.getObjectiveInDisplaySlot(1);
            if (obj != null) {
                lobby = obj.getDisplayName().replaceAll("\u00a7[0-9a-fk-or]", "").trim();
            }
        } catch (Exception ignored) {}
        return (long) (ip + ":" + lobby).hashCode();
    }

    @Override
    public void render(float ox, float oy) {
        // Minimal HUD indicator when talking
        if (isHoldingPtt) {
            mc.fontRendererObj.drawStringWithShadow("VOICE [TX]", ox + 2, oy + 2, 0xFFFF0000);
        }
    }

    @Override
    public int getWidth() { return 80; }
    @Override
    public int getHeight() { return 12; }
}
