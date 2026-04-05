package me.ethan.sceclient.mixins.client.gui;

import me.ethan.sceclient.features.practice.PracticeModeType;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.*;
import net.minecraft.client.gui.*;
import me.ethan.sceclient.features.modules.PracticeModule;
import me.ethan.sceclient.utils.WatermarkRenderer;

@Mixin(GuiIngameMenu.class)
public class MixinGuiIngameMenu extends net.minecraft.client.gui.GuiScreen {
    private static final int BTN_PRACTICE_BRIDGE = 501;
    private static final int BTN_PRACTICE_BLOCK_IN = 502;
    private static final int BTN_PRACTICE_PVP = 503;
    private static final int BTN_PRACTICE_CLUTCH = 504;
    private static final int BTN_MULTIPLAYER = 505;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void initGui(CallbackInfo ci) {
        if (this.mc == null || this.mc.theWorld == null || this.mc.isIntegratedServerRunning()) {
            return;
        }

        int leftX = this.width / 2 - 100;
        int rightX = this.width / 2 + 2;
        int row1Y = this.height / 4 + 128;
        int row2Y = this.height / 4 + 152;

        this.buttonList.add(new GuiButton(BTN_PRACTICE_BRIDGE, leftX, row1Y, 98, 20, "Practice Bridge"));
        this.buttonList.add(new GuiButton(BTN_PRACTICE_BLOCK_IN, rightX, row1Y, 98, 20, "Practice Block-In"));
        this.buttonList.add(new GuiButton(BTN_PRACTICE_PVP, leftX, row2Y, 98, 20, "Practice PvP"));
        this.buttonList.add(new GuiButton(BTN_PRACTICE_CLUTCH, rightX, row2Y, 98, 20, "Practice Clutch"));

        // Thêm nút Multiplayer ở giữa Achievements và Options
        int multiplayerY = this.height / 4 + 72 - 16;
        this.buttonList.add(new GuiButton(BTN_MULTIPLAYER, this.width / 2 - 100, multiplayerY, 200, 20, "Multiplayer"));
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true)
    private void actionPerformed(GuiButton button, CallbackInfo ci) {
        PracticeModeType mode = getPracticeMode(button.id);

        if (mode != null) {
            PracticeModule module = PracticeModule.INSTANCE;
            if (module.startPracticeFromMenu(mode)) {
                this.mc.displayGuiScreen((GuiScreen)null);
                this.mc.setIngameFocus();
                ci.cancel();
                return;
            }
        }

        if (button.id == 1) { // Disconnect button
            boolean isIntegrated = this.mc.isIntegratedServerRunning();
            boolean isDemo = this.mc.isDemo();
            button.enabled = false;
            this.mc.theWorld.sendQuittingDisconnectingPacket();
            this.mc.loadWorld((net.minecraft.client.multiplayer.WorldClient)null);

            if (isIntegrated || isDemo) {
                this.mc.displayGuiScreen(new me.ethan.sceclient.gui.GuiTacticalMainMenu());
            } else {
                this.mc.displayGuiScreen(new me.ethan.sceclient.gui.GuiCustomMultiplayer(new me.ethan.sceclient.gui.GuiTacticalMainMenu()));
            }
            ci.cancel();
            return;
        }

        if (button.id == BTN_MULTIPLAYER) {
            this.mc.displayGuiScreen(new me.ethan.sceclient.gui.GuiCustomMultiplayer(this));
            ci.cancel();
            return;
        }
    }

    @Inject(method = "drawScreen", at = @At("TAIL"))
    private void drawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        WatermarkRenderer.render(this.width, this.height);
    }

    private PracticeModeType getPracticeMode(int buttonId) {
        switch (buttonId) {
            case BTN_PRACTICE_BRIDGE:
                return PracticeModeType.BRIDGE;
            case BTN_PRACTICE_BLOCK_IN:
                return PracticeModeType.BLOCK_IN;
            case BTN_PRACTICE_PVP:
                return PracticeModeType.PVP;
            case BTN_PRACTICE_CLUTCH:
                return PracticeModeType.CLUTCH;
            default:
                return null;
        }
    }
}
