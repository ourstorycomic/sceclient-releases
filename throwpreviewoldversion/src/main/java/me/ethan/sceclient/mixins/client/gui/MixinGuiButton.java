package me.ethan.sceclient.mixins.client.gui;

import net.minecraft.client.gui.*;
import org.spongepowered.asm.mixin.*;
import net.minecraft.client.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import me.ethan.sceclient.*;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.gui.utils.*;
import org.spongepowered.asm.mixin.injection.*;
import me.ethan.sceclient.utils.IButtonSize;
import me.ethan.sceclient.utils.IGuiButton;

@Mixin({ GuiButton.class })
public abstract class MixinGuiButton implements IButtonSize, IGuiButton
{
    @Shadow public int xPosition;
    @Shadow public int yPosition;
    @Shadow protected int width;
    @Shadow protected int height;
    @Shadow public boolean visible;
    @Shadow public boolean enabled;
    @Shadow protected boolean hovered;
    @Shadow public String displayString;
    
    @Shadow
    protected abstract int getHoverState(boolean p0);
    
    @Shadow
    protected abstract void mouseDragged(Minecraft mc, int mouseX, int mouseY);
    
    @Inject(method = { "drawButton" }, at = { @At("HEAD") }, cancellable = true)
    public void drawButton(Minecraft mc, int mouseX, int mouseY, CallbackInfo ci) {
        if (this.visible) {
            this.hovered = (mouseX >= this.xPosition && mouseY >= this.yPosition
                        && mouseX < this.xPosition + this.width
                        && mouseY < this.yPosition + this.height);
            
            // Tactical Style Colors
            int bgColor      = this.enabled ? (this.hovered ? 0xCC101010 : 0x80000000) : 0x80000000;
            int outlineColor = this.enabled ? (this.hovered ? 0xFF00B0FF : 0x40FFFFFF) : 0x20FFFFFF;
            int textColor    = this.enabled ? (this.hovered ? 0xFFFFFFFF : 0xFFE0E0E0) : 0xFFA0A0A0;

            // Draw Background & Outline
            GLRectUtils.drawRoundedRect(this.xPosition, this.yPosition,
                this.xPosition + this.width, this.yPosition + this.height, 2.0f, bgColor);
            GLRectUtils.drawRoundedOutline(this.xPosition, this.yPosition,
                this.xPosition + this.width, this.yPosition + this.height, 2.0f, 1.0f, outlineColor);

            // Draw text
            int strWidth = mc.fontRendererObj.getStringWidth(this.displayString);
            mc.fontRendererObj.drawStringWithShadow(this.displayString,
                this.xPosition + (this.width - strWidth) / 2,
                this.yPosition + (this.height - 8) / 2,
                textColor);

            this.mouseDragged(mc, mouseX, mouseY);
        }
        ci.cancel();
    }

    @Override public int getButtonWidth()  { return this.width;  }
    @Override public int getButtonHeight() { return this.height; }
    @Override public void setWidth(int w)  { this.width = w; }
    @Override public int getWidth()        { return this.width;  }
    @Override public int getHeight()       { return this.height; }
}
