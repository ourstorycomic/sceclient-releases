package me.ethan.sceclient.mixins.client.network;

import me.ethan.sceclient.gui.GuiCustomMultiplayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.util.IChatComponent;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayClient.class)
public abstract class MixinNethandlerPlayClient {

    @Shadow @Final private Minecraft gameController;
    @Shadow @Final private net.minecraft.client.gui.GuiScreen guiScreenServer;

    /**
     * Redirects disconnection screen return target to GuiCustomMultiplayer instead of vanilla GuiMultiplayer.
     */
    @Inject(method = "onDisconnect", at = @At("HEAD"), cancellable = true)
    public void onDisconnect(IChatComponent reason, CallbackInfo ci) {
        ci.cancel();
        this.gameController.loadWorld(null);

        // Always return to GuiCustomMultiplayer to ensure consistency
        GuiScreen parent = new GuiCustomMultiplayer(new net.minecraft.client.gui.GuiMainMenu());
        this.gameController.displayGuiScreen(new GuiDisconnected(parent, "disconnect.lost", reason));
    }
}