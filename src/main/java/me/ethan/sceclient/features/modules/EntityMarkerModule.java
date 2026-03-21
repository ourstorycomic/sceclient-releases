package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.ColorObject;
import me.ethan.sceclient.utils.KeyBinding;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * Entity Marker — press the configured key while looking at an entity to pin
 * a floating 3-D marker above it.
 *
 * Markers are cleared when:
 *  - the world unloads (disconnect / server change)
 *  - the local player teleports more than 8 blocks in a single tick
 *    (e.g.  BedWars death → lobby TP)
 *
 * Rendering uses the same camera-rebuild technique as ProjectileTrailModule:
 *   glLoadIdentity → rotate(pitch) → rotate(yaw+180)
 *   vertices submitted as (worldPos − camEyePos)
 *
 * Visual anatomy (3 GL passes):
 *   1. Dashed vertical beam  : thin translucent lines from entity feet to apex
 *   2. Spinning 3-D diamond  : rotating octahedral gem + outline
 *      Ground halo hexagon   : flat ring at entity-head height, XZ plane
 *   3. Billboard name label  : undo camera rotation, draw font string
 */
public class EntityMarkerModule extends Module {
    public static EntityMarkerModule INSTANCE;

    /** LWJGL key code to press while looking at an entity. Default: M = 50. */
    public final Setting markerKey;
    public final Setting markerColor;
    public final Setting showName;

    // ------------------------------------------------------------------ state
    private final List<Entity> marked = new ArrayList<>();
    private boolean prevKeyDown  = false;
    private double  prevX        = Double.MAX_VALUE;
    private double  prevY        = 0;
    private double  prevZ        = 0;

    // ------------------------------------------------------------------ init
    public EntityMarkerModule() {
        super("Entity Marker", Category.COMBAT);
        INSTANCE = this;
        new Setting(this, "Appearance");
        markerKey   = new Setting(this, "Mark Key", "entitymarker.key").setDefault(new KeyBinding(50));
        markerColor = new Setting(this, "Color")
                .setDefault(new Color(255, 0, 0, 255).getRGB(), 0);
        showName    = new Setting(this, "Show Name").setDefault(true);
    }

    // ------------------------------------------------------------------ tick
    /**
     * Called once per game tick from MixinMinecraft#onRunTick.
     * Handles keybind edge-detection, teleport-check, and dead-entity pruning.
     */
    public void onTick() {
        if (!ModuleConfig.INSTANCE.isEnabled(this)) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) return;

        // ---- teleport detection ----------------------------------------
        double px = mc.thePlayer.posX;
        double py = mc.thePlayer.posY;
        double pz = mc.thePlayer.posZ;

        if (prevX != Double.MAX_VALUE) {
            double dx = px - prevX, dy = py - prevY, dz = pz - prevZ;
            if (dx * dx + dy * dy + dz * dz > 64.0) { // > 8-block jump
                marked.clear();
            }
        }
        prevX = px;  prevY = py;  prevZ = pz;

        // ---- prune dead / unloaded entities ----------------------------
        java.util.Iterator<Entity> it = marked.iterator();
        while (it.hasNext()) {
            if (it.next().isDead) it.remove();
        }

        // ---- keybind edge-detect ---------------------------------------
        boolean curDown = ((KeyBinding) markerKey.getObject()).isKeyDown();
        if (curDown && !prevKeyDown) {
            Entity target = getEntityMouseOver(100.0);
            if (target != null && !target.isDead) {
                if (marked.contains(target)) marker_remove(target);
                else {
                    while (marked.size() >= 3) marked.remove(0);
                    marked.add(target);
                }
            }
        }
        prevKeyDown = curDown;
    }

    /** Raytrace helper to pick entities from long distance. */
    private Entity getEntityMouseOver(double range) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (viewer == null) return null;
        Vec3 eye = viewer.getPositionEyes(1.0f);
        Vec3 look = viewer.getLook(1.0f);
        Vec3 end = eye.addVector(look.xCoord * range, look.yCoord * range, look.zCoord * range);

        Entity pointedEntity = null;
        double bestDist = range;

        List<Entity> list = mc.theWorld.getEntitiesWithinAABBExcludingEntity(viewer,
                viewer.getEntityBoundingBox().addCoord(look.xCoord * range, look.yCoord * range, look.zCoord * range).expand(1.0, 1.0, 1.0));

        for (Entity e : list) {
            if (e.canBeCollidedWith() || e instanceof EntityPlayer) {
                float border = e.getCollisionBorderSize();
                AxisAlignedBB aabb = e.getEntityBoundingBox().expand(border + 0.1, border + 0.1, border + 0.1);
                MovingObjectPosition mop = aabb.calculateIntercept(eye, end);
                if (aabb.isVecInside(eye)) {
                    if (bestDist >= 0.0) { pointedEntity = e; bestDist = 0.0; }
                } else if (mop != null) {
                    double d = eye.distanceTo(mop.hitVec);
                    if (d < bestDist || bestDist == 0.0) { pointedEntity = e; bestDist = d; }
                }
            }
        }
        return pointedEntity;
    }

    /** Toggle-remove helper; also used externally if needed. */
    private void marker_remove(Entity e) { marked.remove(e); }

    // ------------------------------------------------------------------ clear
    /** Clear all markers. Called when the world unloads (disconnect / TP). */
    public void onWorldUnload() {
        marked.clear();
        prevX = Double.MAX_VALUE;
    }

    // ------------------------------------------------------------------ render
    /**
     * Called every frame from MixinEntityRenderer#renderWorldPass.
     * Three sub-passes: (1) beam, (2) gem + halo, (3) billboard labels.
     */
    public void onRenderWorld(float pt) {
        if (!ModuleConfig.INSTANCE.isEnabled(this)) return;
        if (marked.isEmpty()) return;

        Minecraft mc  = Minecraft.getMinecraft();
        Entity view   = mc.getRenderViewEntity();
        if (view == null) return;

        RenderManager rm = mc.getRenderManager();

        // Camera eye position (identical to ProjectileTrailModule)
        double cx = view.lastTickPosX + (view.posX - view.lastTickPosX) * pt;
        double cy = view.lastTickPosY + (view.posY - view.lastTickPosY) * pt
                    /* + view.getEyeHeight() -- removed so we use raw render pos for billboard */ ;
        double cz = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * pt;

        // Unpack color
        int   raw = markerColor.getColor();
        float cr  = ((raw >> 16) & 0xFF) / 255f;
        float cg  = ((raw >>  8) & 0xFF) / 255f;
        float cb  =  (raw        & 0xFF) / 255f;
        float ca  = ((raw >> 24) & 0xFF) / 255f;

        for (Entity e : marked) {
            if (e.isDead) continue;

            // Interpolated entity world position
            double ex = e.lastTickPosX + (e.posX - e.lastTickPosX) * pt;
            double ey = e.lastTickPosY + (e.posY - e.lastTickPosY) * pt;
            double ez = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt;

            // Relative to camera
            double rx = ex - cx;
            double ry = ey - cy;
            double rz = ez - cz;

            GlStateManager.pushMatrix();
            GlStateManager.translate(rx, ry + e.height + 0.3, rz);
            GlStateManager.rotate(-rm.playerViewY, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(rm.playerViewX, 1.0F, 0.0F, 0.0F);
            GlStateManager.scale(-0.025F, -0.025F, 0.025F);

            GlStateManager.disableLighting();
            GlStateManager.depthMask(false);
            GlStateManager.disableDepth();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.disableTexture2D();

            // Draw Red Dot (Square)
            GlStateManager.color(cr, cg, cb, ca);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex2f(-3f, -3f);
            GL11.glVertex2f(-3f, 3f);
            GL11.glVertex2f(3f, 3f);
            GL11.glVertex2f(3f, -3f);
            GL11.glEnd();

            // Draw Name
            if (showName.getBoolean()) {
                GlStateManager.enableTexture2D();
                String name = e.getDisplayName().getFormattedText();
                int strW = mc.fontRendererObj.getStringWidth(name);
                mc.fontRendererObj.drawString(name, -strW / 2, -12, -1);
            }

            GlStateManager.enableTexture2D();
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.enableLighting();
            GlStateManager.disableBlend();
            GlStateManager.resetColor();
            GlStateManager.color(1f, 1f, 1f, 1f);
            GlStateManager.popMatrix();
        }
    }
}
