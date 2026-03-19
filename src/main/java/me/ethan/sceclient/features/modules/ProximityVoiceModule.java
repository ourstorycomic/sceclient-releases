package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.utils.Setting;
import me.ethan.sceclient.voice.vivox.VivoxManager;
import org.lwjgl.input.Keyboard;

/**
 * Main module for Proximity Voice Chat (Command Center Radio).
 * Handles Push-to-Talk and configuration.
 */
public class ProximityVoiceModule extends IModuleRenderer {

    public static ProximityVoiceModule INSTANCE;

    public final Setting pttKey;
    public final Setting voiceMode;
    public final Setting radioFx;
    public final Setting distortion;
    private boolean isHoldingPtt = false;
    private boolean lastMuted = true;
    
    public ProximityVoiceModule() {
        super("Proximity Voice", 0x2299FF);
        
        new Setting(this, "General");
        this.voiceMode   = new Setting(this, "Voice Mode").setDefault(0).setRange("Push to Talk", "Always On");
        this.pttKey      = new Setting(this, "PTT Key").setDefault(new me.ethan.sceclient.utils.KeyBinding(Keyboard.KEY_V));
        this.radioFx     = new Setting(this, "Radio Effects").setDefault(true);
        this.distortion  = new Setting(this, "Distortion").setDefault(0.2f).setRange(0.0f, 1.0f, 0.05f);
        
        INSTANCE = this;
    }

    public void onTick() {
        if (mc.thePlayer == null) return;
        
        // Ensure Vivox is initialized
        VivoxManager vm = VivoxManager.get();
        vm.init();

        // Handle Login
        String playerName = mc.getSession().getUsername();
        vm.login(playerName);

        // Handle Room/Channel Joining (Hash of IP + Scoreboard)
        long roomId = getCurrentRoomId();
        if (roomId != 0) {
            vm.joinChannel(String.valueOf(roomId));
        }
        
        // Handle Push-to-Talk vs Always On
        if (voiceMode.getInt() == 1) { // Always On
            isHoldingPtt = true;
        } else { // Push to Talk
            isHoldingPtt = Keyboard.isKeyDown(pttKey.getInt());
        }

        // Map isHoldingPtt to Vivox mute state (muted = !isHoldingPtt)
        boolean muted = !isHoldingPtt;
        if (muted != lastMuted) {
            vm.setMuted(muted);
            lastMuted = muted;
        }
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
