package me.ethan.sceclient.mixins.client.renderer.entity;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.TNTTimerModule;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.item.EntityTNTPrimed;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders a countdown timer ("2.5s") above primed TNT entities.
 * Billboard rotation uses player yaw/pitch directly — no @Shadow needed.
 */
@Mixin(net.minecraft.client.renderer.entity.RenderTNTPrimed.class)
public abstract class MixinRenderTNTPrimed {

    @Inject(
        method = "doRender(Lnet/minecraft/entity/item/EntityTNTPrimed;DDDFF)V",
        at = @At("RETURN"),
        remap = false
    )
    private void onDoRender(EntityTNTPrimed entity, double x, double y, double z,
                             float entityYaw, float partialTicks, CallbackInfo ci) {
        if (!ModuleConfig.INSTANCE.isEnabled(TNTTimerModule.INSTANCE)) return;

        int fuse = entity.fuse;
        float secs = (fuse - partialTicks + 1f) / 20f;
        String label = String.format("%.1fs", Math.max(0f, secs));

        int color = TNTTimerModule.INSTANCE.getColor(fuse);
        boolean shadow = TNTTimerModule.INSTANCE.shadow.getBoolean();

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;

        // Billboard rotation — match the player camera angles
        float viewYaw   = mc.thePlayer.rotationYaw;
        float viewPitch = mc.thePlayer.rotationPitch;

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 1.8f, z);
        GlStateManager.rotate(-viewYaw,   0f, 1f, 0f);
        GlStateManager.rotate( viewPitch, 1f, 0f, 0f);
        GlStateManager.scale(-0.025f, -0.025f, 0.025f);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GlStateManager.disableDepth();

        int sw = mc.fontRendererObj.getStringWidth(label);
        GLRectUtils.drawRect(-sw / 2f - 2, -9f, sw / 2f + 2, 1f, 0x55000000);
        mc.fontRendererObj.drawString(label, -sw / 2f, -8f, color, shadow);

        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }
}

