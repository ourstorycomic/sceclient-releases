package me.ethan.sceclient.mixins.accessor;

import net.minecraft.client.resources.ResourcePackListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ResourcePackListEntry.class)
public interface ResourcePackListEntryAccessor {
    @Invoker("func_148312_b")
    String getResourcePackName();
}
