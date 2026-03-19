package me.ethan.sceclient.voice;

import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.utils.Setting;
import org.lwjgl.input.Keyboard;

/**
 * Main module for Proximity Voice Chat (Command Center Radio).
 * Handles Push-to-Talk and configuration.
 */
public class VoiceChatModule extends IModuleRenderer {

    public static VoiceChatModule INSTANCE;

    public final Setting pttKey;
    public final Setting radioFx;
    public final Setting distortion;
    public final Setting relayHost;
    public final Setting relayPort;
    
    private boolean isHoldingPtt = false;

    public VoiceChatModule() {
        super("Voice Chat", 0x2299FF);
        
        new Setting(this, "General");
        this.pttKey     = new Setting(this, "PTT Key").setDefault(Keyboard.KEY_V);
        this.radioFx    = new Setting(this, "Radio Effects").setDefault(true);
        this.distortion = new Setting(this, "Distortion").setDefault(0.2f).setRange(0.0f, 1.0f, 0.05f);
        
        new Setting(this, "Network");
        this.relayHost = new Setting(this, "Relay Server").setDefault("localhost");
        this.relayPort = new Setting(this, "Port").setDefault(9988);
        
        INSTANCE = this;
    }

    @Override
    public void onUpdate() {
        if (mc.thePlayer == null) return;
        
        // Handle Push-to-Talk
        boolean pressed = Keyboard.isKeyDown(pttKey.getInt());
        if (pressed && !isHoldingPtt) {
            isHoldingPtt = true;
            onPttStart();
        } else if (!pressed && isHoldingPtt) {
            isHoldingPtt = false;
            onPttEnd();
        }
        
        // Auto-connect if enabled
        if (!VoiceNetworkHandler.get().isConnected()) {
            VoiceNetworkHandler.get().connect(relayHost.getString(), (int) relayPort.getFloat());
        }
    }

    private void onPttStart() {
        VoiceAudioManager.get().startRecording();
    }

    private void onPttEnd() {
        VoiceAudioManager.get().stopRecording();
    }

    @Override
    public void render(float ox, float oy) {
        // Minimal HUD indicator when talking
        if (isHoldingPtt) {
            mc.fontRendererObj.drawStringWithShadow("VOICE [TRANS]", ox + 2, oy + 2, 0xFFFF0000);
        }
    }

    @Override
    public int getWidth() { return 80; }
    @Override
    public int getHeight() { return 12; }
}
