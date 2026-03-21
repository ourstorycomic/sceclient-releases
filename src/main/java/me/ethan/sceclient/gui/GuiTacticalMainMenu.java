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

    // ---- Account dropdown state ----
    private boolean ddOpen      = false;
    private volatile boolean ddSwitching = false;
    private volatile String  ddStatus    = null;
    private volatile long    ddStatusAt  = 0;
    
    // ---- Caching for optimization ----
    private ResourceLocation cachedSkin = null;
    private String lastPlayerId = null;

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

        this.buttonList.add(new GuiTextButton(99, fw - 60, fh - 40, 40, 20, "EXIT"));

        // Catch skipped update notification AFTER buttons are initialized
        // No longer switching to GuiUpdateNotification here to avoid clearing buttons.
        // The toast will be drawn directly in drawScreen below.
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
        
        // --- INTEGRATED UPDATE TOAST (v1.8.30) ---
        if (Client.updateCheckerGlobal != null && Client.updateCheckerGlobal.isUpdateAvailable()) {
            drawUpdateNotification(mouseX, mouseY);
        }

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
        if (handleUpdateClick(mx, my)) return;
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

    // =========================================================================
    // Integrated Update Notification (v1.8.30)
    // =========================================================================
    
    private static me.ethan.sceclient.updater.UpdateDownloader updater;
    private static boolean updateDownloading = false;
    private static boolean updateDone = false;
    private static long updateSpawnTime = -1;

    private void drawUpdateNotification(int mx, int my) {
        if (updater == null) updater = new me.ethan.sceclient.updater.UpdateDownloader();
        if (updateSpawnTime < 0) updateSpawnTime = System.currentTimeMillis();

        // ── HARD GL RESET (Fixes "White Screen" and Rendering Artifacts) ──
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        net.minecraft.client.renderer.RenderHelper.disableStandardItemLighting();

        int tw = 280;
        int th = updateDownloading ? 110 : 84;
        int tx = width - tw - 14;
        
        // Slide animation
        long elapsed = System.currentTimeMillis() - updateSpawnTime;
        float t = Math.min(1f, elapsed / 350f);
        float ease = 1f - (1f - t) * (1f - t) * (1f - t);
        float off = (1f - ease) * (th + 20);
        int ty = (int)(height - th - 14 + off);

        // 1. Box
        drawRect(tx, ty, tx + tw, ty + th, 0xE8141414);
        drawRect(tx, ty + 6, tx + 3, ty + th - 6, 0xFF5865F2);

        // 2. Text
        mc.fontRendererObj.drawStringWithShadow("\u2605 Update Available", tx + 15, ty + 12, 0xFF5865F2);
        String verLine = me.ethan.sceclient.updater.UpdateChecker.getCurrentVersion() + "  \u2192  " + Client.updateCheckerGlobal.getLatestVersion();
        mc.fontRendererObj.drawStringWithShadow(verLine, tx + 15, ty + 25, 0xFF57F287);

        if (updateDownloading) {
            int progress = updater.getProgress();
            String statusTxt = updateDone ? "Done! Click Restart." : updater.getStatus() + "  " + progress + "%";
            mc.fontRendererObj.drawStringWithShadow(statusTxt, tx + 15, ty + 38, updateDone ? 0xFF57F287 : 0xFFAAAAAA);
            
            // Progress Bar
            int barX = tx + 12, barY = ty + 54, barW = tw - 24, barH = 5;
            drawRect(barX, barY, barX + barW, barY + barH, 0xFF2A2A2A);
            int filled = (int)(barW * (progress / 100.0));
            drawRect(barX, barY, barX + filled, barY + barH, updateDone ? 0xFF57F287 : 0xFF5865F2);
        } else {
            mc.fontRendererObj.drawStringWithShadow("A new version is ready to install.", tx + 15, ty + 38, 0xFFAAAAAA);
        }

        // 3. Buttons (Internal logic, not GuiButton objects to avoid stacking)
        int bh = 16, bw = 80;
        int by = (int)(height - 14 - bh - 12); // Buttons are fixed at the bottom UI area
        
        if (updateDone) {
            drawButtonSim(tx + 12, by, tw - 24, bh, "\u25B6  Restart Now", mx, my, 300);
        } else if (updateDownloading) {
            drawButtonSim(tx + 12, by, tw - 24, bh, "Downloading...", mx, my, 301);
        } else {
            drawButtonSim(tx + 12, by, bw, bh, "Update", mx, my, 302);
            drawButtonSim(tx + tw - 12 - bw, by, bw, bh, "Skip", mx, my, 303);
        }

        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
        GlStateManager.popMatrix();
    }

    private void drawButtonSim(int x, int y, int w, int h, String txt, int mx, int my, int id) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        drawRect(x, y, x + w, y + h, hover ? 0xFF5865F2 : 0xFF2A2A2A);
        int tw = mc.fontRendererObj.getStringWidth(txt);
        mc.fontRendererObj.drawStringWithShadow(txt, x + (w - tw) / 2, y + (h - 8) / 2, 0xFFFFFFFF);
    }

    private boolean handleUpdateClick(int mx, int my) {
        if (Client.updateCheckerGlobal == null || !Client.updateCheckerGlobal.isUpdateAvailable()) return false;
        
        int tw = 280, th = updateDownloading ? 110 : 84;
        int tx = width - tw - 14, bh = 16, bw = 80;
        int by = height - 14 - bh - 12;

        if (updateDone) {
            if (mx >= tx + 12 && mx < tx + tw - 12 && my >= by && my < by + bh) {
                updater.applyUpdate();
                return true;
            }
        } else if (!updateDownloading) {
            // Update button
            if (mx >= tx + 12 && mx < tx + 12 + bw && my >= by && my < by + bh) {
                startIntegratedDownload();
                return true;
            }
            // Skip button
            if (mx >= tx + tw - 12 - bw && mx < tx + tw - 12 && my >= by && my < by + bh) {
                Client.updateCheckerGlobal.setUpdateAvailable(false);
                return true;
            }
        }
        
        // consume click if inside toast area
        int ty = height - th - 14;
        return mx >= tx && mx < tx + tw && my >= ty && my < ty + th;
    }

    private void startIntegratedDownload() {
        if (updater == null) updater = new me.ethan.sceclient.updater.UpdateDownloader();
        updateDownloading = true;
        updater.downloadUpdate(Client.updateCheckerGlobal.getDownloadUrl(), new me.ethan.sceclient.updater.UpdateDownloader.UpdateCallback() {
            @Override public void onProgress(int percent, String status) {}
            @Override public void onComplete(java.io.File file) { updateDone = true; }
            @Override public void onError(String error) { updateDownloading = false; }
        });
    }

    private void ensureBackgroundMusic() {
        try {
            if (me.ethan.sceclient.music.MusicManager.get() != null && me.ethan.sceclient.music.MusicManager.get().getNowPlaying() == null) {
                // Keep a dummy ISound for state tracking if used elsewhere, but let MusicManager handle reality
                if (bgMusic == null) bgMusic = PositionedSoundRecord.create(new ResourceLocation("sceclient", "bgmusic"), 1.0F);

                String resourcePath = "/assets/sceclient/sounds/bgmusic.ogg";
                File extracted = Client.getFileFromResource(resourcePath);
                
                if (extracted != null && extracted.exists()) {
                    me.ethan.sceclient.music.MusicManager.get().loadAndPlay(extracted.getAbsolutePath());
                } else {
                    // Dev mode or fallback
                    String userDir = System.getProperty("user.dir");
                    String[] devPaths = {
                        "../src/main/resources/assets/sceclient/sounds/bgmusic.ogg",
                        "src/main/resources/assets/sceclient/sounds/bgmusic.ogg",
                        "src/main/resources/assets/minecraft/sceclient/sounds/bgmusic.ogg",
                        "../src/main/resources/assets/minecraft/sceclient/sounds/bgmusic.ogg"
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
