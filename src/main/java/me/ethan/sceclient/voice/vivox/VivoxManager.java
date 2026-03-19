package me.ethan.sceclient.voice.vivox;

import me.ethan.sceclient.Client;
import net.minecraft.client.Minecraft;
import net.minecraft.util.MathHelper;
import com.sun.jna.ptr.PointerByReference;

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
    private boolean connectorCreated = false;
    private boolean loggedIn = false;
    private boolean channelJoined = false;
    private String currentSessionHandle = "main_session";
    private String connectorHandle = "default_connector";
    
    private VivoxTokenGenerator tokenGenerator;
    private String issuer;
    private String domain;
    private String lastRoomHash = "";

    private VivoxManager() {
        loadConfig();
    }

    private void loadConfig() {
        try {
            // Reset first so we don't keep stale/partial config.
            this.issuer = null;
            this.domain = null;
            this.tokenGenerator = null;

            java.util.List<java.io.File> candidates = new java.util.ArrayList<java.io.File>();

            // 1) Relative paths (works when cwd is project/run dir)
            candidates.add(new java.io.File("vivox_config.json"));
            candidates.add(new java.io.File("run/SCEClient-1.8.9/vivox_config.json"));
            candidates.add(new java.io.File("run/SCEClient-1.8.9", "vivox_config.json"));

            // 2) Minecraft data dir based (works regardless of Gradle cwd)
            try {
                java.io.File mcDir = Minecraft.getMinecraft() != null ? Minecraft.getMinecraft().mcDataDir : null;
                if (mcDir != null) {
                    candidates.add(new java.io.File(mcDir, "vivox_config.json"));
                    candidates.add(new java.io.File(new java.io.File(mcDir, "SCEClient-1.8.9"), "vivox_config.json"));
                    candidates.add(new java.io.File(new java.io.File(mcDir, "run/SCEClient-1.8.9"), "vivox_config.json"));
                }
            } catch (Throwable ignored) {}

            java.io.File file = null;
            for (java.io.File f : candidates) {
                if (f != null && f.exists() && f.isFile()) {
                    file = f;
                    break;
                }
            }

            if (file == null) {
                Client.error("[Vivox] Configuration file NOT found!");
                return;
            }

            String content = new String(java.nio.file.Files.readAllBytes(file.toPath()));
            com.google.gson.JsonObject json = new com.google.gson.JsonParser().parse(content).getAsJsonObject();
            this.issuer = json.has("vivox_issuer") ? json.get("vivox_issuer").getAsString() : null;
            this.domain = json.has("vivox_domain") ? json.get("vivox_domain").getAsString() : null;
            String key = json.has("vivox_token_key") ? json.get("vivox_token_key").getAsString() : null;

            if (issuer == null || issuer.trim().isEmpty()
                    || domain == null || domain.trim().isEmpty()
                    || key == null || key.trim().isEmpty()) {
                Client.error("[Vivox] Config invalid: missing vivox_issuer/vivox_domain/vivox_token_key.");
                return;
            }

            this.tokenGenerator = new VivoxTokenGenerator(issuer, domain, key);
            Client.info("[Vivox] Configuration loaded from " + file.getPath());
        } catch (Exception e) {
            Client.error("[Vivox] Failed to load config: " + e.getMessage());
        }
    }

    public static VivoxManager get() {
        if (instance == null) instance = new VivoxManager();
        return instance;
    }

    public synchronized void init() {
        if (initialized) return;
        try {
            // Ensure configuration is loaded (allows creating config file after client start)
            if (tokenGenerator == null || issuer == null || domain == null || domain.trim().isEmpty()) {
                loadConfig();
            }

            // If still not configured, bail out gracefully
            if (tokenGenerator == null || issuer == null || domain == null || domain.trim().isEmpty()) {
                Client.error("[Vivox] Cannot initialize SDK: configuration is missing or invalid.");
                return;
            }

            Client.info("[Vivox] Initializing SDK...");
            VivoxLib.vx_sdk_config_t config = new VivoxLib.vx_sdk_config_t();
            int result = VivoxLib.INSTANCE.vx_initialize(config);
            if (result == 0) {
                initialized = true;
                Client.info("[Vivox] SDK Initialized successfully.");
                
                // Start polling loop early to catch connector response
                startPolling();

                // Create connector immediately via XML.
                // Different Vivox SDK builds expect slightly different acct mgmt URLs; try a small set.
                java.util.List<String> urls = new java.util.ArrayList<String>();
                String baseHost = domain;
                if (baseHost.startsWith("http://") || baseHost.startsWith("https://")) {
                    // If config provides a full URL, use as-is and also try ensuring trailing slash.
                    urls.add(baseHost);
                    urls.add(baseHost.endsWith("/") ? baseHost : (baseHost + "/"));
                } else {
                    // Prefer the exact host provided first.
                    urls.add("https://" + baseHost + "/api2/");
                    urls.add("https://" + baseHost + "/api2");
                    // Some environments use a ".www" host for acct mgmt.
                    if (baseHost.endsWith(".vivox.com") && !baseHost.contains(".www.vivox.com")) {
                        String prefix = baseHost.substring(0, baseHost.indexOf(".vivox.com"));
                        urls.add("https://" + prefix + ".www.vivox.com/api2/");
                        urls.add("https://" + prefix + ".www.vivox.com/api2");
                    }
                }

                int lastErr = -1;
                for (String serverUrl : urls) {
                    String xml = String.format(
                        "<Request action=\"connector_create\">" +
                        "<server_url>%s</server_url>" +
                        "<acct_mgmt_server>%s</acct_mgmt_server>" +
                        "<connector_handle>%s</connector_handle>" +
                        "</Request>",
                        serverUrl, serverUrl, connectorHandle
                    );

                    Client.info("[Vivox] connector_create server_url=" + serverUrl);
                    lastErr = VivoxLib.INSTANCE.vx_issue_request(xml);
                    if (lastErr == 0) {
                        break;
                    }
                }

                result = lastErr;
                if (result == 0) {
                    connectorCreated = true;
                    Client.info("[Vivox] Connector created (XML).");
                    startPositionLoop();
                } else {
                    Client.error("[Vivox] Failed to create connector (XML): " + result);
                }
            } else {
                Client.error("[Vivox] Failed to initialize SDK: " + result);
            }
        } catch (UnsatisfiedLinkError e) {
            Client.error("[Vivox] vivoxsdk.dll link error: " + e.getMessage());
        } catch (Exception e) {
            Client.error("[Vivox] Init error: " + e.getMessage());
        }
    }

    private void startPolling() {
        ticker.scheduleAtFixedRate(this::pollMessages, 0, 100, TimeUnit.MILLISECONDS);
    }

    private void pollMessages() {
        if (!initialized) return;
        try {
            com.sun.jna.ptr.PointerByReference msgRef = new com.sun.jna.ptr.PointerByReference();
            while (VivoxLib.INSTANCE.vx_get_message(msgRef) == 0) {
                com.sun.jna.Pointer msg = msgRef.getValue();
                if (msg == null) break;
                
                try {
                    String xml = msg.getString(0);
                    if (xml != null && !xml.isEmpty()) {
                        Client.info("[Vivox] Msg received: " + (xml.length() > 200 ? xml.substring(0, 200) + "..." : xml));
                        
                        if (xml.contains("return_code=\"0\"")) {
                            if (xml.contains("action=\"account_login\"")) {
                                loggedIn = true;
                                Client.info("[Vivox] Login SUCCESS.");
                            }
                            if (xml.contains("action=\"session_create\"")) {
                                channelJoined = true;
                                Client.info("[Vivox] Channel join SUCCESS.");
                            }
                        } else if (xml.contains("return_code=\"")) {
                            Client.error("[Vivox] SDK Error Response: " + xml);
                        }
                    }
                } finally {
                    VivoxLib.INSTANCE.vx_destroy_message(msg);
                }
            }
        } catch (Throwable t) {
            // Error logged once per session usually
        }
    }

    private void startPositionLoop() {
        ticker.scheduleAtFixedRate(this::update3DPosition, 0, 50, TimeUnit.MILLISECONDS);
    }

    private void update3DPosition() {
        if (mc.thePlayer == null || !initialized || currentSessionHandle == null) return;

        double x = mc.thePlayer.posX;
        double y = mc.thePlayer.posY;
        double z = mc.thePlayer.posZ;

        float yaw = mc.thePlayer.rotationYaw * 0.017453292F;
        float pitch = mc.thePlayer.rotationPitch * 0.017453292F;
        
        double atX = -MathHelper.sin(yaw) * MathHelper.cos(pitch);
        double atY = -MathHelper.sin(pitch);
        double atZ = MathHelper.cos(yaw) * MathHelper.cos(pitch);

        String xml = String.format(
            "<Request action=\"session_set_3d_position\" session_handle=\"%s\">" +
            "<speaker_position x=\"%.3f\" y=\"%.3f\" z=\"%.3f\" />" +
            "<listener_position x=\"%.3f\" y=\"%.3f\" z=\"%.3f\" />" +
            "<listener_at_orientation x=\"%.3f\" y=\"%.3f\" z=\"%.3f\" />" +
            "<listener_up_orientation x=\"0\" y=\"1\" z=\"0\" />" +
            "</Request>",
            currentSessionHandle, x, y, z, x, y, z, atX, atY, atZ
        );

        VivoxLib.INSTANCE.vx_issue_request(xml);
    }

    public synchronized void login(String username) {
        if (!initialized || !connectorCreated || tokenGenerator == null || loggedIn) return;
        
        String accountHandle = "sip:." + issuer + "." + username + ".@" + domain;
        String token = tokenGenerator.generateLoginToken(username);
        
        String xml = String.format(
            "<Request action=\"account_login\">" +
            "<connector_handle>%s</connector_handle>" +
            "<account_handle>%s</account_handle>" +
            "<account_name>%s</account_name>" +
            "<accessToken>%s</accessToken>" +
            "</Request>",
            connectorHandle, accountHandle, username, token
        );

        int result = VivoxLib.INSTANCE.vx_issue_request(xml);
        if (result == 0) {
            loggedIn = true;
            Client.info("[Vivox] Login requested for " + username);
        } else {
            Client.error("[Vivox] Login failed (XML): " + result);
        }
    }

    public synchronized void joinChannel(String roomHash) {
        if (!initialized || !connectorCreated || !loggedIn || tokenGenerator == null) return;
        if (roomHash.equals(lastRoomHash)) return;

        String playerName = mc.getSession().getUsername();
        String channelUri = "sip:confctl-g-" + roomHash + "@" + domain;
        String token = tokenGenerator.generateJoinPositionalToken(playerName, roomHash);
        
        // In XML API, session_create automatically creates the session group if needed
        String xml = String.format(
            "<Request action=\"session_create\">" +
            "<connector_handle>%s</connector_handle>" +
            "<sessiongroup_handle>%s</sessiongroup_handle>" +
            "<session_handle>%s</session_handle>" +
            "<uri>%s</uri>" +
            "<accessToken>%s</accessToken>" +
            "</Request>",
            connectorHandle, roomHash, roomHash, channelUri, token
        );

        int result = VivoxLib.INSTANCE.vx_issue_request(xml);
        if (result == 0) {
            this.currentSessionHandle = roomHash;
            this.lastRoomHash = roomHash;
            Client.info("[Vivox] Join requested for room " + roomHash);
        } else {
            Client.error("[Vivox] Join failed (XML): " + result);
        }
    }

    public void setMuted(boolean muted) {
        if (!initialized || !connectorCreated) return;
        String xml = String.format(
            "<Request action=\"connector_mute_local_mic\">" +
            "<connector_handle>%s</connector_handle>" +
            "<mute>%d</mute>" +
            "</Request>",
            connectorHandle, muted ? 1 : 0
        );
        try {
            VivoxLib.INSTANCE.vx_issue_request(xml);
        } catch (Exception e) {}
    }

    public void shutdown() {
        ticker.shutdown();
        if (initialized) {
            VivoxLib.INSTANCE.vx_uninitialize();
        }
    }
}
