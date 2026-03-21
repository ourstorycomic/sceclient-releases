package me.ethan.sceclient.mixins.client.gui;

import me.ethan.sceclient.Client;
import me.ethan.sceclient.features.SettingsManager;
import net.minecraft.client.gui.FontRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FontRenderer.class)
public abstract class MixinFontRenderer {

    @Inject(method = "drawString(Ljava/lang/String;FFIZ)I", at = @At("HEAD"), cancellable = true)
    private void onDrawString(String text, float x, float y, int color, boolean dropShadow, CallbackInfoReturnable<Integer> cir) {
        if (Client.ignoreCustomFont) return;
        if (Client.globalRenderer != null && SettingsManager.INSTANCE.improvedFontRenderer.getBoolean()) {
            if (dropShadow) {
                cir.setReturnValue(Client.globalRenderer.drawStringWithShadow(text, x, y, color));
            } else {
                cir.setReturnValue(Client.globalRenderer.drawString(text, x, y, color));
            }
        }
    }

    @Inject(method = "getStringWidth", at = @At("HEAD"), cancellable = true)
    private void onGetStringWidth(String text, CallbackInfoReturnable<Integer> cir) {
        if (Client.ignoreCustomFont) return;
        if (Client.globalRenderer != null && SettingsManager.INSTANCE.improvedFontRenderer.getBoolean()) {
            cir.setReturnValue((int) Client.globalRenderer.getWidth(text));
        }
    }
}
