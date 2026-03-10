package me.ethan.sceclient.mixins.client.gui;

import me.ethan.sceclient.Client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(GuiScreen.class)
public abstract class MixinGuiScreen extends Gui {

    @Shadow public Minecraft mc;
    @Shadow public int width;
    @Shadow public int height;

    /**
     * @author ethan
     * @reason Tactical background for all GUIs
     */
    @Overwrite
    public void drawWorldBackground(int tint) {
        if (this.mc.theWorld != null) {
            // In-game: Dark transparent background + Tactical Grid
            this.drawGradientRect(0, 0, this.width, this.height, 0xD0101010, 0xE0101010);
            this.drawTacticalOverlay();
        } else {
            // Main Menu / Out-of-game: Custom Image + Tactical Grid
            this.drawBackground(tint);
        }
    }

    /**
     * @author ethan
     * @reason Tactical background for out-of-game GUIs
     */
    @Overwrite
    public void drawBackground(int tint) {
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        
        try {
            this.mc.getTextureManager().bindTexture(Client.BACKGROUND);
            GlStateManager.color(0.4f, 0.4f, 0.4f, 1.0f);
            Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, this.width, this.height, this.width, this.height);
        } catch (Exception e) {
            this.drawRect(0, 0, this.width, this.height, 0xFF101010);
        }
        
        this.drawTacticalOverlay();
    }

    private void drawTacticalOverlay() {
        long time = Minecraft.getSystemTime();
        float scroll = (time % 3000) / 3000.0f; 
        
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        
        // Grid
        GlStateManager.color(1.0f, 1.0f, 1.0f, 0.05f);
        GL11.glLineWidth(1.0f);
        GL11.glBegin(GL11.GL_LINES);
        
        int gridSize = 40;
        for (int x = 0; x <= this.width; x += gridSize) {
            GL11.glVertex2f(x, 0);
            GL11.glVertex2f(x, this.height);
        }
        for (int y = 0; y <= this.height; y += gridSize) {
            GL11.glVertex2f(0, y);
            GL11.glVertex2f(this.width, y);
        }
        GL11.glEnd();

        // Scanline
        float scanY = this.height * scroll;
        GlStateManager.color(0.0f, 1.0f, 1.0f, 0.1f); // Cyan scanline
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(0, scanY);
        GL11.glVertex2f(this.width, scanY);
        GL11.glVertex2f(this.width, scanY + 2);
        GL11.glVertex2f(0, scanY + 2);
        GL11.glEnd();

        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }
}