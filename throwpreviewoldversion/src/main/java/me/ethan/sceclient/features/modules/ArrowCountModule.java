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
    public final Setting color;

    private int cachedWidth = 60;
    private int cachedHeight = 10;

    public ArrowCountModule() {
        super("Arrow Count");
        new Setting(this, "Visibility");
        this.onlyHoldingBow = new Setting(this, "Only Holding Bow").setDefault(true);
        this.shadow = new Setting(this, "Text Shadow").setDefault(true);
        this.color = new Setting(this, "Text Color").setDefault(new Color(255, 255, 255).getRGB(), 0);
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

        String text = "\u00a77Arrows: \u00a7e" + arrowCount;
        cachedWidth = mc.fontRendererObj.getStringWidth(text);
        cachedHeight = mc.fontRendererObj.FONT_HEIGHT;

        if (shadow.getBoolean()) {
            mc.fontRendererObj.drawStringWithShadow(text, x, y, color.getColor());
        } else {
            mc.fontRendererObj.drawString(text, (int)x, (int)y, color.getColor());
        }
    }
}