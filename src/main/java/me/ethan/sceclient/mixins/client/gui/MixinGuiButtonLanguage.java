package me.ethan.sceclient.mixins.client.gui;

import net.minecraft.client.gui.*;
import net.minecraft.util.*;
import net.minecraft.client.*;
import me.ethan.sceclient.*;

import java.awt.*;

import me.ethan.sceclient.gui.utils.*;
import net.minecraft.client.renderer.*;
import org.spongepowered.asm.mixin.*;

@Mixin(GuiButtonLanguage.class)
public abstract class MixinGuiButtonLanguage extends GuiButton {
    private final ResourceLocation language = new ResourceLocation("sceclient/icons/language.png");

    public MixinGuiButtonLanguage(int buttonId, int x, int y, String buttonText) {
        super(buttonId, x, y, buttonText);
    }

    /**
     * @author ethan the Clown
     */
    @Overwrite
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (this.visible) {
            this.hovered = (mouseX >= this.xPosition && mouseY >= this.yPosition && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height);
            mc.getTextureManager().bindTexture(this.language);
            GuiUtils.setGlColor(Client.getMainColor(255));
            GlStateManager.enableBlend();
            int b = 12;
            GuiUtils.drawModalRectWithCustomSizedTexture(this.xPosition + b / 3f, this.yPosition + b / 3f - 0.5f, 0.0f, 0.0f, b, b, b, b);
        }
    }
}
