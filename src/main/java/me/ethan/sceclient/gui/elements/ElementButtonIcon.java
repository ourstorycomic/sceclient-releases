package me.ethan.sceclient.gui.elements;

import net.minecraft.util.*;
import java.util.function.*;
import net.minecraft.client.renderer.*;
import java.awt.*;
import me.ethan.sceclient.*;
import me.ethan.sceclient.gui.utils.*;
import me.ethan.sceclient.utils.Animation;

public class ElementButtonIcon extends Element
{
    protected final ResourceLocation ICON;
    private final int textureIndex;
    private final Animation backgroundAnim = new Animation(0.0f, 0.2f);
    
    public ElementButtonIcon(final int width, final int height, final String iconLocation, final Consumer<Element> consumer) {
        this(0, 0, width, height, iconLocation, -1, false, consumer);
    }
    
    public ElementButtonIcon(final int x, final int y, final int width, final int height, final String iconLocation, final int textureIndex, final Consumer<Element> consumer) {
        this(x, y, width, height, iconLocation, textureIndex, false, consumer);
    }
    
    public ElementButtonIcon(final int x, final int y, final int width, final int height, final String iconLocation, final int textureIndex, final boolean shouldScissor, final Consumer<Element> consumer) {
        super(x, y, width, height, shouldScissor, consumer);
        this.textureIndex = textureIndex;
        this.ICON = new ResourceLocation("sceclient/" + iconLocation);
    }
    
    @Override
    public void renderElement(final float partialTicks) {
        float deltaTime = 1.0f / Math.max(net.minecraft.client.Minecraft.getDebugFPS(), 1);
        backgroundAnim.setTarget(this.enabled && this.hovered ? 1.0f : 0.0f);
        backgroundAnim.update(deltaTime);
        float hVal = backgroundAnim.getValue();

        this.mc.getTextureManager().bindTexture(this.ICON);
        final int b = 8;
        GlStateManager.enableBlend();
        
        // Shadow icon
        GuiUtils.setGlColor(new Color(0, 0, 0, 75).getRGB());
        GuiUtils.drawScaledCustomSizeModalRect(this.getX() + (this.width - b) / 2.0f + 0.75f, this.getY() + (this.height - b) / 2.0f + 0.75f, 0.0f, 0.0f, b, b, b, b, b, b);
        
        // Main icon color
        int iconCol = this.enabled ? GuiUtils.getIntermediateColor(Color.WHITE.getRGB(), Client.getMainColor(255), hVal) : new Color(120, 120, 120, 255).getRGB();
        GuiUtils.setGlColor(iconCol);
        GuiUtils.drawScaledCustomSizeModalRect(this.getX() + (this.width - b) / 2, this.getY() + (this.height - b) / 2, 0.0f, 0.0f, b, b, b, b, (float)b, (float)b);
    }
    
    @Override
    public void renderBackground(final float partialTicks) {
        float hVal = backgroundAnim.getValue();
        if (hVal > 0.01f && this.enabled) {
            GLRectUtils.drawRoundedRect(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 3.0f, Client.getMainColor((int)(255 * hVal)));
        }
    }
    
    @Override
    public void update() {
    }
}
