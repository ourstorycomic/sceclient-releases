package me.ethan.sceclient.cosmetics.gui;

import me.ethan.sceclient.Client;
import me.ethan.sceclient.cosmetics.CosmeticManager;
import me.ethan.sceclient.gui.GuiTextButton;
import me.ethan.sceclient.gui.settings.SettingsBase;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.utils.IButtonSize;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.input.Mouse;
import java.io.IOException;
import java.util.List;

public class GuiCosmetics extends SettingsBase {

    // No-arg constructor called from SettingsBase toolbar button
    public GuiCosmetics() { super(null); }
    public GuiCosmetics(net.minecraft.client.gui.GuiScreen parent) { super(parent); }

    // Per-column scroll offsets: clothes, vests, backpacks, masks
    private final int[] scrolls = {0, 0, 0, 0};

    private static final String[] COL_LABEL = {"Clothes", "Vests", "Backpacks", "Masks"};
    // Natural-width fractional positions (out of 540 base width)
    private static final double[] COL_FRAC  = { 5.0/540, 100.0/540, 350.0/540, 450.0/540 };
    private static final int ITEM_H   = 18;
    private static final int HEADER_H = 28; // space above item list (title + col labels)
    private static final int FOOTER_H = 5;  // small bottom margin

    // Computed each initGui: absolute column x positions and column button width
    private final int[] colAbsX = new int[4];
    private int colW;
    private int panelLeft, panelTop, panelRight, panelBottom;
    private int playerPreviewX, playerPreviewY, playerPreviewScale;

    /**
     * Tracks which column was last interacted with.
     * -1 = none, 0=clothes, 1=vests, 2=backpacks, 3=masks
     * Back-view is only shown when lastColumn == 2 (backpacks).
     */
    private int lastColumn = -1;

    // ─────────────────────────── Init ───────────────────────────────────────

    @Override
    public void initGui() {
        super.initGui();  // sets up toolbar via SettingsBase

        // Panel content bounds (toolbar occupies the left 18px strip)
        panelLeft   = width  / 2 - getWidth()  / 2 + 18;
        panelRight  = width  / 2 + getWidth()  / 2;
        panelTop    = height / 2 - getHeight() / 2;
        panelBottom = height / 2 + getHeight() / 2;

        int pW = panelRight  - panelLeft;
        int pH = panelBottom - panelTop;
        double f = Math.min(1.0, pW / 540.0);

        for (int c = 0; c < 4; c++)
            colAbsX[c] = panelLeft + (int)(COL_FRAC[c] * pW);

        colW = Math.max(50, (int)(85 * f));

        // Preview: horizontal center of the clear zone, near bottom of panel
        playerPreviewX = panelLeft + (int)(230 * f);
        playerPreviewScale = Math.max(30, (int)(60 * Math.min(f, pH / 220.0)));
        playerPreviewY = panelBottom - 10;

        rebuildButtons();
    }

    private void rebuildButtons() {
        this.buttonList.clear();

        int maxV = maxVisible();
        List<?>[] lists = {
            CosmeticManager.INSTANCE.clothes,
            CosmeticManager.INSTANCE.vests,
            CosmeticManager.INSTANCE.backpacks,
            CosmeticManager.INSTANCE.masks
        };
        int[] baseIds = {100, 200, 300, 400};

        for (int col = 0; col < 4; col++) {
            @SuppressWarnings("unchecked")
            List<CosmeticManager.Cosmetic> list = (List<CosmeticManager.Cosmetic>) lists[col];
            int from   = Math.max(0, scrolls[col]);
            int to     = Math.min(list.size(), from + maxV);
            int startY = panelTop + HEADER_H;
            for (int i = from; i < to; i++) {
                this.buttonList.add(new GuiTextButton(baseIds[col] + i,
                        colAbsX[col], startY + (i - from) * ITEM_H,
                        colW, 15, list.get(i).name));
            }
        }
    }

    private int maxVisible() {
        return Math.max(1, (panelBottom - panelTop - HEADER_H - FOOTER_H) / ITEM_H);
    }

    // ─────────────────────────── Draw ───────────────────────────────────────

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawBackground();  // SettingsBase: draws dim overlay + panel rect

        // Title
        this.drawCenteredString(fontRendererObj, "Cosmetics",
                (panelLeft + panelRight) / 2, panelTop + 5, -1);

        // Column headers — clamp so they never overflow past panel right
        for (int col = 0; col < 4; col++) {
            int lx = Math.min(colAbsX[col], panelRight - fontRendererObj.getStringWidth(COL_LABEL[col]) - 2);
            this.drawString(fontRendererObj, COL_LABEL[col], lx, panelTop + 18, 0xFFAAAAAA);
        }

        drawScrollIndicators();

        // Player preview
        if (mc.thePlayer != null) {
            boolean showBack = (lastColumn == 2)
                    && CosmeticManager.INSTANCE.selectedBackpack != null
                    && CosmeticManager.INSTANCE.selectedBackpack.model != null;
            if (showBack) {
                drawEntityFromBack(playerPreviewX, playerPreviewY, playerPreviewScale, mc.thePlayer);
            } else {
                GuiInventory.drawEntityOnScreen(playerPreviewX, playerPreviewY, playerPreviewScale,
                        (float) playerPreviewX - mouseX,
                        (float) (playerPreviewY - playerPreviewScale * 1.5f) - mouseY,
                        mc.thePlayer);
            }
        }

        super.drawScreen(mouseX, mouseY, partialTicks);  // draws toolbar + buttons

        // Highlights on top of buttons
        highlightSelected(CosmeticManager.INSTANCE.selectedCloth,    100, CosmeticManager.INSTANCE.clothes,   scrolls[0]);
        highlightSelected(CosmeticManager.INSTANCE.selectedVest,     200, CosmeticManager.INSTANCE.vests,     scrolls[1]);
        highlightSelected(CosmeticManager.INSTANCE.selectedBackpack, 300, CosmeticManager.INSTANCE.backpacks, scrolls[2]);
        highlightSelected(CosmeticManager.INSTANCE.selectedMask,     400, CosmeticManager.INSTANCE.masks,     scrolls[3]);
    }

    private void drawScrollIndicators() {
        int maxV   = maxVisible();
        int[] sizes = {
            CosmeticManager.INSTANCE.clothes.size(),
            CosmeticManager.INSTANCE.vests.size(),
            CosmeticManager.INSTANCE.backpacks.size(),
            CosmeticManager.INSTANCE.masks.size()
        };
        for (int col = 0; col < 4; col++) {
            if (sizes[col] <= maxV) continue;
            int ax   = colAbsX[col] + colW + 2;
            int topY = panelTop + HEADER_H;
            int botY = panelTop + HEADER_H + maxV * ITEM_H - 8;
            if (scrolls[col] > 0)
                drawString(fontRendererObj, "^", ax, topY, 0xFFCCCCCC);
            if (scrolls[col] + maxV < sizes[col])
                drawString(fontRendererObj, "v", ax, botY, 0xFFCCCCCC);
        }
    }

    // ──────────────────── Back-view entity render ────────────────────────────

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
        // Restore state that enableColorMaterial() left dirty — prevents toolbar background vanishing
        GlStateManager.disableColorMaterial();
        GlStateManager.enableTexture2D();
    }

    // ─────────────────────────── Highlight ──────────────────────────────────

    private void highlightSelected(CosmeticManager.Cosmetic selected, int baseId,
            List<CosmeticManager.Cosmetic> list, int scroll) {
        if (selected == null && !list.isEmpty()) {
            if      (baseId == 100) CosmeticManager.INSTANCE.selectedCloth     = list.get(0);
            else if (baseId == 200) CosmeticManager.INSTANCE.selectedVest      = list.get(0);
            else if (baseId == 300) CosmeticManager.INSTANCE.selectedBackpack  = list.get(0);
            else if (baseId == 400) CosmeticManager.INSTANCE.selectedMask      = list.get(0);
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) == selected) {
                for (GuiButton btn : this.buttonList) {
                    if (btn.id == baseId + i) {
                        IButtonSize sz = (IButtonSize) btn;
                        GLRectUtils.drawRoundedOutline(
                                btn.xPosition - 2, btn.yPosition - 2,
                                btn.xPosition + sz.getButtonWidth()  + 2,
                                btn.yPosition + sz.getButtonHeight() + 2,
                                2, 1, 0xFF00FF00);
                    }
                }
                break;
            }
        }
    }

    // ─────────────────────────── Input ──────────────────────────────────────

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) return;

        int dir = wheel > 0 ? -1 : 1;
        int mx  = Mouse.getEventX() * width / mc.displayWidth;
        int col = columnAt(mx);
        if (col < 0) return;

        int[] sizes = {
            CosmeticManager.INSTANCE.clothes.size(),
            CosmeticManager.INSTANCE.vests.size(),
            CosmeticManager.INSTANCE.backpacks.size(),
            CosmeticManager.INSTANCE.masks.size()
        };
        int maxV = maxVisible();
        scrolls[col] = Math.max(0, Math.min(scrolls[col] + dir, sizes[col] - maxV));
        rebuildButtons();
    }

    private int columnAt(int screenX) {
        for (int col = 0; col < 4; col++) {
            if (screenX >= colAbsX[col] && screenX <= colAbsX[col] + colW + 12)
                return col;
        }
        return -1;
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id >= 100 && button.id < 200) {
            int i = button.id - 100;
            if (i < CosmeticManager.INSTANCE.clothes.size()) {
                CosmeticManager.INSTANCE.selectedCloth = CosmeticManager.INSTANCE.clothes.get(i);
                lastColumn = 0;
                CosmeticManager.INSTANCE.onCosmeticsChanged();
            }
        } else if (button.id >= 200 && button.id < 300) {
            int i = button.id - 200;
            if (i < CosmeticManager.INSTANCE.vests.size()) {
                CosmeticManager.INSTANCE.selectedVest = CosmeticManager.INSTANCE.vests.get(i);
                lastColumn = 1;
                CosmeticManager.INSTANCE.onCosmeticsChanged();
            }
        } else if (button.id >= 300 && button.id < 400) {
            int i = button.id - 300;
            if (i < CosmeticManager.INSTANCE.backpacks.size()) {
                CosmeticManager.INSTANCE.selectedBackpack = CosmeticManager.INSTANCE.backpacks.get(i);
                lastColumn = 2;
                CosmeticManager.INSTANCE.onCosmeticsChanged();
            }
        } else if (button.id >= 400 && button.id < 500) {
            int i = button.id - 400;
            if (i < CosmeticManager.INSTANCE.masks.size()) {
                CosmeticManager.INSTANCE.selectedMask = CosmeticManager.INSTANCE.masks.get(i);
                lastColumn = 3;
                CosmeticManager.INSTANCE.onCosmeticsChanged();
            }
        }
    }
}
