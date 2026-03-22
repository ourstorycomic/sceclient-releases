package me.ethan.sceclient.mixins.client.gui;

import net.minecraft.client.gui.GuiScreenServerList;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin for GuiScreenServerList (Direct Connect) to fix:
 * 1. Ensure Join Server button works properly
 * 2. Set default server name when connecting
 */
@Mixin(GuiScreenServerList.class)
public class MixinGuiScreenServerList {

    @Shadow
    private GuiTextField field_146302_g; // IP text field

    @Shadow
    private ServerData field_146301_f; // Server data

    private static final String DEFAULT_SERVER_NAME = "Minecraft Server";

    /**
     * Modify button enabled check in keyTyped
     * Target the boolean assignment
     */
    @ModifyVariable(
        method = "keyTyped",
        at = @At("STORE"),
        ordinal = 0
    )
    private boolean modifyButtonEnabledCheck(boolean original) {
        // Only check if IP field has content
        String ipText = this.field_146302_g.getText();
        return ipText != null && !ipText.trim().isEmpty();
    }

    /**
     * Set default server name when joining
     */
    @Inject(
        method = "actionPerformed",
        at = @At("HEAD"),
        cancellable = false
    )
    private void onActionPerformedHead(GuiButton button, CallbackInfo ci) {
        if (button.enabled && button.id == 0) {
            // Set default name if the server name is empty
            if (this.field_146301_f.serverName == null || this.field_146301_f.serverName.trim().isEmpty()) {
                this.field_146301_f.serverName = DEFAULT_SERVER_NAME;
            }
        }
    }
}
