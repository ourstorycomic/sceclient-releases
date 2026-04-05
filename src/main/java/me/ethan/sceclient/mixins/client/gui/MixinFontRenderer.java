package me.ethan.sceclient.mixins.client.gui;

import me.ethan.sceclient.Client;
import me.ethan.sceclient.features.SettingsManager;
import net.minecraft.client.gui.FontRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FontRenderer.class)
public abstract class MixinFontRenderer {

    @Shadow public float posX;
    @Shadow public float posY;
    @Shadow private float red;
    @Shadow private float green;
    @Shadow private float blue;
    @Shadow public float alpha;

    @Inject(method = "renderStringAtPos(Ljava/lang/String;Z)V", at = @At("HEAD"), cancellable = true)
    private void onRenderStringAtPos(String text, boolean shadow, CallbackInfo ci) {
        if (Client.ignoreCustomFont || text == null || text.isEmpty()) return;
        
        // --- Legacy Icon & Numeric Fallback ---
        if (text.length() == 1 && text.charAt(0) > 0x2000) return;
        
        boolean allDigits = true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00A7') { i++; continue; }
            if (!Character.isDigit(c)) { allDigits = false; break; }
        }
        if (allDigits) return;

        if (Client.globalRenderer != null && SettingsManager.INSTANCE.improvedFontRenderer.getBoolean()) {
            // Calculate color from individual float fields as textColor is not always reliable in 1.8.9
            int r = (int) (this.red * 255.0f);
            int g = (int) (this.green * 255.0f);
            int b = (int) (this.blue * 255.0f);
            int a = (int) (this.alpha * 255.0f);
            int color = (a << 24) | (r << 16) | (g << 8) | b;
            
            // --- Single-Pass Rendering Strategy ---
            // Antialiased custom fonts look "blurry" or "thick" when drawn twice (once for shadow, once for main).
            // We skip the vanilla shadow pass entirely and let the custom renderer handle it during the main pass.
            if (shadow) {
                // Shadow pass: Do nothing but update cursor position
                this.posX += Client.globalRenderer.getWidth(text);
                ci.cancel();
                return;
            }

            // Main pass: Draw both shadow and main text using the custom renderer's optimized logic
            Client.globalRenderer.drawStringWithShadow(text, this.posX, this.posY, color);
            
            // Update posX to maintain cursor position/MOTD alignment
            this.posX += Client.globalRenderer.getWidth(text);
            ci.cancel();
        }
    }

    @Inject(method = "getStringWidth", at = @At("HEAD"), cancellable = true)
    private void onGetStringWidth(String text, CallbackInfoReturnable<Integer> cir) {
        if (Client.ignoreCustomFont || text == null) return;
        if (Client.globalRenderer != null && SettingsManager.INSTANCE.improvedFontRenderer.getBoolean()) {
            cir.setReturnValue((int) Client.globalRenderer.getWidth(text));
        }
    }
}
