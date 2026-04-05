package me.ethan.sceclient.mixins.client.renderer.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RendererLivingEntity.class)
public abstract class MixinRendererLivingEntityELO<T extends EntityLivingBase> {
    
    @Inject(method = "canRenderName(Lnet/minecraft/entity/EntityLivingBase;)Z", at = @At("HEAD"), cancellable = true)
    private void canRenderName(T entity, CallbackInfoReturnable<Boolean> cir) {
        if (Minecraft.getMinecraft().thePlayer == null) {
            cir.setReturnValue(false);
            cir.cancel();
        }
    }
}