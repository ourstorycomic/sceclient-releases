package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Bedwars Shop Highlight — colours slot backgrounds in BW shops:
 *   GREEN  = player has enough resources to buy the item.
 *   RED    = player cannot afford the item.
 *
 * Requires rendering logic injected via MixinGuiContainer.
 */
public class BedwarsShopModule extends Module {

    public static BedwarsShopModule INSTANCE;

    /** Toggle the highlight overlay. */
    public final Setting enabled;
    /** ARGB color when the player can afford the slot item. */
    public final Setting colorAffordable;
    /** ARGB color when the player cannot afford the slot item. */
    public final Setting colorExpensive;

    // Item IDs for BW resources (vanilla 1.8.9)
    public static final int ID_IRON    = 265; // Iron Ingot
    public static final int ID_GOLD    = 266; // Gold Ingot
    public static final int ID_EMERALD = 388; // Emerald
    public static final int ID_DIAMOND = 264; // Diamond

    public BedwarsShopModule() {
        super("BW Shop Highlight", Category.RENDER);
        new Setting(this, "Options");
        this.enabled        = new Setting(this, "Highlight").setDefault(true);
        this.colorAffordable = new Setting(this, "Afford Color")
                .setDefault(0x8000CC00, 0); // green, alpha 128
        this.colorExpensive  = new Setting(this, "Deny Color")
                .setDefault(0x80CC0000, 0); // red,   alpha 128
        BedwarsShopModule.INSTANCE = this;
    }

    // ── Resource counting ─────────────────────────────────────────────────

    /**
     * Returns a map of resource item-ID → total quantity in the player's
     * non-armour inventory (main + hotbar).
     */
    public static Map<Integer, Integer> countPlayerResources() {
        Map<Integer, Integer> counts = new HashMap<>();
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return counts;

        for (ItemStack stack : mc.thePlayer.inventory.mainInventory) {
            if (stack == null) continue;
            int id = Item.getIdFromItem(stack.getItem());
            if (id == ID_IRON || id == ID_GOLD || id == ID_EMERALD || id == ID_DIAMOND) {
                counts.merge(id, stack.stackSize, Integer::sum);
            }
        }
        return counts;
    }

    // ── Price parsing ─────────────────────────────────────────────────────

    /**
     * Parses a cost from an item-stack tooltip, returning [amount, resourceId]
     * or null if no recognizable price is found.
     *
     * Typical Hypixel BW lore line (stripped of formatting):
     *   "Cost: 8 Iron"   "Cost: 1 Gold"   "Cost: 1 Emerald"   "Cost: 4 Diamond"
     * Also accepts bare patterns like "8 Iron" anywhere in the lore.
     */
    public static int[] parseCost(ItemStack stack) {
        if (stack == null) return null;
        Minecraft mc = Minecraft.getMinecraft();
        java.util.List<String> tooltip;
        try {
            tooltip = stack.getTooltip(mc.thePlayer, false);
        } catch (Exception e) {
            return null;
        }
        for (String line : tooltip) {
            // Strip Minecraft colour codes
            String plain = line.replaceAll("§.", "").trim();
            // Match "Cost: N Resource" or just "N Resource"
            java.util.regex.Matcher m = COST_PATTERN.matcher(plain);
            if (m.find()) {
                int amount   = Integer.parseInt(m.group(1));
                int resource = resourceId(m.group(2));
                if (resource != -1) return new int[]{amount, resource};
            }
        }
        return null;
    }

    /** Regex: optional Vietnamese/English cost prefix, then number and resource name (EN + VI). */
    private static final java.util.regex.Pattern COST_PATTERN =
            java.util.regex.Pattern.compile(
                    "(?:(?:Cost|Gi\u00e1):\\s*)?(\\d+)\\s+(Iron|S\\u1eaftf?|Gold|V\u00e0ng|Emerald|Ng\u1ecdc|Diamond|Kim c\u01b0\u01a1ng)",
                    java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE);

    private static int resourceId(String name) {
        switch (name.toLowerCase()) {
            case "iron":   case "s\u1eaft": return ID_IRON;
            case "gold":   case "v\u00e0ng": return ID_GOLD;
            case "emerald": case "ng\u1ecdc": return ID_EMERALD;
            case "diamond": case "kim": case "kim c\u01b0\u01a1ng": return ID_DIAMOND;
            default: return -1;
        }
    }
}
