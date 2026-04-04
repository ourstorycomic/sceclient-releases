package me.ethan.sceclient.mixins.client.multiplayer;

import me.ethan.sceclient.features.modules.PracticeModule;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.entity.EntityPlayerSP;

@Mixin(PlayerControllerMP.class)
public class MixinPlayerControllerMP {

    @Inject(method = "clickBlock", at = @At("HEAD"), cancellable = true)
    private void onClickBlock(BlockPos loc, EnumFacing face, CallbackInfoReturnable<Boolean> cir) {
        if (PracticeModule.INSTANCE != null && PracticeModule.INSTANCE.handlePracticeLeftClick()) {
            cir.setReturnValue(false); // Ngăn đập block nhưng vẫn cho swing
        }
    }

    @Inject(method = "onPlayerDamageBlock", at = @At("HEAD"), cancellable = true)
    private void onPlayerDamageBlock(BlockPos posBlock, EnumFacing directionFacing, CallbackInfoReturnable<Boolean> cir) {
        if (PracticeModule.INSTANCE != null && PracticeModule.INSTANCE.handlePracticeLeftClick()) {
            cir.setReturnValue(false); // Ngăn đập liên tục
        }
    }

    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void onAttackEntity(EntityPlayer playerIn, Entity targetEntity, CallbackInfo ci) {
        if (PracticeModule.INSTANCE != null && PracticeModule.INSTANCE.isPracticeActive()) {
            PracticeModule.INSTANCE.handleClutchEntityHit(targetEntity.getEntityId());
        }
    }

    @Inject(method = "onPlayerRightClick", at = @At("RETURN"), locals = org.spongepowered.asm.mixin.injection.callback.LocalCapture.CAPTURE_FAILSOFT)
    private void onRightClickInject(EntityPlayerSP player, net.minecraft.client.multiplayer.WorldClient worldIn, net.minecraft.item.ItemStack heldStack, BlockPos hitPos, EnumFacing side, net.minecraft.util.Vec3 hitVec, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && PracticeModule.INSTANCE != null && PracticeModule.INSTANCE.isPracticeActive()) {
            BlockPos placedPos = hitPos.offset(side);
            PracticeModule.INSTANCE.registerPlacedBlock(placedPos);
        }
    }

    @Inject(method = "onPlayerDestroyBlock", at = @At("RETURN"))
    private void onBlockDestroyInject(BlockPos posBlock, EnumFacing directionFacing, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && PracticeModule.INSTANCE != null && PracticeModule.INSTANCE.isPracticeActive()) {
            PracticeModule.INSTANCE.registerBrokenBlock(posBlock);
        }
    }
}
