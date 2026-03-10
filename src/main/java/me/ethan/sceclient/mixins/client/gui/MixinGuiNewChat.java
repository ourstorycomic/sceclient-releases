package me.ethan.sceclient.mixins.client.gui;

import org.spongepowered.asm.mixin.*;
import net.minecraft.util.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import me.ethan.sceclient.features.modules.*;
import me.ethan.sceclient.config.*;
import me.ethan.sceclient.features.*;
import org.spongepowered.asm.mixin.injection.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.Minecraft;
import me.ethan.sceclient.gui.utils.*;

@Mixin(GuiNewChat.class)
public class MixinGuiNewChat {

    /** Whether we pushed a GL matrix in preDrawChat (must match postDrawChat). */
    private boolean chatMatrixPushed = false;

    @Inject(method = "printChatMessage", at = @At("HEAD"))
    private void printChatMessage(final IChatComponent chatComponent, final CallbackInfo ci) {
        // existing modules
        AutoGLHFModule.INSTANCE.onChat(chatComponent);
        AutoGGModule.INSTANCE.onChat(chatComponent);
        AutoFriendModule.INSTANCE.onChat(chatComponent);
        // new server type detector
        if (chatComponent != null) {
            String plain = chatComponent.getUnformattedText();
            me.ethan.sceclient.utils.ServerTypeDetector.onMessage(plain);
            me.ethan.sceclient.features.modules.TeamHealthModule.onChatMessage(plain);
            me.ethan.sceclient.utils.KillTracker.onChatMessage(plain);
        }
    }

    /** Shift the chat window by the HUD-editor-configured position. */
    @Inject(method = "drawChat", at = @At("HEAD"))
    private void preDrawChat(int updateCounter, CallbackInfo ci) {
        chatMatrixPushed = false;
        if (ChatModule.INSTANCE == null) return;
        // Vanilla renders chat at (2, scaledHeight-48). Translate from that default
        // to wherever the user dragged the Chat module in the HUD editor.
        ScaledResolution sr = new ScaledResolution(Minecraft.getMinecraft());
        float ox = ModuleConfig.INSTANCE.getActualX(ChatModule.INSTANCE) - 2f;
        float oy = ModuleConfig.INSTANCE.getActualY(ChatModule.INSTANCE) - (sr.getScaledHeight() - 48f);
        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        net.minecraft.client.renderer.GlStateManager.translate(ox, oy, 0f);
        chatMatrixPushed = true;
    }

    @Inject(method = "drawChat", at = @At("RETURN"))
    private void postDrawChat(int updateCounter, CallbackInfo ci) {
        if (chatMatrixPushed) {
            net.minecraft.client.renderer.GlStateManager.popMatrix();
            chatMatrixPushed = false;
        }
    }

    // Redirect ALL Gui.drawRect calls in drawChat to handle:
    //   - showBackground toggle
    //   - custom color tint
    //   - topDown Y coordinate flip
    // Note: in 1.8.9 bytecode INVOKESTATIC uses GuiNewChat (subclass) as owner, NOT Gui,
    // even though drawRect is declared on Gui. Both targets are provided for safety.
    @Redirect(method = "drawChat", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiNewChat;drawRect(IIIII)V"))
    private void drawChatBackground(int left, int top, int right, int bottom, int color) {
        if (ChatModule.INSTANCE == null) {
            net.minecraft.client.gui.Gui.drawRect(left, top, right, bottom, color);
            return;
        }
        // Suppress background when disabled — skip drawing entirely
        if (!ChatModule.INSTANCE.showBackground.getBoolean()) return;

        // Top-down: flip Y for chat-line rects (skip narrow scrollbar rects, right<=2)
        int finalTop = top, finalBottom = bottom;
        if (ChatModule.INSTANCE.topDown.getBoolean() && right > 2) {
            finalTop    = -bottom;
            finalBottom = -top;
        }

        int alpha = (color >> 24) & 0xFF;
        int finalColor = ModuleConfig.INSTANCE.isEnabled(ChatModule.INSTANCE)
                ? GuiUtils.getRGB(ChatModule.INSTANCE.color.getColor(), alpha)
                : color;
        net.minecraft.client.gui.Gui.drawRect(left, finalTop, right, finalBottom, finalColor);
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"))
    private int drawString(final FontRenderer fontRenderer, final String text, final float x, float y, final int color) {
        if (ChatModule.INSTANCE == null) return fontRenderer.drawStringWithShadow(text, x, y, color);
        // Top-down: vanilla text y=j2-8=-i*9-8; flip: new_y = -y - 7  (puts text at i*9+1)
        if (ChatModule.INSTANCE.topDown.getBoolean()) {
            y = -y - 7f;
        }
        boolean shadow = ChatModule.INSTANCE.shadow.getBoolean();
        return FontUtils.drawString(text, x, y, color, shadow);
    }

    /** When Infinite History is enabled, change the 100-message cap to Integer.MAX_VALUE */
    @org.spongepowered.asm.mixin.injection.ModifyConstant(method = "setChatLine", constant = @org.spongepowered.asm.mixin.injection.Constant(intValue = 100))
    private int unlimitedChatHistory(int original) {
        return (ChatModule.INSTANCE != null && ChatModule.INSTANCE.infiniteHistory.getBoolean())
            ? Integer.MAX_VALUE : original;
    }
}
