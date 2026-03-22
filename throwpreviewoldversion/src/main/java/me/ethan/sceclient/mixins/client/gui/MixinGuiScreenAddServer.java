package me.ethan.sceclient.mixins.client.gui;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenAddServer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.io.IOException;

/**
 * Mixin for GuiScreenAddServer to fix:
 * 1. Button only requires IP (not server name)
 * 2. Default server name to "Minecraft Server" if empty
 */
@Mixin(GuiScreenAddServer.class)
public abstract class MixinGuiScreenAddServer extends GuiScreen {

    @Shadow
    private GuiTextField serverNameField;

    @Shadow
    private GuiTextField serverIPField;

    @Shadow
    private ServerData serverData;
    
    @Shadow
    private GuiButton serverResourcePacks;
    
    @Shadow
    private GuiScreen parentScreen;

    private static final String DEFAULT_SERVER_NAME = "Minecraft Server";

    /**
     * Modify button enabled check at the end of keyTyped
     * Target the boolean assignment at end of keyTyped method
     */
    @ModifyVariable(
        method = "keyTyped",
        at = @At("STORE"),
        ordinal = 0
    )
    private boolean modifyButtonEnabledCheck(boolean original) {
        // Only require IP field to have content
        String ipText = this.serverIPField.getText();
        return ipText.length() > 0 && ipText.split(":").length > 0;
    }

    /**
     * Inject at start of actionPerformed to set default name
     */
    @Inject(
        method = "actionPerformed",
        at = @At("HEAD"),
        cancellable = false
    )
    private void onActionPerformedHead(GuiButton button, CallbackInfo ci) {
        if (button.enabled && button.id == 0) {
            // Set default name if empty before vanilla code runs
            if (this.serverNameField.getText().trim().isEmpty()) {
                this.serverData.serverName = DEFAULT_SERVER_NAME;
            }
        }
    }
}
