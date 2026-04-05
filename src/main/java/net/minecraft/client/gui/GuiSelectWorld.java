package net.minecraft.client.gui;

import java.io.IOException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import net.minecraft.client.AnvilConverterException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.storage.ISaveFormat;
import net.minecraft.world.storage.ISaveHandler;
import net.minecraft.world.storage.SaveFormatComparator;
import net.minecraft.world.storage.WorldInfo;
import org.apache.commons.lang3.StringUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import me.ethan.sceclient.gui.GuiTextButton;
import me.ethan.sceclient.gui.GuiMusicPlayer;
import me.ethan.sceclient.gui.GuiAccountManager;
import me.ethan.sceclient.gui.utils.TacticalBackgroundHelper;
import me.ethan.sceclient.utils.AccountStorage;
import me.ethan.sceclient.utils.MicrosoftAuthService;
import org.lwjgl.opengl.GL11;
import java.util.Map;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class GuiSelectWorld extends GuiScreen implements GuiYesNoCallback
{
    private static final Logger logger = LogManager.getLogger();
    private final DateFormat field_146633_h = new SimpleDateFormat();
    protected GuiScreen parentScreen;
    protected String screenTitle = "Select world";
    private boolean field_146634_i;
    private int selectedIndex;
    private java.util.List<SaveFormatComparator> field_146639_s;
    private GuiSelectWorld.List availableWorlds;
    private String field_146637_u;
    private String field_146636_v;
    private String[] field_146635_w = new String[4];
    private boolean confirmingDelete;
    private GuiButton deleteButton;
    private GuiButton selectButton;
    private GuiButton renameButton;
    private GuiButton recreateButton;

    // ---- Account dropdown state ----
    private boolean ddOpen      = false;
    private volatile boolean ddSwitching = false;
    private volatile String  ddStatus    = null;
    private volatile long    ddStatusAt  = 0;

    public GuiSelectWorld(GuiScreen parentScreenIn)
    {
        this.parentScreen = parentScreenIn;
    }

    public void initGui()
    {
        this.screenTitle = I18n.format("selectWorld.title", new Object[0]);

        try
        {
            this.loadLevelList();
        }
        catch (AnvilConverterException anvilconverterexception)
        {
            logger.error((String)"Couldn\'t load level list", (Throwable)anvilconverterexception);
            this.mc.displayGuiScreen(new GuiErrorScreen("Unable to load worlds", anvilconverterexception.getMessage()));
            return;
        }

        this.field_146637_u = I18n.format("selectWorld.world", new Object[0]);
        this.field_146636_v = I18n.format("selectWorld.conversion", new Object[0]);
        this.field_146635_w[WorldSettings.GameType.SURVIVAL.getID()] = I18n.format("gameMode.survival", new Object[0]);
        this.field_146635_w[WorldSettings.GameType.CREATIVE.getID()] = I18n.format("gameMode.creative", new Object[0]);
        this.field_146635_w[WorldSettings.GameType.ADVENTURE.getID()] = I18n.format("gameMode.adventure", new Object[0]);
        this.field_146635_w[WorldSettings.GameType.SPECTATOR.getID()] = I18n.format("gameMode.spectator", new Object[0]);
        
        // --- TOP NAVIGATION ---
        int navX = 20;
        int navY = 15;
        String[] navLabels = {"Controls", "Resourcepack", "Music"};
        for (String lbl : navLabels) {
            int w = this.fontRendererObj.getStringWidth(lbl) + 12;
            this.buttonList.add(new GuiTextButton(100 + this.buttonList.size(), navX, navY, w, 20, lbl));
            navX += w + 5;
        }

        this.availableWorlds = new GuiSelectWorld.List(this.mc);
        this.availableWorlds.registerScrollButtons(4, 5);
        this.addWorldSelectionButtons();
    }

    public void handleMouseInput() throws IOException
    {
        super.handleMouseInput();
        this.availableWorlds.handleMouseInput();
    }

    private void loadLevelList() throws AnvilConverterException
    {
        ISaveFormat isaveformat = this.mc.getSaveLoader();
        this.field_146639_s = isaveformat.getSaveList();
        Collections.sort(this.field_146639_s);
        this.selectedIndex = -1;
    }

    protected String func_146621_a(int p_146621_1_)
    {
        return ((SaveFormatComparator)this.field_146639_s.get(p_146621_1_)).getFileName();
    }

    protected String func_146614_d(int p_146614_1_)
    {
        String s = ((SaveFormatComparator)this.field_146639_s.get(p_146614_1_)).getDisplayName();

        if (StringUtils.isEmpty(s))
        {
            s = I18n.format("selectWorld.world", new Object[0]) + " " + (p_146614_1_ + 1);
        }

        return s;
    }

    public void addWorldSelectionButtons()
    {
        // Arrange buttons in two centered rows so they look clean on small screens
        int bw   = 90;
        int gap  = 4;
        int rowW = bw * 3 + gap * 2;
        int x0   = (this.width - rowW) / 2;

        int row1Y = this.height - 60;
        int row2Y = this.height - 35;

        // Row 1: Select, Create, Rename
        this.buttonList.add(this.selectButton = new GuiButton(1, x0, row1Y, bw, 20,
                I18n.format("selectWorld.select", new Object[0])));
        this.buttonList.add(new GuiButton(3, x0 + (bw + gap), row1Y, bw, 20,
                I18n.format("selectWorld.create", new Object[0])));
        this.buttonList.add(this.renameButton = new GuiButton(6, x0 + (bw + gap) * 2, row1Y, bw, 20,
                I18n.format("selectWorld.rename", new Object[0])));

        // Row 2: Delete, Re-create, Cancel
        this.buttonList.add(this.deleteButton = new GuiButton(2, x0, row2Y, bw, 20,
                I18n.format("selectWorld.delete", new Object[0])));
        this.buttonList.add(this.recreateButton = new GuiButton(7, x0 + (bw + gap), row2Y, bw, 20,
                I18n.format("selectWorld.recreate", new Object[0])));
        this.buttonList.add(new GuiButton(0, x0 + (bw + gap) * 2, row2Y, bw, 20,
                I18n.format("gui.cancel", new Object[0])));

        this.selectButton.enabled = false;
        this.deleteButton.enabled = false;
        this.renameButton.enabled = false;
        this.recreateButton.enabled = false;
    }

    protected void actionPerformed(GuiButton button) throws IOException
    {
        if (button.enabled)
        {
            if (button.id == 2)
            {
                String s = this.func_146614_d(this.selectedIndex);

                if (s != null)
                {
                    this.confirmingDelete = true;
                    GuiYesNo guiyesno = makeDeleteWorldYesNo(this, s, this.selectedIndex);
                    this.mc.displayGuiScreen(guiyesno);
                }
            }
            else if (button.id == 1)
            {
                this.func_146615_e(this.selectedIndex);
            }
            else if (button.id == 3)
            {
                this.mc.displayGuiScreen(new GuiCreateWorld(this));
            }
            else if (button.id == 6)
            {
                this.mc.displayGuiScreen(new GuiRenameWorld(this, this.func_146621_a(this.selectedIndex)));
            }
            else if (button.id == 0)
            {
                this.mc.displayGuiScreen(this.parentScreen);
            }
            else if (button.id == 7)
            {
                GuiCreateWorld guicreateworld = new GuiCreateWorld(this);
                ISaveHandler isavehandler = this.mc.getSaveLoader().getSaveLoader(this.func_146621_a(this.selectedIndex), false);
                WorldInfo worldinfo = isavehandler.loadWorldInfo();
                isavehandler.flush();
                guicreateworld.recreateFromExistingWorld(worldinfo);
                this.mc.displayGuiScreen(guicreateworld);
            }
            else if (button instanceof GuiTextButton)
            {
                String lbl = button.displayString;
                switch (lbl)
                {
                    case "Controls":
                        this.mc.displayGuiScreen(new GuiControls(this, this.mc.gameSettings));
                        break;
                    case "Resourcepack":
                        this.mc.displayGuiScreen(new GuiScreenResourcePacks(this));
                        break;
                    case "Music":
                        this.mc.displayGuiScreen(new GuiMusicPlayer(this));
                        break;
                }
            }
            else
            {
                this.availableWorlds.actionPerformed(button);
            }
        }
    }

    public void func_146615_e(int p_146615_1_)
    {
        this.mc.displayGuiScreen((GuiScreen)null);

        if (!this.field_146634_i)
        {
            this.field_146634_i = true;
            String s = this.func_146621_a(p_146615_1_);

            if (s == null)
            {
                s = "World" + p_146615_1_;
            }

            String s1 = this.func_146614_d(p_146615_1_);

            if (s1 == null)
            {
                s1 = "World" + p_146615_1_;
            }

            if (this.mc.getSaveLoader().canLoadWorld(s))
            {
                this.mc.launchIntegratedServer(s, s1, (WorldSettings)null);
            }
        }
    }

    public void confirmClicked(boolean result, int id)
    {
        if (this.confirmingDelete)
        {
            this.confirmingDelete = false;

            if (result)
            {
                ISaveFormat isaveformat = this.mc.getSaveLoader();
                isaveformat.flushCache();
                isaveformat.deleteWorldDirectory(this.func_146621_a(id));

                try
                {
                    this.loadLevelList();
                }
                catch (AnvilConverterException anvilconverterexception)
                {
                    logger.error((String)"Couldn\'t load level list", (Throwable)anvilconverterexception);
                }
            }

            this.mc.displayGuiScreen(this);
        }
    }

    public void drawScreen(int mouseX, int mouseY, float partialTicks)
    {
        TacticalBackgroundHelper.drawBackground(this.mc, this.width, this.height);
        this.availableWorlds.drawScreen(mouseX, mouseY, partialTicks);
        
        super.drawScreen(mouseX, mouseY, partialTicks);

        // --- USER PROFILE WIDGET (Top Right) ---
        if (mc.getSession() != null) {
            Session session = mc.getSession();
            String username = session.getUsername();
            String rank = "Foxtrot";
            String playerId = (session.getProfile() != null && session.getProfile().getId() != null) ? session.getProfile().getId().toString() : "";
            if (!playerId.isEmpty()) {
                final String puuidStr = playerId.contains("-") ? playerId : playerId.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
                java.util.UUID u = java.util.UUID.fromString(puuidStr);
                rank = me.ethan.sceclient.utils.RoleManager.INSTANCE.getInfo(u).getRankString();
                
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
                     }, "SCE-SP-Rank-Fetch").start();
                }
            }

            int size = 24;
            int endX = width - 20;
            int avatarX = endX - size;
            int avatarY = 15;

            ResourceLocation skin = DefaultPlayerSkin.getDefaultSkinLegacy();
            if (session.getProfile() != null && session.getProfile().getId() != null) {
                skin = DefaultPlayerSkin.getDefaultSkin(session.getProfile().getId());
            }
            try {
                Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> map = mc.getSkinManager().loadSkinFromCache(session.getProfile());
                if (map.containsKey(MinecraftProfileTexture.Type.SKIN)) {
                    skin = mc.getSkinManager().loadSkin(map.get(MinecraftProfileTexture.Type.SKIN), MinecraftProfileTexture.Type.SKIN);
                }
            } catch (Exception ignored) {}
            mc.getTextureManager().bindTexture(skin);
            Gui.drawScaledCustomSizeModalRect(avatarX, avatarY, 8, 8, 8, 8, size, size, 64, 64);
            Gui.drawScaledCustomSizeModalRect(avatarX, avatarY, 40, 8, 8, 8, size, size, 64, 64);

            int nameW = mc.fontRendererObj.getStringWidth(username);
            int nameX = avatarX - nameW - 4;
            mc.fontRendererObj.drawStringWithShadow(username, nameX, avatarY + 2, 0xFFFFFFFF);
            
            int rankW = mc.fontRendererObj.getStringWidth(rank);
            int rankX = avatarX - rankW - 4;
            mc.fontRendererObj.drawStringWithShadow(rank, rankX, avatarY + 12, 0xAAAAAA);

            // Hover indicator
            boolean hovered = !ddOpen && mouseX >= avatarX && mouseX <= avatarX + size && mouseY >= avatarY && mouseY <= avatarY + size;
            if (hovered) {
                GlStateManager.enableBlend();
                GlStateManager.disableTexture2D();
                GlStateManager.color(0.0f, 1.0f, 1.0f, 0.35f);
                GL11.glLineWidth(1.5f);
                GL11.glBegin(GL11.GL_LINE_LOOP);
                GL11.glVertex2f(avatarX - 1, avatarY - 1);
                GL11.glVertex2f(avatarX + size + 1, avatarY - 1);
                GL11.glVertex2f(avatarX + size + 1, avatarY + size + 1);
                GL11.glVertex2f(avatarX - 1, avatarY + size + 1);
                GL11.glEnd();
                GlStateManager.enableTexture2D();
                GlStateManager.disableBlend();
            }
        }

        if (ddOpen) drawAccountDropdown(mouseX, mouseY);

        if (ddStatus != null) {
            if (System.currentTimeMillis() - ddStatusAt > 4000) {
                ddStatus = null;
            } else {
                int ddRight = width - 8;
                int ddLeft  = ddRight - 192;
                java.util.List<AccountStorage.SavedAccount> accs = AccountStorage.getInstance().getAccounts();
                int ddH = 18 + (accs.size() + 2) * 20 + 5 + 6;
                mc.fontRendererObj.drawStringWithShadow(ddStatus, ddLeft + 6, 48 + ddH + 4, 0xFFFFFF);
            }
        }
    }

    public static GuiYesNo makeDeleteWorldYesNo(GuiYesNoCallback selectWorld, String name, int id)
    {
        String s = I18n.format("selectWorld.deleteQuestion", new Object[0]);
        String s1 = "\'" + name + "\' " + I18n.format("selectWorld.deleteWarning", new Object[0]);
        String s2 = I18n.format("selectWorld.deleteButton", new Object[0]);
        String s3 = I18n.format("gui.cancel", new Object[0]);
        GuiYesNo guiyesno = new GuiYesNo(selectWorld, s, s1, s2, s3, id);
        return guiyesno;
    }

    // =========================================================================
    // Account Dropdown & Switching Logic
    // =========================================================================

    private void drawAccountDropdown(int mx, int my) {
        java.util.List<AccountStorage.SavedAccount> accs = AccountStorage.getInstance().getAccounts();
        final int ddW = 192, ddRight = width - 8, ddLeft = ddRight - ddW;
        final int ddTop = 45, rowH = 20, headerH = 18, sepH = 5, footerPad = 6;
        int ddH = headerH + (accs.size() + 2) * rowH + sepH + footerPad;

        drawRect(ddLeft, ddTop, ddRight, ddTop + ddH, 0xEE080C0C);
        drawRect(ddLeft, ddTop, ddLeft + 2, ddTop + ddH, 0xFF00CCCC);
        drawRect(ddLeft, ddTop, ddRight, ddTop + 1, 0x88009999);
        drawRect(ddLeft, ddTop + ddH - 1, ddRight, ddTop + ddH, 0x44009999);
        drawRect(ddRight - 1, ddTop, ddRight, ddTop + ddH, 0x44009999);

        mc.fontRendererObj.drawStringWithShadow("\u00a7bAccounts", ddLeft + 7, ddTop + 4, 0xFFFFFF);
        drawRect(ddLeft + 4, ddTop + 14, ddRight - 4, ddTop + 15, 0x33AAAAAA);

        int curY = ddTop + headerH;
        String currentUuid = mc.getSession() != null ? mc.getSession().getPlayerID() : null;

        for (AccountStorage.SavedAccount acc : accs) {
            boolean inGame = acc.uuid.equals(currentUuid);
            boolean hoverRow = mx >= ddLeft + 2 && mx < ddRight - 1 && my >= curY && my < curY + rowH;

            if (hoverRow && !ddSwitching) drawRect(ddLeft + 2, curY, ddRight - 1, curY + rowH, 0x22FFFFFF);
            if (inGame) drawRect(ddLeft + 2, curY + 2, ddLeft + 4, curY + rowH - 2, 0xFF00FF88);

            String typeStr = AccountStorage.TYPE_MICROSOFT.equals(acc.type) ? "\u00a79[M] \u00a7r" : "\u00a77[O] \u00a7r";
            String label = typeStr + (inGame ? "\u00a7a" : "\u00a7f") + acc.username + (inGame ? " \u00a7a\u2713" : "");
            mc.fontRendererObj.drawStringWithShadow(label, ddLeft + 8, curY + 5, 0xFFFFFF);

            boolean hoverX = mx >= ddRight - 17 && mx < ddRight - 2 && my >= curY && my < curY + rowH;
            mc.fontRendererObj.drawStringWithShadow("\u00a7c\u00d7", ddRight - 13, curY + 5, hoverX ? 0xFFFF3333 : 0x55FF3333);
            curY += rowH;
        }

        drawRect(ddLeft + 4, curY + 2, ddRight - 4, curY + 3, 0x33AAAAAA);
        curY += sepH;

        boolean hoverMs = mx >= ddLeft + 2 && mx < ddRight - 1 && my >= curY && my < curY + rowH;
        if (hoverMs) drawRect(ddLeft + 2, curY, ddRight - 1, curY + rowH, 0x22FFFFFF);
        mc.fontRendererObj.drawStringWithShadow("\u00a7b+\u00a7f Add Microsoft", ddLeft + 8, curY + 5, hoverMs ? 0xFFFFFF : 0xBBBBBB);
        curY += rowH;

        boolean hoverOff = mx >= ddLeft + 2 && mx < ddRight - 1 && my >= curY && my < curY + rowH;
        if (hoverOff) drawRect(ddLeft + 2, curY, ddRight - 1, curY + rowH, 0x22FFFFFF);
        mc.fontRendererObj.drawStringWithShadow("\u00a77+\u00a7f Add Offline", ddLeft + 8, curY + 5, hoverOff ? 0xFFFFFF : 0xBBBBBB);

        if (ddSwitching) {
            int dots = (int) (System.currentTimeMillis() / 350) % 4;
            mc.fontRendererObj.drawStringWithShadow("\u00a7eSwitching" + "...".substring(0, dots), ddLeft + 6, ddTop + ddH + 4, 0xFFFFFF);
        }
    }

    @Override
    protected void mouseClicked(int mx, int my, int mb) throws IOException {
        if (mb == 0) {
            if (ddOpen) {
                if (!handleDropdownClick(mx, my)) ddOpen = false;
                return;
            }
            if (mc.getSession() != null) {
                int size = 24, avatarX = width - 44, avatarY = 15;
                if (mx >= avatarX && mx <= avatarX + size && my >= avatarY && my <= avatarY + size) {
                    ddOpen = !ddOpen;
                    return;
                }
            }
        } else if (ddOpen) {
            ddOpen = false;
        }
        super.mouseClicked(mx, my, mb);
    }

    private boolean handleDropdownClick(int mx, int my) {
        java.util.List<AccountStorage.SavedAccount> accs = AccountStorage.getInstance().getAccounts();
        final int ddW = 192, ddRight = width - 8, ddLeft = ddRight - ddW, ddTop = 45, rowH = 20, headerH = 18, sepH = 5;
        int ddH = headerH + (accs.size() + 2) * rowH + sepH + 6;

        if (mx < ddLeft || mx >= ddRight || my < ddTop || my >= ddTop + ddH) return false;

        int curY = ddTop + headerH;
        for (AccountStorage.SavedAccount acc : accs) {
            if (my >= curY && my < curY + rowH) {
                if (mx >= ddRight - 17) {
                    AccountStorage.getInstance().removeAccount(acc.uuid);
                    ddStatus = "\u00a77Removed \u00a7f" + acc.username;
                    ddStatusAt = System.currentTimeMillis();
                } else if (!ddSwitching) {
                    switchToAccount(acc);
                }
                return true;
            }
            curY += rowH;
        }
        curY += sepH;
        if (my >= curY && my < curY + rowH) { ddOpen = false; mc.displayGuiScreen(new GuiAccountManager(this, 0)); return true; }
        curY += rowH;
        if (my >= curY && my < curY + rowH) { ddOpen = false; mc.displayGuiScreen(new GuiAccountManager(this, 1)); return true; }
        return true;
    }

    private void switchToAccount(AccountStorage.SavedAccount acc) {
        if (acc.uuid.equals(mc.getSession().getPlayerID())) { ddOpen = false; return; }
        if (AccountStorage.TYPE_OFFLINE.equals(acc.type)) {
            AccountStorage.applySession(new Session(acc.username, acc.uuid, "0", "legacy"));
            AccountStorage.getInstance().setActive(acc.uuid);
            ddStatus = "\u00a7aNow playing as \u00a7e" + acc.username;
            ddStatusAt = System.currentTimeMillis();
            ddOpen = false;
            return;
        }
        ddSwitching = true; ddStatus = null;
        new Thread(() -> {
            try {
                MicrosoftAuthService.SessionResult sr = MicrosoftAuthService.refreshSession(acc.refreshToken);
                AccountStorage.getInstance().addOrUpdateAccount(AccountStorage.TYPE_MICROSOFT, sr.session.getUsername(), sr.session.getPlayerID(), sr.session.getToken(), sr.refreshToken);
                AccountStorage.applySession(sr.session);
                ddStatus = "\u00a7aSwitched to \u00a7e" + sr.session.getUsername();
                ddStatusAt = System.currentTimeMillis();
                ddOpen = false;
            } catch (Exception e) {
                ddStatus = "\u00a7cFailed: " + e.getMessage();
                ddStatusAt = System.currentTimeMillis();
            } finally { ddSwitching = false; }
        }).start();
    }

    class List extends GuiSlot
    {
        public List(Minecraft mcIn)
        {
            super(mcIn, GuiSelectWorld.this.width, GuiSelectWorld.this.height, 45, GuiSelectWorld.this.height - 50, 36);
        }

        protected int getSize()
        {
            return GuiSelectWorld.this.field_146639_s.size();
        }

        protected void elementClicked(int slotIndex, boolean isDoubleClick, int mouseX, int mouseY)
        {
            GuiSelectWorld.this.selectedIndex = slotIndex;
            boolean flag = GuiSelectWorld.this.selectedIndex >= 0 && GuiSelectWorld.this.selectedIndex < this.getSize();
            GuiSelectWorld.this.selectButton.enabled = flag;
            GuiSelectWorld.this.deleteButton.enabled = flag;
            GuiSelectWorld.this.renameButton.enabled = flag;
            GuiSelectWorld.this.recreateButton.enabled = flag;

            if (isDoubleClick && flag)
            {
                GuiSelectWorld.this.func_146615_e(slotIndex);
            }
        }

        protected boolean isSelected(int slotIndex)
        {
            return slotIndex == GuiSelectWorld.this.selectedIndex;
        }

        protected int getContentHeight()
        {
            return GuiSelectWorld.this.field_146639_s.size() * 36;
        }

        protected void drawBackground()
        {
        }

        protected void drawSlot(int entryID, int p_180791_2_, int p_180791_3_, int p_180791_4_, int mouseXIn, int mouseYIn)
        {
            SaveFormatComparator saveformatcomparator = (SaveFormatComparator)GuiSelectWorld.this.field_146639_s.get(entryID);
            String s = saveformatcomparator.getDisplayName();

            if (StringUtils.isEmpty(s))
            {
                s = GuiSelectWorld.this.field_146637_u + " " + (entryID + 1);
            }

            String s1 = saveformatcomparator.getFileName();
            s1 = s1 + " (" + GuiSelectWorld.this.field_146633_h.format(new Date(saveformatcomparator.getLastTimePlayed()));
            s1 = s1 + ")";
            String s2 = "";

            if (saveformatcomparator.requiresConversion())
            {
                s2 = GuiSelectWorld.this.field_146636_v + " " + s2;
            }
            else
            {
                s2 = GuiSelectWorld.this.field_146635_w[saveformatcomparator.getEnumGameType().getID()];

                if (saveformatcomparator.isHardcoreModeEnabled())
                {
                    s2 = EnumChatFormatting.DARK_RED + I18n.format("gameMode.hardcore", new Object[0]) + EnumChatFormatting.RESET;
                }

                if (saveformatcomparator.getCheatsEnabled())
                {
                    s2 = s2 + ", " + I18n.format("selectWorld.cheats", new Object[0]);
                }
            }

            GuiSelectWorld.this.drawString(GuiSelectWorld.this.fontRendererObj, s, p_180791_2_ + 2, p_180791_3_ + 1, 16777215);
            GuiSelectWorld.this.drawString(GuiSelectWorld.this.fontRendererObj, s1, p_180791_2_ + 2, p_180791_3_ + 12, 8421504);
            GuiSelectWorld.this.drawString(GuiSelectWorld.this.fontRendererObj, s2, p_180791_2_ + 2, p_180791_3_ + 12 + 10, 8421504);
        }
    }
}
