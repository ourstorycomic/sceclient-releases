package me.ethan.sceclient.cosmetics.gui;

import me.ethan.sceclient.cosmetics.CosmeticManager;
import me.ethan.sceclient.gui.settings.GuiSceBase;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.gui.GuiScrolling;
import me.ethan.sceclient.utils.Animation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.awt.Color;

public class GuiCosmetics extends GuiSceBase {
    private final Animation[] headerAnims = new Animation[5];
    private final Map<CosmeticManager.Cosmetic, Animation> itemAnims = new ConcurrentHashMap<>();

    public GuiCosmetics(net.minecraft.client.gui.GuiScreen parent) { 
        super(parent); 
        this.currentTab = 3;
        for (int i = 0; i < 5; i++) {
            headerAnims[i] = new Animation(0.0f, 0.2f);
        }
    }
    public GuiCosmetics() { this(null); }

    private boolean[] expanded = {true, false, false, false, false};
    private int lastClickedType = -1;

    @Override
    protected void initContent() {
        int scrollBottom = this.startY + this.windowHeight - this.padding;
        int sbX = this.startX + this.windowWidth - 6;
        this.registerScroll(new Scroll(this.width, this.height, this.contentStartY + 25, scrollBottom, sbX));
    }

    @Override
    protected void drawStatic(int mouseX, int mouseY, float partialTicks) {
        me.ethan.sceclient.Client.titleRenderer2.drawString("COSMETICS", 
                this.contentStartX + 20, this.contentStartY + 5, new Color(200, 200, 200, 255).getRGB());
        me.ethan.sceclient.gui.utils.GuiUtils.drawRect(this.contentStartX + 10, this.contentStartY + 19, this.contentStartX + this.contentWidth - 10, this.contentStartY + 20, new Color(255, 255, 255, 30).getRGB());
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float partialTicks) {
        float deltaTime = 1.0f / Math.max(Minecraft.getDebugFPS(), 1);
        int listWidth = this.contentWidth / 2 - 10;
        int previewWidth = this.contentWidth / 2;
        int listX = this.contentStartX;
        int previewX = this.contentStartX + listWidth + 10;
        
        // --- 1. Draw Player Preview ---
        int prYOffset = 25;
        GLRectUtils.drawRoundedRect(previewX, this.contentStartY + prYOffset, previewX + previewWidth, this.contentStartY + this.contentHeight, 5f, new Color(0, 0, 0, 40).getRGB());
        
        if (this.mc.thePlayer != null) {
            int playerX = previewX + previewWidth / 2;
            int playerY = this.contentStartY + this.contentHeight - 30;
            int scale = Math.min(100, this.contentHeight / 3);
            
            boolean showBack = (lastClickedType == 3) && CosmeticManager.INSTANCE.selectedBackpack != null;
            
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
        
        // --- 2. Draw Accordion List ---
        int sc = (this.scroll != null) ? this.scroll.getAmountScrolled() : 0;
        int startY = this.contentStartY + 25 - sc;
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
            
            List<CosmeticManager.Cosmetic> filteredList = list.stream()
                .filter(c -> searchTxt.isEmpty() || c.name.toLowerCase().contains(searchTxt))
                .collect(Collectors.toList());
            
            if (filteredList.isEmpty() && !searchTxt.isEmpty()) continue;

            CosmeticManager.Cosmetic selected = selecteds[g];
            
            // Header Hover Animation
            boolean hHov = mouseX >= listX && mouseX < listX + listWidth && mouseY >= currY && mouseY < currY + 24;
            headerAnims[g].setTarget(hHov ? 1.0f : 0.0f);
            headerAnims[g].update(deltaTime);
            float hVal = headerAnims[g].getValue();

            if (currY + 24 > this.contentStartY + 25 && currY < this.contentStartY + this.contentHeight) {
                int bgAlpha = (int)(15 + 15 * hVal);
                GLRectUtils.drawRoundedRect(listX, currY, listX + listWidth, currY + 24, 4f, new Color(255, 255, 255, bgAlpha).getRGB());
                this.mc.fontRendererObj.drawStringWithShadow("\u00A7l" + titles[g].toUpperCase(), listX + 8, currY + 8, Color.WHITE.getRGB());
                this.mc.fontRendererObj.drawStringWithShadow(expanded[g] ? "-" : "+", listX + listWidth - 14, currY + 8, Color.CYAN.getRGB());
            }
            currY += 26;
            
            if (expanded[g] || !searchTxt.isEmpty()) {
                for (int i = 0; i < filteredList.size(); i++) {
                    CosmeticManager.Cosmetic c = filteredList.get(i);
                    boolean sHov = mouseX >= listX + 10 && mouseX < listX + listWidth && mouseY >= currY && mouseY < currY + 18;
                    boolean sSel = (c == selected);
                    
                    if (currY + 18 > this.contentStartY + 25 && currY < this.contentStartY + this.contentHeight) {
                        drawCosmeticItem(listX + 10, currY, listWidth - 10, 18, c, sSel, sHov, deltaTime);
                    }
                    currY += 20;
                }
                currY += 5;
            }
        }
        
        if (this.scroll instanceof Scroll) {
            ((Scroll)this.scroll).setTotalContentHeight(currY - startY + 20);
        }
    }
    
    private void drawCosmeticItem(int x, int y, int w, int h, CosmeticManager.Cosmetic c, boolean selected, boolean hovered, float deltaTime) {
        Animation anim = itemAnims.computeIfAbsent(c, k -> new Animation(0.0f, 0.2f));
        anim.setTarget(hovered ? 1.0f : 0.0f);
        anim.update(deltaTime);
        float hVal = anim.getValue();

        if (selected) {
            GLRectUtils.drawRoundedRect(x, y, x + w, y + h, 2f, new Color(0, 190, 210, 80).getRGB());
            GLRectUtils.drawRoundedOutline(x, y, x + w, y + h, 2f, 1f, new Color(0, 230, 255).getRGB());
        } else {
            int bgAlpha = (int)(10 + 30 * hVal);
            GLRectUtils.drawRoundedRect(x, y, x + w, y + h, 2f, new Color(255, 255, 255, bgAlpha).getRGB());
        }
        
        int greyVal = (int)(200 + 55 * hVal);
        int col = selected ? Color.WHITE.getRGB() : (255 << 24) | (greyVal << 16) | (greyVal << 8) | greyVal;
        this.mc.fontRendererObj.drawString(c.name, x + 6, y + 5, col);
    }

    @Override
    protected void mouseClickedContent(int mouseX, int mouseY, int mouseButton) throws IOException {
        int sc = (this.scroll != null) ? this.scroll.getAmountScrolled() : 0;
        int listWidth = this.contentWidth / 2 - 10;
        int listX = this.contentStartX;
        int startY = this.contentStartY + 25 - sc;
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

            if (mouseX >= listX && mouseX < listX + listWidth && mouseY >= currY && mouseY < currY + 24) {
                expanded[g] = !expanded[g];
                return;
            }
            currY += 26;
            
            if (expanded[g] || !searchTxt.isEmpty()) {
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
            me.ethan.sceclient.features.tacticalkill.TacticalKillManager.INSTANCE.updateFromSelection();
        }
        CosmeticManager.INSTANCE.onCosmeticsChanged();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        super.keyTyped(typedChar, keyCode);
        if (this.search != null && this.search.isFocused()) {
            if (this.scroll != null) this.scroll.scrollTo(0, false);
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

        Minecraft mc2 = Minecraft.getMinecraft();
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

    public static class Scroll extends GuiScrolling {
        private final int sbX;
        private int contentH;

        public Scroll(int width, int height, int top, int bottom, int sbX) {
            super(Minecraft.getMinecraft(), width, height, top, bottom, 20);
            this.sbX = sbX;
        }

        public void setTotalContentHeight(int h) { this.contentH = h; }

        @Override public int getContentHeight() { return contentH; }
        @Override public int getScrollBarX() { return sbX; }

        @Override
        public void drawScroll(int i, int j) {
            final int maxScroll = this.func_148135_f();
            if (maxScroll > 0) {
                int trackH = this.bottom - this.top;
                int thumbH = MathHelper.clamp_int(trackH * trackH / this.getContentHeight(), 20, trackH - 4);
                int thumbY = Math.min(Math.max((int) (this.getAmountScrolled() * (trackH - thumbH) / maxScroll) + this.top, this.top), this.bottom - thumbH);
                GLRectUtils.drawRoundedRect(sbX, this.top, sbX + 4, this.bottom, 2f, new Color(255, 255, 255, 30).getRGB());
                GLRectUtils.drawRoundedRect(sbX, thumbY, sbX + 4, thumbY + thumbH, 2f, GuiSceBase.getMainColor(200));
            }
        }

        @Override protected int getSize() { return 0; }
        @Override protected void elementClicked(int p0, boolean p1, int p2, int p3) {}
        @Override protected boolean isSelected(int p0) { return false; }
        @Override protected void drawBackground() {}
        @Override protected void drawSlot(int p0, int p1, int p2, int p3, int p4, int p5) {}
    }
}
