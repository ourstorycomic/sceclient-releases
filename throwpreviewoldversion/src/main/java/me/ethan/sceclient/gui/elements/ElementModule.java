package me.ethan.sceclient.gui.elements;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.*;
import java.util.function.*;
import java.awt.*;
import me.ethan.sceclient.config.*;
import me.ethan.sceclient.*;
import net.minecraft.client.renderer.*;
import me.ethan.sceclient.gui.utils.*;

public class ElementModule extends Element
{
    private final Module module;
    private float scale;
    private int bgFade;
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
        if (ModuleConfig.INSTANCE.isEnabled(this.module)) {
            GLRectUtils.drawRoundedRect(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 7.0f, Client.getMainColor(30));
            GLRectUtils.drawRoundedOutline(this.getX(), this.getY(), this.getX() + this.width - 1, this.getY() + this.height - 1, 7.0f, 3.0f, new Color(0, 0, 0, 40).getRGB());
        }
        GLRectUtils.drawRoundedOutline(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 7.0f, 3.0f, ModuleConfig.INSTANCE.isEnabled(this.module) ? Client.getMainColor(255 - this.bgFade) : new Color(120, 120, 120, 255 - this.bgFade).getRGB());
        // drawStringScaled handles its own push/translate/scale internally, so do NOT apply
        // GlStateManager.scale() here — doing so shifts the text position toward the origin.
        Client.textRenderer.drawStringScaled(this.module.displayName,
                this.getX() + 35,
                this.getY() + this.height / 2.0f - 1.0f,
                ModuleConfig.INSTANCE.isEnabled(this.module) ? Client.getMainColor(255) : this.disabledColor,
                this.scale);
        GuiUtils.drawRect(this.getX() + 30, this.getY() + 5, this.getX() + 31, this.getY() + this.height - 5, ModuleConfig.INSTANCE.isEnabled(this.module) ? Client.getMainColor(255) : this.disabledColor);
        if (this.module.hasIcon()) {
            GlStateManager.pushMatrix();
            this.mc.getTextureManager().bindTexture(this.module.getIcon());
            final int b = (this.module.getTextureIndex() != -1) ? this.module.getTextureIndex() : 24;
            GlStateManager.enableBlend();
            // center icon vertically based on actual box height
            float iconY = this.getY() + (this.height - b) / 2.0f;
            GuiUtils.setGlColor(new Color(0, 0, 0, 75).getRGB());
            GuiUtils.drawModalRectWithCustomSizedTexture(this.getX() + 5 + (24 - b) / 2 + 0.75f, iconY + 0.75f, 0.0f, 0.0f, b, b, b, b);
            GuiUtils.setGlColor(ModuleConfig.INSTANCE.isEnabled(this.module) ? Client.getMainColor(255) : this.disabledColor);
            GuiUtils.drawModalRectWithCustomSizedTexture(this.getX() + 5 + (24 - b) / 2, iconY, 0.0f, 0.0f, b, b, b, b);
            GlStateManager.popMatrix();
        }
    }
    
    @Override
    public void renderBackground(final float partialTicks) {
        GLRectUtils.drawRoundedRect(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 7.0f, new Color(0, 0, 0, this.bgFade).getRGB());
    }
    
    @Override
    public void update() {
        if (this.hovered && this.bgFade + 5 <= 70) {
            this.bgFade += 5;
        }
        else if (!this.hovered && this.bgFade - 5 >= 0) {
            this.bgFade -= 5;
        }
    }
    
    private float rescale(final float scale) {
        // ensure scaled text does not exceed available width minus padding
        float textW = Client.textRenderer.getWidth(this.module.displayName);
        float available = this.width - 37;
        if (textW * scale > available && scale > 0.1f) {
            return this.rescale(scale - 0.05f);
        }
        return scale;
    }
}
