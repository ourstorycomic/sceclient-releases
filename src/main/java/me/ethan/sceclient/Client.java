package me.ethan.sceclient;

import java.io.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.util.*;
import me.ethan.sceclient.discord.*;
import me.ethan.sceclient.gui.GuiTacticalMainMenu;
import me.ethan.sceclient.updater.UpdateChecker;
import me.ethan.sceclient.gui.GuiUpdateNotification;
import me.ethan.sceclient.cosmetics.*;
import me.ethan.sceclient.network.ClientConnection;
import net.minecraft.client.gui.*;
import me.ethan.sceclient.features.modules.*;
import me.ethan.sceclient.gui.utils.blur.*;
import me.ethan.sceclient.gui.settings.*;
import me.ethan.sceclient.gui.GuiMusicPlayer;
import me.ethan.sceclient.config.*;
import me.ethan.sceclient.features.modules.utils.*;
import me.ethan.sceclient.utils.*;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.gui.utils.*;
import java.util.regex.*;
import org.apache.logging.log4j.*;

public class Client
{
    public static boolean ignoreCustomFont = false;
    public static String cachedUuid = null;
    public static final Client INSTANCE;
    public static final Logger LOGGER;
    public static final String minecraftVersion = "1.8.9";
    public static final File dir;
    private final Minecraft mc;
    public static final ResourceLocation LOGO;
    public static final ResourceLocation BACKGROUND;
    public static final ResourceLocation TRANSPARENT;
    public static CustomFontRenderer titleRenderer;
    public static CustomFontRenderer titleRenderer2;
    public static CustomFontRenderer textRenderer;
    public static CustomFontRenderer menuTitleRenderer;
    public static CustomFontRenderer menuTextRenderer;
    public static CustomFontRenderer globalRenderer;
    public static final CPSUtils left;
    public static final CPSUtils right;
    /** WebSocket connection used for cosmetic sync between SCE-Client users. */
    public static ClientConnection wsConnection;
    /** Timestamp of the last automatic config save (ms). Saved every 30 s. */
    private long lastAutoSaveMs = 0L;
    
    /** update checker state shared across application */
    public static boolean updateCheckStarted = false;
    public static UpdateChecker updateCheckerGlobal = null;

    public Client() {
        this.mc = Minecraft.getMinecraft();
    }
    
    public void onPreInit() {
        try {
            DiscordIPC.init();
            ModuleManager.INSTANCE.init();
            ConfigManager.INSTANCE.loadAll();
            CosmeticConfig.INSTANCE.loadConfig();
            // first load any embedded API file packaged with the mod
            GeneralConfig.INSTANCE.loadConfigFromResource("/sceclient.json");
            // then optionally pull from remote location if you still want
            GeneralConfig.INSTANCE.loadConfigFromUrl("https://rwstudio.is-local.org/rwpartyz/sceclient.json");
            // save merged result so keys persist locally
            ConfigManager.INSTANCE.saveAll();
            // instantiate voice manager to start its background thread
            me.ethan.sceclient.voice.VoiceManager.getInstance();
            new Thread(CosmeticManager::init, "Cosmetic Fetcher").start();
            // Start WebSocket connection for cosmetic sync
            try {
                wsConnection = new ClientConnection(new java.net.URI("wss://rwstudio.is-local.org/sceclient-ws"));
                wsConnection.connect();
            } catch (Exception wsEx) {
                Client.warn("Could not start cosmetic sync WS: {}", wsEx.getMessage());
            }
        }
        catch (Throwable $ex) {
            throw $ex;
        }
    }
    
    public void onPostInit() {
        // General GUI fonts (Roboto)
        Client.titleRenderer = new CustomFontRenderer("Roboto Bold", 12.0f);
        Client.titleRenderer2 = new CustomFontRenderer("Roboto Light", 12.0f);
        Client.textRenderer = new CustomFontRenderer("Roboto Light", 10.0f);

        // Main Menu specific fonts (Jovanny)
        Client.menuTitleRenderer = new CustomFontRenderer("Jovanny Lemonad - Bender-Bold", 10.0f);
        Client.menuTextRenderer = new CustomFontRenderer("Jovanny Lemonad - Bender", 9.0f);
        
        // Global beautiful font
        Client.globalRenderer = new CustomFontRenderer("Roboto-Regular", 9.0f);
        
        // kick off update checker as soon as possible (before menu)
        startUpdateChecker();

        // ── OptiFine Zoom Decoupling ─────────────────────────────────────────
        // We explicitly remove OptiFine's built-in zoom keybind from the settings
        // array so it doesn't appear in Controls and doesn't steal focus from 
        // the SCE Client zoom (BowZoomModule).
        if (this.mc.gameSettings != null && this.mc.gameSettings.keyBindings != null) {
            java.util.List<net.minecraft.client.settings.KeyBinding> filtered = new java.util.ArrayList<>();
            for (net.minecraft.client.settings.KeyBinding kb : this.mc.gameSettings.keyBindings) {
                // of.key.zoom is the internal description used by OptiFine 1.8.9
                if ("of.key.zoom".equals(kb.getKeyDescription())) {
                    System.out.println("[SCE] Removed OptiFine zoom keybind from controls.");
                    continue; 
                }
                filtered.add(kb);
            }
            this.mc.gameSettings.keyBindings = filtered.toArray(new net.minecraft.client.settings.KeyBinding[0]);
        }
    }
    
    public void onKeyPress(final int keycode) {
        if (Minecraft.getMinecraft().inGameHasFocus) {
            // open modules config
            if (keycode == 54) {
                Minecraft.getMinecraft().displayGuiScreen((GuiScreen)((SettingsBase.lastWindow == null) ? new GuiModules(null) : SettingsBase.lastWindow));
                return;
            }
            // music player toggle (configurable keybind)
            if (MusicModule.INSTANCE != null) {
                Object keyObj = MusicModule.INSTANCE.openKey.getObject();
                int kc = (keyObj instanceof me.ethan.sceclient.utils.KeyBinding)
                        ? ((me.ethan.sceclient.utils.KeyBinding) keyObj).getKeyCode()
                        : 50; // fallback: KEY_M
                if (keycode == kc && ModuleConfig.INSTANCE.isEnabled(MusicModule.INSTANCE)) {
                    Minecraft.getMinecraft().displayGuiScreen(new GuiMusicPlayer());
                }
            }
        }
    }
    
    public void onRenderOverlay() {
        // Autosave every 30 seconds so settings survive crashes / abrupt exits.
        long now = System.currentTimeMillis();
        if (now - lastAutoSaveMs >= 30_000L) {
            lastAutoSaveMs = now;
            ConfigManager.INSTANCE.saveAll();
        }
        if (this.mc.gameSettings.showDebugInfo || this.mc.currentScreen instanceof GuiHUDEditor) {
            return;
        }
        PerspectiveModule.INSTANCE.onTick();
        HotbarModule.INSTANCE.onTick();
        if (VoiceModule.INSTANCE != null) VoiceModule.INSTANCE.onTick();
        BlurShader.INSTANCE.onRenderTick();
        if (this.mc.currentScreen instanceof GuiModules || this.mc.currentScreen instanceof GuiSettings) {
            return;
        }
        // Use plain for-loop to avoid per-frame stream/lambda allocation (GC pressure reduction)
        for (me.ethan.sceclient.features.Module module : ModuleManager.INSTANCE.modules) {
            if (ModuleConfig.INSTANCE.isEnabled(module) && module.isRender()) {
                IModuleRenderer r = (IModuleRenderer) module;
                float scale = ModuleConfig.INSTANCE.getScale(module);
                int width = (int)(r.getWidth() * scale);
                int height = (int)(r.getHeight() * scale);
                float x = BoxUtils.getBoxOffX(module, ModuleConfig.INSTANCE.getActualX(module), width);
                float y = BoxUtils.getBoxOffY(module, ModuleConfig.INSTANCE.getActualY(module), height);
                
                GlStateManager.pushMatrix();
                GlStateManager.translate(x, y, 0);
                GlStateManager.scale(scale, scale, 1);
                r.render(0, 0);
                GlStateManager.popMatrix();
            }
        }
        Client.left.tick();
        Client.right.tick();
    }
    
    public void onShutdown() {
        ConfigManager.INSTANCE.saveAll();
        CosmeticConfig.INSTANCE.saveConfig();
        if (wsConnection != null) {
            try { wsConnection.close(); } catch (Exception ignored) {}
        }
        DiscordIPC.shutdown();
        try {
            me.ethan.sceclient.music.MusicManager.INSTANCE.shutdown();
        } catch (Exception ignored) {}
        try {
            java.io.File tmpDir = new java.io.File(System.getProperty("java.io.tmpdir"), "ytdlp_mc");
            if (tmpDir.exists() && tmpDir.isDirectory()) {
                java.io.File[] files = tmpDir.listFiles();
                if (files != null) {
                    for (java.io.File f : files) {
                        try { deleteRecursive(f); } catch (Exception ignored2) {}
                    }
                }
                tmpDir.delete();
            }
        } catch (Exception ignored) {}
    }

    private static void deleteRecursive(java.io.File f) {
        if (f.isDirectory()) {
            java.io.File[] children = f.listFiles();
            if (children != null) for (java.io.File c : children) deleteRecursive(c);
        }
        f.delete();
    }

    /**
     * Extracts a resource from the classpath to a temporary file in the client's data directory.
     * This allows external libraries (like Lavaplayer or Font system) to access resources
     * that are bundled inside the JAR as if they were normal files on the disk.
     *
     * @param resourcePath Path to the resource (e.g. "/assets/sceclient/sounds/bgmusic.ogg")
     * @return The extracted File, or null if it could not be extracted.
     */
    public static File getFileFromResource(String resourcePath) {
        try (InputStream in = Client.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                Client.warn("Resource not found: {}", resourcePath);
                return null;
            }

            // Create a temporary file in the client's data directory
            File tempDir = new File(dir, "temp");
            if (!tempDir.exists()) tempDir.mkdirs();

            // Use a stable name based on the resource path to avoid regenerating unnecessarily
            String safeName = resourcePath.replace("/", "_").replace("\\", "_");
            if (safeName.startsWith("_")) safeName = safeName.substring(1);
            File tempFile = new File(tempDir, safeName);

            // Copy the stream to the file
            try (OutputStream out = new FileOutputStream(tempFile)) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = in.read(buffer)) != -1) {
                    out.write(buffer, 0, bytesRead);
                }
            }
            
            return tempFile;
        } catch (Exception e) {
            Client.error("Failed to extract resource {}: {}", resourcePath, e.getMessage());
            return null;
        }
    }
    
    public static int getMainColor(final int alpha) {
        return GuiUtils.getRGB(SettingsManager.INSTANCE.mainColor.getColor(), alpha);
    }
    
    /**
     * Start the update-checking thread once per session.
     * If a newer version is found the GUI popup will be scheduled on the game thread,
     * regardless of whether the player is on the main menu or in-game.
     */
    public static void startUpdateChecker() {
        if (updateCheckStarted) return;
        updateCheckStarted = true;
        new Thread(() -> {
            UpdateChecker checker = new UpdateChecker();
            checker.checkForUpdates();
            updateCheckerGlobal = checker;
            if (checker.isUpdateAvailable()) {
                // schedule popup on main thread (may be already in-game)
                try {
                    Minecraft mc = Minecraft.getMinecraft();
                    mc.addScheduledTask(() -> {
                        GuiScreen parent = mc.currentScreen;
                        if (parent instanceof GuiTacticalMainMenu) {
                            checker.setNotified(true);
                            mc.displayGuiScreen(new GuiUpdateNotification(parent, checker));
                        } else {
                            // Let GuiTacticalMainMenu show it safely on next init.
                            checker.setNotified(false);
                        }
                    });
                } catch (Exception e) {
                    LOGGER.warn("Failed to schedule update notification", e);
                }
            }
        }, "Update-Checker").start();
    }

    public static void info(final Object msg, final Object... objs) {
        Client.LOGGER.info("$[SCE Client] " + msg, objs);
    }
    
    public static void debug(final Object msg, final Object... objs) {
        Client.LOGGER.debug("$[SCE Client] " + msg, objs);
    }
    
    public static void warn(final Object msg, final Object... objs) {
        Client.LOGGER.warn("$[SCE Client] " + msg, objs);
    }
    
    public static void error(final Object msg, final Object... objs) {
        Client.LOGGER.error("$[SCE Client] " + msg, objs);
    }
    
    public static Pattern getSearchPattern(final String text) {
        return Pattern.compile("\\Q" + text.replace("*", "\\E.*\\Q") + "\\E", 2);
    }
    
    static {
        INSTANCE = new Client();
        LOGGER = LogManager.getLogger();
        dir = new File(Minecraft.getMinecraft().mcDataDir, "SCEClient-1.8.9");
        LOGO = new ResourceLocation("sceclient/icons/logo.png");
        BACKGROUND = new ResourceLocation("sceclient/bg.png");
        TRANSPARENT = new ResourceLocation("sceclient/transparent.png");
        left = new CPSUtils(CPSUtils.Type.LEFT);
        right = new CPSUtils(CPSUtils.Type.RIGHT);
    }
}
