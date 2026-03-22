package me.ethan.sceclient.gui;

import me.ethan.sceclient.music.MusicManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.MathHelper;

/**
 * A volume slider that matches GuiOptionSlider visually.
 * MixinGuiButton cancels drawButton and calls mouseDragged at the end,
 * so we override mouseDragged to draw the vanilla thumb texture.
 */
public class GuiMusicVolumeSlider extends GuiButton {
    private float sliderValue;
    public boolean dragging;

    public GuiMusicVolumeSlider(int buttonId, int x, int y, int widthIn, int heightIn) {
        super(buttonId, x, y, widthIn, heightIn, "");
        if (MusicManager.get() != null) {
            this.sliderValue = MusicManager.get().getVolume() / 100.0F;
        } else {
            this.sliderValue = 0.5f;
        }
        updateLabel();
    }

    private void updateLabel() {
        this.displayString = "Volume: " + (int)(this.sliderValue * 100) + "%";
    }

    @Override
    protected int getHoverState(boolean mouseOver) {
        return 0; // Suppress GuiButton texture state
    }

    /**
     * Called by MixinGuiButton at the end of the button draw cycle.
     * Draw the vanilla slider thumb here — exactly like GuiOptionSlider.
     */
    @Override
    protected void mouseDragged(Minecraft mc, int mouseX, int mouseY) {
        if (this.visible) {
            if (this.dragging) {
                this.sliderValue = (float)(mouseX - (this.xPosition + 4)) / (float)(this.width - 8);
                this.sliderValue = MathHelper.clamp_float(this.sliderValue, 0.0F, 1.0F);
                int vol = (int)(this.sliderValue * 100);
                if (MusicManager.get() != null) {
                    MusicManager.get().setVolume(vol);
                }
                updateLabel();
            }

            // Draw vanilla slider thumb – widgets.png row 66 (same sprite as FOV / Sensitivity)
            mc.getTextureManager().bindTexture(buttonTextures);
            int theme = me.ethan.sceclient.features.SettingsManager.INSTANCE.mainColor.getColor();
            float r = ((theme >> 16) & 0xFF) / 255.0f;
            float g = ((theme >> 8) & 0xFF) / 255.0f;
            float b = (theme & 0xFF) / 255.0f;
            GlStateManager.color(r, g, b, 1.0F);
            int thumbX = this.xPosition + (int)(this.sliderValue * (float)(this.width - 8));
            this.drawTexturedModalRect(thumbX,     this.yPosition, 0,   66, 4, 20);
            this.drawTexturedModalRect(thumbX + 4, this.yPosition, 196, 66, 4, 20);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    @Override
    public boolean mousePressed(Minecraft mc, int mouseX, int mouseY) {
        if (super.mousePressed(mc, mouseX, mouseY)) {
            this.sliderValue = (float)(mouseX - (this.xPosition + 4)) / (float)(this.width - 8);
            this.sliderValue = MathHelper.clamp_float(this.sliderValue, 0.0F, 1.0F);
            int vol = (int)(this.sliderValue * 100);
            if (MusicManager.get() != null) {
                MusicManager.get().setVolume(vol);
            }
            updateLabel();
            this.dragging = true;
            return true;
        }
        return false;
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY) {
        this.dragging = false;
    }
}
