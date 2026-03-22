package me.ethan.sceclient.mixins.accessor;

import net.minecraft.entity.projectile.EntityArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityArrow.class)
public interface IMixinEntityArrow {
    @Accessor("inGround")
    boolean getInGround();
}