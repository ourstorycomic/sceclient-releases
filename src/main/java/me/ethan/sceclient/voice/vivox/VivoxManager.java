package me.ethan.sceclient.voice.vivox;

import me.ethan.sceclient.Client;
import net.minecraft.client.Minecraft;
import net.minecraft.util.MathHelper;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Manages the connection, login, and 3D state for Unity Vivox.
 */
public class VivoxManager {

    private static VivoxManager instance;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor();

    private boolean initialized = false;
    private String currentSessionHandle = "main_session";

    private VivoxManager() {}

    public static VivoxManager get() {
        if (instance == null) instance = new VivoxManager();
        return instance;
    }

    public void init() {
        if (initialized) return;
        try {
            VivoxLib.vx_sdk_config_t config = new VivoxLib.vx_sdk_config_t();
            int result = VivoxLib.INSTANCE.vx_initialize(config);
            if (result == 0) {
                initialized = true;
                Client.info("[Vivox] SDK Initialized.");
                startPositionLoop();
            } else {
                Client.error("[Vivox] Failed to initialize SDK: " + result);
            }
        } catch (UnsatisfiedLinkError e) {
            Client.error("[Vivox] vivoxsdk.dll not found in natives!");
        }
    }

    private void startPositionLoop() {
        ticker.scheduleAtFixedRate(this::update3DPosition, 0, 50, TimeUnit.MILLISECONDS);
    }

    private void update3DPosition() {
        if (mc.thePlayer == null || !initialized) return;

        double x = mc.thePlayer.posX;
        double y = mc.thePlayer.posY;
        double z = mc.thePlayer.posZ;

        // Calculate "At" vector from Yaw/Pitch
        float yaw = mc.thePlayer.rotationYaw * 0.017453292F;
        float pitch = mc.thePlayer.rotationPitch * 0.017453292F;
        
        double atX = -MathHelper.sin(yaw) * MathHelper.cos(pitch);
        double atY = -MathHelper.sin(pitch);
        double atZ = MathHelper.cos(yaw) * MathHelper.cos(pitch);

        VivoxLib.vx_3d_position_t pos = new VivoxLib.vx_3d_position_t(x, y, z);
        VivoxLib.vx_3d_position_t at = new VivoxLib.vx_3d_position_t(atX, atY, atZ);
        VivoxLib.vx_3d_position_t up = new VivoxLib.vx_3d_position_t(0, 1, 0);

        // Update Vivox 3D State
        // In Vivox, we set both the speaker position (for our own voice) 
        // and the listener position (where we hear from).
        VivoxLib.INSTANCE.vx_set_3d_position(currentSessionHandle, pos, pos, at, up);
    }

    public void login(String username) {
        // TODO: Issue vx_issue_account_login with provided credentials
        Client.info("[Vivox] Logging in as " + username);
    }

    public void joinChannel(String channelName) {
        // TODO: Issue vx_issue_session_create for positional channel
        Client.info("[Vivox] Joining channel: " + channelName);
        this.currentSessionHandle = channelName;
    }

    public void shutdown() {
        ticker.shutdown();
        if (initialized) {
            VivoxLib.INSTANCE.vx_uninitialize();
        }
    }
}
