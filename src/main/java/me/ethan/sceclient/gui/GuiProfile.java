package me.ethan.sceclient.gui;

import com.google.gson.JsonObject;
import me.ethan.sceclient.Client;
import me.ethan.sceclient.database.SupabaseSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.List;
import net.minecraft.util.Session;
import me.ethan.sceclient.utils.AccountStorage;
import me.ethan.sceclient.utils.MicrosoftAuthService;

public class GuiProfile extends GuiScreen {

    private GuiScreen parent;
    private String targetUuid;
    private String targetName; 
    private final boolean isOwner;

    private int activeTab = 0; // 0 = Profile, 1 = Accounts
    private int editingState = 0; // 0 = None, 1 = Banner, 2 = Flag
    private JsonObject profileData;

    private static final ResourceLocation ICON_CLOSE = new ResourceLocation("sceclient/icons/close.png");
    private static final ResourceLocation ICON_SETTINGS = new ResourceLocation("sceclient/icons/settings.png");
    private static final ResourceLocation ICON_EDIT = new ResourceLocation("sceclient/icons/edit.png");
    private static final ResourceLocation ICON_DELETE = new ResourceLocation("sceclient/icons/close.png");

    private net.minecraft.client.gui.GuiTextField bioField;
    private net.minecraft.client.entity.EntityOtherPlayerMP previewEntity;
    private float modelYaw = 0, modelPitch = 0;
    private int dragX, dragY;
    private boolean isDraggingModel = false;
    private ResourceLocation bannerLoc;
    private long lastSaveTime = 0;
    private int scrollAmount = 0;
    private int maxScroll = 0;
    private String currentFlag = "sce";
    private final String[] banners = {"None", "banner1", "banner2"};
    private final String[] bannerNames = {"None", "Bloody Heist", "Karl's room"};
    private final String[] flags = {"sce","aa","ad","ae","af","ag","ai","al","am","an","ao","ar","as","at","au","aw","ax","az","ba","bb","bd","be","bf","bg","bh","bi","bj","bm","bn","bo","br","bs","bt","bv","bw","by","bz","ca","catalonia","cc","cd","cf","cg","ch","ci","ck","cl","cm","cn","co","cr","cs","cu","cv","cx","cy","cz","de","dj","dk","dm","do","dz","ec","ee","eg","eh","england","er","es","et","europeanunion","fam","fi","fj","fk","fm","fo","fr","ga","gb","gd","ge","gf","gh","gi","gl","gm","gn","gp","gq","gr","gs","gt","gu","gw","gy","hk","hm","hn","hr","ht","hu","id","ie","il","im","in","io","iq","ir","is","it","jm","jo","jp","ke","kg","kh","ki","km","kn","kp","kr","kw","ky","kz","la","lb","lc","li","lk","lr","ls","lt","lu","lv","ly","ma","mc","md","me","mg","mh","mk","ml","mm","mn","mo","mp","mq","mr","ms","mt","mu","mv","mw","mx","my","mz","na","nc","ne","nf","ng","ni","nl","no","np","nr","nu","nz","om","pa","pe","pf","pg","ph","pirate","pk","pl","pm","pn","pr","ps","pt","pw","py","qa","re","ro","rs","ru","rw","sa","sb","sc","scotland","sd","se","sg","sh","si","sj","sk","sl","sm","sn","so","sr","st","sv","sy","sz","tc","td","tf","tg","th","tj","tk","tl","tm","tn","to","tr","tt","tv","tw","tz","ua","ug","um","us","uy","uz","va","vc","ve","vg","vi","vn","vu","wales","wf","ws","ye","yt","za","zm","zw"};
    
    private net.minecraft.client.gui.GuiTextField popupSearch;
    private String currentBanner = "None";
    private int accountScroll = 0;
    private String msUserCode = null, msVerifyUrl = null;
    private boolean msAuthPolling = false;
    private long msAuthExpiry = 0;
    private String msAuthStatus = "";
    private String editingUuid = null;
    private net.minecraft.client.gui.GuiTextField offlineAccountField;


    public GuiProfile(net.minecraft.client.gui.GuiScreen parent, String targetUuid, String targetName) {
        this.parent = parent;
        this.targetName = (targetName == null || targetName.isEmpty()) ? "Guest" : targetName;
        
        // LOCKDOWN: If viewing self, force-use session UUID to prevent name leakage
        if (this.targetName.equals(Minecraft.getMinecraft().getSession().getUsername())) {
            this.targetUuid = SupabaseSync.normalizeUuid(Minecraft.getMinecraft().getSession().getPlayerID());
            this.isOwner = true;
        } else {
            this.targetUuid = SupabaseSync.normalizeUuid(targetUuid);
            this.isOwner = false;
        }
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int tabW = 90, tabX = (width - (tabW * 2 + 10)) / 2;
        // Raise tabs to avoid overlap with panel headers on small screens
        buttonList.add(new GuiButton(0, tabX, 10, tabW, 20, "DASHBOARD"));
        buttonList.add(new GuiButton(1, tabX + tabW + 10, 10, tabW, 20, "ACCOUNTS"));
        
        int pW = Math.min(520, width - 60), pH = Math.min(300, height - 80);
        int pX = (width - pW) / 2, pY = (height - pH) / 2 + 15;
        int bH = pH / 3, avS = (int)(bH * 0.55), pad = 15, colW = (pW - (pad * 5)) / 4;
        int cY = pY + bH + (avS / 2) + 35;

        // Keep navigation tabs visible at all times for better UX
        buttonList.forEach(b -> b.visible = true);

        if (activeTab == 0) {
            bioField = new net.minecraft.client.gui.GuiTextField(100, fontRendererObj, pX + pad + 5, cY + 18, colW - 10, (pY + pH) - (cY + 18) - pad - 5);
            bioField.setEnableBackgroundDrawing(false); bioField.setMaxStringLength(500); bioField.setEnabled(isOwner);
            if (!isOwner) bioField.setText("");
        }
        
        // Popup Search
        int sPW = Math.min((int)(width * 0.7), 420), sPX = (width - sPW) / 2;
        popupSearch = new net.minecraft.client.gui.GuiTextField(101, fontRendererObj, sPX + 25, (height - Math.min((int)(height * 0.6), 260)) / 2 + 30, sPW - 50, 12);
        popupSearch.setEnableBackgroundDrawing(true); popupSearch.setMaxStringLength(32);
        
        // Offline Account Input Field (Invisible by default, centered on popup)
        int oW = 160, oH = 20;
        offlineAccountField = new net.minecraft.client.gui.GuiTextField(102, fontRendererObj, (width - oW) / 2, (height - oH) / 2, oW, oH);
        offlineAccountField.setMaxStringLength(16);
        offlineAccountField.setEnableBackgroundDrawing(true);
        offlineAccountField.setFocused(true);
        offlineAccountField.setText("Username");

        fetchData();
        initPreviewEntity();
    }

    private void resetData() {
        this.bannerLoc = null;
        this.currentFlag = "sce";
        if (bioField != null) bioField.setText("");
    }

    private void initPreviewEntity() {
        net.minecraft.world.World world = (mc.theWorld != null) ? mc.theWorld : me.ethan.sceclient.utils.MenuWorldHolder.dummy;
        if (world == null) return;
        java.util.UUID uuid = getSafeUuid(targetUuid);
        // Use targetName instead of Guest for skin resolving
        com.mojang.authlib.GameProfile gp = new com.mojang.authlib.GameProfile(uuid, targetName);
        previewEntity = new DummyPlayer(world, gp);
    }
    
    private java.util.UUID getSafeUuid(String str) {
        if (str == null) return java.util.UUID.randomUUID();
        try {
            // Handle 32-char UUIDs (no dashes) correctly so fromString doesn't fail
            String normalized = (str.length() == 32) ? str.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5") : str;
            return java.util.UUID.fromString(normalized);
        } catch (Exception e) {
            return java.util.UUID.nameUUIDFromBytes(str.getBytes());
        }
    }
    
    // Internal class to handle skins without a real world context
    private class DummyPlayer extends net.minecraft.client.entity.EntityOtherPlayerMP {
        private ResourceLocation skinLoc, capeLoc;
        private String skinType;
        public DummyPlayer(net.minecraft.world.World world, com.mojang.authlib.GameProfile gp) {
            super(world, gp);
            mc.getSkinManager().loadProfileTextures(gp, (type, loc, tex) -> {
                if (type == com.mojang.authlib.minecraft.MinecraftProfileTexture.Type.SKIN) {
                    skinLoc = loc; skinType = tex.getMetadata("model");
                } else if (type == com.mojang.authlib.minecraft.MinecraftProfileTexture.Type.CAPE) capeLoc = loc;
            }, true);
        }
        @Override public ResourceLocation getLocationSkin() { return skinLoc != null ? skinLoc : net.minecraft.client.resources.DefaultPlayerSkin.getDefaultSkin(getUniqueID()); }
        @Override public ResourceLocation getLocationCape() { return capeLoc; }
        @Override public String getSkinType() { return skinType != null ? skinType : net.minecraft.client.resources.DefaultPlayerSkin.getSkinType(getUniqueID()); }
        @Override public boolean hasSkin() { return skinLoc != null; }
        @Override public net.minecraft.client.network.NetworkPlayerInfo getPlayerInfo() { return null; }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isInvisibleToPlayer(net.minecraft.entity.player.EntityPlayer player) { return false; }
        @Override public net.minecraft.scoreboard.Team getTeam() { return null; }
        @Override public boolean getAlwaysRenderNameTag() { return false; }
        @Override public double getDistanceSqToEntity(net.minecraft.entity.Entity entityIn) { return 0.0D; }
        @Override public float getDistanceToEntity(net.minecraft.entity.Entity entityIn) { return 0.0F; }

        @Override
        public boolean isWearing(net.minecraft.entity.player.EnumPlayerModelParts p_175148_1_) {
            // ALWAYS keep the head overlay (Hat) as requested
            if (p_175148_1_ == net.minecraft.entity.player.EnumPlayerModelParts.HAT) return true;

            String uuid = getUniqueID().toString();
            me.ethan.sceclient.cosmetics.CosmeticManager.SelectedCosmetics sel = 
                me.ethan.sceclient.cosmetics.CosmeticManager.INSTANCE.playerCosmetics.get(uuid);

            if (sel == null) return true; // Show overlays by default if no cosmetic data yet

            boolean hasCloth = sel.clothName != null && !sel.clothName.equalsIgnoreCase("None");
            boolean hasVest = sel.vestName != null && !sel.vestName.equalsIgnoreCase("None");
            boolean hasBackpack = sel.backpackName != null && !sel.backpackName.equalsIgnoreCase("None");

            // Hide Jacket overlay if any torso cosmetic is worn to prevent clipping
            if (p_175148_1_ == net.minecraft.entity.player.EnumPlayerModelParts.JACKET) {
                return !hasCloth && !hasVest && !hasBackpack;
            }

            // Hide Sleeves/Pants overlay if a full 'Cloth' set is worn
            if (p_175148_1_ == net.minecraft.entity.player.EnumPlayerModelParts.LEFT_SLEEVE || 
                p_175148_1_ == net.minecraft.entity.player.EnumPlayerModelParts.RIGHT_SLEEVE ||
                p_175148_1_ == net.minecraft.entity.player.EnumPlayerModelParts.LEFT_PANTS_LEG ||
                p_175148_1_ == net.minecraft.entity.player.EnumPlayerModelParts.RIGHT_PANTS_LEG) {
                return !hasCloth;
            }

            return true;
        }
    }

    private void fetchData() {
        resetData();
        new Thread(() -> {
            this.targetUuid = SupabaseSync.normalizeUuid(targetUuid);
            profileData = SupabaseSync.fetchFullProfile(targetUuid, targetName);
            
            String bId = "None";
            if (profileData != null) {
                Client.info("[Profile] Loaded data for {} (ID: {})", targetName, targetUuid);

                // 1. AUTO-SWAP Identity
                if (profileData.has("found_uuid")) {
                    String found = profileData.get("found_uuid").getAsString();
                    if (found.contains("-") && !found.equals(targetUuid)) {
                        targetUuid = found;
                        mc.addScheduledTask(() -> initPreviewEntity());
                    }
                }
                
                // 2. Sync Cosmetics to Global Map (After Swap)
                if (profileData.has("cosmetics")) {
                    JsonObject c = profileData.getAsJsonObject("cosmetics");
                    me.ethan.sceclient.cosmetics.CosmeticManager.INSTANCE.playerCosmetics.put(targetUuid, 
                        new me.ethan.sceclient.cosmetics.CosmeticManager.SelectedCosmetics(
                            c.has("cloth") ? c.get("cloth").getAsString() : "None",
                            c.has("vest") ? c.get("vest").getAsString() : "None",
                            c.has("mask") ? c.get("mask").getAsString() : "None",
                            c.has("backpack") ? c.get("backpack").getAsString() : "None",
                            c.has("animation") ? c.get("animation").getAsString() : "None"
                        )
                    );

                    if (c.has("banner_id")) { bId = c.get("banner_id").getAsString(); currentBanner = bId; }
                    if (c.has("flag_id")) currentFlag = c.get("flag_id").getAsString();
                    if (c.has("bio") && !c.get("bio").isJsonNull()) {
                        final String bValue = c.get("bio").getAsString();
                        mc.addScheduledTask(() -> { if (bioField != null) bioField.setText(bValue); });
                    }
                }
                
                // 3. ELO Sync
                if (profileData.has("stats")) {
                    JsonObject s = profileData.getAsJsonObject("stats");
                    if (s.has("elo") && !s.get("elo").isJsonNull()) {
                        int e = s.get("elo").getAsInt();
                        if (isOwner) me.ethan.sceclient.utils.KillTracker.updateEloFromCloud(targetName, e);
                    }
                }
            } else {
                Client.warn("[Profile] Could not fetch data for {} (ID: {})", targetName, targetUuid);
            }
            
            final String fB = bId;
            mc.addScheduledTask(() -> {
                if (fB == null || fB.equalsIgnoreCase("None")) {
                    this.bannerLoc = null;
                } else {
                    this.bannerLoc = new ResourceLocation("sceclient/textures/profile/banner/" + fB + ".jpg");
                }
            });
        }, "Profile-Fetch-Thread").start();
    }

    @Override
    public void drawScreen(int mX, int mY, float ticks) {
        // Draw a solid background instead of the interactive parent to avoid any "overlap" confusion
        // 1. Cinematic Background
        if (mc.theWorld == null) {
            mc.getTextureManager().bindTexture(me.ethan.sceclient.Client.BACKGROUND);
            GlStateManager.color(0.4f, 0.4f, 0.4f, 1.0f);
            Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, width, height, width, height);
        } else {
            drawDefaultBackground();
        }
        drawRect(0, 0, width, height, 0x66000000); // Added tint for depth
        int pW = Math.min(520, width - 60), pH = Math.min(300, height - 80);
        int pX = (width - pW) / 2, pY = (height - pH) / 2 + 15;
        
        // -- CHASSIS --
        drawGlassRect(pX, pY, pX + pW, pY + pH, 0xEE111111, 0x33444444);
        if (editingState == 0 && bannerLoc != null) {
            renderBanner(pX, pY, pW, pH / 3, bannerLoc);
        }
        
        // -- CONTROLS --
        mc.getTextureManager().bindTexture(ICON_CLOSE); GlStateManager.color(1,1,1,1);
        drawModalRectWithCustomSizedTexture(pX + pW - 20, pY + 8, 0, 0, 12, 12, 12, 12);
        
        if (isOwner) {
            mc.getTextureManager().bindTexture(ICON_SETTINGS);
            boolean hovS = mX >= pX + 8 && mX <= pX + 22 && mY >= pY + 8 && mY <= pY + 22;
            GlStateManager.color(hovS ? 0.3f : 1.0f, 1.0f, 1.0f, 1.0f);
            drawModalRectWithCustomSizedTexture(pX + 8, pY + 8, 0, 0, 14, 14, 14, 14);
        }

        if (editingState == 0 || editingState == 3) {
            if (activeTab == 0) drawEliteProfile(pX, pY, pW, pH, mX, mY);
            else drawEliteAccountManager(pX, pY, pW, pH);
        }

        if (editingState == 1 || editingState == 2) drawEditingPopup(mX, mY);
        super.drawScreen(mX, mY, ticks);
    }

    private void drawEliteProfile(int pX, int pY, int pW, int pH, int mX, int mY) {
        int bH = pH / 3, gap = 5;
        int col1W = (int)(pW * 0.28), col3W = (int)(pW * 0.28);
        int col2W = pW - col1W - col3W - (gap * 2);
        int cY = pY + bH + gap;
        int contentH = pH - bH - gap;

        // 1. IDENTITY BOX (Left)
        drawGlassRect(pX, cY, pX + col1W, pY + pH, 0xDD080808, 0x33FFFFFF);
        drawEliteHeader("PROFILE", pX + 5, cY + 5);
        if (previewEntity != null) {
            // Adjusted Scale and Position (lower down to avoid header overlap)
            int pS = (int)(contentH * 0.32); 
            
            // Fix for "green model" - ensure no leftover color from text
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            
            net.minecraft.client.gui.inventory.GuiInventory.drawEntityOnScreen(pX + col1W/2, pY + pH - 22, pS, (float)(pX + col1W/2) - (pX + col1W/2 + (int)modelYaw), (float)(pY + pH - 30 - pS*1.2f) - (pY + pH - 30 - pS*1.2f + (int)modelPitch), previewEntity);
            
            // Return to GUI state
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
        }
        int elo = 1000; String nm = targetName;
        if (profileData != null && profileData.has("stats")) {
            JsonObject s = profileData.getAsJsonObject("stats"); nm = s.get("player_name").getAsString();
            if (s.has("elo") && !s.get("elo").isJsonNull()) elo = s.get("elo").getAsInt();
        }
        int nmW = fontRendererObj.getStringWidth(nm);
        drawCenteredString(fontRendererObj, nm, pX + col1W/2, pY + pH - 12, 0xFFFFFFFF);
        
        // Flag Slot next to name
        ResourceLocation flagLoc = new ResourceLocation("sceclient/flags/" + currentFlag + ".png");
        mc.getTextureManager().bindTexture(flagLoc); GlStateManager.color(1,1,1,1);
        int fX = pX + col1W/2 + nmW/2 + 4, fY = pY + pH - 14;
        drawModalRectWithCustomSizedTexture(fX, fY, 0, 0, 16, 11, 16, 11);
        if (isOwner && mX >= fX && mX <= fX + 16 && mY >= fY && mY <= fY + 11) drawRect(fX, fY, fX + 16, fY + 11, 0x44FFFFFF);


        // 2. MIDDLE STACK (Bio + Elo)
        int mX_ = pX + col1W + gap;
        int bioH = (int)(contentH * 0.40);
        drawGlassRect(mX_, cY, mX_ + col2W, cY + bioH, 0xDD080808, 0x33FFFFFF);
        drawEliteHeader("BIO", mX_ + 5, cY + 4);
        if (isOwner) {
            boolean rec = System.currentTimeMillis() - lastSaveTime < 2000;
            String sT = rec ? "[SAVED!]" : "[SAVE]"; int sW = fontRendererObj.getStringWidth(sT);
            boolean hov = mX >= mX_ + col2W - sW - 5 && mX <= mX_ + col2W - 5 && mY >= cY + bioH - 12 && mY <= cY + bioH - 2;
            fontRendererObj.drawString(hov ? "\u00a7b" + sT : (rec ? "\u00a7a" + sT : "\u00a73" + sT), mX_ + col2W - sW - 5, cY + bioH - 11, 0xFFFFFFFF);
        }
        beginScissor(mX_, cY + 16, col2W, bioH - 20);
        if (isOwner && bioField != null) { bioField.xPosition = mX_ + 8; bioField.yPosition = cY + 16; bioField.drawTextBox(); }
        else if (profileData != null && profileData.has("cosmetics") && !profileData.getAsJsonObject("cosmetics").get("bio").isJsonNull()) fontRendererObj.drawSplitString(profileData.getAsJsonObject("cosmetics").get("bio").getAsString(), mX_ + 8, cY + 16, col2W - 16, 0xFFAAAAAA);
        endScissor();

        int eloY = cY + bioH + gap;
        drawGlassRect(mX_, eloY, mX_ + col2W, pY + pH, 0xDD080808, 0x33FFFFFF);
        drawEliteHeader("ELO & RANK", mX_ + 5, eloY + 4);
        
        java.util.UUID u = targetUuid.contains("-") ? java.util.UUID.fromString(targetUuid) : java.util.UUID.nameUUIDFromBytes(nm.getBytes());
        ResourceLocation rl = me.ethan.sceclient.utils.RoleManager.INSTANCE.getLogo(u);
        String rN = me.ethan.sceclient.utils.elo.RankTier.getTierByElo(elo).getName();

        // UNIVERSAL CENTERED LAYOUT (Hotfix 8.28)
        int boxH = (pY + pH) - eloY;
        int rS = Math.max(32, Math.min(128, Math.min(height / 8, boxH - 45))); 
        int centerX = mX_ + col2W / 2;
        
        fontRendererObj.drawString("\u00a73ELO: \u00a7b" + elo, mX_ + 10, eloY + 15, 0xFFFFFFFF);
        
        // Re-bind texture AFTER drawing text (important!)
        mc.getTextureManager().bindTexture(rl); GlStateManager.color(1,1,1,1);
        Gui.drawModalRectWithCustomSizedTexture(centerX - rS/2, eloY + 15, 0, 0, rS, rS, rS, rS);
        
        drawCenteredString(fontRendererObj, "\u00a7eRANK: " + rN, centerX, eloY + 15 + rS + 2, 0xFFFFFFFF);

        // 3. ACHIEVEMENTS (Right)
        int aX_ = mX_ + col2W + gap;
        drawGlassRect(aX_, cY, pX + pW, pY + pH, 0xDD080808, 0x33FFFFFF);
        drawEliteHeader("ACHIEVEMENTS", aX_ + 5, cY + 5);
        // Placeholders removed per user request
        drawCenteredString(fontRendererObj, "\u00a77Coming Soon...", aX_ + col3W/2, cY + contentH/2, 0xFF666666);
    }

    private void drawEditingPopup(int mX, int mY) {
        drawRect(0, 0, width, height, 0xCC000000); 
        int pW = Math.min((int)(width * 0.7), 420), pH = Math.min((int)(height * 0.6), 260);
        int pX = (width - pW) / 2, pY = (height - pH) / 2;
        
        drawGlassRect(pX, pY, pX + pW, pY + pH, 0xEE121212, 0x4400E5FF);
        drawCenteredString(fontRendererObj, (editingState == 1 ? "BANNER" : "FLAG") + " SELECT", width/2, pY + 10, 0xFF00E5FF);

        // Popup Close Button
        mc.getTextureManager().bindTexture(ICON_CLOSE); GlStateManager.color(1,1,1,1);
        boolean hovC = mX >= pX + pW - 20 && mX <= pX + pW - 5 && mY >= pY + 5 && mY <= pY + 20;
        if (hovC) GlStateManager.color(1.0f, 0.3f, 0.3f, 1.0f);
        drawModalRectWithCustomSizedTexture(pX + pW - 18, pY + 8, 0, 0, 10, 10, 10, 10);
        
        // Search Bar Logic
        popupSearch.xPosition = pX + 25; popupSearch.yPosition = pY + 28;
        popupSearch.drawTextBox();
        if (popupSearch.getText().isEmpty() && !popupSearch.isFocused()) {
            fontRendererObj.drawString("\u00a78Search...", popupSearch.xPosition + 5, popupSearch.yPosition + 2, 0xFFFFFFFF);
        }
        
        String query = popupSearch.getText().toLowerCase();
        
        if (editingState != 0) {
            int gX = pX+20, gY = pY+45;
            if (editingState == 1) { // Banners
                int iW = pW - 40, iH = (int)(iW / 3.5), gap = 12;
                java.util.List<Integer> matches = new java.util.ArrayList<>();
                for (int i=0; i<banners.length; i++) if (bannerNames[i].toLowerCase().contains(query)) matches.add(i);
                
                maxScroll = Math.max(0, (matches.size() * (iH + gap)) - (pH - 80));
                beginScissor(pX + 5, pY + 45, pW - 10, pH - 65);
                for (int i=0; i<matches.size(); i++) {
                    int idx = matches.get(i);
                    int ix = gX, iy = gY + i*(iH+gap) - scrollAmount;
                    if (!banners[idx].equalsIgnoreCase("None")) {
                        ResourceLocation loc = new ResourceLocation("sceclient/textures/profile/banner/" + banners[idx] + ".jpg");
                        mc.getTextureManager().bindTexture(loc); GlStateManager.color(1,1,1,1);
                        Gui.drawScaledCustomSizeModalRect(ix, iy, 0, 0, 1024, 400, iW, iH, 1024, 400);
                    } else {
                        drawRect(ix, iy, ix + iW, iy + iH, 0x44FFFFFF);
                        drawCenteredString(fontRendererObj, "NONE", ix + iW/2, iy + iH/2 - 4, 0xFFAAAAAA);
                    }
                    if (mX >= ix && mX <= ix+iW && mY >= iy && mY <= iy+iH && mY >= pY+45 && mY <= pY+pH-20) drawRect(ix, iy, ix+iW, iy+iH, 0x44FFFFFF);
                    fontRendererObj.drawStringWithShadow("\u00a7b" + bannerNames[idx], ix + 2, iy + iH - 10, 0xFFFFFFFF);
                }
                endScissor();
            } else if (editingState == 2) { // Flags
                int fW = 24, fH = 16, gap = 8;
                int cols = (pW - 40) / (fW + gap); // DYNAMIC COLS
                java.util.List<Integer> matches = new java.util.ArrayList<>();
                for (int i=0; i<flags.length; i++) {
                    String fullName = me.ethan.sceclient.utils.FlagUtils.getName(flags[i]).toLowerCase();
                    if (flags[i].toLowerCase().contains(query) || fullName.contains(query)) matches.add(i);
                }
                
                int rows = (matches.size() + cols - 1) / cols;
                maxScroll = Math.max(0, (rows * (fH + gap)) - (pH - 80));
                beginScissor(pX + 5, pY + 45, pW - 10, pH - 65);
                String hoverName = null;
                for (int i=0; i<matches.size(); i++) {
                    int idx = matches.size() > 0 ? matches.get(i) : 0;
                    int ix = gX + (i % cols)*(fW + gap), iy = gY + (i / cols)*(fH + gap) - scrollAmount;
                    ResourceLocation loc = new ResourceLocation("sceclient/flags/" + flags[idx] + ".png");
                    mc.getTextureManager().bindTexture(loc); GlStateManager.color(1,1,1,1);
                    drawModalRectWithCustomSizedTexture(ix, iy, 0, 0, fW, fH, fW, fH);
                    if (mX >= ix && mX <= ix+fW && mY >= iy && mY <= iy+fH && mY >= pY+45 && mY <= pY+pH-20) {
                        drawRect(ix, iy, ix+fW, iy+fH, 0x44FFFFFF);
                        hoverName = me.ethan.sceclient.utils.FlagUtils.getName(flags[idx]);
                    }
                }
                endScissor();
                // Flag Tooltip
                if (hoverName != null) {
                    int tw = fontRendererObj.getStringWidth(hoverName) + 6;
                    drawRect(mX + 10, mY - 15, mX + 10 + tw, mY, 0xCC000000);
                    fontRendererObj.drawString(hoverName, mX + 13, mY - 12, 0xFF00E5FF);
                }
            }
        } 
        drawCenteredString(fontRendererObj, "\u00a77Scroll \u2022 ESC to exit", width/2, pY + pH - 11, 0xFF888888);
    }

    private void drawGlassRect(int x1, int y1, int x2, int y2, int col, int brd) {
        drawRect(x1, y1, x2, y2, col);
        drawHorizontalLine(x1, x2, y1, brd); drawHorizontalLine(x1, x2, y2, brd);
        drawVerticalLine(x1, y1, y2, brd); drawVerticalLine(x2, y1, y2, brd);
    }

    private void renderBanner(int x, int y, int w, int h, ResourceLocation loc) {
        mc.getTextureManager().bindTexture(loc); GlStateManager.color(1, 1, 1, 1);
        // Corrected centered-crop: Using a specific source region to avoid stretching
        Gui.drawScaledCustomSizeModalRect(x, y, 0, 0, 1024, 400, w, h, 1024, 512); 
        drawGradientRect(x, y + h - 50, x + w, y + h, 0x00000000, 0xCC111111);
    }

    private void beginScissor(int x, int y, int w, int h) {
        int f = new ScaledResolution(mc).getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x * f, mc.displayHeight - (y + h) * f, w * f, h * f);
    }
    private void endScissor() { GL11.glDisable(GL11.GL_SCISSOR_TEST); }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) { activeTab = 0; editingState = 0; initGui(); }
        else if (button.id == 1) { activeTab = 1; editingState = 0; initGui(); }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (editingState == 3) {
            if (keyCode == 1) { editingState = 0; return; }
            if (keyCode == 28) { // Enter to confirm
                String name = offlineAccountField.getText().trim();
                if (!name.isEmpty()) {
                    AccountStorage.getInstance().addOrUpdateAccount("offline", name, java.util.UUID.randomUUID().toString(), "0", null);
                    editingState = 0;
                }
                return;
            }
            offlineAccountField.textboxKeyTyped(typedChar, keyCode);
            return;
        }

        if (editingState != 0) { 
            if (keyCode == 1) { editingState = 0; popupSearch.setText(""); }
            else if (popupSearch.isFocused()) { 
                popupSearch.textboxKeyTyped(typedChar, keyCode);
                scrollAmount = 0; // Reset scroll on search
            }
            return; 
        }
        if (isOwner && bioField != null && bioField.isFocused()) bioField.textboxKeyTyped(typedChar, keyCode);
        else if (keyCode == 1) mc.displayGuiScreen(parent);
    }

    @Override
    protected void mouseClicked(int mX, int mY, int b) throws IOException {
        super.mouseClicked(mX, mY, b);
        if (editingState == 1 || editingState == 2) { 
            popupSearch.mouseClicked(mX, mY, b);
            handlePopupClick(mX, mY); 
            return; 
        }
        
        int pW = Math.min(520, width - 60), pH = Math.min(300, height - 80);
        int pX = (width - pW) / 2, pY = (height - pH) / 2 + 15;
        int bH = pH / 3, gap = 5;
        int col1W = (int)(pW * 0.28);
        int mX_ = pX + col1W + gap;
        int col2W = pW - col1W - (int)(pW * 0.28) - (gap * 2);
        int bioH = (int)((pH - bH - gap) * 0.40);
        int cY = pY + bH + gap;

        // 0. EXIT Button (Top Right Icon)
        if (mX >= pX + pW - 25 && mX <= pX + pW - 5 && mY >= pY + 5 && mY <= pY + 25) {
            mc.displayGuiScreen(parent);
            return;
        }

        if (isOwner) {
            // SETTINGS Click
            if (mX >= pX + 8 && mX <= pX + 22 && mY >= pY + 8 && mY <= pY + 22) {
                editingState = 1; popupSearch.setText(""); initGui(); return;
            }
        
            if (activeTab == 1) {
                handleAccountClick(mX, mY);
                return;
            }

            // BANNER Click
            if (mX >= pX && mX <= pX + pW && mY >= pY && mY <= pY + bH) {
                editingState = 1; popupSearch.setText(""); scrollAmount = 0;
                return;
            }
            
            // FLAG Click
            int nmW = fontRendererObj.getStringWidth(targetName);
            int fX = pX + col1W/2 + nmW/2 + 4, fY = pY + pH - 14;
            if (mX >= fX && mX <= fX + 16 && mY >= fY && mY <= fY + 11) {
                editingState = 2; scrollAmount = 0;
                return;
            }

            // SAVE Button
            String sT = "[SAVE]"; int sW = fontRendererObj.getStringWidth(sT);
            if (mX >= mX_ + col2W - sW - 5 && mX <= mX_ + col2W - 5 && mY >= cY + bioH - 12 && mY <= cY + bioH - 2) {
                lastSaveTime = System.currentTimeMillis();
                // Use current session ID to ensure it always saves to the active account
                String saveUuid = isOwner ? SupabaseSync.normalizeUuid(mc.getSession().getPlayerID()) : targetUuid;
                new Thread(() -> SupabaseSync.pushProfileUpdate(saveUuid, mc.getSession().getUsername(), bioField.getText(), currentBanner, currentFlag)).start();
            }
            if (bioField != null) bioField.mouseClicked(mX, mY, b);
            
            // 3D Model Drag
            if (mX >= pX && mX <= pX + col1W && mY >= cY && mY <= pY + pH) {
                isDraggingModel = true; dragX = mX; dragY = mY;
            }
        }
    }

    @Override
    protected void mouseClickMove(int mX, int mY, int b, long t) {
        if (isDraggingModel) {
            modelYaw += (mX - dragX);
            modelPitch += (mY - dragY);
            dragX = mX; dragY = mY;
        }
    }

    @Override
    protected void mouseReleased(int mX, int mY, int s) {
        super.mouseReleased(mX, mY, s);
        isDraggingModel = false;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        if (editingState != 0) {
            int wheel = org.lwjgl.input.Mouse.getEventDWheel();
            if (wheel != 0) {
                if (wheel > 0) scrollAmount -= 20;
                else scrollAmount += 20;
                if (scrollAmount < 0) scrollAmount = 0;
                if (scrollAmount > maxScroll) scrollAmount = maxScroll;
            }
        }
    }

    private void handlePopupClick(int mX, int mY) {
        int pW = Math.min((int)(width * 0.7), 420), pH = Math.min((int)(height * 0.6), 260);
        int pX = (width - pW) / 2, pY = (height - pH) / 2;
        int gX = pX+20, gY = pY+45;
        
        String query = popupSearch.getText().toLowerCase();

        if (editingState == 1) { // Banners
            int iW = pW - 40, iH = (int)(iW / 3.5), gap = 12;
            java.util.List<Integer> matches = new java.util.ArrayList<>();
            for (int i=0; i<banners.length; i++) if (bannerNames[i].toLowerCase().contains(query)) matches.add(i);
            
            for (int i=0; i<matches.size(); i++) {
                int idx = matches.get(i);
                int ix = gX, iy = gY + i*(iH+gap) - scrollAmount;
                if (mX >= ix && mX <= ix+iW && mY >= iy && mY <= iy+iH && mY >= pY+45 && mY <= pY+pH-20) {
                    currentBanner = banners[idx]; editingState = 0; popupSearch.setText("");
                    this.bannerLoc = currentBanner.equalsIgnoreCase("None") ? null : new ResourceLocation("sceclient/textures/profile/banner/" + currentBanner + ".jpg");
                }
            }
        } else if (editingState == 2) { // Flags
            int fW = 24, fH = 16, gap = 8;
            int cols = (pW - 40) / (fW + gap); // DYNAMIC COLS
            java.util.List<Integer> matches = new java.util.ArrayList<>();
            for (int i=0; i<flags.length; i++) {
                String fullName = me.ethan.sceclient.utils.FlagUtils.getName(flags[i]).toLowerCase();
                if (flags[i].toLowerCase().contains(query) || fullName.contains(query)) matches.add(i);
            }
            
            for (int i=0; i<matches.size(); i++) {
                int idx = matches.get(i);
                int ix = gX + (i % cols)*(fW + gap), iy = gY + (i / cols)*(fH + gap) - scrollAmount;
                if (mX >= ix && mX <= ix+fW && mY >= iy && mY <= iy+fH && mY >= pY+45 && mY <= pY+pH-20) {
                    currentFlag = flags[idx]; editingState = 0; popupSearch.setText("");
                }
            }
        }
        
        // Close Popup check
        if (mX >= pX + pW - 20 && mX <= pX + pW - 5 && mY >= pY + 5 && mY <= pY + 20) { 
            editingState = 0; popupSearch.setText(""); 
        }
    }

    private void drawEliteHeader(String t, int x, int y) {
        drawRect(x, y, x + 2, y + 10, 0xFF00E5FF);
        fontRendererObj.drawStringWithShadow("\u00a7b" + t, x + 6, y + 1, 0xFFFFFFFF);
    }
    
    private void drawEliteAccountManager(int pX, int pY, int pW, int pH) {
        // ENLARGED PANEL
        int nW = pW + 80, nH = pH + 40;
        int nX = (width - nW) / 2, nY = (height - nH) / 2;

        drawGlassRect(nX, nY, nX + nW, nY + nH, 0xDD080808, 0x33FFFFFF);
        // Position header lower for visual balance
        drawEliteHeader("IDENTITY AUTH MANAGER", nX + 15, nY + 20);

        // CLOSE Panel Button (Slightly further in to avoid clipping)
        boolean closeHov = getMouseX() >= nX + nW - 22 && getMouseX() <= nX + nW - 7 && getMouseY() >= nY + 8 && getMouseY() <= nY + 23;
        mc.getTextureManager().bindTexture(ICON_CLOSE);
        GlStateManager.color(1, 1, 1, closeHov ? 1f : 0.6f);
        drawModalRectWithCustomSizedTexture(nX + nW - 22, nY + 8, 0, 0, 15, 15, 15, 15);

        int mX_ = nX + 30, mY_ = nY + 50;
        int innerW = nW - 60, innerH = nH - 95;

        List<AccountStorage.SavedAccount> accounts = AccountStorage.getInstance().getAccounts();
        int rowH = 35;
        int listY = mY_ + 5;
        
        // 1. Account List
        beginScissor(mX_, listY, innerW, innerH);
        for (int i = 0; i < accounts.size(); i++) {
            AccountStorage.SavedAccount acc = accounts.get(i);
            int ry = listY + (i * rowH) - accountScroll;
            if (ry + rowH < listY || ry > listY + innerH) continue;
            
            boolean active = acc.uuid.equals(SupabaseSync.normalizeUuid(mc.getSession().getPlayerID()));
            boolean hov = getMouseX() >= mX_ && getMouseX() <= mX_ + innerW && getMouseY() >= ry && getMouseY() <= ry + rowH - 4;
            
            drawRect(mX_, ry, mX_ + innerW, ry + rowH - 4, active ? 0x4400E5FF : (hov ? 0x22FFFFFF : 0x11FFFFFF));
            fontRendererObj.drawStringWithShadow(acc.username, mX_ + 10, ry + 12, active ? 0xFF00E5FF : 0xFFFFFFFF);
            fontRendererObj.drawString("\u00a77" + (acc.type.equalsIgnoreCase("microsoft") ? "MICROSOFT" : "OFFLINE"), mX_ + 150, ry + 13, 0xFFAAAAAA);
            
            // ACTION ICONS (EDIT and DELETE)
            if (hov) {
                // DELETE
                boolean delHov = getMouseX() >= mX_ + innerW - 25 && getMouseX() <= mX_ + innerW - 10 && getMouseY() >= ry + 10 && getMouseY() <= ry + 25;
                mc.getTextureManager().bindTexture(ICON_DELETE);
                GlStateManager.color(1, delHov ? 0.3f : 1f, delHov ? 0.3f : 1f, 1);
                drawModalRectWithCustomSizedTexture(mX_ + innerW - 25, ry + 10, 0, 0, 15, 15, 15, 15);
                
                // EDIT
                boolean edHov = getMouseX() >= mX_ + innerW - 45 && getMouseX() <= mX_ + innerW - 30 && getMouseY() >= ry + 10 && getMouseY() <= ry + 25;
                mc.getTextureManager().bindTexture(ICON_EDIT);
                GlStateManager.color(edHov ? 0.3f : 1f, edHov ? 1f : 1f, edHov ? 0.3f : 1f, 1);
                drawModalRectWithCustomSizedTexture(mX_ + innerW - 45, ry + 10, 0, 0, 15, 15, 15, 15);
            }
        }
        endScissor();

        // 2. Control Buttons
        int btnY = nY + nH - 35;
        drawAccountBtn("ADD MICROSOFT", nX + 30, btnY, 130, 20, 0xFF00FF88);
        drawAccountBtn("ADD OFFLINE", nX + 170, btnY, 120, 20, 0xFF00E5FF);

        // Logged-in/MS Status - Positioned better to avoid button overlap
        if (!msAuthStatus.isEmpty()) {
            drawCenteredString(fontRendererObj, "\u00a7bSTATUS: \u00a7f" + msAuthStatus, nX + nW - 90, nY + 30, -1);
        }

        // 4. Overlays (MODALS)
        if (msAuthPolling) {
            drawRect(0, 0, width, height, 0xAA000000);
            drawCenteredString(fontRendererObj, "\u00a7bMICROSOFT AUTH REQUIRED", width/2, height/2 - 50, -1);
            drawCenteredString(fontRendererObj, "\u00a7f1. Go to: \u00a7e" + msVerifyUrl, width/2, height/2 - 20, -1);
            drawCenteredString(fontRendererObj, "\u00a7f2. Enter Code: \u00a76\u00a7l" + msUserCode, width/2, height/2 + 5, -1);
            
            // Interaction Buttons
            int bxW = 100, bxH = 16, bxG = 15;
            int bxX1 = width/2 - bxW - bxG/2, bxY = height/2 + 25;
            drawAccountBtn("COPY CODE", bxX1, bxY, bxW, bxH, 0xFF00FF88);
            drawAccountBtn("OPEN BROWSER", bxX1 + bxW + bxG, bxY, bxW, bxH, 0xFF00E5FF);

            drawCenteredString(fontRendererObj, "\u00a77Waiting for login...", width/2, height/2 + 55, -1);
            if (System.currentTimeMillis() > msAuthExpiry) { msAuthPolling = false; msAuthStatus = "\u00a7cAuth Expired"; }
        }
        
        if (editingState == 3) {
            drawRect(0, 0, width, height, 0xBB000000);
            drawCenteredString(fontRendererObj, "\u00a7bADD OFFLINE IDENTITY", width/2, height/2 - 40, -1);
            drawCenteredString(fontRendererObj, "\u00a77Type your preferred in-game name:", width/2, height/2 - 25, -1);
            offlineAccountField.drawTextBox();
            drawAccountBtn("CONFIRM", width/2 - 40, height/2 + 25, 80, 20, 0xFF00FF88);
            drawCenteredString(fontRendererObj, "\u00a77(Press ESC to cancel)", width/2, height/2 + 55, -1);
        }
    }

    private int getMouseX() { return (int)(org.lwjgl.input.Mouse.getX() * width / mc.displayWidth); }
    private int getMouseY() { return height - (int)(org.lwjgl.input.Mouse.getY() * height / mc.displayHeight) - 1; }

    private void drawAccountBtn(String t, int x, int y, int w, int h, int col) {
        boolean hov = getMouseX() >= x && getMouseX() <= x + w && getMouseY() >= y && getMouseY() <= y + h;
        drawGlassRect(x, y, x + w, y + h, hov ? 0x66FFFFFF : 0x22FFFFFF, col);
        drawCenteredString(fontRendererObj, t, x + w/2, y + 5, -1);
    }

    private void handleAccountClick(int mX, int mY) {
        int pW = Math.min(520, width - 60), pH = Math.min(300, height - 80);
        int nW = pW + 80, nH = pH + 40;
        int nX = (width - nW) / 2, nY = (height - nH) / 2;
        int mX_ = nX + 30, mY_ = nY + 45;
        int innerW = nW - 60, innerH = nH - 95;
        int listY = mY_ + 5, rowH = 35;
        int btnY = nY + nH - 35;

        // CLOSE PANEL Click
        if (mX >= nX + nW - 20 && mX <= nX + nW - 5 && mY >= nY + 5 && mY <= nY + 20) {
            activeTab = 0; return;
        }

        if (msAuthPolling) {
            int bxW = 100, bxH = 16, bxG = 15;
            int bxX1 = width/2 - bxW - bxG/2, bxY = height/2 + 25;
            if (mX >= bxX1 && mX <= bxX1 + bxW && mY >= bxY && mY <= bxY + bxH) {
                setClipboardString(msUserCode);
                msAuthStatus = "\u00a7aCode Copied!";
            } else if (mX >= bxX1 + bxW + bxG && mX <= bxX1 + bxW + bxG + bxW && mY >= bxY && mY <= bxY + bxH) {
                try { java.awt.Desktop.getDesktop().browse(new java.net.URI(msVerifyUrl)); } catch (Exception e) {}
            }
            return;
        }

        if (editingState == 3) {
            offlineAccountField.mouseClicked(mX, mY, 0);
            if (mX >= width/2 - 40 && mX <= width/2 + 40 && mY >= height/2 + 25 && mY <= height/2 + 45) {
                String name = offlineAccountField.getText().trim();
                if (!name.isEmpty()) {
                    String targetId = (editingUuid != null) ? editingUuid : java.util.UUID.randomUUID().toString();
                    AccountStorage.getInstance().addOrUpdateAccount("offline", name, targetId, "0", null);
                    editingState = 0; editingUuid = null;
                }
            }
            return;
        }

        List<AccountStorage.SavedAccount> accounts = AccountStorage.getInstance().getAccounts();

        // 1. Row Clicks
        if (mX >= mX_ && mX <= mX_ + innerW && mY >= listY && mY <= listY + innerH) {
            int idx = accountScroll / rowH + (mY - listY) / rowH;
            if (idx >= 0 && idx < accounts.size()) {
                AccountStorage.SavedAccount acc = accounts.get(idx);
                
                // DELETE ICON
                if (mX >= mX_ + innerW - 25 && mX <= mX_ + innerW - 10) {
                    AccountStorage.getInstance().removeAccount(acc.uuid);
                } 
                // EDIT ICON
                else if (mX >= mX_ + innerW - 45 && mX <= mX_ + innerW - 30) {
                    if (acc.type.equalsIgnoreCase("offline")) {
                        editingState = 3;
                        editingUuid = acc.uuid;
                        offlineAccountField.setText(acc.username);
                    }
                }
                // SWITCH SESSION
                else {
                    msAuthStatus = "\u00a7eSwitching...";
                    me.ethan.sceclient.cosmetics.CosmeticConfig.INSTANCE.saveConfig();
                    if (acc.type.equalsIgnoreCase("microsoft")) {
                        new Thread(() -> {
                            try {
                                MicrosoftAuthService.SessionResult res = MicrosoftAuthService.refreshSession(acc.refreshToken);
                                AccountStorage.applySession(res.session);
                                AccountStorage.getInstance().updateTokens(acc.uuid, res.session.getToken(), res.refreshToken);
                                me.ethan.sceclient.cosmetics.CosmeticConfig.INSTANCE.loadConfig();
                                me.ethan.sceclient.cosmetics.CosmeticManager.INSTANCE.broadcastCosmetics();
                                if (isOwner) {
                                    targetUuid = SupabaseSync.normalizeUuid(res.session.getPlayerID());
                                    targetName = res.session.getUsername();
                                    fetchData(); // Load profile for new account
                                }
                                msAuthStatus = "\u00a7aSuccess!";
                            } catch (Exception e) { e.printStackTrace(); msAuthStatus = "\u00a7cSwitch Failed"; }
                        }).start();
                    } else {
                        AccountStorage.applySession(new Session(acc.username, acc.uuid, "0", "legacy"));
                        me.ethan.sceclient.cosmetics.CosmeticConfig.INSTANCE.loadConfig();
                        me.ethan.sceclient.cosmetics.CosmeticManager.INSTANCE.broadcastCosmetics();
                        if (isOwner) {
                            targetUuid = SupabaseSync.normalizeUuid(acc.uuid);
                            targetName = acc.username;
                            fetchData(); // Load profile for new account
                        }
                        msAuthStatus = "\u00a7bOffline OK";
                    }
                }
            }
        }

        // 2. Add Buttons
        if (mY >= btnY && mY <= btnY + 20) {
            if (mX >= nX + 30 && mX <= nX + 160) startMsAuth();
            if (mX >= nX + 170 && mX <= nX + 290) {
                editingState = 3;
                editingUuid = null;
                offlineAccountField.setText("");
                offlineAccountField.setFocused(true);
            }
        }
    }

    private void startMsAuth() {
        if (msAuthPolling) return;
        msAuthStatus = "\u00a7eConnecting...";
        new Thread(() -> {
            try {
                MicrosoftAuthService.DeviceCodeResult dc = MicrosoftAuthService.requestDeviceCode();
                msUserCode = dc.userCode; msVerifyUrl = dc.verificationUri;
                msAuthExpiry = System.currentTimeMillis() + (dc.expiresIn * 1000L);
                msAuthPolling = true;
                msAuthStatus = "\u00a76Awaiting Code...";
                MicrosoftAuthService.SessionResult res = MicrosoftAuthService.pollAndAuthenticate(dc, null);
                if (res != null) {
                    AccountStorage.applySession(res.session);
                    AccountStorage.getInstance().addOrUpdateAccount("microsoft", res.session.getUsername(), res.session.getPlayerID(), res.session.getToken(), res.refreshToken);
                    me.ethan.sceclient.cosmetics.CosmeticConfig.INSTANCE.loadConfig();
                    me.ethan.sceclient.cosmetics.CosmeticManager.INSTANCE.broadcastCosmetics();
                    if (isOwner) {
                        targetUuid = SupabaseSync.normalizeUuid(res.session.getPlayerID());
                        targetName = res.session.getUsername();
                        fetchData(); // Load profile for new account
                    }
                    msAuthPolling = false;
                    msAuthStatus = "\u00a7aLogged In!";
                }
            } catch (Exception e) { e.printStackTrace(); msAuthPolling = false; msAuthStatus = "\u00a7cAuth Error"; }
        }).start();
    }
}
