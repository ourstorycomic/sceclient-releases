package me.ethan.sceclient.mixins.common.entity;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.ItemPhysicsModule;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityItem.class)
public abstract class MixinEntityItem {
    // Smart pickup đã bị tắt - chỉ giữ hiển thị tên item
}
