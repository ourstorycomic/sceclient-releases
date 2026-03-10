package me.ethan.sceclient.mixins.accessor;

import net.minecraft.client.renderer.entity.RenderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the private renderPosX/Y/Z fields of RenderManager.
 * These are the interpolated camera positions that vanilla uses as the
 * origin for all entity rendering — all entity vertices are submitted as
 * (worldPos - renderPos) so that the rotation-only camera matrix maps them
 * correctly to eye space.
 */
@Mixin(RenderManager.class)
public interface RenderManagerAccessor {
    @Accessor("renderPosX")
    double getRenderPosX();

    @Accessor("renderPosY")
    double getRenderPosY();

    @Accessor("renderPosZ")
    double getRenderPosZ();
}
