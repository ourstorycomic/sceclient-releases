package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.gui.settings.GuiHUDEditor;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;

import java.awt.Color;

public class ArrowCountModule extends IModuleRenderer {
    public static ArrowCountModule INSTANCE;

    public final Setting onlyHoldingBow;
    public final Setting shadow;
    public final Setting labelColor;
    public final Setting countColor;

    private int cachedWidth = 60;
    private int cachedHeight = 10;

    public ArrowCountModule() {
        super("Arrow Count");
        new Setting(this, "Visibility");
        this.onlyHoldingBow = new Setting(this, "Only Holding Bow").setDefault(true);
        this.shadow = new Setting(this, "Text Shadow").setDefault(true);
        this.labelColor = new Setting(this, "Label Color").setDefault(new Color(170, 170, 170).getRGB(), 0); // Gray
        this.countColor = new Setting(this, "Value Color").setDefault(new Color(255, 255, 85).getRGB(), 0);   // Yellow
        ArrowCountModule.INSTANCE = this;
    }

    @Override
    public int getWidth() {
        return cachedWidth;
    }

    @Override
    public int getHeight() {
        return cachedHeight;
    }

    @Override
    public void render(float x, float y) {
        if (mc.thePlayer == null) return;

        ItemStack held = mc.thePlayer.getHeldItem();
        boolean holdingBow = held != null && held.getItem() instanceof ItemBow;

        if (onlyHoldingBow.getBoolean() && !holdingBow) {
            if (!(mc.currentScreen instanceof GuiHUDEditor)) {
                return;
            }
        }

        int arrowCount = 0;
        for (int i = 0; i < mc.thePlayer.inventory.getSizeInventory(); i++) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && stack.getItem() == Items.arrow) {
                arrowCount += stack.stackSize;
            }
        }

        String labelText = "Arrows: ";
        String valueText = String.valueOf(arrowCount);
        
        int labelWidth = mc.fontRendererObj.getStringWidth(labelText);
        int valueWidth = mc.fontRendererObj.getStringWidth(valueText);
        
        cachedWidth = labelWidth + valueWidth;
        cachedHeight = mc.fontRendererObj.FONT_HEIGHT;

        if (shadow.getBoolean()) {
            mc.fontRendererObj.drawStringWithShadow(labelText, x, y, labelColor.getColor());
            mc.fontRendererObj.drawStringWithShadow(valueText, x + labelWidth, y, countColor.getColor());
        } else {
            mc.fontRendererObj.drawString(labelText, (int)x, (int)y, labelColor.getColor());
            mc.fontRendererObj.drawString(valueText, (int)x + labelWidth, (int)y, countColor.getColor());
        }
    }
}