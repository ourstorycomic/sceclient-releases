package me.ethan.sceclient.mixins.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.lwjgl.opengl.GL11;

/**
 * Removes the vanilla dirt background and gradients from all lists (GuiSlot).
 * Provides a clean, tactical scrollbar rendering and subtle selection box.
 * Uses glScissor for transparent clipping of list entries.
 */
@Mixin(GuiSlot.class)
public abstract class MixinGuiSlot {
    @Shadow protected Minecraft mc;
    @Shadow protected int width;
    @Shadow protected int height;
    @Shadow protected int left;
    @Shadow protected int right;
    @Shadow protected int top;
    @Shadow protected int bottom;
    @Shadow protected boolean field_178041_q;
    @Shadow protected int mouseX;
    @Shadow protected int mouseY;
    @Shadow protected float amountScrolled;
    @Shadow protected boolean hasListHeader;
    @Shadow protected int slotHeight;
    @Shadow protected int headerPadding;
    @Shadow protected boolean showSelectionBox;

    @Shadow protected abstract void bindAmountScrolled();
    @Shadow public abstract int func_148135_f();
    @Shadow protected abstract void drawListHeader(int p_148129_1_, int p_148129_2_, Tessellator p_148129_3_);
    @Shadow protected abstract void func_148142_b(int p_148142_1_, int p_148142_2_);
    @Shadow public abstract int getListWidth();
    @Shadow protected abstract int getScrollBarX();
    @Shadow protected abstract int getContentHeight();
    @Shadow protected abstract int getSize();
    @Shadow protected abstract void func_178040_a(int p_178040_1_, int p_178040_2_, int p_178040_3_);
    @Shadow protected abstract boolean isSelected(int p_148131_1_);
    @Shadow protected abstract void drawSlot(int p_148126_1_, int p_148126_2_, int p_148126_3_, int p_148126_4_, int mouseXIn, int mouseYIn);

    /**
     * @author Ethan
     * @reason Overwrite drawScreen to remove vanilla shadows and use a custom scrollbar + glScissor.
     */
    @Overwrite
    public void drawScreen(int mouseXIn, int mouseYIn, float p_148128_3_) {
        if (this.field_178041_q) {
            this.mouseX = mouseXIn;
            this.mouseY = mouseYIn;
            
            // Note: We are NOT calling this.drawBackground() to avoid dirt artifacts.
            
            int i = this.getScrollBarX();
            int j = i + 6;
            this.bindAmountScrolled();
            GlStateManager.disableLighting();
            GlStateManager.disableFog();
            Tessellator tessellator = Tessellator.getInstance();
            WorldRenderer worldrenderer = tessellator.getWorldRenderer();
            
            int k = this.left + this.width / 2 - this.getListWidth() / 2 + 2;
            int l = this.top + 4 - (int)this.amountScrolled;

            if (this.hasListHeader) {
                this.drawListHeader(k, l, tessellator);
            }

            // --- Scissor Start ---
            ScaledResolution res = new ScaledResolution(this.mc);
            int scale = res.getScaleFactor();
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            // x, y (bottom-left), width, height
            GL11.glScissor(this.left * scale, (this.mc.displayHeight - this.bottom * scale), (this.right - this.left) * scale, (this.bottom - this.top) * scale);
            
            this.drawSelectionBox(k, l, mouseXIn, mouseYIn);
            
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            // --- Scissor End ---
            
            GlStateManager.disableDepth();
            
            // These are now empty or draw nothing substantial to allow grid visibility.
            this.overlayBackground(0, this.top, 255, 255);
            this.overlayBackground(this.bottom, this.height, 255, 255);
            
            int j1 = this.func_148135_f();
            if (j1 > 0) {
                int k1 = (this.bottom - this.top) * (this.bottom - this.top) / this.getContentHeight();
                k1 = MathHelper.clamp_int(k1, 32, this.bottom - this.top - 8);
                int l1 = (int)this.amountScrolled * (this.bottom - this.top - k1) / j1 + this.top;

                if (l1 < this.top) {
                    l1 = this.top;
                }

                GlStateManager.disableTexture2D();
                worldrenderer.begin(7, DefaultVertexFormats.POSITION_COLOR);
                worldrenderer.pos((double)i, (double)this.bottom, 0.0D).color(0, 0, 0, 100).endVertex();
                worldrenderer.pos((double)j, (double)this.bottom, 0.0D).color(0, 0, 0, 100).endVertex();
                worldrenderer.pos((double)j, (double)this.top, 0.0D).color(0, 0, 0, 100).endVertex();
                worldrenderer.pos((double)i, (double)this.top, 0.0D).color(0, 0, 0, 100).endVertex();
                tessellator.draw();
                
                worldrenderer.begin(7, DefaultVertexFormats.POSITION_COLOR);
                worldrenderer.pos((double)i, (double)(l1 + k1), 0.0D).color(0, 176, 255, 255).endVertex();
                worldrenderer.pos((double)j, (double)(l1 + k1), 0.0D).color(0, 176, 255, 255).endVertex();
                worldrenderer.pos((double)j, (double)l1, 0.0D).color(0, 176, 255, 255).endVertex();
                worldrenderer.pos((double)i, (double)l1, 0.0D).color(0, 176, 255, 255).endVertex();
                tessellator.draw();
                GlStateManager.enableTexture2D();
            }

            this.func_148142_b(mouseXIn, mouseYIn);
            GlStateManager.enableTexture2D();
            GlStateManager.shadeModel(7424);
            GlStateManager.enableAlpha();
            GlStateManager.disableBlend();
        }
    }

    /**
     * @author Ethan
     * @reason Overwrite drawSelectionBox to use Aqua outline.
     */
    @Overwrite
    protected void drawSelectionBox(int p_148120_1_, int p_148120_2_, int mouseXIn, int mouseYIn) {
        int i = this.getSize();
        for (int j = 0; j < i; ++j) {
            int k = p_148120_2_ + j * this.slotHeight + this.headerPadding;
            int l = this.slotHeight - 4;

            if (k > this.bottom || k + l < this.top) {
                this.func_178040_a(j, p_148120_1_, k);
            }

            if (this.showSelectionBox && this.isSelected(j)) {
                int i1 = this.left + (this.width / 2 - this.getListWidth() / 2);
                int j1 = this.left + this.width / 2 + this.getListWidth() / 2;
                
                // Draw 1px Aqua outline
                net.minecraft.client.gui.Gui.drawRect(i1, k - 2, j1, k - 1, 0xFF00B0FF);
                net.minecraft.client.gui.Gui.drawRect(i1, k + l + 1, j1, k + l + 2, 0xFF00B0FF);
                net.minecraft.client.gui.Gui.drawRect(i1 - 1, k - 2, i1, k + l + 2, 0xFF00B0FF);
                net.minecraft.client.gui.Gui.drawRect(j1, k - 2, j1 + 1, k + l + 2, 0xFF00B0FF);
            }

            this.drawSlot(j, p_148120_1_, k, l, mouseXIn, mouseYIn);
        }
    }

    /**
     * @author Ethan
     * @reason Overwrite overlayBackground to be completely transparent.
     */
    @Overwrite
    protected void overlayBackground(int startY, int endY, int startAlpha, int endAlpha) {
        // Draw nothing to allow grid background visibility. 
        // Logic is now handled by glScissor in drawScreen.
    }
}
