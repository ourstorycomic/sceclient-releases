package me.ethan.sceclient.gui;

import me.ethan.sceclient.features.modules.PracticeModule;
import me.ethan.sceclient.gui.utils.TacticalBackgroundHelper;
import me.ethan.sceclient.updater.UpdateChecker;
import me.ethan.sceclient.utils.AccountStorage;
import me.ethan.sceclient.utils.MicrosoftAuthService;
import net.minecraft.client.gui.*;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.network.OldServerPinger;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.UnknownHostException;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
/**
 * Custom Multiplayer screen matching GuiTacticalMainMenu visual style.
 * Includes account dropdown (disabled when in-game) and live server pinging.
 */
public class GuiCustomMultiplayer extends net.minecraft.client.gui.GuiScreen {

    private final net.minecraft.client.gui.GuiScreen parentScreen;
    private ServerList serverList;
    private int selectedIndex = -1;
    private int scrollOffset  = 0;
    private long lastClickTime = 0;

    // Layout
    private static final int ROW_H        = 48;
    private static final int COL_ONLINE_W = 55;
    private static final int COL_PING_W   = 65;
    private static final int ICON_SIZE    = 32;
    private int tableX, tableY, tableW;

    // Tooltip state (per frame)
    private long tooltipPing = -999;
    private int  tooltipX, tooltipY;

    // Server icon textures
    private final Map<String, ResourceLocation> iconCache = new HashMap<>();
    private final Map<String, int[]>            decodedIcons = new ConcurrentHashMap<>();
    private final Set<String>                   pendingIconDecomp = Collections.synchronizedSet(new HashSet<>());

    // Pinger
    private final OldServerPinger oldServerPinger = new OldServerPinger();

    // ── Account dropdown (same as GuiTacticalMainMenu) ────────────────────
    private boolean ddOpen = false;
    private volatile boolean ddSwitching = false;
    private volatile String  ddStatus    = null;
    private volatile long    ddStatusAt  = 0;

    // Button IDs
    private static final int B_JOIN=0,B_DIRECT=1,B_ADD=2,B_EDIT=3,B_DELETE=4,B_REFRESH=5,B_CANCEL=6;
    
    // State tracking for confirmClicked
    private boolean addingServer = false;
    private boolean directConnecting = false;
    private ServerData pendingServerData = null;

    public GuiCustomMultiplayer(net.minecraft.client.gui.GuiScreen parent) {
        this.parentScreen = parent;
    }

    // ── Init ──────────────────────────────────────────────────────────────

    @Override
    public void initGui() {
        this.buttonList.clear();
        this.serverList = new ServerList(mc);
        this.serverList.loadServerList();

        int margin = Math.max(8, width / 20);
        tableX = margin;
        tableW = width - margin * 2;
        tableY = 40; // Moved up from 82 to save space

        // Top nav
        String[] nav = {"Controls", "Resourcepack", "Music"};
        int nx = 20;
        for (String lbl : nav) {
            int bw = fontRendererObj.getStringWidth(lbl) + 16;
            buttonList.add(new GuiTextButton(100 + buttonList.size(), nx, 10, bw, 20, lbl));
            nx += bw + 5;
        }

        // Action buttons (GuiButton → gets cyan outline from MixinGuiButton)
        int bw1 = Math.min(130, (width - 30) / 3);
        int r1x  = (width - bw1 * 3 - 10) / 2, r1y = height - 65;
        buttonList.add(new GuiButton(B_JOIN,   r1x,             r1y, bw1, 20, "Join Server"));
        buttonList.add(new GuiButton(B_DIRECT, r1x + bw1 + 5,  r1y, bw1, 20, "Direct Connect"));
        buttonList.add(new GuiButton(B_ADD,    r1x + bw1*2+10, r1y, bw1, 20, "Add Server"));

        int bw2 = Math.min(92, (width - 25) / 4);
        int r2x  = (width - bw2 * 4 - 15) / 2, r2y = height - 40;
        buttonList.add(new GuiButton(B_EDIT,    r2x,               r2y, bw2, 20, "Edit"));
        buttonList.add(new GuiButton(B_DELETE,  r2x + bw2 + 5,    r2y, bw2, 20, "Delete"));
        buttonList.add(new GuiButton(B_REFRESH, r2x + bw2*2 + 10, r2y, bw2, 20, "Refresh"));
        buttonList.add(new GuiButton(B_CANCEL,  r2x + bw2*3 + 15, r2y, bw2, 20, "Cancel"));

        iconCache.clear();
        ddOpen = false;
        updateButtonState();
        oldServerPinger.clearPendingNetworks();
        refreshPings();
    }

    private void updateButtonState() {
        for (Object o : buttonList) {
            GuiButton btn = (GuiButton) o;
            if (btn.id == B_JOIN || btn.id == B_EDIT || btn.id == B_DELETE)
                btn.enabled = (selectedIndex >= 0 && selectedIndex < serverList.countServers());
        }
    }

    // ── Actions ───────────────────────────────────────────────────────────

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (ddOpen) { ddOpen = false; return; }
        int n = serverList.countServers();
        switch (button.id) {
            case B_JOIN:
                if (selectedIndex >= 0 && selectedIndex < n)
                    joinServer(serverList.getServerData(selectedIndex));
                break;
            case B_DIRECT:
                directConnecting = true;
                addingServer = false;
                pendingServerData = new ServerData("", "", false);
                mc.displayGuiScreen(new net.minecraft.client.gui.GuiScreenServerList(this, pendingServerData));
                break;
            case B_ADD:
                addingServer = true;
                directConnecting = false;
                selectedIndex = -1;
                pendingServerData = new ServerData("", "", false);
                mc.displayGuiScreen(new net.minecraft.client.gui.GuiScreenAddServer(this, pendingServerData));
                break;
            case B_EDIT:
                if (selectedIndex >= 0 && selectedIndex < n) {
                    addingServer = false;
                    directConnecting = false;
                    pendingServerData = serverList.getServerData(selectedIndex);
                    mc.displayGuiScreen(new net.minecraft.client.gui.GuiScreenAddServer(this, pendingServerData));
                }
                break;
            case B_DELETE:
                if (selectedIndex >= 0 && selectedIndex < n) {
                    serverList.removeServerData(selectedIndex);
                    serverList.saveServerList();
                    selectedIndex = -1;
                    updateButtonState();
                }
                break;
            case B_REFRESH: refreshPings(); break;
            case B_CANCEL:  mc.displayGuiScreen(parentScreen); break;
            default:
                if (button instanceof GuiTextButton) {
                    switch (button.displayString) {
                        case "Controls":    mc.displayGuiScreen(new GuiControls(this, mc.gameSettings)); break;
                        case "Resourcepack": mc.displayGuiScreen(new GuiScreenResourcePacks(this)); break;
                        case "Music":       mc.displayGuiScreen(new GuiMusicPlayer(this)); break;
                    }
                }
        }
    }

    /** Called by GuiScreenAddServer and GuiScreenServerList. */
    @Override
    public void confirmClicked(boolean result, int id) {
        if (result && pendingServerData != null) {
            if (addingServer) {
                // Add new server to list
                serverList.addServerData(pendingServerData);
                serverList.saveServerList();
                addingServer = false;
            } else if (directConnecting) {
                // Join server directly
                directConnecting = false;
                joinServer(pendingServerData);
                return; // Don't switch GUI, joinServer handles it
            }
        }
        // Reset state
        addingServer = false;
        directConnecting = false;
        pendingServerData = null;
        
        // Reload and refresh
        serverList.loadServerList();
        selectedIndex = -1;
        updateButtonState();
        refreshPings();
        mc.displayGuiScreen(this);
    }

    private void joinServer(ServerData server) {
        if (PracticeModule.INSTANCE != null && PracticeModule.INSTANCE.isPracticeActive()) {
            PracticeModule.INSTANCE.stopPractice("Switching server.");
        }

        if (this.mc.theWorld != null) {
            this.mc.theWorld.sendQuittingDisconnectingPacket();
            this.mc.loadWorld(null); // Rất quan trọng: Dọn sạch World cũ để tránh lỗi state/disconnect khi sang server mới
        } else if (this.mc.getNetHandler() != null) {
            this.mc.getNetHandler().getNetworkManager().closeChannel(new ChatComponentText(""));
        }
        mc.displayGuiScreen(new GuiConnecting(this, mc, server));
    }

    // ── Pinging ───────────────────────────────────────────────────────────

    private void refreshPings() {
        for (int i = 0; i < serverList.countServers(); i++) {
            ServerData sd = serverList.getServerData(i);
            
            // Set trạng thái hiển thị thành "Pinging..." trước khi lấy dữ liệu
            sd.pingToServer = -2L;
            sd.serverMOTD = "";
            sd.populationInfo = "";
            
            new Thread(() -> {
                try {
                    oldServerPinger.ping(sd);
                } catch (UnknownHostException e) {
                    sd.pingToServer = -1L;
                    sd.serverMOTD = EnumChatFormatting.DARK_RED + "Can't resolve hostname.";
                } catch (Exception e) {
                    sd.pingToServer = -1L;
                    sd.serverMOTD = EnumChatFormatting.DARK_RED + "Can't connect to server.";
                }
            }).start();
        }
    }

    private void checkIcons() {
        for (int i = 0; i < serverList.countServers(); i++) {
            ServerData sd = serverList.getServerData(i);
            String ip = sd.serverIP;

            // Step 1: Check if already cached in GL
            if (iconCache.containsKey(ip)) continue;

            // Step 2: Check if decoded and waiting for GL upload (on main thread)
            if (decodedIcons.containsKey(ip)) {
                int[] pix = decodedIcons.remove(ip);
                DynamicTexture dt = new DynamicTexture(ICON_SIZE, ICON_SIZE);
                System.arraycopy(pix, 0, dt.getTextureData(), 0, pix.length);
                dt.updateDynamicTexture();
                iconCache.put(ip, mc.getTextureManager().getDynamicTextureLocation("scesvicon_" + Math.abs(ip.hashCode()), dt));
                continue;
            }

            // Step 3: Check if we need to start decoding
            String iconData = sd.getBase64EncodedIconData();
            if (iconData != null && !pendingIconDecomp.contains(ip)) {
                pendingIconDecomp.add(ip);
                new Thread(() -> {
                    try {
                        BufferedImage img = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(iconData)));
                        if (img != null) {
                            BufferedImage rs = new BufferedImage(ICON_SIZE, ICON_SIZE, BufferedImage.TYPE_INT_ARGB);
                            Graphics2D g = rs.createGraphics();
                            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                            g.drawImage(img, 0, 0, ICON_SIZE, ICON_SIZE, null);
                            g.dispose();
                            int[] pix = new int[ICON_SIZE * ICON_SIZE];
                            rs.getRGB(0, 0, ICON_SIZE, ICON_SIZE, pix, 0, ICON_SIZE);
                            decodedIcons.put(ip, pix);
                        }
                    } catch (Exception ignored) {
                    } finally {
                        pendingIconDecomp.remove(ip);
                    }
                }, "IconDecoder-" + ip).start();
            }
        }
    }

    // ── Rendering ─────────────────────────────────────────────────────────

    @Override
    public void drawScreen(int mx, int my, float pt) {
        TacticalBackgroundHelper.drawBackground(mc, width, height);
        checkIcons();

        int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor() & 0x00FFFFFF;
        drawRect(0, 0, width, 35, 0x88000000);
        drawRect(0, 35, width, 36, 0x44000000 | theme);

        // Removed "Multiplayer Server List" title to save space on small screens

        tooltipPing = -999;
        drawServerTable(mx, my);
        drawScrollbar();

        super.drawScreen(mx, my, pt);

        // Account widget (top-right) — no switching when in-game
        drawAccountWidget(mx, my);
        if (ddOpen) drawAccountDropdown(mx, my);

        if (ddStatus != null) {
            if (System.currentTimeMillis() - ddStatusAt > 4000) ddStatus = null;
            else {
                int ddRight = width - 8, ddLeft = ddRight - 192;
                List<AccountStorage.SavedAccount> accs = AccountStorage.getInstance().getAccounts();
                int ddH = 18 + (accs.size() + 2) * 20 + 5 + 6;
                fontRendererObj.drawStringWithShadow(ddStatus, ddLeft + 6, 48 + ddH + 4, 0xFFFFFF);
            }
        }

        String ver = "SCEClient " + UpdateChecker.getCurrentVersion();
        fontRendererObj.drawStringWithShadow(ver, width - fontRendererObj.getStringWidth(ver) - 5, height - 12, 0x44FFFFFF);

        if (tooltipPing >= 0) {
            String tip = tooltipPing + " ms";
            int tw = fontRendererObj.getStringWidth(tip) + 8;
            int tx = Math.min(tooltipX + 4, width - tw - 2), ty = tooltipY - 16;
            drawRect(tx-2, ty-2, tx+tw, ty+10, 0xEE000000);
            drawRect(tx-2, ty-2, tx+tw, ty-1,  0xFF000000 | theme);
            fontRendererObj.drawStringWithShadow(tip, tx+2, ty, 0xFF000000 | theme);
        }
    }

    private void drawServerTable(int mx, int my) {
        int n = serverList.countServers();
        int colInfoW = tableW - COL_ONLINE_W - COL_PING_W;
        int headerH  = 20;
        int maxRows  = Math.max(1, (height - tableY - 75) / ROW_H); // Adjusted footer margin
        scrollOffset = Math.max(0, Math.min(scrollOffset, Math.max(0, n - maxRows)));
        int pingColX = tableX + colInfoW + COL_ONLINE_W;

        int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor() & 0x00FFFFFF;
        drawRect(tableX, tableY, tableX+tableW, tableY+headerH, 0xCC000000);
        drawRect(tableX, tableY, tableX+1, tableY+headerH+maxRows*ROW_H, 0xFF000000 | theme);
        drawRect(tableX, tableY, tableX+tableW, tableY+1, 0xFF000000 | theme);
        drawRect(tableX+tableW-1, tableY, tableX+tableW, tableY+headerH+maxRows*ROW_H, 0x44000000 | theme);
        drawRect(tableX, tableY+headerH, tableX+tableW, tableY+headerH+1, 0x44000000 | theme);

        fontRendererObj.drawStringWithShadow("Server Info / MOTD", tableX+ICON_SIZE+10, tableY+6, 0xCCCCCC);
        fontRendererObj.drawStringWithShadow("Online", tableX+colInfoW+4, tableY+6, 0xCCCCCC);
        fontRendererObj.drawStringWithShadow("Connection", pingColX+4, tableY+6, 0xCCCCCC);

        int ry = tableY + headerH + 1;
        for (int i = scrollOffset; i < Math.min(n, scrollOffset + maxRows); i++) {
            ServerData sd = serverList.getServerData(i);
            boolean sel = (i == selectedIndex);
            boolean hov = mx >= tableX && mx < tableX + tableW && my >= ry && my < ry + ROW_H;
            
            // Background
            drawRect(tableX + 1, ry, tableX + tableW - 1, ry + ROW_H, sel ? 0x99003333 : hov ? 0x55001A1A : i % 2 == 0 ? 0x44000000 : 0x33111111);
            if (sel) drawRect(tableX, ry, tableX + 2, ry + ROW_H, 0xFF000000 | theme);

            // Icon
            int ix = tableX + 4, iy = ry + (ROW_H - ICON_SIZE) / 2;
            ResourceLocation icon = iconCache.get(sd.serverIP);
            if (icon != null) {
                GlStateManager.enableBlend();
                mc.getTextureManager().bindTexture(icon);
                GlStateManager.color(1f, 1f, 1f, 1f);
                Gui.drawModalRectWithCustomSizedTexture(ix, iy, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
                GlStateManager.disableBlend();
            } else {
                drawRect(ix, iy, ix + ICON_SIZE, iy + ICON_SIZE, 0x22FFFFFF);
                fontRendererObj.drawStringWithShadow("?", ix + 12, iy + 12, 0x88FFFFFF);
            }

            // Text
            int tx = tableX + ICON_SIZE + 10;
            String name = (sd.serverName == null || sd.serverName.isEmpty()) ? sd.serverIP : sd.serverName;
            fontRendererObj.drawStringWithShadow(name, tx, ry + 7, 0xFFFFFF);
            
            String motd = (sd.serverMOTD != null && !sd.serverMOTD.isEmpty()) ? sd.serverMOTD : "\u00a77" + sd.serverIP;
            int maxW = colInfoW - ICON_SIZE - 12;
            List<String> wrap = fontRendererObj.listFormattedStringToWidth(motd, maxW);
            if (!wrap.isEmpty()) {
                fontRendererObj.drawStringWithShadow(wrap.get(0), tx, ry + 22, 0xAAAAAA);
            }

            // Players
            String pop = sd.populationInfo != null ? sd.populationInfo : "-/-";
            int pw = fontRendererObj.getStringWidth(pop);
            fontRendererObj.drawStringWithShadow(pop, tableX + colInfoW + (COL_ONLINE_W - pw) / 2, ry + 17, 0xCCCCCC);

            // Connection
            drawPingBars(pingColX + 8, ry + 13, sd.pingToServer);
            if (mx >= pingColX && mx < tableX + tableW && my >= ry && my < ry + ROW_H && sd.pingToServer >= 0) {
                tooltipPing = sd.pingToServer;
                tooltipX = mx;
                tooltipY = ry + 13;
            }
            drawRect(tableX + 1, ry + ROW_H - 1, tableX + tableW - 1, ry + ROW_H, 0x22FFFFFF);
            ry += ROW_H;
        }
        drawRect(tableX, ry, tableX + tableW, ry + 1, 0x44000000 | theme);
    }

    private void drawScrollbar() {
        int n = serverList.countServers();
        int maxRows = Math.max(1, (height - tableY - 75) / ROW_H);
        if (n <= maxRows) return;

        int sx = tableX + tableW + 3;
        int sy = tableY + 20;
        int sh = maxRows * ROW_H;
        int sw = 4;

        int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor() & 0x00FFFFFF;
        drawRect(sx, sy, sx + sw, sy + sh, 0x44000000);
        float barH = (float) sh * maxRows / n;
        float barY = (float) sh * scrollOffset / n;
        drawRect(sx, (int)(sy + barY), sx + sw, (int)(sy + barY + barH), 0xFF000000 | theme);
    }

    private void drawPingBars(int x,int y,long ping){
        if(ping==-2){fontRendererObj.drawStringWithShadow("...",x,y,0x88CCCCCC);return;}
        if(ping<0){fontRendererObj.drawStringWithShadow("[ - ]",x,y,0x88AAAAAA);return;}
        int bars=ping<150?5:ping<300?4:ping<600?3:ping<1000?2:1;
        int col=ping<300?0xFF55FF55:ping<600?0xFFFFFF55:0xFFFF5555;
        fontRendererObj.drawStringWithShadow("[",x,y,0xFFCCCCCC);
        int bx=x+fontRendererObj.getStringWidth("[")+1;
        for(int i=0;i<5;i++) drawRect(bx+i*5,y+1,bx+i*5+3,y+8,i<bars?col:0x44FFFFFF);
        fontRendererObj.drawStringWithShadow("]",bx+26,y,0xFFCCCCCC);
    }

    // ── Account widget + dropdown ─────────────────────────────────────────

    private void drawAccountWidget(int mx, int my) {
        if (mc.getSession() == null) return;
        Session session = mc.getSession();
        int sz=24, ax=width-44, ay=5;
        
        ResourceLocation skin = DefaultPlayerSkin.getDefaultSkinLegacy();
        try {
            Map<MinecraftProfileTexture.Type,MinecraftProfileTexture> map = mc.getSkinManager().loadSkinFromCache(session.getProfile());
            if (map.containsKey(MinecraftProfileTexture.Type.SKIN))
                skin = mc.getSkinManager().loadSkin(map.get(MinecraftProfileTexture.Type.SKIN), MinecraftProfileTexture.Type.SKIN);
        } catch(Exception ignored){}
        
        mc.getTextureManager().bindTexture(skin);
        // Draw head (8,8,8,8) and overlay (40,8,8,8)
        Gui.drawScaledCustomSizeModalRect(ax, ay, 8.0F, 8.0F, 8, 8, sz, sz, 64.0F, 64.0F);
        Gui.drawScaledCustomSizeModalRect(ax, ay, 40.0F, 8.0F, 8, 8, sz, sz, 64.0F, 64.0F);

        String username = session.getUsername();
        String rank = "Foxtrot";
        String playerId = (session.getProfile() != null && session.getProfile().getId() != null) ? session.getProfile().getId().toString() : "";
        if (!playerId.isEmpty()) {
            final String puuidStr = playerId.contains("-") ? playerId : playerId.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
            java.util.UUID u = java.util.UUID.fromString(puuidStr);
            rank = me.ethan.sceclient.utils.RoleManager.INSTANCE.getInfo(u).getRankString();
            
            // Check if we need to fetch for this UI
            if (me.ethan.sceclient.utils.RoleManager.INSTANCE.getInfo(u).role.equals("Member") && me.ethan.sceclient.utils.RoleManager.INSTANCE.getInfo(u).elo == 1000) {
                 new Thread(() -> {
                     com.google.gson.JsonArray rolesData = me.ethan.sceclient.database.SupabaseSync.fetchRolesAndElo(puuidStr);
                     if (rolesData != null && rolesData.size() > 0) {
                         try {
                             com.google.gson.JsonObject rObj = rolesData.get(0).getAsJsonObject();
                             int elo = rObj.has("elo") && !rObj.get("elo").isJsonNull() ? rObj.get("elo").getAsInt() : 1000;
                             String role = rObj.has("role") && !rObj.get("role").isJsonNull() ? rObj.get("role").getAsString() : "Member";
                             me.ethan.sceclient.utils.RoleManager.INSTANCE.updatePlayer(u, role, elo);
                         } catch (Exception ignored) {}
                     }
                 }, "SCE-MP-Rank-Fetch").start();
            }
        }
        
        fontRendererObj.drawStringWithShadow(username, ax-fontRendererObj.getStringWidth(username)-4, ay+2,  0xFFFFFF);
        fontRendererObj.drawStringWithShadow(rank,     ax-fontRendererObj.getStringWidth(rank)-4,     ay+13, 0xAAAAAA);

        // Only show dropdown hint when NOT in-game
        if (mc.theWorld == null) {
            boolean hovered = mx>=ax&&mx<=ax+sz&&my>=ay&&my<=ay+sz;
            if (hovered) {
                String hint = "\u00a7bClick to manage accounts";
                fontRendererObj.drawStringWithShadow(hint, ax-fontRendererObj.getStringWidth(hint)-6, ay+sz/2-4, 0xFFFFFF);
            }
            if (ddOpen) fontRendererObj.drawStringWithShadow("\u00a7b\u25b2", ax+sz/2-3, ay+sz+2, 0xFFFFFF);
        }
    }

    private void drawAccountDropdown(int mx, int my) {
        List<AccountStorage.SavedAccount> accs = AccountStorage.getInstance().getAccounts();
        String currentUuid = mc.getSession()!=null ? mc.getSession().getPlayerID() : null;
        final int ddW=192, ddRight=width-8, ddLeft=ddRight-ddW;
        final int ddTop=48, rowH=20, headerH=18, sepH=5, footerPad=6;
        int ddH = headerH + (accs.size()+2)*rowH + sepH + footerPad;

        int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor() & 0x00FFFFFF;
        drawRect(ddLeft,ddTop,ddRight,ddTop+ddH,0xEE080C0C);
        drawRect(ddLeft,ddTop,ddLeft+2,ddTop+ddH,0xFF000000 | theme);
        drawRect(ddLeft,ddTop,ddRight,ddTop+1,0x88000000 | theme);
        drawRect(ddLeft,ddTop+ddH-1,ddRight,ddTop+ddH,0x44000000 | theme);
        drawRect(ddRight-1,ddTop,ddRight,ddTop+ddH,0x44000000 | theme);
        fontRendererObj.drawStringWithShadow("\u00a7bAccounts",ddLeft+7,ddTop+4,0xFFFFFF);
        drawRect(ddLeft+4,ddTop+14,ddRight-4,ddTop+15,0x33AAAAAA);

        int curY = ddTop + headerH;
        for (int i=0;i<accs.size();i++) {
            AccountStorage.SavedAccount acc = accs.get(i);
            boolean inGame = acc.uuid.equals(currentUuid);
            boolean hov = mx>=ddLeft+2&&mx<ddRight-1&&my>=curY&&my<curY+rowH;
            if (hov&&!ddSwitching) drawRect(ddLeft+2,curY,ddRight-1,curY+rowH,0x22FFFFFF);
            if (inGame) drawRect(ddLeft+2,curY+2,ddLeft+4,curY+rowH-2,0xFF00FF88);
            String typeStr=AccountStorage.TYPE_MICROSOFT.equals(acc.type)?"\u00a79[M] \u00a7r":"\u00a77[O] \u00a7r";
            String label=typeStr+(inGame?"\u00a7a":"\u00a7f")+acc.username+(inGame?" \u00a7a\u2713":"");
            fontRendererObj.drawStringWithShadow(label,ddLeft+8,curY+5,0xFFFFFF);
            boolean hoverX=mx>=ddRight-17&&mx<ddRight-2&&my>=curY&&my<curY+rowH;
            fontRendererObj.drawStringWithShadow("\u00a7c\u00d7",ddRight-13,curY+5,hoverX?0xFFFF3333:0x55FF3333);
            curY+=rowH;
        }
        drawRect(ddLeft+4,curY+2,ddRight-4,curY+3,0x33AAAAAA);
        curY+=sepH;
        boolean hoverMs=mx>=ddLeft+2&&mx<ddRight-1&&my>=curY&&my<curY+rowH;
        if(hoverMs) drawRect(ddLeft+2,curY,ddRight-1,curY+rowH,0x22FFFFFF);
        fontRendererObj.drawStringWithShadow("\u00a7b+\u00a7f Add Microsoft Account",ddLeft+8,curY+5,hoverMs?0xFFFFFF:0xBBBBBB);
        curY+=rowH;
        boolean hoverOff=mx>=ddLeft+2&&mx<ddRight-1&&my>=curY&&my<curY+rowH;
        if(hoverOff) drawRect(ddLeft+2,curY,ddRight-1,curY+rowH,0x22FFFFFF);
        fontRendererObj.drawStringWithShadow("\u00a77+\u00a7f Add Offline Account",ddLeft+8,curY+5,hoverOff?0xFFFFFF:0xBBBBBB);
        if(ddSwitching){
            int dots=(int)(System.currentTimeMillis()/350)%4;
            fontRendererObj.drawStringWithShadow("\u00a7eSwitching"+"...".substring(0,dots),ddLeft+6,ddTop+ddH+4,0xFFFFFF);
        }
    }

    // ── Input ─────────────────────────────────────────────────────────────

    @Override
    protected void mouseClicked(int mx, int my, int mb) throws IOException {
        // Account avatar click (only when not in-game)
        if (mc.theWorld == null && mc.getSession() != null && mb == 0) {
            int sz=24, ax=width-44, ay=5;
            if (mx>=ax&&mx<=ax+sz&&my>=ay&&my<=ay+sz) {
                mc.displayGuiScreen(new GuiProfile((net.minecraft.client.gui.GuiScreen)this, mc.getSession().getPlayerID(), mc.getSession().getUsername()));
                return;
            }
            if (ddOpen) { if (!handleDropdownClick(mx,my)) ddOpen=false; return; }
        } else if (ddOpen) { ddOpen=false; }

        super.mouseClicked(mx, my, mb);

        int ry0 = tableY + 21;
        // Bound click to the table area (avoid overlapping with bottom buttons)
        if (mb==0 && mx>=tableX && mx<tableX+tableW && my>=ry0 && my < height - 70) {
            int idx=(my-ry0)/ROW_H+scrollOffset;
            if (idx>=0 && idx<serverList.countServers()) {
                long now=System.currentTimeMillis();
                if (idx==selectedIndex && now-lastClickTime<500) joinServer(serverList.getServerData(idx));
                else { selectedIndex=idx; lastClickTime=now; updateButtonState(); }
            }
        }
    }

    private boolean handleDropdownClick(int mx, int my) {
        List<AccountStorage.SavedAccount> accs = AccountStorage.getInstance().getAccounts();
        final int ddW=192, ddRight=width-8, ddLeft=ddRight-ddW;
        final int ddTop=48, rowH=20, headerH=18, sepH=5, footerPad=6;
        int ddH=headerH+(accs.size()+2)*rowH+sepH+footerPad;
        if (mx<ddLeft||mx>=ddRight||my<ddTop||my>=ddTop+ddH) return false;
        int curY=ddTop+headerH;
        for (int i=0;i<accs.size();i++) {
            if (my>=curY&&my<curY+rowH) {
                AccountStorage.SavedAccount acc=accs.get(i);
                if (mx>=ddRight-17) { AccountStorage.getInstance().removeAccount(acc.uuid); ddStatus="\u00a77Removed \u00a7f"+acc.username; ddStatusAt=System.currentTimeMillis(); }
                else if (!ddSwitching) switchToAccount(acc);
                return true;
            }
            curY+=rowH;
        }
        curY+=sepH;
        if (my>=curY&&my<curY+rowH) { ddOpen=false; mc.displayGuiScreen(new GuiProfile((net.minecraft.client.gui.GuiScreen)this, mc.getSession().getPlayerID(), mc.getSession().getUsername())); return true; }
        curY+=rowH;
        if (my>=curY&&my<curY+rowH) { ddOpen=false; mc.displayGuiScreen(new GuiProfile((net.minecraft.client.gui.GuiScreen)this, mc.getSession().getPlayerID(), mc.getSession().getUsername())); return true; }
        return true;
    }

    private void switchToAccount(AccountStorage.SavedAccount acc) {
        String currentUuid = mc.getSession()!=null ? mc.getSession().getPlayerID() : null;
        if (acc.uuid.equals(currentUuid)){ddOpen=false;return;}
        if (AccountStorage.TYPE_OFFLINE.equals(acc.type)) {
            Session s=new Session(acc.username,acc.uuid,"0","legacy");
            AccountStorage.getInstance().setActive(acc.uuid);
            AccountStorage.applySession(s);
            ddStatus="\u00a7aNow playing as \u00a7e"+acc.username; ddStatusAt=System.currentTimeMillis(); ddOpen=false; return;
        }
        if (acc.refreshToken==null){ddStatus="\u00a7cNo refresh token – please re-login";ddStatusAt=System.currentTimeMillis();ddOpen=false;mc.displayGuiScreen(new me.ethan.sceclient.gui.GuiAccountManager((net.minecraft.client.gui.GuiScreen)this,0));return;}
        ddSwitching=true; ddStatus=null;
        final String rt=acc.refreshToken;
        Thread t=new Thread(()->{
            try {
                MicrosoftAuthService.SessionResult sr=MicrosoftAuthService.refreshSession(rt);
                AccountStorage.getInstance().addOrUpdateAccount(AccountStorage.TYPE_MICROSOFT,sr.session.getUsername(),sr.session.getPlayerID(),sr.session.getToken(),sr.refreshToken);
                AccountStorage.applySession(sr.session);
                ddStatus="\u00a7aSwitched to \u00a7e"+sr.session.getUsername(); ddStatusAt=System.currentTimeMillis(); ddOpen=false;
            }catch(Exception e){String msg=e.getMessage()!=null?e.getMessage():e.toString();ddStatus="\u00a7cFailed: "+msg;ddStatusAt=System.currentTimeMillis();}
            finally{ddSwitching=false;}
        },"SCE-Account-Switch");
        t.setDaemon(true); t.start();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 200) { // UP
            if (selectedIndex > 0) { selectedIndex--; updateButtonState(); }
        } else if (keyCode == 208) { // DOWN
            if (selectedIndex < serverList.countServers() - 1) { selectedIndex++; updateButtonState(); }
        } else if (keyCode == 28 || keyCode == 156) { // ENTER
            if (selectedIndex >= 0) joinServer(serverList.getServerData(selectedIndex));
        } else if (keyCode == 1) { // ESC
            mc.displayGuiScreen(parentScreen);
        } else if (keyCode == 63) { // F5
            refreshPings();
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        oldServerPinger.pingPendingNetworks();
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int dw=org.lwjgl.input.Mouse.getEventDWheel();
        if (dw!=0) scrollOffset=Math.max(0,scrollOffset-(dw/120));
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override
    public void onGuiClosed() {
        oldServerPinger.clearPendingNetworks();
    }
}
