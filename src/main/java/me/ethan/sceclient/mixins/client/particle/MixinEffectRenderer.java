package me.ethan.sceclient.mixins.client.particle;

import me.ethan.sceclient.features.SettingsManager;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.particle.EntityFX;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(EffectRenderer.class)
public class MixinEffectRenderer {

    /**
     * Adjust the per-layer particle cap (vanilla = 4000) based on the
     * "Max Particles" performance setting:
     *   0 = Minimal  →  64 per layer
     *   1 = Reduced  → 512 per layer
     *   2 = All      → 4000 (vanilla default, no change)
     */
    @ModifyConstant(method = "addEffect", constant = @Constant(intValue = 4000))
    private int getMaxParticlesPerLayer(int original) {
        int level = SettingsManager.INSTANCE.maxParticles.getInt();
        if (level == 0) return 64;
        if (level == 1) return 512;
        return original;
    }
}
