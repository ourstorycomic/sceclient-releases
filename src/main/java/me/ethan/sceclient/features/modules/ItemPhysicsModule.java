package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.List;

public class ItemPhysicsModule extends Module {
    public static ItemPhysicsModule INSTANCE;

    public final Setting size;
    public final Setting hoverName;
    public final Setting smartPick;
    public final Setting pickupRange;

    private boolean wasRightClickDown = false;

    public ItemPhysicsModule() {
        super("Item Physics", Category.RENDER);
        new Setting(this, "Physics Visuals");
        this.size = new Setting(this, "Size").setDefault(0.75f).setRange(0.1f, 1.5f, 0.05f);
        this.hoverName = new Setting(this, "Show Hover Name").setDefault(true);
        
        // Smart Pick đã bị tắt - chỉ giữ hiển thị tên
        new Setting(this, "Item Display");
        this.smartPick = new Setting(this, "Show Item Name").setDefault(true);
        this.pickupRange = new Setting(this, "Display Range").setDefault(3.5f).setRange(1.5f, 6.0f, 0.5f);
        
        ItemPhysicsModule.INSTANCE = this;
    }

    public void onUpdate() {
        // Smart pickup đã bị tắt - module này chỉ còn hiển thị tên item
        // Logic hiển thị được xử lý trong render event
    }

    /**
     * Custom raytracing to find EntityItem under the cursor.
     * EntityItem doesn't normally have a collision box for mc.objectMouseOver.
     */
    public EntityItem getMouseOverItem() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) return null;

        double dist = pickupRange.getFloat();
        Vec3 eyes = mc.thePlayer.getPositionEyes(1.0f);
        Vec3 look = mc.thePlayer.getLook(1.0f);
        Vec3 end = eyes.addVector(look.xCoord * dist, look.yCoord * dist, look.zCoord * dist);

        EntityItem bestItem = null;
        double bestDist = dist;

        List<EntityItem> items = mc.theWorld.getEntitiesWithinAABB(EntityItem.class,
                mc.thePlayer.getEntityBoundingBox().addCoord(look.xCoord * dist, look.yCoord * dist, look.zCoord * dist).expand(1.0, 1.0, 1.0));

        for (EntityItem item : items) {
            float border = item.getCollisionBorderSize();
            AxisAlignedBB bb = item.getEntityBoundingBox().expand(border, border, border);
            // Expand slightly for easier hovering
            bb = bb.expand(0.2, 0.2, 0.2);
            
            MovingObjectPosition mop = bb.calculateIntercept(eyes, end);

            if (bb.isVecInside(eyes)) {
                if (bestDist >= 0.0) {
                    bestItem = item;
                    bestDist = 0.0;
                }
            } else if (mop != null) {
                double d = eyes.distanceTo(mop.hitVec);
                if (d < bestDist || bestDist == 0.0) {
                    bestItem = item;
                    bestDist = d;
                }
            }
        }
        return bestItem;
    }
}
