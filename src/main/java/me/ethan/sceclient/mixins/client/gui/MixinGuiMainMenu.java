package me.ethan.sceclient.mixins.client.gui;

import java.util.Random;

import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import me.ethan.sceclient.gui.GuiTacticalMainMenu;
import me.ethan.sceclient.gui.GuiCustomMultiplayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.gui.GuiVideoSettings;

@Mixin({GuiMainMenu.class, me.ethan.sceclient.gui.GuiDeadSpaceMainMenu.class})

public class MixinGuiMainMenu extends net.minecraft.client.gui.GuiScreen implements GuiYesNoCallback {
    @Unique private final Random rand = new Random();
    @Unique private boolean sce$queuedSwitch = false;

    // simplified button ids
    private static final int ID_SINGLEPLAYER = 0;
    private static final int ID_MULTIPLAYER  = 1;
    private static final int ID_LEADERBOARD  = 2;
    private static final int ID_OPTIONS      = 3;
    private static final int ID_LANGUAGE     = 4;
    private static final int ID_EXIT         = 5;    // extra option buttons (below main list)
    private static final int ID_CONFIG       = 10;
    private static final int ID_RESOURCEPACK = 11;
    private static final int ID_VIDEO        = 12;
    private static final int ID_MUSIC        = 13;

    // backgrounds for main buttons (and extras reuse option background)
    @Unique private static final ResourceLocation[] BG_TEXTURES = new ResourceLocation[] {
            new ResourceLocation("sceclient/singleplayer.png"),
            new ResourceLocation("sceclient/multiplayer.png"),
            new ResourceLocation("sceclient/leaderboard.png"),
            new ResourceLocation("sceclient/option.jpg"),
            new ResourceLocation("sceclient/language.png"),
            new ResourceLocation("sceclient/leave.jpg"),
            /* extras will show same option background */
    };

    @Unique private int hoveredMainIndex = -1; // which main button is hovered
    @Unique private float bgFade = 0f; // fade factor for background transition
    @Inject(method = "initGui", at = @At("HEAD"), cancellable = true)
    private void onInitGui(CallbackInfo ci) {
        // Switch to our tactical menu on the next tick (see updateScreen injector).
        if (this.getClass().equals(GuiMainMenu.class) || this.getClass().equals(me.ethan.sceclient.gui.GuiDeadSpaceMainMenu.class)) {
            sce$queuedSwitch = true;
        }
    }

    @Inject(method = "drawScreen", at = @At("HEAD"), cancellable = true)
    private void onDrawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        // Ensure we always transfer control to the tactical menu.
        // Doing this here avoids relying on updateScreen mappings/call order.
        // only switch to tactical if we aren't currently showing the update notification
        if (sce$queuedSwitch && !(this.mc.currentScreen instanceof me.ethan.sceclient.gui.GuiUpdateNotification)) {
            sce$queuedSwitch = false;
            try {
                this.mc.displayGuiScreen(new GuiTacticalMainMenu());
            } catch (Throwable ignored) {}
            ci.cancel();
            return;
        }

        // simple background + noise + logo; everything else is handled by the
        // tactical menu class once we transfer control.
        try {
            this.mc.getTextureManager().bindTexture(me.ethan.sceclient.Client.BACKGROUND);
            net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, this.width, this.height, this.width, this.height);
        } catch (Exception e) {
            this.drawRect(0, 0, this.width, this.height, 0xFF101010);
        }

        for (int n = 0; n < 800; n++) {
            int nx = this.rand.nextInt(this.width);
            int ny = this.rand.nextInt(this.height);
            int a = 10 + this.rand.nextInt(20);
            int c = (a << 24) | 0xFFFFFF;
            this.drawRect(nx, ny, nx+1, ny+1, c);
        }

        int logoW = 128;
        int logoH = 64;
        int logoX = 20;
        int logoY = 20;
        this.mc.getTextureManager().bindTexture(new ResourceLocation("sceclient/icons/logo.png"));
        Gui.drawModalRectWithCustomSizedTexture(logoX, logoY, 0, 0, logoW, logoH, logoW, logoH);

        ci.cancel();
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        if (mouseButton != 0) return;
        for (GuiButton btn : this.buttonList) {
            int bx = btn.xPosition;
            int by = btn.yPosition;
            int bw = 150;
            int bh = 20;
            if (mouseX >= bx && mouseY >= by
                    && mouseX < bx + bw
                    && mouseY < by + bh) {
                try {
                    this.actionPerformed(btn);
                } catch (IOException ignored) {}
                ci.cancel();
                return;
            }
        }
    }

    // remap=false: actionPerformed is declared in GuiScreen (superclass), not GuiMainMenu,
    // so the Mixin AP cannot find a direct obfuscation mapping in the target class.
    // The OptiFineClassTransformer provides GuiMainMenu with MCP names at runtime,
    // so the unremapped MCP name "actionPerformed" is correct in production as well.
    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true, remap = false)
    private void onActionPerformed(GuiButton button, CallbackInfo ci) throws IOException {
        switch (button.id) {
            case ID_SINGLEPLAYER:
                this.mc.displayGuiScreen(new GuiSelectWorld(this));
                break;
            case ID_MULTIPLAYER:
                this.mc.displayGuiScreen(new GuiCustomMultiplayer(this));
                break;
            case ID_LEADERBOARD:
                this.mc.displayGuiScreen(new me.ethan.sceclient.gui.GuiLeaderboard());
                break;
            case ID_OPTIONS:
                this.mc.displayGuiScreen(new GuiOptions(this, this.mc.gameSettings));
                break;
            case ID_LANGUAGE:
                this.mc.displayGuiScreen(new GuiLanguage(this, this.mc.gameSettings, this.mc.getLanguageManager()));
                break;
            case ID_EXIT:
                this.mc.shutdown();
                break;
            case ID_CONFIG:
                // open keybind config (reuse vanilla controls screen)
                this.mc.displayGuiScreen(new GuiControls(this, this.mc.gameSettings));
                break;
            case ID_RESOURCEPACK:
                this.mc.displayGuiScreen(new GuiScreenResourcePacks(this));
                break;
            case ID_VIDEO:
                this.mc.displayGuiScreen(new GuiVideoSettings(this, this.mc.gameSettings));
                break;
            case ID_MUSIC:
                // no dedicated music settings, open sound options
                this.mc.displayGuiScreen(new GuiOptions(this, this.mc.gameSettings));
                break;
        }
        ci.cancel();
    }
}
