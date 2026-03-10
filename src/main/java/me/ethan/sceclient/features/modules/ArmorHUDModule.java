package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;

import java.awt.Color;

/**
 * Armor HUD — renders the player's 4 armor pieces with per-slot show/hide,
 * configurable scale, spacing, orientation (Vertical / Horizontal), optional
 * durability numbers, and an optional background rect.
 *
 * Slot order (index in armorInventory): 3=Helmet 2=Chest 1=Legs 0=Boots.
 * Display order keeps that same top-to-bottom / left-to-right sequence.
 */
public class ArmorHUDModule extends IModuleRenderer {

    public static ArmorHUDModule INSTANCE;

    // ── settings ──────────────────────────────────────────────────────────
    /** 0 = Vertical, 1 = Horizontal */
    public final Setting orientation;
    /** Item icon scale (multiplier on the 16x16 base) */
    public final Setting scale;
    /** Pixel gap between item cells */
    public final Setting spacing;
    /** Individual slot visibility */
    public final Setting showHelmet;
    public final Setting showChest;
    public final Setting showLegs;
    public final Setting showBoots;
    /** Show durability number below / beside each item */
    public final Setting showDurability;
    /** Background rect */
    public final Setting background;
    public final Setting backgroundColor;

    // ── cached geometry ───────────────────────────────────────────────────
    private int cachedWidth  = 16;
    private int cachedHeight = 64;

    public ArmorHUDModule() {
        super("Armor HUD", 14);
        new Setting(this, "Layout");
        this.orientation = new Setting(this, "Orientation").setDefault(0)
                .setRange("Vertical", "Horizontal");
        this.scale   = new Setting(this, "Scale").setDefault(1.5f).setRange(0.5f, 3.0f, 0.25f);
        this.spacing = new Setting(this, "Spacing").setDefault(2).setRange(0, 12, 1);
        new Setting(this, "Slots");
        this.showHelmet = new Setting(this, "Show Helmet").setDefault(true);
        this.showChest  = new Setting(this, "Show Chest").setDefault(true);
        this.showLegs   = new Setting(this, "Show Legs").setDefault(true);
        this.showBoots  = new Setting(this, "Show Boots").setDefault(true);
        new Setting(this, "Display");
        this.showDurability  = new Setting(this, "Durability").setDefault(true);
        this.background      = new Setting(this, "Background").setDefault(true);
        this.backgroundColor = new Setting(this, "Background Color")
                .setDefault(new Color(0, 0, 0, 100).getRGB(), 0);
        ArmorHUDModule.INSTANCE = this;
    }

    @Override public int getWidth()  { return cachedWidth; }
    @Override public int getHeight() { return cachedHeight; }

    // Slot render order: helmet(3) → chest(2) → legs(1) → boots(0)
    private static final int[] SLOT_ORDER = {3, 2, 1, 0};
    private static final boolean[] DUMMY_ENABLED = {true, true, true, true};

    @Override
    public void render(float ox, float oy) {
        if (mc.thePlayer == null) return;

        float  s    = scale.getFloat();
        int    gap  = spacing.getInt();
        int    cell = (int)(16 * s);
        boolean showDur  = showDurability.getBoolean();
        boolean showBg   = background.getBoolean();
        boolean vertical = orientation.getInt() == 0;
        boolean[] show = {
            showHelmet.getBoolean(),
            showChest.getBoolean(),
            showLegs.getBoolean(),
            showBoots.getBoolean()
        };

        // Build list of slots to render (SLOT_ORDER index → show[] index 0,1,2,3)
        int durFontH = showDur ? (int)(mc.fontRendererObj.FONT_HEIGHT * 0.8f) + 1 : 0;
        int cellH    = cell + (showDur ? durFontH : 0);  // full height of one slot including dur text

        // Count visible slots
        int count = 0;
        for (boolean b : show) if (b) count++;
        if (count == 0) return;

        // Compute total bounds
        int totalW, totalH;
        if (vertical) {
            totalW = cell;
            totalH = count * cellH + (count - 1) * gap;
        } else {
            totalW = count * cell + (count - 1) * gap;
            totalH = cellH;
        }

        cachedWidth  = totalW;
        cachedHeight = totalH;

        // Background
        if (showBg) {
            GLRectUtils.drawRect(ox - 2, oy - 2, ox + totalW + 2, oy + totalH + 2,
                    backgroundColor.getColor());
        }

        // Render items
        GlStateManager.enableDepth();
        GlStateManager.enableRescaleNormal();
        RenderHelper.enableGUIStandardItemLighting();

        int cursor = 0;
        for (int si = 0; si < 4; si++) {
            if (!show[si]) continue;
            int armorSlot = SLOT_ORDER[si];       // 3,2,1,0 in armorInventory
            ItemStack stack = mc.thePlayer.inventory.armorInventory[armorSlot];

            float drawX = vertical ? ox              : ox + cursor;
            float drawY = vertical ? oy + cursor     : oy;

            if (stack != null) {
                // Render item icon at (drawX, drawY) with scale s
                GlStateManager.pushMatrix();
                GlStateManager.translate(drawX, drawY, 0);
                GlStateManager.scale(s, s, 1.0f);
                GlStateManager.translate(0, 0, 32);   // z-offset for item on top of bg
                mc.getRenderItem().zLevel = 200.0f;
                mc.getRenderItem().renderItemAndEffectIntoGUI(stack, 0, 0);
                mc.getRenderItem().renderItemOverlayIntoGUI(mc.fontRendererObj, stack, 0, 0, null);
                mc.getRenderItem().zLevel = 0.0f;
                GlStateManager.popMatrix();

                // Durability number
                if (showDur && stack.getItem() != null && stack.isItemStackDamageable()) {
                    int remaining = stack.getMaxDamage() - stack.getItemDamage();
                    int maxDur    = stack.getMaxDamage();
                    float frac    = (float) remaining / maxDur;
                    int durColor  = durabilityColor(frac);
                    String durStr = String.valueOf(remaining);

                    GlStateManager.pushMatrix();
                    float ts = 0.8f;
                    int strW = mc.fontRendererObj.getStringWidth(durStr);
                    float tx = drawX + (cell - strW * ts) / 2f;
                    float ty = drawY + cell + 1;
                    GlStateManager.translate(tx, ty, 300);
                    GlStateManager.scale(ts, ts, 1);
                    mc.fontRendererObj.drawStringWithShadow(durStr, 0, 0, durColor);
                    GlStateManager.popMatrix();
                }
            }

            cursor += (vertical ? cellH : cell) + gap;
        }

        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
    }

    private static int durabilityColor(float frac) {
        if (frac > 0.6f) return 0xFF55FF55;       // green
        if (frac > 0.3f) return 0xFFFFFF55;       // yellow
        return 0xFFFF5555;                         // red
    }
}

