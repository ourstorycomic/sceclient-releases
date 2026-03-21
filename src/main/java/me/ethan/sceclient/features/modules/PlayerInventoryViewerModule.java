package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.gui.utils.FontUtils;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.utils.KeyBinding;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import java.awt.Color;
import java.util.List;

/**
 * Displays a compact inventory popup for another player while a keybind is held
 * and the crosshair is on that player.
 *
 * Panel layout:
 *  â”Œâ”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”
 *  â”‚ <Name>'s inv                   â”‚
 *  â”‚â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”‚
 *  â”‚ [Helmet][Chest][Legs][Boots] [Hand] â”‚
 *  â”‚â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”‚
 *  â”‚ [9 ][10]...[17]                â”‚  row 1
 *  â”‚ [18]...[26]                    â”‚  row 2
 *  â”‚ [27]...[35]                    â”‚  row 3
 *  â”‚ [0 ]...[8 ]  â† hotbar         â”‚
 *  â””â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”˜
 *
 * Positioning: the panel is anchored to the right of the target player's
 * projected screen position, clamped to remain fully on-screen.
 */
public class PlayerInventoryViewerModule extends Module {
    public static PlayerInventoryViewerModule INSTANCE;

    // â”€â”€ Screen position captured during 3D render pass (MixinRenderPlayer) â”€
    public static volatile int lastScreenX  = -1;
    public static volatile int lastScreenY  = -1;
    public static volatile int lastTargetId = -1;

    // â”€â”€ Settings â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    public final Setting keybind;
    public final Setting backgroundColor;
    public final Setting titleColor;

    // â”€â”€ Layout constants â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    private static final int SLOT   = 16;
    private static final int STRIDE = 18;
    private static final int PAD    = 6;
    private static final int TITLE_H = 9;

    public PlayerInventoryViewerModule() {
        super("Inventory Viewer", Category.RENDER);
        new Setting(this, "Controls");
        this.keybind = new Setting(this, "Keybind", "invviewer.keybind")
                .setDefault(new KeyBinding(44));  // Z key
        new Setting(this, "Display");
        this.backgroundColor = new Setting(this, "Background")
                .setDefault(new Color(0, 0, 0, 160).getRGB(), 0);
        this.titleColor = new Setting(this, "Title Color")
                .setDefault(new Color(85, 255, 255).getRGB(), 0);
        PlayerInventoryViewerModule.INSTANCE = this;
    }

    /**
     * The inventory panel is now rendered in 3-D world space by MixinRenderPlayer
     * via WorldBillboardRenderer.  This 2-D HUD fallback is intentionally disabled.
     */
    public void onRenderOverlay(ScaledResolution sr) { /* superseded by 3D billboard */ }
    private static void renderStack(Minecraft mc, ItemStack s, int x, int y) {
        mc.getRenderItem().renderItemAndEffectIntoGUI(s, x, y);
        mc.getRenderItem().renderItemOverlays(mc.fontRendererObj, s, x, y);
    }

    private static void drawSlotBg(int x, int y) {
        GLRectUtils.drawRect(x - 1, y - 1, x + SLOT + 1, y + SLOT + 1, 0x28FFFFFF);
    }

    /** Extended ray-cast (128 blocks) to find a player under the crosshair. */
    private static EntityPlayer getPointedPlayer(Minecraft mc) {
        EntityPlayer viewer = mc.thePlayer;
        Vec3 eye  = viewer.getPositionEyes(1.0f);
        Vec3 look = viewer.getLook(1.0f);
        Vec3 end  = eye.addVector(look.xCoord * 128, look.yCoord * 128, look.zCoord * 128);

        EntityPlayer best = null;
        double bestDist = Double.MAX_VALUE;

        @SuppressWarnings("unchecked")
        List<Entity> entities = mc.theWorld.loadedEntityList;
        for (Entity e : entities) {
            if (!(e instanceof EntityPlayer) || e == viewer) continue;
            MovingObjectPosition hit = e.getEntityBoundingBox()
                    .expand(0.3, 0.3, 0.3).calculateIntercept(eye, end);
            if (hit != null) {
                double d = eye.distanceTo(hit.hitVec);
                if (d < bestDist) { bestDist = d; best = (EntityPlayer) e; }
            }
        }
        return best;
    }
}
