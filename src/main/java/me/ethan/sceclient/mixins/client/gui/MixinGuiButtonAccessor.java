package me.ethan.sceclient.mixins.client.gui;

import net.minecraft.client.gui.GuiButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiButton.class)
public interface MixinGuiButtonAccessor {
    
    @Accessor("width")
    int getWidth();

    @Accessor("width")
    void setWidth(int width);

    @Accessor("height")
    int getHeight();
}