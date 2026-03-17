package me.ethan.sceclient.mixins.client.renderer.entity;

import me.ethan.sceclient.features.tacticalkill.TacticalKillManager;
import me.ethan.sceclient.features.tacticalkill.TacticalKillRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.model.ModelBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin for RenderPlayer to:
 * 1. Suppress rendering of the local player during tactical kill animation
 * 2. Render the tactical kill model instead
 * 
 * This mixin integrates with the existing MixinRenderPlayer in the project.
 */
@Mixin(RenderPlayer.class)
public abstract class MixinTacticalKillRenderPlayer extends RendererLivingEntity<AbstractClientPlayer> {
    
    public MixinTacticalKillRenderPlayer(RenderManager renderManagerIn, ModelBase modelBaseIn, float shadowSizeIn) {
        super(renderManagerIn, modelBaseIn, shadowSizeIn);
    }
    
    /**
     * Inject at the start of doRender to potentially cancel the default player render
     * and render the tactical kill model instead.
     */
    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V",
            at = @At("HEAD"),
            cancellable = true)
    private void onDoRenderHead(AbstractClientPlayer entity, double x, double y, double z, 
                                float entityYaw, float partialTicks, CallbackInfo ci) {
        TacticalKillManager manager = TacticalKillManager.INSTANCE;
        
        // Thay vì chỉ kiểm tra bản thân, hãy kiểm tra xem thực thể hiện tại (bất kỳ ai) có đang chạy animation không
        if (manager.isAnimationActive(entity)) {
            // Cancel the vanilla render
            ci.cancel();
            
            // Render the tactical kill model
            TacticalKillRenderer renderer = TacticalKillRenderer.INSTANCE;
            renderer.render(entity, this.renderManager, partialTicks, x, y, z);
        }
    }
    
    /**
     * Additional inject at the RETURN point to handle any cleanup if needed.
     */
    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V",
            at = @At("RETURN"))
    private void onDoRenderReturn(AbstractClientPlayer entity, double x, double y, double z, 
                                  float entityYaw, float partialTicks, CallbackInfo ci) {
        // Restore any GL state if needed after rendering
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }
}
