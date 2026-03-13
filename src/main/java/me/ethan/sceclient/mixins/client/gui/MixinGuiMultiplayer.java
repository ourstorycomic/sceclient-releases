package me.ethan.sceclient.mixins.client.gui;

import me.ethan.sceclient.gui.utils.TacticalBackgroundHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.util.ChatComponentText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiMultiplayer.class)
public abstract class MixinGuiMultiplayer extends GuiScreen {

    @Inject(method = "connectToServer", at = @At("HEAD"), remap = false)
    private void connectToServer(ServerData server, CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != null) {
            mc.theWorld.sendQuittingDisconnectingPacket();
        }
        NetHandlerPlayClient nh = mc.getNetHandler();
        if (nh != null) {
            nh.getNetworkManager().closeChannel(new ChatComponentText(""));
        }
    }

    /**
     * Draw Client.BACKGROUND before GuiSlot renders its own dirt background.
     * The background call sits before super.drawScreen() so it acts as a base layer.
     */
    @Inject(method = "drawScreen", at = @At("HEAD"))
    private void onDrawScreenHead(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        TacticalBackgroundHelper.drawBackground(this.mc, this.width, this.height);
    }

    /**
     * Re-apply the tactical overlay after GuiSlot has rendered, so it sits on top.
     */
    @Inject(method = "drawScreen", at = @At("RETURN"))
    private void onDrawScreenReturn(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        TacticalBackgroundHelper.drawOverlay(this.width, this.height);
    }
}
