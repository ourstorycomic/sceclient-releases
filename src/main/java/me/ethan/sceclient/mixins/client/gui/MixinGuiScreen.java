package me.ethan.sceclient.mixins.client.gui;

import me.ethan.sceclient.gui.utils.TacticalBackgroundHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Replaces vanilla dirt background on ALL GuiScreens with the
 * same tactical background used by GuiTacticalMainMenu.
 */
@Mixin(GuiScreen.class)
public abstract class MixinGuiScreen extends Gui {

    @Shadow public Minecraft mc;
    @Shadow public int width;
    @Shadow public int height;

    /**
     * @author ethan
     * @reason Consistent tactical background for all GUIs
     */
    @Overwrite
    public void drawWorldBackground(int tint) {
        if (this.mc.theWorld != null) {
            this.drawGradientRect(0, 0, this.width, this.height, 0xD0101010, 0xE0101010);
        } else {
            this.drawBackground(tint);
        }
    }

    /**
     * @author ethan
     * @reason Replace dirt with Client.BACKGROUND + tactical overlay
     */
    @Overwrite
    public void drawBackground(int tint) {
        TacticalBackgroundHelper.drawBackground(this.mc, this.width, this.height);
    }
}