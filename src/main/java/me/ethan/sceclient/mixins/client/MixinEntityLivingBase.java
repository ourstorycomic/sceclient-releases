package me.ethan.sceclient.mixins.client;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.DamageSource;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import me.ethan.sceclient.features.tacticalkill.KillAnimationHandler;
import me.ethan.sceclient.utils.KillTracker;

/**
 * Tracks player‑vs‑player kills on the client in order to populate the
 * leaderboard.  Injection happens in onDeath so we can inspect the killer
 * DamageSource.
 */
@Mixin(EntityLivingBase.class)
public class MixinEntityLivingBase {
    @Inject(method = "onDeath", at = @At("TAIL"))
    private void onDeath(DamageSource source, CallbackInfo ci) {
        if (Minecraft.getMinecraft().theWorld == null || !Minecraft.getMinecraft().theWorld.isRemote) {
            return; // only care about client side
        }

        EntityLivingBase self = (EntityLivingBase) (Object) this;
        if (!(self instanceof EntityPlayer)) {
            return;
        }

        EntityPlayer killer = null;
        if (source.getEntity() instanceof EntityPlayer) {
            killer = (EntityPlayer) source.getEntity();
        } else if (source.getSourceOfDamage() instanceof EntityPlayer) {
            killer = (EntityPlayer) source.getSourceOfDamage();
        }

        if (killer instanceof EntityPlayerSP) {
            String victimName = ((EntityPlayer) self).getName();
            KillTracker.recordKill(victimName, (EntityPlayer) self);
        }
    }
    
    @Inject(method = "attackEntityFrom", at = @At("HEAD"))
    private void onAttackEntityFrom(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        EntityLivingBase self = (EntityLivingBase) (Object) this;
        if (self == Minecraft.getMinecraft().thePlayer) {
            KillAnimationHandler.INSTANCE.onPlayerDamaged();
        }
    }
}
