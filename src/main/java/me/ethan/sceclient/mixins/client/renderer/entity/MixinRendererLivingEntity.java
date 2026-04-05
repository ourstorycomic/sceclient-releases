package me.ethan.sceclient.mixins.client.renderer.entity;

import net.minecraft.client.renderer.entity.*;
import net.minecraft.entity.EntityLivingBase;
import me.ethan.sceclient.config.*;
import me.ethan.sceclient.features.modules.*;
import me.ethan.sceclient.features.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import me.ethan.sceclient.gui.utils.*;
import me.ethan.sceclient.features.modules.PracticeModule;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import me.ethan.sceclient.features.SettingsManager;

@Mixin({ RendererLivingEntity.class })
public class MixinRendererLivingEntity
{
    @ModifyArg(method = { "renderLayers" }, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/RendererLivingEntity;setBrightness(Lnet/minecraft/entity/EntityLivingBase;FZ)Z"))
    private boolean combineTextures(final boolean shouldCombine) {
        return (ModuleConfig.INSTANCE.isEnabled(OldAnimationsModule.INSTANCE) && OldAnimationsModule.INSTANCE.damage.getBoolean()) || shouldCombine;
    }

    @ModifyArg(method = { "setBrightness" }, at = @At(value = "INVOKE", target = "Ljava/nio/FloatBuffer;put(F)Ljava/nio/FloatBuffer;", ordinal = 0))
    private float setRed(final float redIn) {
        float red = (ModuleConfig.INSTANCE.isEnabled(OldAnimationsModule.INSTANCE) && OldAnimationsModule.INSTANCE.damage.getBoolean()) ? 0.7f : redIn;
        red = (ModuleConfig.INSTANCE.isEnabled(OldAnimationsModule.INSTANCE) ? ((OldAnimationsModule.INSTANCE.hitColor.getColor() >> 16 & 0xFF) / 255.0f) : red);
        return red;
    }

    @ModifyArg(method = { "setBrightness" }, at = @At(value = "INVOKE", target = "Ljava/nio/FloatBuffer;put(F)Ljava/nio/FloatBuffer;", ordinal = 1))
    private float setGreen(final float greenIn) {
        return ModuleConfig.INSTANCE.isEnabled(OldAnimationsModule.INSTANCE) ? GuiUtils.rgbToGl(OldAnimationsModule.INSTANCE.hitColor.getColor() >> 8 & 0xFF) : greenIn;
    }

    @ModifyArg(method = { "setBrightness" }, at = @At(value = "INVOKE", target = "Ljava/nio/FloatBuffer;put(F)Ljava/nio/FloatBuffer;", ordinal = 2))
    private float setBlue(final float blueIn) {
        return ModuleConfig.INSTANCE.isEnabled(OldAnimationsModule.INSTANCE) ? GuiUtils.rgbToGl(OldAnimationsModule.INSTANCE.hitColor.getColor() & 0xFF) : blueIn;
    }

    @ModifyArg(method = { "setBrightness" }, at = @At(value = "INVOKE", target = "Ljava/nio/FloatBuffer;put(F)Ljava/nio/FloatBuffer;", ordinal = 3))
    private float setAlpha(final float alphaIn) {
        return ModuleConfig.INSTANCE.isEnabled(OldAnimationsModule.INSTANCE) ? GuiUtils.rgbToGl(OldAnimationsModule.INSTANCE.hitColor.getColor() >> 24 & 0xFF) : alphaIn;
    }
    @Inject(method = "doRender", at = @At("HEAD"), cancellable = true)
    private void hidePlayersOnPractice(EntityLivingBase entity, double x, double y, double z, float entityYaw, float partialTicks, CallbackInfo ci) {
        if (PracticeModule.INSTANCE != null && PracticeModule.INSTANCE.shouldHideRealPlayers()) {
            if (entity instanceof EntityPlayer && !(entity instanceof EntityPlayerSP)) {
                if (!PracticeModule.INSTANCE.isPracticeNPC(entity.getEntityId())) {
                    ci.cancel();
                }
            }
        }
    }

    @Inject(method = "canRenderName", at = @At("HEAD"), cancellable = true)
    private void canRenderName(EntityLivingBase entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof EntityPlayerSP && SettingsManager.INSTANCE.showName.getBoolean()) {
            cir.setReturnValue(true);
        }
    }
}
