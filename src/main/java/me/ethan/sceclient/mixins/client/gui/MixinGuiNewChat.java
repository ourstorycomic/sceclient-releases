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
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import me.ethan.sceclient.utils.accessor.IGuiNewChat;
import me.ethan.sceclient.utils.BoxUtils;
import java.util.List;

@Mixin(GuiNewChat.class)
public class MixinGuiNewChat implements IGuiNewChat {

    @Shadow
    private List<ChatLine> drawnChatLines;

    @Override
    public List<ChatLine> getDrawnChatLines() {
        return this.drawnChatLines;
    }

    private static final Logger LOGGER = LogManager.getLogger("SCEClient");
    
    /** Whether we pushed a GL matrix in preDrawChat (must match postDrawChat). */
    private boolean chatMatrixPushed = false;

    @Inject(method = "printChatMessage", at = @At("HEAD"))
    private void printChatMessage(final IChatComponent chatComponent, final CallbackInfo ci) {
        // existing modules
        // Auto modules were removed.
        // new server type detector
        if (chatComponent != null) {
            String plain = chatComponent.getUnformattedText();
            if (plain != null && !plain.isEmpty()) {
                LOGGER.info("[TacticalKill] Chat: " + plain);
                me.ethan.sceclient.utils.ServerTypeDetector.onMessage(plain);
                me.ethan.sceclient.features.modules.TeamHealthModule.onChatMessage(plain);
                me.ethan.sceclient.utils.KillTracker.onChatMessage(plain);
                me.ethan.sceclient.features.tacticalkill.TacticalKillManager.INSTANCE.onChatMessage(plain);
                if (me.ethan.sceclient.features.modules.TriggerSoundModule.INSTANCE != null) {
                    me.ethan.sceclient.features.modules.TriggerSoundModule.INSTANCE.onChatMessage(plain);
                }
            } else {
                LOGGER.info("[TacticalKill] Chat empty or null");
            }
        } else {
            LOGGER.info("[TacticalKill] Chat component is null");
        }
    }

    /** Shift the chat window by the HUD-editor-configured position. */
    @Inject(method = "drawChat", at = @At("HEAD"))
    private void preDrawChat(int updateCounter, CallbackInfo ci) {
        chatMatrixPushed = false;
        if (ChatModule.INSTANCE == null || !me.ethan.sceclient.config.ModuleConfig.INSTANCE.isEnabled(ChatModule.INSTANCE)) return;
        ScaledResolution sr = new ScaledResolution(Minecraft.getMinecraft());
        float sc = ModuleConfig.INSTANCE.getScale(ChatModule.INSTANCE);
        float ax = ModuleConfig.INSTANCE.getActualX(ChatModule.INSTANCE);
        float ay = ModuleConfig.INSTANCE.getActualY(ChatModule.INSTANCE);
        
        // Pivot around the bottom-left of the SCREEN (simplest absolute reference)
        float vanillaX = 2f;
        float vanillaY = sr.getScaledHeight();

        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        // 1. Move to desired screen position (the anchor point)
        net.minecraft.client.renderer.GlStateManager.translate(ax, ay, 0);
        // 2. Apply scale around that anchor point
        if (sc != 1.0f) net.minecraft.client.renderer.GlStateManager.scale(sc, sc, 1.0f);
        // 3. Move back by the vanilla anchor point position
        net.minecraft.client.renderer.GlStateManager.translate(-vanillaX, -vanillaY, 0);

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

    @ModifyVariable(method = "getChatComponent", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private int modifyMouseX(int mouseX) {
        if (ChatModule.INSTANCE == null || !me.ethan.sceclient.config.ModuleConfig.INSTANCE.isEnabled(ChatModule.INSTANCE)) return mouseX;
        ScaledResolution sr = new ScaledResolution(Minecraft.getMinecraft());
        float sc = me.ethan.sceclient.config.ModuleConfig.INSTANCE.getScale(ChatModule.INSTANCE);
        float ax = me.ethan.sceclient.config.ModuleConfig.INSTANCE.getActualX(ChatModule.INSTANCE);
        
        int scaleFactor = sr.getScaleFactor();
        float scaledMouseX = mouseX / (float) scaleFactor;
        
        // Calculate distance from anchor, scale it, then add vanilla internal offset (3)
        float adjustedX = (scaledMouseX - ax) / sc + 3.0f;
        
        return (int)(adjustedX * scaleFactor);
    }

    @ModifyVariable(method = "getChatComponent", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    private int modifyMouseY(int mouseY) {
        if (ChatModule.INSTANCE == null || !me.ethan.sceclient.config.ModuleConfig.INSTANCE.isEnabled(ChatModule.INSTANCE)) return mouseY;
        ScaledResolution sr = new ScaledResolution(Minecraft.getMinecraft());
        float sc = me.ethan.sceclient.config.ModuleConfig.INSTANCE.getScale(ChatModule.INSTANCE);
        float ay = me.ethan.sceclient.config.ModuleConfig.INSTANCE.getActualY(ChatModule.INSTANCE);
        
        int scaleFactor = sr.getScaleFactor();
        float scaledMouseY_Bottom = mouseY / (float) scaleFactor;
        
        // Our 'ay' is from TOP. Convert to BOTTOM coordinate for anchor.
        float ay_Bottom = sr.getScaledHeight() - ay;
        
        // Calculate distance from screen anchor in scaled units
        float diff = (scaledMouseY_Bottom - ay_Bottom) / sc;
        
        // If top-down is enabled, the Y axis of chat is flipped.
        if (ChatModule.INSTANCE.topDown.getBoolean()) {
            diff = -diff;
        }

        // Add vanilla internal offset (27) to the difference
        float adjustedY = diff + 27.0f;
        
        return (int)(adjustedY * scaleFactor);
    }
}
