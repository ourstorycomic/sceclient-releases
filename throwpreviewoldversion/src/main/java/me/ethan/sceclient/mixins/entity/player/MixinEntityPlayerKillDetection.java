package me.ethan.sceclient.mixins.entity.player;

import me.ethan.sceclient.features.tacticalkill.TacticalKillManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.stats.StatList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin for EntityPlayer to detect when the local player kills another entity.
 * Triggers the tactical kill animation when appropriate.
 */
@Mixin(EntityPlayer.class)
public class MixinEntityPlayerKillDetection {
    
    /**
     * Inject into onKillEntity to detect player kills.
     * This method is called on the client when the player kills an entity.
     * 
     * @param entityLiving The entity being killed
     * @param ci Callback info
     */
    @Inject(method = "onKillEntity", at = @At("HEAD"))
    private void onKillEntity(EntityLivingBase entityLiving, CallbackInfo ci) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        
        System.out.println("[TacticalKill] onKillEntity called - isRemote: " + player.worldObj.isRemote + 
            ", isLocalPlayer: " + (net.minecraft.client.Minecraft.getMinecraft().thePlayer == player) +
            ", victim: " + entityLiving.getName());
        
        // Only trigger for the local player (client-side)
        if (!player.worldObj.isRemote) {
            return;
        }
        
        // Only process if this is the local player
        if (net.minecraft.client.Minecraft.getMinecraft().thePlayer != player) {
            return;
        }
        
        // Trigger the tactical kill animation
        TacticalKillManager.INSTANCE.onPlayerKill(entityLiving, entityLiving.getName());
    }
}
