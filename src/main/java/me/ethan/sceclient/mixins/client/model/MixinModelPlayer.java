package me.ethan.sceclient.mixins.client.model;

import me.ethan.sceclient.cosmetics.CosmeticManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses body skin overlay parts (jacket, armwear, legwear) for
 * the local player while a body cosmetic is active.
 * bipedHeadwear (layer 2 hat) is intentionally kept visible at all times.
 *
 * Injecting directly into ModelPlayer.render() is the most reliable approach:
 * it fires at the exact site where overlay renderers would be invoked, so
 * there is no window for any intermediate code to undo the flag.
 */
@Mixin(ModelPlayer.class)
public abstract class MixinModelPlayer extends ModelBiped {

    // ── Shadows for ModelPlayer's overlay renderers ───────────────────────────
    @Shadow public ModelRenderer bipedBodyWear;
    @Shadow public ModelRenderer bipedLeftArmwear;
    @Shadow public ModelRenderer bipedRightArmwear;
    @Shadow public ModelRenderer bipedLeftLegwear;
    @Shadow public ModelRenderer bipedRightLegwear;

    // bipedHeadwear is on ModelBiped — accessible via super field directly

    // ── Inject at HEAD: hide body overlay parts before any part renders ────────
    @Inject(method = "render", at = @At("HEAD"))
    private void onRenderHead(Entity entityIn, float f1, float f2, float f3,
                               float f4, float f5, float scale, CallbackInfo ci) {
        if (entityIn == null) return;
        if (entityIn != Minecraft.getMinecraft().thePlayer) return;

        CosmeticManager cm = CosmeticManager.INSTANCE;
        boolean hasBody = cm.selectedBackpack != null
                || cm.selectedVest != null
                || cm.selectedCloth != null;

        if (hasBody) {
            bipedBodyWear.showModel     = false;
            bipedLeftArmwear.showModel  = false;
            bipedRightArmwear.showModel = false;
            bipedLeftLegwear.showModel  = false;
            bipedRightLegwear.showModel = false;
        }
        // bipedHeadwear (layer 2 hat) is never hidden — always stays visible.
    }

    // ── Inject at RETURN: restore body overlay parts so other render calls are unaffected ──
    @Inject(method = "render", at = @At("RETURN"))
    private void onRenderReturn(Entity entityIn, float f1, float f2, float f3,
                                float f4, float f5, float scale, CallbackInfo ci) {
        if (entityIn == null) return;
        if (entityIn != Minecraft.getMinecraft().thePlayer) return;

        bipedBodyWear.showModel     = true;
        bipedLeftArmwear.showModel  = true;
        bipedRightArmwear.showModel = true;
        bipedLeftLegwear.showModel  = true;
        bipedRightLegwear.showModel = true;
        // bipedHeadwear is never touched — no need to restore it.
    }
}
