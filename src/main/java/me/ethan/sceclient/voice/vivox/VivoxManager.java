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
    private long lastInitAttemptMs = 0L;
    private static final long INIT_RETRY_COOLDOWN_MS = 5000L;
    private boolean loggedIn = false;
    private boolean channelJoined = false;
    private boolean positionLoopStarted = false;
    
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

        long now = System.currentTimeMillis();
        if (now - lastInitAttemptMs < INIT_RETRY_COOLDOWN_MS) return;
        lastInitAttemptMs = now;

        try {
            // Ensure configuration is loaded (allows creating config file after client start)
            if (tokenGenerator == null || issuer == null || domain == null || domain.trim().isEmpty()) {
                loadConfig();
            }

            // If still not configured, bail out gracefully
            if (tokenGenerator == null || issuer == null || domain == null || domain.trim().isEmpty()) {
                Client.error("[Vivox] Cannot initialize via bridge: configuration is missing or invalid.");
                return;
            }

            Client.info("[Vivox] Initializing via native bridge...");

            java.util.List<String> urls = new java.util.ArrayList<String>();
            String baseHost = domain;
            if (baseHost.startsWith("http://") || baseHost.startsWith("https://")) {
                urls.add(baseHost);
                urls.add(baseHost.endsWith("/") ? baseHost : (baseHost + "/"));
            } else {
                // Bridge expects acct_mgmt_server, try the most common variants.
                urls.add("https://" + baseHost + "/api2/");
                urls.add("https://" + baseHost + "/api2");

                // Some environments use a ".www" host for acct mgmt.
                if (baseHost.endsWith(".vivox.com") && !baseHost.contains(".www.vivox.com")) {
                    String prefix = baseHost.substring(0, baseHost.indexOf(".vivox.com"));
                    urls.add("https://" + prefix + ".www.vivox.com/api2/");
                    urls.add("https://" + prefix + ".www.vivox.com/api2");
                }
            }

            int lastRc = -1;
            for (String acctUrl : urls) {
                Client.info("[Vivox] bridge init acct_mgmt_server=" + acctUrl);
                lastRc = VivoxBridge.INSTANCE.sce_vivox_init(acctUrl);
                if (lastRc == 0) break;
            }

            if (lastRc == 0) {
                initialized = true;
                Client.info("[Vivox] Initialized via native bridge.");
            } else {
                Client.error("[Vivox] Native bridge init failed: " + lastRc);
            }
        } catch (UnsatisfiedLinkError e) {
            Client.error("[Vivox] sce_vivox_bridge.dll link error: " + e.getMessage());
        } catch (Throwable e) {
            Client.error("[Vivox] Init error: " + e.getMessage());
        }
    }

    // Bridge calls are synchronous, so no SDK polling loop is needed.

    private void startPositionLoop() {
        if (positionLoopStarted) return;
        positionLoopStarted = true;
        ticker.scheduleAtFixedRate(this::update3DPosition, 0, 50, TimeUnit.MILLISECONDS);
    }

    private void update3DPosition() {
        if (mc.thePlayer == null || !initialized || !channelJoined) return;

        double x = mc.thePlayer.posX;
        double y = mc.thePlayer.posY;
        double z = mc.thePlayer.posZ;

        float yaw = mc.thePlayer.rotationYaw * 0.017453292F;
        float pitch = mc.thePlayer.rotationPitch * 0.017453292F;
        
        double atX = -MathHelper.sin(yaw) * MathHelper.cos(pitch);
        double atY = -MathHelper.sin(pitch);
        double atZ = MathHelper.cos(yaw) * MathHelper.cos(pitch);

        try {
            VivoxBridge.INSTANCE.sce_vivox_set_3d_position(x, y, z, atX, atY, atZ);
        } catch (Throwable ignored) {}
    }

    public synchronized void login(String username) {
        if (!initialized || tokenGenerator == null || loggedIn) return;

        String userUri = String.format("sip:.%s.%s.@%s", issuer, username, domain);
        String token = tokenGenerator.generateLoginToken(username);

        int result = VivoxBridge.INSTANCE.sce_vivox_login(userUri, username, token);
        if (result == 0) {
            loggedIn = true;
            Client.info("[Vivox] Login requested for " + username);
        } else {
            Client.error("[Vivox] Login failed via bridge: " + result);
        }
    }

    public synchronized void joinChannel(String roomHash) {
        if (!initialized || !loggedIn || tokenGenerator == null) return;
        if (roomHash.equals(lastRoomHash)) return;

        String playerName = mc.getSession().getUsername();
        String channelUri = "sip:confctl-g-" + roomHash + "@" + domain;
        String token = tokenGenerator.generateJoinPositionalToken(playerName, roomHash);

        int result = VivoxBridge.INSTANCE.sce_vivox_join_channel(channelUri, token);
        if (result == 0) {
            this.lastRoomHash = roomHash;
            this.channelJoined = true;
            Client.info("[Vivox] Joined channel via bridge: " + roomHash);
            startPositionLoop();
        } else {
            Client.error("[Vivox] Join failed via bridge: " + result);
        }
    }

    public void setMuted(boolean muted) {
        if (!initialized) return;
        try {
            VivoxBridge.INSTANCE.sce_vivox_set_mute(muted ? 1 : 0);
        } catch (Throwable ignored) {}
    }

    public void shutdown() {
        ticker.shutdown();
        if (initialized) {
            try {
                VivoxBridge.INSTANCE.sce_vivox_shutdown();
            } catch (Throwable ignored) {}
        }
    }
}
