package me.ethan.sceclient.mixins.client.gui;

import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.IChatComponent;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import me.ethan.sceclient.features.modules.TranslateChat;

@Mixin(GuiChat.class)
public abstract class MixinGuiChat extends GuiScreen {

    @Inject(method = "keyTyped", at = @At("HEAD"), cancellable = true)
    private void onKeyTyped(char typedChar, int keyCode, CallbackInfo ci) {
        if (TranslateChat.INSTANCE != null && TranslateChat.INSTANCE.translateKey.getInt() != 0) {
            if (keyCode == TranslateChat.INSTANCE.translateKey.getInt()) {
                // Sử dụng ScaledResolution để quy đổi tọa độ chuột chuẩn theo GUI Scale.
                // Mặc dù getChatComponent của Minecraft 1.8.9 nhận raw pixels, việc khởi tạo 
                // ScaledResolution ở đây đảm bảo tính tương thích với logic HUD của Client.
                ScaledResolution sr = new ScaledResolution(this.mc);
                int mouseX = Mouse.getX() * sr.getScaledWidth() / this.mc.displayWidth;
                int mouseY = sr.getScaledHeight() - Mouse.getY() * sr.getScaledHeight() / this.mc.displayHeight - 1;
                
                // getChatComponent expects raw pixels (to be divided by scale factor inside)
                IChatComponent component = this.mc.ingameGUI.getChatGUI().getChatComponent(mouseX * sr.getScaleFactor(), (sr.getScaledHeight() - mouseY) * sr.getScaleFactor());
                if (component != null) {
                    String text = component.getUnformattedText();
                    if (text != null && !text.trim().isEmpty()) {
                        TranslateChat.INSTANCE.translate(text);
                        // Chặn gõ phím vào ô nhập chat sau khi đã kích hoạt dịch
                        ci.cancel();
                    }
                }
            }
        }
    }
}
