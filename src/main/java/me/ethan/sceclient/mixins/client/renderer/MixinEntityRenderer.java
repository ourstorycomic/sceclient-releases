package me.ethan.sceclient.mixins.client.renderer;

import net.minecraft.client.renderer.*;
import net.minecraft.client.*;
import org.spongepowered.asm.mixin.*;
import me.ethan.sceclient.config.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import me.ethan.sceclient.features.modules.*;
import net.minecraft.util.*;
import net.minecraft.entity.*;
import me.ethan.sceclient.features.tacticalkill.KillAnimationHandler;
import org.spongepowered.asm.mixin.injection.*;
import net.minecraft.item.*;
import net.minecraft.potion.*;
import net.minecraft.src.Config;
@Mixin({EntityRenderer.class})
public abstract class MixinEntityRenderer {
    @Shadow
    private Minecraft mc;

    @ModifyVariable(method = "isDrawBlockOutline", at = @At(value = "STORE", ordinal = 2))
    private boolean isDrawBlockOutline(boolean flag) {
        return flag || (ModuleConfig.INSTANCE.isEnabled(BlockOverlayModule.INSTANCE) && BlockOverlayModule.INSTANCE.persistent.getBoolean());
    }

    @Inject(method = "renderHand", at = @At("TAIL"), remap = false)
    private void renderHand(float partialTicks, int xOffset, CallbackInfo ci) {
        if (this.mc.thePlayer != null && OldAnimationsModule.INSTANCE.build.getBoolean()) {
            if (this.mc.thePlayer.getItemInUseCount() != 0 && this.mc.gameSettings.keyBindAttack.isKeyDown() && this.mc.gameSettings.keyBindUseItem.isKeyDown() && this.mc.objectMouseOver != null && this.mc.objectMouseOver.typeOfHit.equals(MovingObjectPosition.MovingObjectType.BLOCK)) {
                this.swingItem(this.mc.thePlayer);
            }
            if (this.mc.gameSettings.keyBindAttack.isKeyDown() && this.mc.gameSettings.keyBindUseItem.isKeyDown() && this.mc.objectMouseOver != null && this.mc.objectMouseOver.typeOfHit.equals(MovingObjectPosition.MovingObjectType.BLOCK)) {
                // Removed MixinPlayerControllerMP reference
            }
        }
    }

    private void swingItem(EntityLivingBase entity) {
        ItemStack stack = entity.getHeldItem();
        if (stack != null && stack.getItem() != null && (!entity.isSwingInProgress || entity.swingProgressInt >= this.getArmSwingAnimationEnd(entity) / 2 || entity.swingProgressInt < 0)) {
            entity.swingProgressInt = -1;
            entity.isSwingInProgress = true;
        }
    }

    private int getArmSwingAnimationEnd(EntityLivingBase e) {
        return e.isPotionActive(Potion.digSpeed) ? (6 - (1 + e.getActivePotionEffect(Potion.digSpeed).getAmplifier())) : (e.isPotionActive(Potion.digSlowdown) ? (6 + (1 + e.getActivePotionEffect(Potion.digSlowdown).getAmplifier()) * 2) : 6);
    }

    /**
     * Trail rendering + PerspectiveModule tick + ThrowPreview arc.
     * remap=false required — no refmap is generated in this project.
     */
    @Inject(method = "renderWorldPass", at = @At("RETURN"), remap = false)
    private void onRenderWorldPass(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        if (PerspectiveModule.INSTANCE != null && this.mc.thePlayer != null) {
            PerspectiveModule.INSTANCE.onTick();
        }
        if (LeanModule.INSTANCE != null && this.mc.thePlayer != null) {
            LeanModule.INSTANCE.onTick(partialTicks);
        }
        // crosshair no longer has a tick handler
        if (this.mc.theWorld == null) {
            if (ProjectileTrailModule.INSTANCE != null) ProjectileTrailModule.INSTANCE.onWorldUnload();
            if (EntityMarkerModule.INSTANCE    != null) EntityMarkerModule.INSTANCE.onWorldUnload();
            if (TeamHealthModule.INSTANCE      != null) TeamHealthModule.onWorldUnload();
            return;
        }
        if (ProjectileTrailModule.INSTANCE != null) {
            ProjectileTrailModule.INSTANCE.onRenderWorld(this.mc.theWorld, partialTicks);
        }
        if (ThrowPreviewModule.INSTANCE != null) {
            ThrowPreviewModule.INSTANCE.onRenderWorld(partialTicks);
        }
        if (EntityMarkerModule.INSTANCE != null) {
            EntityMarkerModule.INSTANCE.onRenderWorld(partialTicks);
        }

        // Tactical kill animation render tick for smooth interpolation
        KillAnimationHandler.INSTANCE.onRenderTick(partialTicks);
    }

    /**
     * Lean: apply camera roll (Z-axis rotation) BEFORE vanilla pitch/yaw so the
     * tilt happens in the initial camera frame and produces a true sideways lean.
     * At HEAD the matrix is still identity, so rotate(roll,0,0,1) = screen tilt.
     */
    @Inject(method = "orientCamera", at = @At("HEAD"), remap = false)
    private void leanCameraRoll(float partialTicks, CallbackInfo ci) {
        if (LeanModule.INSTANCE == null) return;
        float roll = LeanModule.INSTANCE.getRoll(partialTicks);
        if (Math.abs(roll) > 0.01f) {
            GlStateManager.rotate(roll, 0f, 0f, 1f);
        }
    }

    /**
     * Zoom tick — called once per frame at the very start of renderWorldPass,
     * before any getFOVModifier calls happen. This guarantees the lerp runs
     * exactly once per frame regardless of how many FOV queries occur.
     */
    @Inject(method = "renderWorldPass", at = @At("HEAD"), remap = false)
    private void onZoomTick(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        if (BowZoomModule.INSTANCE != null && this.mc.thePlayer != null) {
            BowZoomModule.INSTANCE.tick(partialTicks);
        }
    }

    /**
     * Cancel getFOVModifier entirely when our module is zooming.
     * This runs BEFORE OptiFine's code, so it never sets Config.zoomMode,
     * displayListEntitiesDirty, or smoothCamera — the trigge of the 1-frame jitter.
     */
    @Inject(method = "getFOVModifier", at = @At("HEAD"), cancellable = true, remap = false)
    private void zoomFovHead(float partialTicks, boolean useFOVSetting,
                             CallbackInfoReturnable<Float> cir) {
        if (BowZoomModule.INSTANCE == null || !BowZoomModule.INSTANCE.isZooming()) return;
        // When no scroll zoom has been applied yet (currentFovMult ≈ 1.0), let vanilla
        // run its own bow-charge FOV so the initial zoom matches default Minecraft behaviour.
        // The RETURN hook (modifyFov) will not touch it since mult ≈ 1.0.
        if (BowZoomModule.INSTANCE.currentFovMult >= 0.999f) return;
        // Clean up in case OptiFine's zoom had been activated previously (e.g. key conflict).
        if (Config.zoomMode) {
            Config.zoomMode = false;
            mc.gameSettings.smoothCamera = Config.zoomSmoothCamera;
        }
        // Use fovSetting as the base for world render; 70 for hand/other passes.
        float base = useFOVSetting ? mc.gameSettings.fovSetting : 70.0f;
        cir.setReturnValue(base * BowZoomModule.INSTANCE.currentFovMult);
        cir.cancel();
    }

    /**
     * When zoom key is released, currentFovMult lerps back to 1.0 over several frames.
     * Apply that factor here. Only fires when zoomFovHead did NOT cancel (isZooming=false).
     * Skip if OptiFine's own zoom is active to avoid double-applying FOV changes.
     */
    @Inject(method = "getFOVModifier", at = @At("RETURN"), cancellable = true, remap = false)
    private void modifyFov(float partialTicks, boolean useFOVSetting,
                           CallbackInfoReturnable<Float> cir) {
        if (BowZoomModule.INSTANCE == null || Config.zoomMode) return;
        float mult = BowZoomModule.INSTANCE.currentFovMult;
        if (Math.abs(mult - 1.0f) > 0.001f) {
            cir.setReturnValue(cir.getReturnValue() * mult);
        }
    }
}
