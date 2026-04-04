package me.ethan.sceclient.mixins.client;

import me.ethan.sceclient.features.commands.CommandDevPractice;
import net.minecraft.client.entity.EntityPlayerSP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityPlayerSP.class)
public abstract class MixinEntityPlayerSP {
    @Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
    private void onSendChatMessage(String message, CallbackInfo ci) {
        // Kiểm tra nếu tin nhắn bắt đầu bằng lệnh dev của chúng ta
        if (message.startsWith("/devpractice") || message.startsWith("/dp")) {
            String[] args = message.split(" ");

            // Tách tên lệnh ra khỏi các tham số
            String[] subArgs = new String[0];
            if (args.length > 1) {
                subArgs = new String[args.length - 1];
                System.arraycopy(args, 1, subArgs, 0, args.length - 1);
            }

            // Thực thi lệnh ngay tại máy khách (Client-side)
            new CommandDevPractice().processCommand((EntityPlayerSP) (Object) this, subArgs);

            // Hủy (cancel) packet gửi lên server để tránh lỗi "Unknown Command" từ server
            ci.cancel();
        }
    }
}
