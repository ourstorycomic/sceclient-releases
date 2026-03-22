package me.ethan.sceclient.mixins.client.resources;

import net.minecraft.client.resources.DefaultResourcePack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashSet;
import java.util.Set;

@Mixin(DefaultResourcePack.class)
public class MixinDefaultResourcePack {
    @Inject(method = "getResourceDomains", at = @At("RETURN"), cancellable = true)
    public void addCustomDomain(CallbackInfoReturnable<Set<String>> cir) {
        Set<String> domains = new HashSet<String>(cir.getReturnValue());
        domains.add("sceclient");
        cir.setReturnValue(domains);
    }
}