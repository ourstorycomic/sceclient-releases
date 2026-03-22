package me.ethan.sceclient.mixins.client.renderer;

import me.ethan.sceclient.features.modules.EnchantDisplayModule;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderItem;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderItem.class)
public class MixinRenderItem {

    /**
     * Intercept enchantment glint rendering.
     * - Hide        : cancel (no render, best perf).
     * - Custom/Rainbow: apply a GL colour tint then let vanilla renderEffect proceed.
     *   The glint texture is drawn additively, so our colour acts as a multiplier.
     *   Tooltip / inventory enchant data comes from NBT — unaffected.
     */
    @Inject(method = "renderEffect", at = @At("HEAD"), cancellable = true)
    private void modifyGlint(IBakedModel model, CallbackInfo ci) {
        if (!EnchantDisplayModule.isActive()) return;

        int mode = EnchantDisplayModule.INSTANCE.getMode();

        if (mode == 0) {
            // Hide: skip rendering entirely
            ci.cancel();
            return;
        }

        // Custom / Rainbow: tint the glint with the desired colour.
        // We set GL colour here before vanilla draws; renderEffect uses GL_SRC_COLOR
        // blending so our multiplier propagates into the final composited result.
        float[] c = EnchantDisplayModule.INSTANCE.getGlColor();
        GL11.glColor4f(c[0], c[1], c[2], c[3]);
        // Let vanilla renderEffect run — it will bake our colour into the blend.
        // Colour is reset to white by GlStateManager after the GUI draw chain anyway.
    }
}
