package me.ethan.sceclient.mixins.client.gui;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.ModuleManager;
import me.ethan.sceclient.features.modules.BedwarsShopModule;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.inventory.*;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.*;
import me.ethan.sceclient.utils.*;

import java.util.Map;

@Mixin(GuiContainer.class)
public abstract class MixinGuiContainer extends GuiScreen {

    @Shadow protected int guiLeft;
    @Shadow protected int guiTop;
    @Shadow public Container inventorySlots;

    @Shadow
    protected abstract boolean checkHotbarKeys(int keyCode);

    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void mouseClicked(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        this.checkHotbarKeys(mouseButton - 100);
    }

    @Inject(method = "drawScreen", at = @At("HEAD"))
    private void drawScreenHead(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        // Shop highlight drawn at HEAD so items/tooltips always render on top
        drawShopHighlight();
    }

    @Inject(method = "drawScreen", at = @At("RETURN"))
    private void drawScreenReturn(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        // Logo drawn at RETURN so it appears above the dark background overlay
        WatermarkRenderer.render(this.width, this.height);
    }

    // ── Bedwars Shop Highlight ─────────────────────────────────────────────

    private void drawShopHighlight() {
        // resolve module instance dynamically in case reflection didn't run yet
        BedwarsShopModule shop = BedwarsShopModule.INSTANCE;
        if (shop == null) {
            shop = ModuleManager.INSTANCE.getModule("BWSHOPHIGHLIGHT")
                    .filter(m -> m instanceof BedwarsShopModule)
                    .map(m -> (BedwarsShopModule)m)
                    .orElse(null);
        }
        if (shop == null) return;
        if (!ModuleConfig.INSTANCE.isEnabled(shop)) return;
        if (!shop.enabled.getBoolean()) return;

        // Only chest GUIs; no title filter — price parsing determines if a slot is relevant
        if (!(inventorySlots instanceof ContainerChest)) return;
        ContainerChest chest = (ContainerChest) inventorySlots;

        Map<Integer, Integer> resources = BedwarsShopModule.countPlayerResources();

        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        net.minecraft.client.renderer.GlStateManager.disableDepth();
        net.minecraft.client.renderer.GlStateManager.enableBlend();
        net.minecraft.client.renderer.GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        int numSlots = inventorySlots.inventorySlots.size();
        // Only colour the upper inventory slots (the shop rows, not player inventory)
        int shopSlots = chest.getLowerChestInventory().getSizeInventory();

        for (int i = 0; i < shopSlots && i < numSlots; i++) {
            Slot slot = inventorySlots.getSlot(i);
            if (!slot.getHasStack()) continue;

            int[] cost = BedwarsShopModule.parseCost(slot.getStack());
            if (cost == null) continue;

            int needed   = cost[0];
            int resource = cost[1];
            int have     = resources.getOrDefault(resource, 0);
            boolean canAfford = have >= needed;

            int color = canAfford
                    ? shop.colorAffordable.getColorObject().getColor()
                    : shop.colorExpensive.getColorObject().getColor();

            float sx = guiLeft + slot.xDisplayPosition - 1;
            float sy = guiTop  + slot.yDisplayPosition - 1;
            GLRectUtils.drawRect(sx, sy, sx + 18, sy + 18, color);
        }

        net.minecraft.client.renderer.GlStateManager.enableDepth();
        net.minecraft.client.renderer.GlStateManager.disableBlend();
        net.minecraft.client.renderer.GlStateManager.popMatrix();
    }
}
