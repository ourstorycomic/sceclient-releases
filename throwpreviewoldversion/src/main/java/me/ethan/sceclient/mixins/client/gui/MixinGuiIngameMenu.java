package me.ethan.sceclient.mixins.client.gui;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.*;
import net.minecraft.client.gui.*;
import me.ethan.sceclient.gui.GuiCustomMultiplayer;
import me.ethan.sceclient.utils.*;

@Mixin(GuiIngameMenu.class)
public class MixinGuiIngameMenu extends net.minecraft.client.gui.GuiScreen {
    @Inject(method = "initGui", at = @At("TAIL"))
    private void initGui(CallbackInfo ci) {
        this.buttonList.add(new GuiButton(-1, this.width / 2 - 100, this.height / 4 + 56, 200, 20, "Serverlist"));
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true)
    private void actionPerformed(GuiButton button, CallbackInfo ci) {
        if (button.id == -1) {
            this.mc.displayGuiScreen(new GuiCustomMultiplayer((net.minecraft.client.gui.GuiScreen) this));
            ci.cancel();
        } else if (button.id == 1) { // Disconnect button
            if (!this.mc.isIntegratedServerRunning()) {
                // Manually handle disconnect for servers to ensure redirection
                button.enabled = false;
                this.mc.theWorld.sendQuittingDisconnectingPacket();
                this.mc.loadWorld(null);
                
                // Redirect to our custom multiplayer screen
                this.mc.displayGuiScreen(new GuiCustomMultiplayer(new GuiMainMenu()));
                ci.cancel();
            }
        }
    }

    @Inject(method = "drawScreen", at = @At("TAIL"))
    private void drawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        WatermarkRenderer.render(this.width, this.height);
    }
}
