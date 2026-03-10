package me.ethan.sceclient.mixins.client;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.InvMoveModule;
import me.ethan.sceclient.gui.settings.GuiModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * InvMove — allows WASD movement while any GuiScreen is open.
 *
 * Vanilla (EntityPlayerSP.onLivingUpdate) blocks movement like this:
 *
 *   if (this.mc.currentScreen != null) {
 *       movementInput.moveForward = movementInput.moveStrafe = 0;
 *       movementInput.jump = movementInput.sneak = false;
 *   } else {
 *       movementInput.updatePlayerMoveState();   // reads KeyBinding.pressed
 *   }
 *
 * Fix — two cooperating injections:
 *
 *  1. HEAD inject: call KeyBinding.setKeyBindState() for each movement key
 *     with raw Keyboard.isKeyDown() so that .pressed reflects real hardware.
 *
 *  2. @Redirect on every GETFIELD of mc.currentScreen inside onLivingUpdate:
 *     when InvMove is active, return null — vanilla then falls into the
 *     else-branch and calls updatePlayerMoveState() instead of zeroing.
 *
 * GuiChat is excluded so typing in chat does not move the player.
 */
@Mixin(EntityPlayerSP.class)
public abstract class MixinEntityPlayerSP {

    /** STEP 1 — sync KeyBinding.pressed to real hardware state each tick */
    @Inject(method = "onLivingUpdate", at = @At("HEAD"), remap = false)
    private void forceKeyPressedAtHead(final CallbackInfo ci) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (!canInvMove(mc)) return;
        syncKey(mc.gameSettings.keyBindForward.getKeyCode());
        syncKey(mc.gameSettings.keyBindBack.getKeyCode());
        syncKey(mc.gameSettings.keyBindLeft.getKeyCode());
        syncKey(mc.gameSettings.keyBindRight.getKeyCode());
        syncKey(mc.gameSettings.keyBindJump.getKeyCode());
    }

    /** Mirrors what Minecraft.runTick() does when no GUI is open. */
    private static void syncKey(int code) {
        if (code > 0) KeyBinding.setKeyBindState(code, Keyboard.isKeyDown(code));
    }

    /**
     * STEP 2 — redirect every read of Minecraft.currentScreen inside
     * onLivingUpdate.  When InvMove is active, return null so vanilla
     * uses the movement branch instead of the zero-input branch.
     *
     * opcode = 180 (0xB4) = GETFIELD, distinguishes from PUTFIELD.
     */
    @Redirect(
        method = "onLivingUpdate",
        at = @At(value = "FIELD",
                 target = "Lnet/minecraft/client/Minecraft;currentScreen:Lnet/minecraft/client/gui/GuiScreen;",
                 opcode = 180),
        remap = false
    )
    private GuiScreen redirectCurrentScreen(Minecraft mc) {
        if (canInvMove(mc)) return null;
        return mc.currentScreen;
    }

    private static boolean canInvMove(Minecraft mc) {
        final GuiScreen s = mc.currentScreen;
        if (s == null)               return false;
        if (s instanceof GuiChat)    return false;  // typing must not move player
        if (s instanceof GuiModules) return true;   // mod menu: always allow
        return InvMoveModule.INSTANCE != null
            && ModuleConfig.INSTANCE.isEnabled(InvMoveModule.INSTANCE);
    }

}
