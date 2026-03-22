package me.ethan.sceclient.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Helper responsible for drawing the avatar / head & name on main menu screens.
 * Used by mixins targeting both the vanilla and "Dead Space" menues.
 */
public final class MenuAvatarRenderer {
    // no 3D entity needed any more
    private MenuAvatarRenderer() {}

    // no state required any more

    public static void render(Minecraft mc, int screenWidth, int screenHeight) {
        if (mc == null) return;
        Session session = mc.getSession();
        if (session == null) return;

        // draw the player model instead of raw texture (avoids missing skin pink)
        int size = 32;
        int x = 20;
        int y = screenHeight - 60;
        if (mc.thePlayer != null) {
            // drawEntityOnScreen takes centre x/y and size
            GuiInventory.drawEntityOnScreen(x + size / 2, y + size, size, 0f, 0f, mc.thePlayer);
        } else {
            // fallback to 2D head if player object not available
            ResourceLocation skin = net.minecraft.client.entity.AbstractClientPlayer.getLocationSkin(session.getUsername());
            if (skin == null) {
                skin = new ResourceLocation("textures/entity/steve.png");
            }
            mc.getTextureManager().bindTexture(skin);
            Gui.drawModalRectWithCustomSizedTexture(x, y, 8, 8, size, size, 64, 64);
        }

        mc.fontRendererObj.drawStringWithShadow(session.getUsername(), x + size + 4, y, 0xFFFFFFFF);
        String rank = KillTracker.getRank(session.getUsername());
        mc.fontRendererObj.drawStringWithShadow(rank, x + size + 4, y + 10, 0xAAAAAA);
    }


    private static void drawRect(int x0, int y0, int x1, int y1, int color) {
        Gui.drawRect(x0, y0, x1, y1, color);
    }
}
