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
    
    private VivoxTokenGenerator tokenGenerator;
    private String issuer;
    private String domain;

    private VivoxManager() {
        loadConfig();
    }

    private void loadConfig() {
        try {
            java.io.File file = new java.io.File("vivox_config.json");
            if (file.exists()) {
                String content = new String(java.nio.file.Files.readAllBytes(file.toPath()));
                com.google.gson.JsonObject json = new com.google.gson.JsonParser().parse(content).getAsJsonObject();
                this.issuer = json.get("vivox_issuer").getAsString();
                this.domain = json.get("vivox_domain").getAsString();
                String key = json.get("vivox_token_key").getAsString();
                
                this.tokenGenerator = new VivoxTokenGenerator(issuer, domain, key);
                Client.info("[Vivox] Configuration loaded.");
            }
        } catch (Exception e) {
            Client.error("[Vivox] Failed to load config: " + e.getMessage());
        }
    }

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
        VivoxLib.INSTANCE.vx_set_3d_position(currentSessionHandle, pos, pos, at, up);
    }

    public void login(String username) {
        if (!initialized || tokenGenerator == null) return;
        
        String token = tokenGenerator.generateLoginToken(username);
        String accountHandle = "sip:." + issuer + "." + username + ".@" + domain;
        
        Client.info("[Vivox] Issuing login for " + username + " with token: " + (token.length() > 20 ? token.substring(0, 20) + "..." : "ERR"));
        // JNA call: vx_issue_account_login(connector_handle, account_handle, username, password/token, request_handle)
    }

    public void joinChannel(String roomHash) {
        if (!initialized || tokenGenerator == null) return;
        
        String playerName = mc.getSession().getUsername();
        String token = tokenGenerator.generateJoinPositionalToken(playerName, roomHash);
        
        Client.info("[Vivox] Issuing join for room " + roomHash);
        this.currentSessionHandle = roomHash;
        // JNA call: vx_issue_session_create(roomHash, token, ...)
    }

    public void shutdown() {
        ticker.shutdown();
        if (initialized) {
            VivoxLib.INSTANCE.vx_uninitialize();
        }
    }
}
