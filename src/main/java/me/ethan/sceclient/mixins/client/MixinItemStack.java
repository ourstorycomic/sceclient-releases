package me.ethan.sceclient.mixins.client;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Injects an arrow-count line into the bow tooltip whenever the player
 * hovers over (or holds) a bow item. The line is inserted directly below
 * the item name so it reads:
 *   Bow
 *   Arrows: 64
 *   ...durability / enchants...
 */
@Mixin(ItemStack.class)
public class MixinItemStack {

    @SuppressWarnings("unchecked")
    @Inject(method = "getTooltip", at = @At("RETURN"))
    private void addArrowCountToBow(EntityPlayer player, boolean advanced,
                                     CallbackInfoReturnable<List<String>> cir) {
        ItemStack self = (ItemStack) (Object) this;
        if (self.getItem() != Items.bow) return;
        if (player == null) return;

        // Count all arrow stacks in the player's inventory (main + armour slots)
        int total = 0;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack s = player.inventory.getStackInSlot(i);
            if (s != null && s.getItem() == Items.arrow) {
                total += s.stackSize;
            }
        }

        List<String> tooltip = cir.getReturnValue();
        // Insert at index 1 (right after the item name at 0)
        String line = "\u00a77Arrows: \u00a7e" + total;
        if (tooltip.size() >= 1) {
            tooltip.add(1, line);
        } else {
            tooltip.add(line);
        }
    }
}
