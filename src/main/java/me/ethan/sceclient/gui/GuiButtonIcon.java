package me.ethan.sceclient.gui;

import net.minecraft.client.gui.*;
import net.minecraft.util.*;
import net.minecraft.client.*;
import me.ethan.sceclient.*;
import java.awt.*;
import net.minecraft.client.renderer.*;
import me.ethan.sceclient.gui.utils.*;
import me.ethan.sceclient.utils.Animation;

public class GuiButtonIcon extends GuiButton
{
    private final ResourceLocation ICON;
    private final Animation hoverAnimation = new Animation(0.0f, 0.2f);
    
    public GuiButtonIcon(final int buttonId, final int x, final int y, final int width, final int height, final String iconName) {
        super(buttonId, x, y, width, height, "");
        this.ICON = new ResourceLocation("sceclient/icons/" + iconName);
    }
    
    public void drawButton(final Minecraft mc, final int mouseX, final int mouseY) {
        if (this.visible) {
            float deltaTime = 1.0f / Math.max(Minecraft.getDebugFPS(), 1);
            this.hovered = (mouseX >= this.xPosition && mouseY >= this.yPosition && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height);
            
            // Update animation
            hoverAnimation.setTarget(this.enabled && this.hovered ? 1.0f : 0.0f);
            hoverAnimation.update(deltaTime);
            float hVal = hoverAnimation.getValue();

            // Interpolate colors
            Color mainColor = new Color(Client.getMainColor(255));
            int alpha = (int) (150 + (105 * hVal));
            if (!this.enabled) alpha = 100;
            int outlineColor = new Color(mainColor.getRed(), mainColor.getGreen(), mainColor.getBlue(), alpha).getRGB();
            
            int bgColor = this.enabled 
                ? GuiUtils.getIntermediateColor(new Color(0, 0, 0, 100).getRGB(), new Color(30, 30, 30, 100).getRGB(), hVal)
                : new Color(70, 70, 70, 50).getRGB();

            GLRectUtils.drawRoundedOutline(this.xPosition, this.yPosition, this.xPosition + this.width, this.yPosition + this.height, 3.0f, 2.0f, outlineColor);
            GLRectUtils.drawRoundedRect(this.xPosition, this.yPosition, this.xPosition + this.width, this.yPosition + this.height, 3.0f, bgColor);
            
            mc.getTextureManager().bindTexture(this.ICON);
            final int b = 10;
            GlStateManager.enableBlend();
            
            // Apply scale effect
            float scaleEffect = 1.0f + (0.1f * hVal);
            GlStateManager.pushMatrix();
            GlStateManager.translate(this.xPosition + this.width / 2.0f, this.yPosition + this.height / 2.0f, 0);
            GlStateManager.scale(scaleEffect, scaleEffect, 1.0f);
            GlStateManager.translate(-(this.xPosition + this.width / 2.0f), -(this.yPosition + this.height / 2.0f), 0);

            GuiUtils.setGlColor(new Color(0, 0, 0, 75).getRGB());
            GuiUtils.drawScaledCustomSizeModalRect(this.xPosition + (this.width - b) / 2.0f + 0.75f, this.yPosition + (this.height - b) / 2.0f + 0.75f, 0.0f, 0.0f, b, b, b, b, b, b);
            GuiUtils.setGlColor(Client.getMainColor(255));
            GuiUtils.drawScaledCustomSizeModalRect(this.xPosition + (this.width - b) / 2, this.yPosition + (this.height - b) / 2, 0.0f, 0.0f, b, b, b, b, (float)b, (float)b);
            
            GlStateManager.popMatrix();
        }
    }
}
