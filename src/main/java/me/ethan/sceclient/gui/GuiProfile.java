package me.ethan.sceclient.gui;

import com.google.gson.JsonObject;
import me.ethan.sceclient.database.SupabaseSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.io.IOException;

public class GuiProfile extends GuiScreen {

    private final GuiScreen parent;
    private final String targetUuid;
    private final boolean isOwner;

    private int activeTab = 0; // 0 = Profile, 1 = Accounts
    private int editingState = 0; // 0 = None, 1 = Banner Grid, 2 = Avatar Grid
    private JsonObject profileData;

    private static final ResourceLocation ICON_CLOSE = new ResourceLocation("sceclient/icons/close.png");

    private net.minecraft.client.gui.GuiTextField bioField;
    private net.minecraft.client.entity.EntityOtherPlayerMP previewEntity;
    private float modelYaw = 0, modelPitch = 0;
    private int dragX, dragY;
    private boolean isDraggingModel = false;
    private ResourceLocation bannerLoc;
    private long lastSaveTime = 0;
    private final String[] banners = {"banner1", "banner2", "banner3", "banner4", "banner5"};
    private final String[] avatars = {"Steve", "Alex", "Classic", "Cyber", "Elite"};

    public GuiProfile(net.minecraft.client.gui.GuiScreen parent, String targetUuid) {
        this.parent = parent;
        this.targetUuid = targetUuid;
        this.isOwner = Minecraft.getMinecraft().getSession().getPlayerID().replace("-", "").equalsIgnoreCase(targetUuid.replace("-", ""));
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int tabW = 90, tabX = (width - (tabW * 2 + 10)) / 2;
        buttonList.add(new GuiButton(0, tabX, 20, tabW, 20, "DASHBOARD"));
        buttonList.add(new GuiButton(1, tabX + tabW + 10, 20, tabW, 20, "ACCOUNTS"));
        
        int pW = Math.min(520, width - 60), pH = Math.min(300, height - 80);
        int pX = (width - pW) / 2, pY = (height - pH) / 2 + 15;
        int bH = pH / 3, avS = (int)(bH * 0.55), pad = 15, colW = (pW - (pad * 5)) / 4;
        int cY = pY + bH + (avS / 2) + 35;

        if (activeTab == 0 && isOwner) {
            bioField = new net.minecraft.client.gui.GuiTextField(100, fontRendererObj, pX + pad + 5, cY + 18, colW - 10, (pY + pH) - (cY + 18) - pad - 5);
            bioField.setEnableBackgroundDrawing(false); bioField.setMaxStringLength(500);
        }
        fetchData();
        initPreviewEntity();
    }

    private void initPreviewEntity() {
        net.minecraft.world.World world = (mc.theWorld != null) ? mc.theWorld : me.ethan.sceclient.utils.MenuWorldHolder.dummy;
        if (world == null) return;
        java.util.UUID uuid = getSafeUuid(targetUuid);
        com.mojang.authlib.GameProfile gp = new com.mojang.authlib.GameProfile(uuid, isOwner ? mc.getSession().getUsername() : "Guest");
        previewEntity = new DummyPlayer(world, gp);
    }
    
    private java.util.UUID getSafeUuid(String str) {
        try { return java.util.UUID.fromString(str); }
        catch (Exception e) { return java.util.UUID.nameUUIDFromBytes(str.getBytes()); }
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
    }

    private void fetchData() {
        new Thread(() -> {
            profileData = SupabaseSync.fetchFullProfile(targetUuid);
            String bId = "banner1";
            if (profileData != null) {
                if (profileData.has("cosmetics")) {
                    JsonObject c = profileData.getAsJsonObject("cosmetics");
                    if (c.has("banner")) bId = c.get("banner").getAsString();
                    if (isOwner && bioField != null && c.has("bio") && !c.get("bio").isJsonNull()) {
                        final String b = c.get("bio").getAsString();
                        mc.addScheduledTask(() -> bioField.setText(b));
                    }
                }
            }
            final String fB = bId;
            mc.addScheduledTask(() -> {
                this.bannerLoc = new ResourceLocation("sceclient/textures/profile/banner/" + fB + ".jpg");
            });
        }, "Profile-Elite-7.0").start();
    }

    @Override
    public void drawScreen(int mX, int mY, float ticks) {
        if (mc.theWorld == null) parent.drawScreen(0, 0, ticks); else drawDefaultBackground();
        drawRect(0, 0, width, height, 0xAA000000); 

        int pW = Math.min(520, width - 60), pH = Math.min(300, height - 80);
        int pX = (width - pW) / 2, pY = (height - pH) / 2 + 15;
        
        // -- CHASSIS --
        drawGlassRect(pX, pY, pX + pW, pY + pH, 0xEE111111, 0x33444444);
        renderBanner(pX, pY, pW, pH / 3, bannerLoc != null ? bannerLoc : new ResourceLocation("sceclient/textures/profile/banner/banner1.jpg"));
        
        // -- CONTROLS --
        mc.getTextureManager().bindTexture(ICON_CLOSE); GlStateManager.color(1,1,1,1);
        drawModalRectWithCustomSizedTexture(pX + pW - 20, pY + 8, 0, 0, 12, 12, 12, 12);

        if (activeTab == 0) drawEliteProfile(pX, pY, pW, pH, mX, mY);
        else drawEliteAccountManager(pX, pY, pW, pH);

        if (editingState != 0) drawEditingPopup(mX, mY);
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
            int pS = (int)(contentH * 0.38);
            net.minecraft.client.gui.inventory.GuiInventory.drawEntityOnScreen(pX + col1W/2, pY + pH - 30, pS, (float)(pX + col1W/2) - (pX + col1W/2 + (int)modelYaw), (float)(pY + pH - 30 - pS*1.5f) - (pY + pH - 30 - pS*1.5f + (int)modelPitch), previewEntity);
        }
        drawCenteredString(fontRendererObj, isOwner ? mc.getSession().getUsername() : "Guest", pX + col1W/2, pY + pH - 15, 0xFFFFFFFF);

        // 2. MIDDLE STACK (Bio + Elo)
        int mX_ = pX + col1W + gap;
        int bioH = (int)(contentH * 0.40);
        drawGlassRect(mX_, cY, mX_ + col2W, cY + bioH, 0xDD080808, 0x33FFFFFF);
        drawEliteHeader("MÔ T\u1ea2", mX_ + 5, cY + 4);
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
        int elo = 1000; String nm = isOwner ? mc.getSession().getUsername() : "Guest";
        if (profileData != null && profileData.has("stats")) {
            JsonObject s = profileData.getAsJsonObject("stats"); nm = s.get("player_name").getAsString();
            if (s.has("elo") && !s.get("elo").isJsonNull()) elo = s.get("elo").getAsInt();
        }
        fontRendererObj.drawString("\u00a73ELO: \u00a7b" + elo, mX_ + 10, eloY + 15, 0xFFFFFFFF);
        ResourceLocation rl = me.ethan.sceclient.utils.RoleManager.INSTANCE.getLogo(java.util.UUID.nameUUIDFromBytes(nm.getBytes()));
        mc.getTextureManager().bindTexture(rl); GlStateManager.color(1,1,1,1);
        int rS = 28; Gui.drawModalRectWithCustomSizedTexture(mX_ + col2W/2 - rS/2, eloY + 22, 0, 0, rS, rS, rS, rS);
        String rN = me.ethan.sceclient.utils.elo.RankTier.getTierByElo(elo).getName();
        drawCenteredString(fontRendererObj, "\u00a7eRANK: " + rN, mX_ + col2W/2, eloY + rS + 25, 0xFFFFFFFF);

        // 3. ACHIEVEMENTS (Right)
        int aX_ = mX_ + col2W + gap;
        drawGlassRect(aX_, cY, pX + pW, pY + pH, 0xDD080808, 0x33FFFFFF);
        drawEliteHeader("ACHIEVEMENTS", aX_ + 5, cY + 5);
        renderEliteGrid(aX_ + 10, cY + 20, col3W - 20);
    }

    private void drawEditingPopup(int mX, int mY) {
        drawRect(0, 0, width, height, 0xCC000000); 
        int pW = 350, pH = 200, pX = (width - pW) / 2, pY = (height - pH) / 2;
        drawGlassRect(pX, pY, pX + pW, pY + pH, 0xEE121212, 0x4400E5FF);
        drawCenteredString(fontRendererObj, (editingState == 1 ? "BANNER" : "AVATAR") + " HUD SELECT", width/2, pY + 15, 0xFF00E5FF);
        
        if (editingState == 1) {
            int gX = pX+25, gY = pY+50, iW = 90, iH = 60, gap = 15;
            for (int i=0; i<banners.length; i++) {
                int ix = gX + (i % 3)*(iW+gap), iy = gY + (i / 3)*(iH+gap);
                ResourceLocation loc = new ResourceLocation("sceclient/textures/profile/banner/" + banners[i] + ".jpg");
                mc.getTextureManager().bindTexture(loc); GlStateManager.color(1,1,1,1);
                Gui.drawScaledCustomSizeModalRect(ix, iy, 0, 0, 1024, 512, iW, iH, 1024, 512);
                if (mX >= ix && mX <= ix+iW && mY >= iy && mY <= iy+iH) drawRect(ix, iy, ix+iW, iy+iH, 0x44FFFFFF);
            }
        } else {
            int aX = pX+25, aY = pY+60, aW = 55, aH = 55, gap = 12;
            for (int i=0; i<avatars.length; i++) {
                int ix = aX + i*(aW+gap), iy = aY;
                ResourceLocation loc = new ResourceLocation("textures/entity/" + (i==1 ? "alex" : "steve") + ".png");
                mc.getTextureManager().bindTexture(loc); GlStateManager.color(1,1,1,1);
                drawModalRectWithCustomSizedTexture(ix, iy, 8.0f, 8.0f, aW, aH, 64.0f, 64.0f);
                if (mX >= ix && mX <= ix+aW && mY >= iy && mY <= iy+aH) drawRect(ix, iy, ix+aW, iy+aH, 0x44FFFFFF);
            }
        }
        drawCenteredString(fontRendererObj, "\u00a77Press ESC to return", width/2, pY + pH - 15, 0xFF888888);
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

    private void renderEliteGrid(int x, int y, int w) {
        int iW = 22, gap = 8, cols = 3;
        for (int i = 0; i < 9; i++) {
            int ix = x + (i % cols) * (iW + gap), iy = y + (i / cols) * (iW + gap);
            drawGlassRect(ix, iy, ix + iW + 4, iy + iW + 4, 0x33FFFFFF, 0x22FFFFFF);
            ItemStack s = (i == 0) ? new ItemStack(Items.diamond_sword) : (i == 1) ? new ItemStack(net.minecraft.init.Blocks.chest) : (i == 2) ? new ItemStack(Items.compass) : (i == 3) ? new ItemStack(Items.diamond) : (i == 4) ? new ItemStack(Items.nether_star) : (i == 5) ? new ItemStack(Items.ender_pearl) : (i == 6) ? new ItemStack(net.minecraft.init.Blocks.netherrack) : (i == 7) ? new ItemStack(Items.cake) : new ItemStack(net.minecraft.init.Items.ender_eye);
            RenderHelper.enableGUIStandardItemLighting();
            mc.getRenderItem().renderItemAndEffectIntoGUI(s, ix + 3, iy + 3);
            RenderHelper.disableStandardItemLighting();
        }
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
        if (button.id == 0) { activeTab = 0; initGui(); }
        else if (button.id == 1) { activeTab = 1; initGui(); }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (editingState != 0) { if (keyCode == 1) editingState = 0; return; }
        if (isOwner && bioField != null && bioField.isFocused()) bioField.textboxKeyTyped(typedChar, keyCode);
        else if (keyCode == 1) mc.displayGuiScreen(parent);
    }

    @Override
    protected void mouseClicked(int mX, int mY, int b) throws IOException {
        super.mouseClicked(mX, mY, b);
        if (editingState != 0) { handlePopupClick(mX, mY); return; }
        
        int pW = Math.min(520, width - 60), pH = Math.min(300, height - 80);
        int pX = (width - pW) / 2, pY = (height - pH) / 2 + 15;
        int bH = pH / 3, gap = 5;
        int col1W = (int)(pW * 0.28);
        int mX_ = pX + col1W + gap;
        int col2W = pW - col1W - (int)(pW * 0.28) - (gap * 2);
        int bioH = (int)((pH - bH - gap) * 0.40);
        int cY = pY + bH + gap;

        if (mX >= pX + pW - 22 && mX <= pX + pW - 5 && mY >= pY + 5 && mY <= pY + 22) mc.displayGuiScreen(parent);
        
        if (isOwner) {
            String sT = "[SAVE]"; int sW = fontRendererObj.getStringWidth(sT);
            if (mX >= mX_ + col2W - sW - 5 && mX <= mX_ + col2W - 5 && mY >= cY + bioH - 12 && mY <= cY + bioH - 2) {
                lastSaveTime = System.currentTimeMillis();
                new Thread(() -> SupabaseSync.pushProfileUpdate(targetUuid, mc.getSession().getUsername(), bioField.getText(), "banner1")).start();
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

    private void handlePopupClick(int mX, int mY) {
        int pW = 350, pH = 200, pX = (width - pW) / 2, pY = (height - pH) / 2;
        if (editingState == 1) {
            int gX = pX+25, gY = pY+50, iW=90, iH=60, gap=15;
            for (int i=0; i<banners.length; i++) {
                int ix = gX + (i%3)*(iW+gap), iy = gY + (i/3)*(iH+gap);
                if (mX >= ix && mX <= ix+iW && mY >= iy && mY <= iy+iH) {
                    final String b = banners[i];
                    new Thread(() -> { SupabaseSync.pushProfileUpdate(targetUuid, mc.getSession().getUsername(), bioField != null ? bioField.getText() : "", b); mc.addScheduledTask(() -> { editingState=0; fetchData(); }); }).start();
                }
            }
        } else {
            int aX = pX+25, aY = pY+60, aW=55, aH=55, gap=12;
            for (int i=0; i<avatars.length; i++) {
                int ix = aX + i*(aW+gap), iy = aY;
                if (mX >= ix && mX <= ix+aW && mY >= iy && mY <= iy+aH) { editingState=0; fetchData(); }
            }
        }
    }

    private void drawEliteHeader(String t, int x, int y) {
        drawRect(x, y, x + 2, y + 10, 0xFF00E5FF);
        fontRendererObj.drawStringWithShadow("\u00a7b" + t, x + 6, y + 1, 0xFFFFFFFF);
    }
    
    private void drawEliteAccountManager(int pX, int pY, int pW, int pH) {
        drawGlassRect(pX + 20, pY + 20, pX + pW - 20, pY + pH - 20, 0xDD111111, 0x33FFFFFF);
        drawCenteredString(fontRendererObj, "ACCOUNT AUTH MANAGER", width / 2, pY + 35, 0xFFFFFFFF);
    }
}
