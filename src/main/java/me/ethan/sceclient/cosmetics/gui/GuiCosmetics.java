package me.ethan.sceclient.cosmetics.gui;

import me.ethan.sceclient.cosmetics.CosmeticManager;
import me.ethan.sceclient.gui.settings.GuiSceBase;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.features.tacticalkill.TacticalKillManager;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.input.Mouse;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;
import java.awt.Color;

public class GuiCosmetics extends GuiSceBase {

    public GuiCosmetics(net.minecraft.client.gui.GuiScreen parent) { 
        super(parent); 
        this.currentTab = 3; // COSMETICS tab
    }
    public GuiCosmetics() { this(null); }

    // Scroll & Accordion state
    private int scrollY = 0;
    private int maxScrollY = 0;
    
    // Group indexes: 0=Clothes, 1=Vests, 2=Masks, 3=Backpacks, 4=Animations
    private boolean[] expanded = {true, false, false, false, false};
    
    // Tracks which element type was clicked last (for determining back view)
    private int lastClickedType = -1; // 3 = backpack (needs back view)

    @Override
    protected void initContent() {
        this.scrollY = 0;
    }

    @Override
    protected void drawStatic(int mouseX, int mouseY, float partialTicks) {
        // Title area consistent with Settings & Modules
        me.ethan.sceclient.Client.titleRenderer2.drawString("COSMETICS", 
                this.contentStartX + 20, this.contentStartY + 5, new Color(200, 200, 200, 255).getRGB());
        me.ethan.sceclient.gui.utils.GuiUtils.drawRect(this.contentStartX + 10, this.contentStartY + 19, this.contentStartX + this.contentWidth - 10, this.contentStartY + 20, new Color(255, 255, 255, 30).getRGB());
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        int listWidth = this.contentWidth / 2 - 10;
        int previewWidth = this.contentWidth / 2;
        int listX = this.contentStartX;
        int previewX = this.contentStartX + listWidth + 10;
        
        // --- 1. Draw Player Preview (Right Side) - Offset by 25px ---
        int prYOffset = 25;
        GLRectUtils.drawRoundedRect(previewX, this.contentStartY + prYOffset, previewX + previewWidth, this.contentStartY + this.contentHeight, 5f, new Color(0, 0, 0, 40).getRGB());
        
        if (this.mc.thePlayer != null) {
            int playerX = previewX + previewWidth / 2;
            int playerY = this.contentStartY + this.contentHeight - 30;
            int scale = Math.min(100, this.contentHeight / 3);
            
            boolean showBack = (lastClickedType == 3) && CosmeticManager.INSTANCE.selectedBackpack != null && CosmeticManager.INSTANCE.selectedBackpack.model != null;
            
            if (showBack) {
                GlStateManager.color(1f, 1f, 1f, 1f);
                drawEntityFromBack(playerX, playerY, scale, this.mc.thePlayer);
            } else {
                GlStateManager.color(1f, 1f, 1f, 1f);
                GuiInventory.drawEntityOnScreen(playerX, playerY, scale, (float) playerX - mouseX, (float) (playerY - scale * 1.5f) - mouseY, this.mc.thePlayer);
                RenderHelper.disableStandardItemLighting();
                GlStateManager.disableRescaleNormal();
                OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
                GlStateManager.disableTexture2D();
                OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            }
        }
        

        // --- 2. Draw Accordion List - Offset by 25px ---
        int startY = this.contentStartY + 25 - this.scrollY;
        int currY = startY;
        
        String[] titles = {"Clothes", "Vests", "Masks", "Backpacks", "Kill Animations"};
        List<?>[] lists = {
            CosmeticManager.INSTANCE.clothes,
            CosmeticManager.INSTANCE.vests,
            CosmeticManager.INSTANCE.masks,
            CosmeticManager.INSTANCE.backpacks,
            CosmeticManager.INSTANCE.animations
        };
        CosmeticManager.Cosmetic[] selecteds = {
            CosmeticManager.INSTANCE.selectedCloth,
            CosmeticManager.INSTANCE.selectedVest,
            CosmeticManager.INSTANCE.selectedMask,
            CosmeticManager.INSTANCE.selectedBackpack,
            CosmeticManager.INSTANCE.selectedAnimation
        };
        
        for (int g = 0; g < 5; g++) {
            final String searchTxt = (this.search != null) ? this.search.getText().toLowerCase() : "";
            
            @SuppressWarnings("unchecked")
            List<CosmeticManager.Cosmetic> list = (List<CosmeticManager.Cosmetic>) lists[g];
            
            // Lọc danh sách theo search
            List<CosmeticManager.Cosmetic> filteredList = list.stream()
                .filter(c -> searchTxt.isEmpty() || c.name.toLowerCase().contains(searchTxt))
                .collect(Collectors.toList());
            
            if (filteredList.isEmpty() && !searchTxt.isEmpty()) continue; // Ẩn group nếu ko có gì khớp

            CosmeticManager.Cosmetic selected = selecteds[g];
            
            // Draw Group Header
            boolean hHov = mouseX >= listX && mouseX < listX + listWidth && mouseY >= currY && mouseY < currY + 24;
            GLRectUtils.drawRoundedRect(listX, currY, listX + listWidth, currY + 24, 4f, hHov ? new Color(255, 255, 255, 30).getRGB() : new Color(255, 255, 255, 15).getRGB());
            this.mc.fontRendererObj.drawStringWithShadow("\u00A7l" + titles[g].toUpperCase(), listX + 8, currY + 8, Color.WHITE.getRGB());
            this.mc.fontRendererObj.drawStringWithShadow(expanded[g] ? "-" : "+", listX + listWidth - 14, currY + 8, Color.CYAN.getRGB());
            currY += 26;
            
            // Draw Items in Group
            if (expanded[g] || !searchTxt.isEmpty()) { // Tự động bung nếu search khớp
                for (int i = 0; i < filteredList.size(); i++) {
                    CosmeticManager.Cosmetic c = filteredList.get(i);
                    boolean sHov = mouseX >= listX + 10 && mouseX < listX + listWidth && mouseY >= currY && mouseY < currY + 18;
                    boolean sSel = (c == selected);
                    drawCosmeticItem(listX + 10, currY, listWidth - 10, 18, c.name, sSel, sHov);
                    currY += 20;
                }
                currY += 5;
            }
        }
        
        // Calculate max scroll
        int totalHeight = currY - startY;
        this.maxScrollY = Math.max(0, totalHeight - (this.contentHeight - 25) + 20);
    }
    
    private void drawCosmeticItem(int x, int y, int w, int h, String name, boolean selected, boolean hovered) {
        if (selected) {
            GLRectUtils.drawRoundedRect(x, y, x + w, y + h, 2f, new Color(0, 190, 210, 80).getRGB());
            GLRectUtils.drawRoundedOutline(x, y, x + w, y + h, 2f, 1f, new Color(0, 230, 255).getRGB());
        } else if (hovered) {
            GLRectUtils.drawRoundedRect(x, y, x + w, y + h, 2f, new Color(255, 255, 255, 40).getRGB());
        } else {
            GLRectUtils.drawRoundedRect(x, y, x + w, y + h, 2f, new Color(255, 255, 255, 10).getRGB());
        }
        this.mc.fontRendererObj.drawString(name, x + 6, y + 5, selected ? Color.WHITE.getRGB() : new Color(200, 200, 200).getRGB());
    }

    @Override
    protected void mouseClickedContent(int mouseX, int mouseY, int mouseButton) throws IOException {
        int listWidth = this.contentWidth / 2 - 10;
        int listX = this.contentStartX;
        
        int startY = this.contentStartY + 25 - this.scrollY;
        int currY = startY;
        
        List<?>[] lists = {
            CosmeticManager.INSTANCE.clothes,
            CosmeticManager.INSTANCE.vests,
            CosmeticManager.INSTANCE.masks,
            CosmeticManager.INSTANCE.backpacks,
            CosmeticManager.INSTANCE.animations
        };
        
        for (int g = 0; g < 5; g++) {
            final String searchTxt = (this.search != null) ? this.search.getText().toLowerCase() : "";
            @SuppressWarnings("unchecked")
            List<CosmeticManager.Cosmetic> list = (List<CosmeticManager.Cosmetic>) lists[g];
            
            List<CosmeticManager.Cosmetic> filteredList = list.stream()
                .filter(c -> searchTxt.isEmpty() || c.name.toLowerCase().contains(searchTxt))
                .collect(Collectors.toList());
            
            if (filteredList.isEmpty() && !searchTxt.isEmpty()) continue;

            // Group Header Click
            if (mouseX >= listX && mouseX < listX + listWidth && mouseY >= currY && mouseY < currY + 24) {
                expanded[g] = !expanded[g];
                return;
            }
            currY += 26;
            
            if (expanded[g] || !searchTxt.isEmpty()) {
                // Click Items
                for (int i = 0; i < filteredList.size(); i++) {
                    if (mouseX >= listX + 10 && mouseX < listX + listWidth && mouseY >= currY && mouseY < currY + 18) {
                        setCosmetic(g, filteredList.get(i));
                        return;
                    }
                    currY += 20;
                }
                currY += 5;
            }
        }
    }
    
    private void setCosmetic(int groupIndex, CosmeticManager.Cosmetic c) {
        lastClickedType = groupIndex;
        if (groupIndex == 0) CosmeticManager.INSTANCE.selectedCloth = c;
        else if (groupIndex == 1) CosmeticManager.INSTANCE.selectedVest = c;
        else if (groupIndex == 2) CosmeticManager.INSTANCE.selectedMask = c;
        else if (groupIndex == 3) CosmeticManager.INSTANCE.selectedBackpack = c;
        else if (groupIndex == 4) {
            CosmeticManager.INSTANCE.selectedAnimation = c;
            // Đồng bộ trực tiếp với System Setting và TacticalKill
            if (me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKillMode != null) {
                me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKillMode.setValue(c.name.contains("Pistol") ? 1 : 0);
            }
            me.ethan.sceclient.features.tacticalkill.TacticalKillManager.INSTANCE.updateFromSelection();
        }
        CosmeticManager.INSTANCE.onCosmeticsChanged();
    }
    
    @Override
    public void handleMouseInput() throws IOException {
        int wheel = Mouse.getEventDWheel();
        super.handleMouseInput();
        if (wheel != 0) {
            int dir = wheel > 0 ? -1 : 1;
            this.scrollY += dir * 15;
            this.scrollY = Math.max(0, Math.min(this.scrollY, this.maxScrollY));
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        super.keyTyped(typedChar, keyCode);
        if (this.search != null && this.search.isFocused()) {
            this.scrollY = 0;
        }
    }

    private static void drawEntityFromBack(int posX, int posY, int scale, EntityLivingBase ent) {
        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) posX, (float) posY, 50.0F);
        GlStateManager.scale((float) (-scale), (float) scale, (float) scale);
        GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);

        float savedRYO  = ent.renderYawOffset;
        float savedRY   = ent.rotationYaw;
        float savedRP   = ent.rotationPitch;
        float savedPRYH = ent.prevRotationYawHead;
        float savedRYH  = ent.rotationYawHead;

        RenderHelper.enableStandardItemLighting();

        ent.renderYawOffset     = 180.0F;
        ent.rotationYaw         = 180.0F;
        ent.rotationPitch       = 0.0F;
        ent.rotationYawHead     = 180.0F;
        ent.prevRotationYawHead = 180.0F;

        net.minecraft.client.Minecraft mc2 = net.minecraft.client.Minecraft.getMinecraft();
        mc2.getRenderManager().setPlayerViewY(180.0F);
        mc2.getRenderManager().setRenderShadow(false);
        mc2.getRenderManager().renderEntityWithPosYaw(ent, 0.0D, 0.0D, 0.0D, 0.0F, 1.0F);
        mc2.getRenderManager().setRenderShadow(true);

        ent.renderYawOffset     = savedRYO;
        ent.rotationYaw         = savedRY;
        ent.rotationPitch       = savedRP;
        ent.prevRotationYawHead = savedPRYH;
        ent.rotationYawHead     = savedRYH;

        GlStateManager.popMatrix();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.disableColorMaterial();
        GlStateManager.enableTexture2D();
    }
}
