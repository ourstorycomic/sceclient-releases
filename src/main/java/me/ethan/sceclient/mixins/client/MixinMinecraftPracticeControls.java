package me.ethan.sceclient.mixins.client;

import me.ethan.sceclient.features.modules.PracticeModule;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MixinMinecraftPracticeControls {

    @Inject(method = "rightClickMouse", at = @At("HEAD"), cancellable = true)
    private void onRightClickMouse(CallbackInfo ci) {
        if (PracticeModule.INSTANCE != null && PracticeModule.INSTANCE.isPracticeActive()) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.thePlayer != null) {
                net.minecraft.item.ItemStack held = mc.thePlayer.getHeldItem();
                // If holding a block, let vanilla handle it for maximum responsiveness
                if (held != null && held.getItem() instanceof net.minecraft.item.ItemBlock) {
                    return;
                }
            }
            
            if (PracticeModule.INSTANCE.handlePracticeRightClick()) {
                ci.cancel();
            }
        }
    }
}