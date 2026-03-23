package me.ethan.sceclient.gui.elements;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.*;
import java.util.function.*;
import java.awt.*;
import me.ethan.sceclient.config.*;
import me.ethan.sceclient.*;
import net.minecraft.client.renderer.*;
import me.ethan.sceclient.gui.utils.*;
import me.ethan.sceclient.utils.Animation;

public class ElementModule extends Element
{
    private final Module module;
    private float scale;
    private final Animation hoverAnim = new Animation(0.0f, 0.2f);
    private final int disabledColor;
    
    public ElementModule(final int x, final int y, final int width, final int height, final Module module, final Consumer<Element> consumer) {
        super(x, y, width, height, true, consumer);
        this.disabledColor = new Color(120, 120, 120, 255).getRGB();
        this.module = module;
    }
    
    @Override
    public void init() {
        this.scale = this.rescale(1.0f);
    }
    
    @Override
    public void renderElement(final float partialTicks) {
        float deltaTime = 1.0f / Math.max(net.minecraft.client.Minecraft.getDebugFPS(), 1);
        hoverAnim.setTarget(this.enabled && this.hovered ? 1.0f : 0.0f);
        hoverAnim.update(deltaTime);
        float hVal = hoverAnim.getValue();

        boolean enabled = ModuleConfig.INSTANCE.isEnabled(this.module);
        
        if (enabled) {
            GLRectUtils.drawRoundedRect(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 7.0f, Client.getMainColor(30));
            GLRectUtils.drawRoundedOutline(this.getX(), this.getY(), this.getX() + this.width - 1, this.getY() + this.height - 1, 7.0f, 3.0f, new Color(0, 0, 0, 40).getRGB());
        }
        
        int outlineAlpha = (int)(255 - 70 * hVal);
        int baseCol = enabled ? Client.getMainColor(outlineAlpha) : new Color(120, 120, 120, outlineAlpha).getRGB();
        GLRectUtils.drawRoundedOutline(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 7.0f, 3.0f, baseCol);

        Client.textRenderer.drawStringScaled(this.module.displayName,
                this.getX() + 35,
                this.getY() + this.height / 2.0f - 1.0f,
                enabled ? Client.getMainColor(255) : this.disabledColor,
                this.scale);
        
        GuiUtils.drawRect(this.getX() + 30, this.getY() + 5, this.getX() + 31, this.getY() + this.height - 5, enabled ? Client.getMainColor(255) : this.disabledColor);
        
        if (this.module.hasIcon()) {
            GlStateManager.pushMatrix();
            this.mc.getTextureManager().bindTexture(this.module.getIcon());
            final int b = (this.module.getTextureIndex() != -1) ? this.module.getTextureIndex() : 24;
            GlStateManager.enableBlend();
            float iconY = this.getY() + (this.height - b) / 2.0f;
            GuiUtils.setGlColor(new Color(0, 0, 0, 75).getRGB());
            GuiUtils.drawModalRectWithCustomSizedTexture(this.getX() + 5 + (24 - b) / 2 + 0.75f, iconY + 0.75f, 0.0f, 0.0f, b, b, b, b);
            GuiUtils.setGlColor(enabled ? Client.getMainColor(255) : this.disabledColor);
            GuiUtils.drawModalRectWithCustomSizedTexture(this.getX() + 5 + (24 - b) / 2, iconY, 0.0f, 0.0f, b, b, b, b);
            GlStateManager.popMatrix();
        }
    }
    
    @Override
    public void renderBackground(final float partialTicks) {
        float hVal = hoverAnim.getValue();
        if (hVal > 0.01f && this.enabled) {
            GLRectUtils.drawRoundedRect(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 7.0f, new Color(0, 0, 0, (int)(70 * hVal)).getRGB());
        }
    }
    
    @Override
    public void update() {
    }
    
    private float rescale(final float scale) {
        float textW = Client.textRenderer.getWidth(this.module.displayName);
        float available = this.width - 37;
        if (textW * scale > available && scale > 0.1f) {
            return this.rescale(scale - 0.05f);
        }
        return scale;
    }
}
