package me.ethan.sceclient.mixins.client;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.BowZoomModule;
import net.minecraft.entity.player.InventoryPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents the hotbar slot from changing while Bow Zoom is active.
 *
 * Problem: scroll wheel is read twice —
 *   1. BowZoomModule.tick() (called from EntityRenderer) reads it for zoom-level adjustment.
 *   2. Minecraft.runTick() also reads it and calls InventoryPlayer.changeCurrentItem(),
 *      which silently changes the selected hotbar slot mid-zoom.
 *
 * Fix: cancel changeCurrentItem() entirely while BowZoomModule reports isZooming().
 * This has no side effects because vanilla only calls this from the scroll-wheel handler.
 */
@Mixin(InventoryPlayer.class)
public class MixinInventoryPlayer {

    @Inject(method = "changeCurrentItem", at = @At("HEAD"), cancellable = true, remap = false)
    private void cancelScrollWhenZooming(int direction, CallbackInfo ci) {
        BowZoomModule bz = BowZoomModule.INSTANCE;
        if (bz != null && ModuleConfig.INSTANCE.isEnabled(bz) && bz.isZooming()) {
            ci.cancel();
        }
    }
}
