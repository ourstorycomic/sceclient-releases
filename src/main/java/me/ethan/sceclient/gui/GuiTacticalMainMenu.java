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
import me.ethan.sceclient.utils.KillTracker;
import me.ethan.sceclient.utils.AccountStorage;
import me.ethan.sceclient.utils.MicrosoftAuthService;
import me.ethan.sceclient.updater.UpdateChecker;
import net.minecraft.client.resources.DefaultPlayerSkin;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import java.util.List;
import java.util.Map;

import java.io.File;
import java.io.IOException;

/**
 * Custom main menu with a tactical-style layout inspired by Ghost Recon Breakpoint.
 *
 * Top navigation bar with text buttons and a grid of large image-backed tiles.
 * Each tile is rendered with a texture and displays its label in the bottom-left.
 * Hovering over a tile or nav button highlights it and clicking triggers the
 * associated action (opening another screen or exiting the game).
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
    
    // ---- Caching for optimization ----
    private ResourceLocation cachedSkin = null;
    private String lastPlayerId = null;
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

        // Ensure background music is handled (this method now also auto-resumes if idle)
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
        // Singleplayer: Massive vertical block
        int spW = (int)(fw * 0.22);
        int spH = (int)(fh * 0.50);
        
        this.buttonList.add(new GuiImageButton(0, startX, startY, spW, spH,
                "SINGLEPLAYER", new ResourceLocation("sceclient/singleplayer.png")));
        
        // Multiplayer: Immediately right of SP
        int mpW = (int)(fw * 0.28);
        int mpH = (int)(fh * 0.32);
        int mpX = startX + spW + gap;
        int mpY = startY;
        
        this.buttonList.add(new GuiImageButton(1, mpX, mpY, mpW, mpH,
                "MULTIPLAYER", new ResourceLocation("sceclient/multiplayer.png")));

        // Options: Immediately under Multiplayer, aligns with SP bottom
        int optW = mpW;
        int optH = spH - mpH - gap;
        int optX = mpX;
        int optY = mpY + mpH + gap;
        
        this.buttonList.add(new GuiImageButton(2, optX, optY, optW, optH,
                "OPTIONS", new ResourceLocation("sceclient/option.jpg")));

        // 2. RIGHT BLOCK
        int rightX = (int)(fw * 0.65);
        int rightY = startY;
        int cardW = (int)(fw * 0.25f);
        int cardH = (int)(fh * 0.22f);
        
        this.buttonList.add(new GuiImageButton(5, rightX, rightY, cardW, cardH,
                "LEADERBOARD", new ResourceLocation("sceclient/leaderboard.png")));
        
        this.buttonList.add(new GuiImageButton(6, rightX, rightY + cardH + gap, cardW, cardH,
                "LANGUAGE", new ResourceLocation("sceclient/language.png")));

        // Extra Text Buttons (Keybind/Video) - Placed under Left Block
        int txtBtnW = 80;
        int txtY = startY + spH + 15;
        this.buttonList.add(new GuiTextButton(4, startX, txtY, txtBtnW * 2 + 10, 20, "Video Settings"));

        // Changelog button (Đặt thẳng hàng ngay bên cạnh Video Settings)
        int changelogX = startX + (txtBtnW * 2 + 10) + 5;
        this.buttonList.add(new GuiTextButton(98, changelogX, txtY, 80, 20, "Changelog"));

        // Exit Button (Bottom Right Corner)
        this.buttonList.add(new GuiTextButton(99, fw - 60, fh - 40, 40, 20, "EXIT"));

        // Update toast only AFTER full menu exists — otherwise parent backdrop has no buttons.
        if (!suppressStartupUpdatePopup
                && Client.updateCheckerGlobal != null
                && Client.updateCheckerGlobal.isUpdateAvailable()
                && !Client.updateCheckerGlobal.isNotified()) {
            Client.updateCheckerGlobal.setNotified(true);
            final UpdateChecker checker = Client.updateCheckerGlobal;
            this.mc.addScheduledTask(() -> {
                if (this.mc.currentScreen == GuiTacticalMainMenu.this) {
                    this.mc.displayGuiScreen(new GuiUpdateNotification(GuiTacticalMainMenu.this, checker));
                }
            });
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        // Auto-resume background music if idle and on main menu
        if (mc.theWorld == null) {
            ensureBackgroundMusic();
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case 0: // singleplayer
                this.mc.displayGuiScreen(new GuiSelectWorld(this));
                break;
            case 1: // multiplayer
                this.mc.displayGuiScreen(new GuiCustomMultiplayer(this));
                break;
            case 2: // options
                this.mc.displayGuiScreen(new GuiOptions(this, this.mc.gameSettings));
                break;
            case 4: // video settings
                this.mc.displayGuiScreen(new GuiVideoSettings(this, this.mc.gameSettings));
                break;
            case 5: // leaderboard
                this.mc.displayGuiScreen(new GuiLeaderboard());
                break;
            case 6: // language
                this.mc.displayGuiScreen(new GuiLanguage(this, this.mc.gameSettings, this.mc.getLanguageManager()));
                break;
            case 98: // changelog
                this.mc.displayGuiScreen(new GuiChangelogScreen(this));
                break;
            case 99: // exit
                this.mc.shutdown();
                break;
            default:
                // navigation buttons have ids >= 10
                if (button instanceof GuiTextButton) {
                    String lbl = button.displayString;
                    switch (lbl) {
                        case "Controls":
                            this.mc.displayGuiScreen(new GuiControls(this, this.mc.gameSettings));
                            break;
                        case "Resourcepack":
                            this.mc.displayGuiScreen(new GuiScreenResourcePacks(this));
                            break;
                        case "Music":
                            // Tắt nhạc nền nếu người chơi mở Music Player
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
        // 1. Background
        try {
            mc.getTextureManager().bindTexture(Client.BACKGROUND);
            GlStateManager.color(0.4f, 0.4f, 0.4f, 1.0f); // Dimmed background
            Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, width, height, width, height);
        } catch (Exception ignored) {
            Gui.drawRect(0, 0, width, height, 0xFF101010);
        }

        // 2. Ambient Tactical Effects (Scanlines/Grid)
        drawTacticalOverlay();

        // 3. Logo (Watermark)
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 0.1F); // Heavily dimmed logo
        mc.getTextureManager().bindTexture(logo);
        int logoW = 256;
        int logoH = 128;
        int lx = (this.width - logoW) / 2;
        int ly = (this.height - logoH) / 2;
        Gui.drawModalRectWithCustomSizedTexture(lx, ly, 0, 0, logoW, logoH, logoW, logoH);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();

        super.drawScreen(mouseX, mouseY, partialTicks);

        // custom profile display (Top Right)
        if (mc.getSession() != null) {
            Session session = mc.getSession();
            String username = session.getUsername();
            String rank = KillTracker.getRank(username);

            int size = 24;
            int endX = width - 20;
            int avatarX = endX - size;
            int avatarY = 20;

            ResourceLocation skin = DefaultPlayerSkin.getDefaultSkinLegacy();
            String playerId = (session.getProfile() != null && session.getProfile().getId() != null) 
                    ? session.getProfile().getId().toString() : "";
            
            if (this.cachedSkin != null && playerId.equals(this.lastPlayerId)) {
                skin = this.cachedSkin;
            } else {
                if (session.getProfile() != null && session.getProfile().getId() != null) {
                    skin = DefaultPlayerSkin.getDefaultSkin(session.getProfile().getId());
                }
                try {
                    Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> map = mc.getSkinManager().loadSkinFromCache(session.getProfile());
                    if (map.containsKey(MinecraftProfileTexture.Type.SKIN)) {
                        skin = mc.getSkinManager().loadSkin(map.get(MinecraftProfileTexture.Type.SKIN), MinecraftProfileTexture.Type.SKIN);
                    }
                } catch (Exception ignored) {}
                this.cachedSkin = skin;
                this.lastPlayerId = playerId;
            }
            mc.getTextureManager().bindTexture(skin);
            // Draw base head
            Gui.drawScaledCustomSizeModalRect(avatarX, avatarY, 8, 8, 8, 8, size, size, 64, 64);
            // Draw head overlay
            Gui.drawScaledCustomSizeModalRect(avatarX, avatarY, 40, 8, 8, 8, size, size, 64, 64);

            int nameW = (int)Client.menuTextRenderer.getWidth(username);
            int nameX = avatarX - nameW - 4;
            int rankW = (int)Client.menuTextRenderer.getWidth(rank);
            int rankX = avatarX - rankW - 4;
            
            Client.menuTextRenderer.drawString(username, nameX, avatarY + 3, 0xFFFFFFFF);
            Client.menuTextRenderer.drawString(rank, rankX, avatarY + 13, 0xAAAAAA);

            // Hover glow / click hint
            boolean hovered = !ddOpen
                    && mouseX >= avatarX && mouseX <= avatarX + size
                    && mouseY >= avatarY && mouseY <= avatarY + size;
            if (hovered) {
                GlStateManager.enableBlend();
                GlStateManager.disableTexture2D();
                GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
                int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor();
                float r = ((theme >> 16) & 0xFF) / 255.0f;
                float g = ((theme >> 8) & 0xFF) / 255.0f;
                float b = (theme & 0xFF) / 255.0f;
                GlStateManager.color(r, g, b, 0.35f);
                GL11.glLineWidth(1.5f);
                GL11.glBegin(GL11.GL_LINE_LOOP);
                GL11.glVertex2f(avatarX - 1, avatarY - 1);
                GL11.glVertex2f(avatarX + size + 1, avatarY - 1);
                GL11.glVertex2f(avatarX + size + 1, avatarY + size + 1);
                GL11.glVertex2f(avatarX - 1, avatarY + size + 1);
                GL11.glEnd();
                GlStateManager.color(1f, 1f, 1f, 1f);
                GlStateManager.enableTexture2D();
                GlStateManager.disableBlend();

                Client.menuTextRenderer.drawString("\u00a7bClick to manage accounts",
                        avatarX - (int)Client.menuTextRenderer.getWidth("\u00a7bClick to manage accounts") - 6,
                        avatarY + size / 2 - 4, 0xFFFFFF);
            }

            // Open-indicator arrow
            if (ddOpen) {
                Client.menuTextRenderer.drawString("\u00a7b\u25b2",
                        avatarX + size / 2 - 3, avatarY + size + 2, 0xFFFFFF);
            }
        }

        // Dropdown (drawn outside the session null check since ddOpen implies session != null)
        if (ddOpen) drawAccountDropdown(mouseX, mouseY);

        // Status message (below dropdown anchor, auto-clears after 4 s)
        if (ddStatus != null) {
            if (System.currentTimeMillis() - ddStatusAt > 4000) {
                ddStatus = null;
            } else {
                int ddRight = width - 8;
                int ddLeft  = ddRight - 192;
                List<AccountStorage.SavedAccount> accs = AccountStorage.getInstance().getAccounts();
                int ddH = 18 + (accs.size() + 2) * 20 + 5 + 6;
                Client.menuTextRenderer.drawString(ddStatus,
                        ddLeft + 6, 48 + ddH + 4, 0xFFFFFF);
            }
        }
        // draw only client version at bottom-left, grey text with outline
        String clientVer = "SCEClient " + me.ethan.sceclient.updater.UpdateChecker.getCurrentVersion();
        int verX = 10;
        int verY = this.height - 20;
        // simple outline for contrast
        Client.menuTextRenderer.drawString(clientVer, verX+1, verY+1, 0x000000);
        Client.menuTextRenderer.drawString(clientVer, verX-1, verY-1, 0x000000);
        Client.menuTextRenderer.drawString(clientVer, verX+1, verY-1, 0x000000);
        Client.menuTextRenderer.drawString(clientVer, verX-1, verY+1, 0x000000);
        Client.menuTextRenderer.drawString(clientVer, verX, verY, 0x888888);
    }

    // =========================================================================
    // Account Dropdown
    // =========================================================================

    private void drawAccountDropdown(int mx, int my) {
        List<AccountStorage.SavedAccount> accs = AccountStorage.getInstance().getAccounts();
        String currentUuid = mc.getSession() != null ? mc.getSession().getPlayerID() : null;

        final int ddW   = 192, ddRight = width - 8, ddLeft = ddRight - ddW;
        final int ddTop = 48, rowH = 20, headerH = 18, sepH = 5, footerPad = 6;
        int ddH = headerH + (accs.size() + 2) * rowH + sepH + footerPad;

        int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor() & 0x00FFFFFF;
        // Background + borders
        drawRect(ddLeft,     ddTop,     ddRight, ddTop + ddH, 0xEE080C0C);
        drawRect(ddLeft,     ddTop,     ddLeft + 2, ddTop + ddH, 0xFF000000 | theme); // left accent
        drawRect(ddLeft,     ddTop,     ddRight, ddTop + 1,   0x88000000 | theme); // top
        drawRect(ddLeft,     ddTop + ddH - 1, ddRight, ddTop + ddH, 0x44000000 | theme); // bottom
        drawRect(ddRight - 1, ddTop,    ddRight, ddTop + ddH, 0x44000000 | theme); // right

        // Header
        Client.menuTextRenderer.drawString("\u00a7bAccounts", ddLeft + 7, ddTop + 4, 0xFFFFFF);
        drawRect(ddLeft + 4, ddTop + 14, ddRight - 4, ddTop + 15, 0x33AAAAAA);

        int curY = ddTop + headerH;

        for (int i = 0; i < accs.size(); i++) {
            AccountStorage.SavedAccount acc = accs.get(i);
            boolean inGame  = acc.uuid.equals(currentUuid);
            boolean hoverRow = mx >= ddLeft + 2 && mx < ddRight - 1
                    && my >= curY && my < curY + rowH;

            if (hoverRow && !ddSwitching)
                drawRect(ddLeft + 2, curY, ddRight - 1, curY + rowH, 0x22FFFFFF);
            if (inGame)
                drawRect(ddLeft + 2, curY + 2, ddLeft + 4, curY + rowH - 2, 0xFF00FF88);

            String typeStr = AccountStorage.TYPE_MICROSOFT.equals(acc.type) ? "\u00a79[M] \u00a7r" : "\u00a77[O] \u00a7r";
            String label   = typeStr + (inGame ? "\u00a7a" : "\u00a7f") + acc.username
                           + (inGame ? " \u00a7a\u2713" : "");
            Client.menuTextRenderer.drawString(label, ddLeft + 8, curY + 5, 0xFFFFFF);

            // Delete [×]
            boolean hoverX = mx >= ddRight - 17 && mx < ddRight - 2
                    && my >= curY && my < curY + rowH;
            Client.menuTextRenderer.drawString("\u00a7c\u00d7", ddRight - 13, curY + 5,
                    hoverX ? 0xFFFF3333 : 0x55FF3333);

            curY += rowH;
        }

        // Separator
        drawRect(ddLeft + 4, curY + 2, ddRight - 4, curY + 3, 0x33AAAAAA);
        curY += sepH;

        // + Add Microsoft
        boolean hoverMs = mx >= ddLeft + 2 && mx < ddRight - 1 && my >= curY && my < curY + rowH;
        if (hoverMs) drawRect(ddLeft + 2, curY, ddRight - 1, curY + rowH, 0x22FFFFFF);
        Client.menuTextRenderer.drawString("\u00a7b+\u00a7f Add Microsoft Account",
                ddLeft + 8, curY + 5, hoverMs ? 0xFFFFFF : 0xBBBBBB);
        curY += rowH;

        // + Add Offline
        boolean hoverOff = mx >= ddLeft + 2 && mx < ddRight - 1 && my >= curY && my < curY + rowH;
        if (hoverOff) drawRect(ddLeft + 2, curY, ddRight - 1, curY + rowH, 0x22FFFFFF);
        Client.menuTextRenderer.drawString("\u00a77+\u00a7f Add Offline Account",
                ddLeft + 8, curY + 5, hoverOff ? 0xFFFFFF : 0xBBBBBB);

        // Switching animation
        if (ddSwitching) {
            int dots = (int) (System.currentTimeMillis() / 350) % 4;
            String anim = "\u00a7eSwitching" + "...".substring(0, dots);
            Client.menuTextRenderer.drawString(anim, ddLeft + 6, ddTop + ddH + 4, 0xFFFFFF);
        }
    }

    /** Returns true if the click was consumed by the dropdown. */
    private boolean handleDropdownClick(int mx, int my) {
        List<AccountStorage.SavedAccount> accs = AccountStorage.getInstance().getAccounts();
        final int ddW   = 192, ddRight = width - 8, ddLeft = ddRight - ddW;
        final int ddTop = 48, rowH = 20, headerH = 18, sepH = 5, footerPad = 6;
        int ddH = headerH + (accs.size() + 2) * rowH + sepH + footerPad;

        if (mx < ddLeft || mx >= ddRight || my < ddTop || my >= ddTop + ddH) {
            return false; // outside – caller should close
        }

        int curY = ddTop + headerH;

        // Account rows
        for (int i = 0; i < accs.size(); i++) {
            if (my >= curY && my < curY + rowH) {
                AccountStorage.SavedAccount acc = accs.get(i);
                if (mx >= ddRight - 17) {
                    // Delete
                    AccountStorage.getInstance().removeAccount(acc.uuid);
                    ddStatus  = "\u00a77Removed \u00a7f" + acc.username;
                    ddStatusAt = System.currentTimeMillis();
                } else if (!ddSwitching) {
                    switchToAccount(acc);
                }
                return true;
            }
            curY += rowH;
        }

        curY += sepH; // separator

        // Add Microsoft
        if (my >= curY && my < curY + rowH) {
            ddOpen = false;
            mc.displayGuiScreen(new GuiAccountManager(this, 0));
            return true;
        }
        curY += rowH;

        // Add Offline
        if (my >= curY && my < curY + rowH) {
            ddOpen = false;
            mc.displayGuiScreen(new GuiAccountManager(this, 1));
            return true;
        }

        return true; // consumed (click within panel body)
    }

    private void switchToAccount(AccountStorage.SavedAccount acc) {
        String currentUuid = mc.getSession() != null ? mc.getSession().getPlayerID() : null;
        if (acc.uuid.equals(currentUuid)) {
            ddOpen = false;
            return;
        }

        if (AccountStorage.TYPE_OFFLINE.equals(acc.type)) {
            Session s = new Session(acc.username, acc.uuid, "0", "legacy");
            AccountStorage.getInstance().setActive(acc.uuid);
            AccountStorage.applySession(s);
            ddStatus   = "\u00a7aNow playing as \u00a7e" + acc.username;
            ddStatusAt = System.currentTimeMillis();
            ddOpen     = false;
            return;
        }

        // Microsoft – need to refresh access token silently
        if (acc.refreshToken == null) {
            ddStatus   = "\u00a7cNo refresh token – please re-login";
            ddStatusAt = System.currentTimeMillis();
            ddOpen     = false;
            mc.displayGuiScreen(new GuiAccountManager(this, 0));
            return;
        }

        ddSwitching = true;
        ddStatus    = null;
        final String refreshToken = acc.refreshToken;

        Thread t = new Thread(() -> {
            try {
                MicrosoftAuthService.SessionResult sr =
                        MicrosoftAuthService.refreshSession(refreshToken);
                AccountStorage.getInstance().addOrUpdateAccount(
                        AccountStorage.TYPE_MICROSOFT,
                        sr.session.getUsername(),
                        sr.session.getPlayerID(),
                        sr.session.getToken(),
                        sr.refreshToken);
                AccountStorage.applySession(sr.session);
                ddStatus    = "\u00a7aSwitched to \u00a7e" + sr.session.getUsername();
                ddStatusAt  = System.currentTimeMillis();
                ddOpen      = false;
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : e.toString();
                ddStatus    = "\u00a7cFailed: " + msg;
                ddStatusAt  = System.currentTimeMillis();
            } finally {
                ddSwitching = false;
            }
        }, "SCE-Account-Switch");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void onGuiClosed() {
        // Đã xóa lệnh tắt nhạc ở đây. 
        // Nhạc nền giờ sẽ giữ nguyên khi duyệt qua các Options, Multiplayer...
        // và sẽ tự động tắt thông qua luồng ngầm khi người chơi join vào world.
    }

    @Override
    protected void mouseClicked(int mx, int my, int mb) throws IOException {
        if (mb == 0) {
            if (ddOpen) {
                if (!handleDropdownClick(mx, my)) ddOpen = false;
                return;
            }
            // Head click → toggle dropdown
            if (mc.getSession() != null) {
                int size = 24, avatarX = width - 44, avatarY = 20;
                if (mx >= avatarX && mx <= avatarX + size
                        && my >= avatarY && my <= avatarY + size) {
                    ddOpen = !ddOpen;
                    return;
                }
            }
        } else if (ddOpen) {
            ddOpen = false;
        }
        super.mouseClicked(mx, my, mb);
    }

    private void drawTacticalOverlay() {
        long time = Minecraft.getSystemTime();
        float scroll = (time % 3000) / 3000.0f; // 3 seconds loop
        
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        
        // Draw subtle grid
        GlStateManager.color(1.0f, 1.0f, 1.0f, 0.05f);
        GL11.glLineWidth(1.0f);
        GL11.glBegin(GL11.GL_LINES);
        
        int gridSize = 40;
        for (int x = 0; x <= width; x += gridSize) {
            GL11.glVertex2f(x, 0);
            GL11.glVertex2f(x, height);
        }
        for (int y = 0; y <= height; y += gridSize) {
            GL11.glVertex2f(0, y);
            GL11.glVertex2f(width, y);
        }
        GL11.glEnd();

        // Draw scanning line
        float scanY = height * scroll;
        int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor();
        float r = ((theme >> 16) & 0xFF) / 255f;
        float g = ((theme >> 8) & 0xFF) / 255f;
        float b = (theme & 0xFF) / 255f;
        GlStateManager.color(r, g, b, 0.1f); // theme scanline
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(0, scanY);
        GL11.glVertex2f(width, scanY);
        GL11.glVertex2f(width, scanY + 2);
        GL11.glVertex2f(0, scanY + 2);
        GL11.glEnd();

        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    private void ensureBackgroundMusic() {
        try {
            if (me.ethan.sceclient.features.SettingsManager.INSTANCE.bgMusicEnabled.getBoolean() 
                && me.ethan.sceclient.music.MusicManager.get() != null 
                && me.ethan.sceclient.music.MusicManager.get().getNowPlaying() == null) {
                
                // Keep a dummy ISound for state tracking if used elsewhere, but let MusicManager handle reality
                if (bgMusic == null) bgMusic = PositionedSoundRecord.create(new ResourceLocation("sceclient", "bgmusic"), 1.0F);

                // Set initial volume
                me.ethan.sceclient.music.MusicManager.get().setVolume(me.ethan.sceclient.features.SettingsManager.INSTANCE.bgMusicVolume.getInt());

                // Randomly pick track 1 or 2
                int track = musicRandom.nextInt(2) + 1;
                String trackName = (track == 1) ? "bgmusic" : "bgmusic2";
                
                String resourcePath = "/assets/minecraft/sceclient/sounds/" + trackName + ".ogg";
                File extracted = Client.getFileFromResource(resourcePath);
                
                if (extracted != null && extracted.exists()) {
                    me.ethan.sceclient.music.MusicManager.get().loadAndPlay(extracted.getAbsolutePath());
                } else {
                    // Dev mode or fallback
                    String userDir = System.getProperty("user.dir");
                    String[] devPaths = {
                        "../src/main/resources/assets/minecraft/sceclient/sounds/" + trackName + ".ogg",
                        "src/main/resources/assets/minecraft/sceclient/sounds/" + trackName + ".ogg"
                    };
                    for (String p : devPaths) {
                        java.io.File f = new java.io.File(userDir, p);
                        if (f.exists()) {
                            me.ethan.sceclient.music.MusicManager.get().loadAndPlay(f.getAbsolutePath());
                            break; 
                        }
                    }
                }
            }
        } catch (Throwable t) {
            // Silent catch to prevent menu breakage
        }
    }
}
