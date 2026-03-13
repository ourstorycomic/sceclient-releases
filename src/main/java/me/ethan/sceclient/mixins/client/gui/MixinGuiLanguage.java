package me.ethan.sceclient.mixins.client.gui;

import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiLanguage.class)
public abstract class MixinGuiLanguage extends GuiScreen {

    /**
     * GuiLanguage.drawScreen does not call drawDefaultBackground, 
     * causing the screen to not clear and missing our custom tactical background.
     */
    @Inject(method = "drawScreen", at = @At("HEAD"))
    private void onDrawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        this.drawDefaultBackground();
    }
}
