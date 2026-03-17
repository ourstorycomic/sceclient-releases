package me.ethan.sceclient.mixins.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.lwjgl.opengl.GL11;
import me.ethan.sceclient.Client;

@Mixin(GuiScreen.class)
public abstract class MixinGuiScreen extends Gui {

    @Shadow public Minecraft mc;
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = {"drawBackground", "drawWorldBackground"}, at = @At("HEAD"), cancellable = true)
    private void onDrawBackground(int tint, CallbackInfo ci) {
        // Chỉ thay thế nền khi người chơi đang ở ngoài menu (chưa vào thế giới)
        if (this.mc != null && this.mc.theWorld == null) {
            me.ethan.sceclient.gui.utils.TacticalBackgroundHelper.drawBackground(this.mc, this.width, this.height);
            
            // Hủy không cho Minecraft vẽ nền đất mặc định nữa
            ci.cancel();
        }
    }
}