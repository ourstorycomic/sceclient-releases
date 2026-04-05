package me.ethan.sceclient.gui;

import me.ethan.sceclient.Client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import net.minecraft.util.Session;
import me.ethan.sceclient.utils.AccountStorage;
import me.ethan.sceclient.utils.MicrosoftAuthService;
import me.ethan.sceclient.updater.UpdateChecker;
import net.minecraft.client.resources.DefaultPlayerSkin;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import me.ethan.sceclient.utils.Animation;

import java.io.File;
import java.io.IOException;

/**
 * Custom main menu with a tactical-style layout inspired by Ghost Recon Breakpoint.
 */
public class GuiTacticalMainMenu extends GuiScreen {

    private final ResourceLocation logo = new ResourceLocation("sceclient/icons/logo.png");

    // Background music sound instance (main menu only)
    private static volatile ISound bgMusic;
    private static final java.util.Random musicRandom = new java.util.Random();

    // ---- Account dropdown state ----
    private boolean ddOpen      = false;
    private volatile boolean ddSwitching = false;
    private volatile String  ddStatus    = null;
    private volatile long    ddStatusAt  = 0;
    
    // Animations
    private final Animation avatarAnimation = new Animation(0.0f, 0.2f);
    private final Map<String, Animation> accountRowAnimations = new ConcurrentHashMap<>();
    
    // ---- Caching for optimization ----
    private ResourceLocation cachedSkin = null;
    private String lastPlayerId = null;
    private static int totalActivePlayers = -1;
    private final boolean suppressStartupUpdatePopup;

    public GuiTacticalMainMenu() {
        this(false);
    }

    public GuiTacticalMainMenu(boolean suppressStartupUpdatePopup) {
        this.suppressStartupUpdatePopup = suppressStartupUpdatePopup;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();

        // Ensure background music is handled
        ensureBackgroundMusic();

        int fw = this.width;
        int fh = this.height;

        // Top Navigation
        String[] leftNav = {"Controls", "Resourcepack", "Music"};
        int navX = 20;
        int navY = 20;
        for (String lbl : leftNav) {
            int w = (int)Client.menuTextRenderer.getWidth(lbl) + 12;
            this.buttonList.add(new GuiTextButton(100 + this.buttonList.size(), navX, navY, w, 20, lbl));
            navX += w + 5;
        }

        // --- AGGRESSIVE SCALING & TIGHT LAYOUT ---
        int gap = 5;
        int startX = (int)(fw * 0.08);
        int startY = (int)(fh * 0.25);
        
        // 1. LEFT BLOCK
        int spW = (int)(fw * 0.22);
        int spH = (int)(fh * 0.50);
        this.buttonList.add(new GuiImageButton(0, startX, startY, spW, spH, "SINGLEPLAYER", new ResourceLocation("sceclient/singleplayer.png")));
        
        int mpW = (int)(fw * 0.28);
        int mpH = (int)(fh * 0.32);
        int mpX = startX + spW + gap;
        int mpY = startY;
        this.buttonList.add(new GuiImageButton(1, mpX, mpY, mpW, mpH, "MULTIPLAYER", new ResourceLocation("sceclient/multiplayer.png")));

        int optW = mpW;
        int optH = spH - mpH - gap;
        int optX = mpX;
        int optY = mpY + mpH + gap;
        this.buttonList.add(new GuiImageButton(2, optX, optY, optW, optH, "OPTIONS", new ResourceLocation("sceclient/option.jpg")));

        // 2. RIGHT BLOCK
        int rightX = (int)(fw * 0.65);
        int rightY = startY;
        int cardW = (int)(fw * 0.25f);
        int cardH = (int)(fh * 0.22f);
        this.buttonList.add(new GuiImageButton(5, rightX, rightY, cardW, cardH, "LEADERBOARD", new ResourceLocation("sceclient/leaderboard.png")));
        this.buttonList.add(new GuiImageButton(6, rightX, rightY + cardH + gap, cardW, cardH, "LANGUAGE", new ResourceLocation("sceclient/language.png")));

        // Extra Text Buttons
        int txtBtnW = 80;
        int txtY = startY + spH + 15;
        this.buttonList.add(new GuiTextButton(4, startX, txtY, txtBtnW * 2 + 10, 20, "Video Settings"));

        int changelogX = startX + (txtBtnW * 2 + 10) + 5;
        this.buttonList.add(new GuiTextButton(98, changelogX, txtY, 80, 20, "Changelog"));

        // Exit Button
        this.buttonList.add(new GuiTextButton(99, fw - 60, fh - 40, 40, 20, "EXIT"));

        if (!suppressStartupUpdatePopup && Client.updateCheckerGlobal != null && Client.updateCheckerGlobal.isUpdateAvailable() && !Client.updateCheckerGlobal.isNotified()) {
            Client.updateCheckerGlobal.setNotified(true);
            final UpdateChecker checker = Client.updateCheckerGlobal;
            this.mc.addScheduledTask(() -> {
                if (this.mc.currentScreen == GuiTacticalMainMenu.this) {
                    this.mc.displayGuiScreen(new GuiUpdateNotification(GuiTacticalMainMenu.this, checker));
                }
            });
        }

        // Fetch total active players (Real-time: Filter by last 60 seconds)
        Thread t = new Thread(() -> {
            while (this.mc.currentScreen == this) {
                try {
                    java.util.TimeZone tz = java.util.TimeZone.getTimeZone("UTC");
                    java.text.DateFormat df = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
                    df.setTimeZone(tz);
                    String minuteAgo = df.format(new java.util.Date(System.currentTimeMillis() - 300000)); // 5 mins range
                    
                    int count = me.ethan.sceclient.database.SupabaseSync.fetchTotalActivePlayers("updated_at=gt." + minuteAgo);
                    if (count >= 0) totalActivePlayers = count;
                    
                    Thread.sleep(15000); // Cập nhật lại sau 15 giây
                } catch (Exception e) {
                    break;
                }
            }
        }, "SCE-Total-Players-Fetch");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (mc.theWorld == null) {
            ensureBackgroundMusic();
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case 0: this.mc.displayGuiScreen(new GuiSelectWorld(this)); break;
            case 1: this.mc.displayGuiScreen(new GuiCustomMultiplayer(this)); break;
            case 2: this.mc.displayGuiScreen(new GuiOptions(this, this.mc.gameSettings)); break;
            case 4: this.mc.displayGuiScreen(new GuiVideoSettings(this, this.mc.gameSettings)); break;
            case 5: this.mc.displayGuiScreen(new GuiLeaderboard()); break;
            case 6: this.mc.displayGuiScreen(new GuiLanguage(this, this.mc.gameSettings, this.mc.getLanguageManager())); break;
            case 98: this.mc.displayGuiScreen(new GuiChangelogScreen(this)); break;
            case 99: this.mc.shutdown(); break;
            default:
                if (button instanceof GuiTextButton) {
                    String lbl = button.displayString;
                    switch (lbl) {
                        case "Controls": this.mc.displayGuiScreen(new GuiControls(this, this.mc.gameSettings)); break;
                        case "Resourcepack": this.mc.displayGuiScreen(new GuiScreenResourcePacks(this)); break;
                        case "Music":
                            if (bgMusic != null) {
                                me.ethan.sceclient.music.MusicManager.get().stop();
                                bgMusic = null;
                            }
                            this.mc.displayGuiScreen(new GuiMusicPlayer());
                            break;
                    }
                }
                break;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float deltaTime = 1.0f / Math.max(Minecraft.getDebugFPS(), 1);

        // 1. Background
        try {
            mc.getTextureManager().bindTexture(Client.BACKGROUND);
            GlStateManager.color(0.4f, 0.4f, 0.4f, 1.0f);
            Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, width, height, width, height);
        } catch (Exception ignored) {
            Gui.drawRect(0, 0, width, height, 0xFF101010);
        }

        // 2. Overlay
        drawTacticalOverlay();

        // 3. Logo
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 0.1F);
        mc.getTextureManager().bindTexture(logo);
        int logoSize = 120;
        Gui.drawModalRectWithCustomSizedTexture((this.width - logoSize) / 2, (this.height - logoSize) / 2, 0, 0, logoSize, logoSize, logoSize, logoSize);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();

        super.drawScreen(mouseX, mouseY, partialTicks);

        if (mc.getSession() != null) {
            Session session = mc.getSession();
            String username = session.getUsername();
            int size = 24, endX = width - 20, avatarX = endX - size, avatarY = 20;
            ResourceLocation skin = DefaultPlayerSkin.getDefaultSkinLegacy();
            String playerId = (session.getProfile() != null && session.getProfile().getId() != null) ? session.getProfile().getId().toString() : "";
            
            if (this.cachedSkin != null && playerId.equals(this.lastPlayerId)) {
                skin = this.cachedSkin;
            } else {
                if (session.getProfile() != null && session.getProfile().getId() != null) skin = DefaultPlayerSkin.getDefaultSkin(session.getProfile().getId());
                try {
                    Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> map = mc.getSkinManager().loadSkinFromCache(session.getProfile());
                    if (map.containsKey(MinecraftProfileTexture.Type.SKIN)) skin = mc.getSkinManager().loadSkin(map.get(MinecraftProfileTexture.Type.SKIN), MinecraftProfileTexture.Type.SKIN);
                } catch (Exception ignored) {}
                this.cachedSkin = skin;
                this.lastPlayerId = playerId;
                
                // Fetch Role from Supabase whenever account changes
                refreshIdentity(playerId);
            }
            
            String rank = "Foxtrot";
            try {
                if (!playerId.isEmpty()) {
                    String puuidStr = playerId.contains("-") ? playerId : playerId.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
                    rank = me.ethan.sceclient.utils.RoleManager.INSTANCE.getInfo(java.util.UUID.fromString(puuidStr)).getRankString();
                }
            } catch (Exception e) {}
            mc.getTextureManager().bindTexture(skin);
            Gui.drawScaledCustomSizeModalRect(avatarX, avatarY, 8, 8, 8, 8, size, size, 64, 64);
            Gui.drawScaledCustomSizeModalRect(avatarX, avatarY, 40, 8, 8, 8, size, size, 64, 64);

            int nameW = (int)Client.menuTextRenderer.getWidth(username);
            int nameX = avatarX - nameW - 4, rankW = (int)Client.menuTextRenderer.getWidth(rank), rankX = avatarX - rankW - 4;
            
            Client.menuTextRenderer.drawString(username, nameX, avatarY + 3, 0xFFFFFFFF);
            Client.menuTextRenderer.drawString(rank, rankX, avatarY + 13, 0xAAAAAA);

            // Hover animation
            boolean hovered = !ddOpen && mouseX >= avatarX && mouseX <= avatarX + size && mouseY >= avatarY && mouseY <= avatarY + size;
            avatarAnimation.setTarget(hovered ? 1.0f : 0.0f);
            avatarAnimation.update(deltaTime);
            float avVal = avatarAnimation.getValue();

            if (avVal > 0.01f) {
                GlStateManager.enableBlend();
                GlStateManager.disableTexture2D();
                int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor();
                float r = ((theme >> 16) & 0xFF) / 255.0f, g = ((theme >> 8) & 0xFF) / 255.0f, b = (theme & 0xFF) / 255.0f;
                GlStateManager.color(r, g, b, 0.35f * avVal);
                GL11.glLineWidth(1.5f);
                GL11.glBegin(GL11.GL_LINE_LOOP);
                GL11.glVertex2f(avatarX - 1, avatarY - 1);
                GL11.glVertex2f(avatarX + size + 1, avatarY - 1);
                GL11.glVertex2f(avatarX + size + 1, avatarY + size + 1);
                GL11.glVertex2f(avatarX - 1, avatarY + size + 1);
                GL11.glEnd();
                GlStateManager.color(1f, 1f, 1f, 1f);
                GlStateManager.enableTexture2D();

                int hintAlpha = (int)(255 * avVal);
                Client.menuTextRenderer.drawString(String.format("\u00a7b%sClick to manage accounts", hintAlpha < 16 ? "0" : ""),
                        avatarX - (int)Client.menuTextRenderer.getWidth("Click to manage accounts") - 6,
                        avatarY + size / 2 - 4, (hintAlpha << 24) | 0xFFFFFF);
            }

            if (ddOpen) Client.menuTextRenderer.drawString("\u00a7b\u25b2", avatarX + size / 2 - 3, avatarY + size + 2, 0xFFFFFF);
        }

        if (ddOpen) drawAccountDropdown(mouseX, mouseY, deltaTime);

        if (ddStatus != null) {
            if (System.currentTimeMillis() - ddStatusAt > 4000) ddStatus = null;
            else {
                List<AccountStorage.SavedAccount> accs = AccountStorage.getInstance().getAccounts();
                int ddH = 18 + (accs.size() + 2) * 20 + 5 + 6;
                Client.menuTextRenderer.drawString(ddStatus, width - 200 + 6, 48 + ddH + 4, 0xFFFFFF);
            }
        }
        
        String clientVer = "SCEClient " + me.ethan.sceclient.updater.UpdateChecker.getCurrentVersion();
        Client.menuTextRenderer.drawString(clientVer, 10, this.height - 20, 0x888888);

        if (totalActivePlayers >= 0) {
            String activeText = "\u00a7bActive SCE Users: \u00a7f" + totalActivePlayers;
            Client.menuTextRenderer.drawString(activeText, this.width - (int)Client.menuTextRenderer.getWidth(activeText) - 10, this.height - 20, 0xFFFFFFFF);
        }
    }

    private void drawAccountDropdown(int mx, int my, float deltaTime) {
        List<AccountStorage.SavedAccount> accs = AccountStorage.getInstance().getAccounts();
        String currentUuid = mc.getSession() != null ? mc.getSession().getPlayerID() : null;

        final int ddRight = width - 8, ddLeft = ddRight - 192;
        final int ddTop = 48, rowH = 20, headerH = 18, sepH = 5, footerPad = 6;
        int ddH = headerH + (accs.size() + 2) * rowH + sepH + footerPad;

        int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor() & 0x00FFFFFF;
        drawRect(ddLeft, ddTop, ddRight, ddTop + ddH, 0xEE080C0C);
        drawRect(ddLeft, ddTop, ddLeft + 2, ddTop + ddH, 0xFF000000 | theme);
        
        Client.menuTextRenderer.drawString("\u00a7bAccounts", ddLeft + 7, ddTop + 4, 0xFFFFFF);
        drawRect(ddLeft + 4, ddTop + 14, ddRight - 4, ddTop + 15, 0x33AAAAAA);

        int curY = ddTop + headerH;

        for (int i = 0; i < accs.size(); i++) {
            AccountStorage.SavedAccount acc = accs.get(i);
            boolean inGame  = acc.uuid.equals(currentUuid);
            boolean hoverRow = mx >= ddLeft + 2 && mx < ddRight - 1 && my >= curY && my < curY + rowH;

            Animation rowAnim = accountRowAnimations.computeIfAbsent(acc.uuid, k -> new Animation(0.0f, 0.2f));
            rowAnim.setTarget(hoverRow && !ddSwitching ? 1.0f : 0.0f);
            rowAnim.update(deltaTime);
            float rVal = rowAnim.getValue();

            if (rVal > 0.01f) drawRect(ddLeft + 2, curY, ddRight - 1, curY + rowH, ((int)(34 * rVal) << 24) | 0xFFFFFF);
            if (inGame) drawRect(ddLeft + 2, curY + 2, ddLeft + 4, curY + rowH - 2, 0xFF00FF88);

            String typeStr = AccountStorage.TYPE_MICROSOFT.equals(acc.type) ? "\u00a79[M] \u00a7r" : "\u00a77[O] \u00a7r";
            String label   = typeStr + (inGame ? "\u00a7a" : "\u00a7f") + acc.username + (inGame ? " \u00a7a\u2713" : "");
            Client.menuTextRenderer.drawString(label, ddLeft + 8, curY + 5, 0xFFFFFF);

            boolean hoverX = mx >= ddRight - 17 && mx < ddRight - 2 && my >= curY && my < curY + rowH;
            int xColor = (int)(85 + (170 * (hoverX ? 1.0f : 0.0f)));
            Client.menuTextRenderer.drawString("\u00a7c\u00d7", ddRight - 13, curY + 5, (255 << 24) | (xColor << 16) | (51 << 8) | 51);

            curY += rowH;
        }

        drawRect(ddLeft + 4, curY + 2, ddRight - 4, curY + 3, 0x33AAAAAA);
        curY += sepH;

        // Add Microsoft
        boolean hoverMs = mx >= ddLeft + 2 && mx < ddRight - 1 && my >= curY && my < curY + rowH;
        if (hoverMs) drawRect(ddLeft + 2, curY, ddRight - 1, curY + rowH, 0x22FFFFFF);
        Client.menuTextRenderer.drawString("\u00a7b+\u00a7f Add Microsoft Account", ddLeft + 8, curY + 5, hoverMs ? 0xFFFFFF : 0xBBBBBB);
        curY += rowH;

        // Add Offline
        boolean hoverOff = mx >= ddLeft + 2 && mx < ddRight - 1 && my >= curY && my < curY + rowH;
        if (hoverOff) drawRect(ddLeft + 2, curY, ddRight - 1, curY + rowH, 0x22FFFFFF);
        Client.menuTextRenderer.drawString("\u00a77+\u00a7f Add Offline Account", ddLeft + 8, curY + 5, hoverOff ? 0xFFFFFF : 0xBBBBBB);

        if (ddSwitching) {
            int dots = (int) (System.currentTimeMillis() / 350) % 4;
            Client.menuTextRenderer.drawString("\u00a7eSwitching" + "...".substring(0, dots), ddLeft + 6, ddTop + ddH + 4, 0xFFFFFF);
        }
    }

    private boolean handleDropdownClick(int mx, int my) {
        List<AccountStorage.SavedAccount> accs = AccountStorage.getInstance().getAccounts();
        final int ddTop = 48, rowH = 20, headerH = 18, sepH = 5;
        if (mx < width - 200 || mx >= width - 8 || my < ddTop || my >= ddTop + 100 + accs.size() * rowH) return false;

        int curY = ddTop + headerH;
        for (int i = 0; i < accs.size(); i++) {
            if (my >= curY && my < curY + rowH) {
                AccountStorage.SavedAccount acc = accs.get(i);
                if (mx >= width - 25) AccountStorage.getInstance().removeAccount(acc.uuid);
                else if (!ddSwitching) switchToAccount(acc);
                return true;
            }
            curY += rowH;
        }
        curY += sepH;
        if (my >= curY && my < curY + rowH) { ddOpen = false; mc.displayGuiScreen(new GuiProfile(this, mc.getSession().getPlayerID(), mc.getSession().getUsername())); return true; }
        curY += rowH;
        if (my >= curY && my < curY + rowH) { ddOpen = false; mc.displayGuiScreen(new GuiProfile(this, mc.getSession().getPlayerID(), mc.getSession().getUsername())); return true; }
        return true;
    }

    private void switchToAccount(AccountStorage.SavedAccount acc) {
        String currentUuid = mc.getSession() != null ? mc.getSession().getPlayerID() : null;
        if (acc.uuid.equals(currentUuid)) { ddOpen = false; return; }
        if (AccountStorage.TYPE_OFFLINE.equals(acc.type)) {
            AccountStorage.getInstance().setActive(acc.uuid);
            AccountStorage.applySession(new Session(acc.username, acc.uuid, "0", "legacy"));
            ddStatus = "\u00a7aNow playing as \u00a7e" + acc.username;
            ddStatusAt = System.currentTimeMillis();
            ddOpen = false;
            return;
        }
        if (acc.refreshToken == null) { ddOpen = false; mc.displayGuiScreen(new GuiAccountManager(this, 0)); return; }
        ddSwitching = true;
        Thread t = new Thread(() -> {
            try {
                MicrosoftAuthService.SessionResult sr = MicrosoftAuthService.refreshSession(acc.refreshToken);
                AccountStorage.getInstance().addOrUpdateAccount(AccountStorage.TYPE_MICROSOFT, sr.session.getUsername(), sr.session.getPlayerID(), sr.session.getToken(), sr.refreshToken);
                AccountStorage.applySession(sr.session);
                ddStatus = "\u00a7aSwitched to \u00a7e" + sr.session.getUsername();
                ddStatusAt = System.currentTimeMillis();
                ddOpen = false;
            } catch (Exception e) { ddStatus = "\u00a7cFailed: " + e.getMessage(); ddStatusAt = System.currentTimeMillis(); }
            finally { ddSwitching = false; }
        }, "SCE-Account-Switch");
        t.setDaemon(true); t.start();
    }

    @Override
    public void onGuiClosed() {}

    @Override
    protected void mouseClicked(int mx, int my, int mb) throws IOException {
        if (mb == 0) {
            if (ddOpen) { if (!handleDropdownClick(mx, my)) ddOpen = false; return; }
            if (mc.getSession() != null) {
                int size = 24, avatarX = width - 44, avatarY = 20;
                if (mx >= avatarX && mx <= avatarX + size && my >= avatarY && my <= avatarY + size) {
                    mc.displayGuiScreen(new GuiProfile(this, mc.getSession().getPlayerID(), mc.getSession().getUsername()));
                    return;
                }
            }
        } else if (ddOpen) ddOpen = false;
        super.mouseClicked(mx, my, mb);
    }

    private void drawTacticalOverlay() {
        long time = Minecraft.getSystemTime();
        float scroll = (time % 3000) / 3000.0f;
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 0.05f);
        GL11.glLineWidth(1.0f);
        GL11.glBegin(GL11.GL_LINES);
        int gridSize = 40;
        for (int x = 0; x <= width; x += gridSize) { GL11.glVertex2f(x, 0); GL11.glVertex2f(x, height); }
        for (int y = 0; y <= height; y += gridSize) { GL11.glVertex2f(0, y); GL11.glVertex2f(width, y); }
        GL11.glEnd();
        float scanY = height * scroll;
        int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor();
        float r = ((theme >> 16) & 0xFF) / 255f, g = ((theme >> 8) & 0xFF) / 255f, b = (theme & 0xFF) / 255f;
        GlStateManager.color(r, g, b, 0.1f);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(0, scanY); GL11.glVertex2f(width, scanY); GL11.glVertex2f(width, scanY + 2); GL11.glVertex2f(0, scanY + 2);
        GL11.glEnd();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    private void ensureBackgroundMusic() {
        try {
            if (me.ethan.sceclient.features.SettingsManager.INSTANCE.bgMusicEnabled.getBoolean() && me.ethan.sceclient.music.MusicManager.get() != null && me.ethan.sceclient.music.MusicManager.get().getNowPlaying() == null) {
                if (bgMusic == null) bgMusic = PositionedSoundRecord.create(new ResourceLocation("sceclient", "bgmusic"), 1.0F);
                me.ethan.sceclient.music.MusicManager.get().setVolume(me.ethan.sceclient.features.SettingsManager.INSTANCE.bgMusicVolume.getInt());
                int track = musicRandom.nextInt(2) + 1;
                String trackName = (track == 1) ? "bgmusic" : "bgmusic2";
                File extracted = Client.getFileFromResource("/assets/minecraft/sceclient/sounds/" + trackName + ".ogg");
                if (extracted != null && extracted.exists()) me.ethan.sceclient.music.MusicManager.get().loadAndPlay(extracted.getAbsolutePath());
            }
        } catch (Throwable t) {}
    }

    private void refreshIdentity(String playerId) {
        if (playerId == null || playerId.isEmpty()) return;
        final String puuidStr = playerId.contains("-") ? playerId : playerId.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
        new Thread(() -> {
            com.google.gson.JsonArray rolesData = me.ethan.sceclient.database.SupabaseSync.fetchRolesAndElo(puuidStr);
            if (rolesData != null && rolesData.size() > 0) {
                try {
                    com.google.gson.JsonObject rObj = rolesData.get(0).getAsJsonObject();
                    int elo = rObj.has("elo") && !rObj.get("elo").isJsonNull() ? rObj.get("elo").getAsInt() : 1000;
                    String role = rObj.has("role") && !rObj.get("role").isJsonNull() ? rObj.get("role").getAsString() : "Member";
                    me.ethan.sceclient.utils.RoleManager.INSTANCE.updatePlayer(java.util.UUID.fromString(puuidStr), role, elo);
                } catch (Exception ignored) {}
            }
        }, "SCE-Rank-Fetch").start();
    }
}
