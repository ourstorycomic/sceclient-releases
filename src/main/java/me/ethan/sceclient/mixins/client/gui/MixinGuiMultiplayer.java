package me.ethan.sceclient.mixins.client.gui;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.util.ChatComponentText;
import org.spongepowered.asm.mixin.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.multiplayer.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.client.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin({ GuiMultiplayer.class })
public class MixinGuiMultiplayer
{
    @Inject(method = { "connectToServer" }, at = { @At("HEAD") }, remap = false)
    private void connectToServer(final ServerData server, final CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != null) {
            mc.theWorld.sendQuittingDisconnectingPacket();
        }
        // Forcibly close any lingering TCP channel. Without this, BungeeCord still
        // sees the old socket as alive when the player reconnects after a kick,
        // and replies "You are already connected to this server!"
        NetHandlerPlayClient nh = mc.getNetHandler();
        if (nh != null) {
            nh.getNetworkManager().closeChannel(new ChatComponentText(""));
        }
    }
}
