package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.*;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * ThrowPreviewModule
 * ==================
 * Draws a dashed red trajectory arc in 3D world-space showing exactly where
 * the player's currently-held throwable / charged bow will travel.
 */
public class ThrowPreviewModule extends Module {

    public static ThrowPreviewModule INSTANCE;

    // ── Settings ─────────────────────────────────────────────────────────────
    public final Setting showBow;
    public final Setting showSnowball;
    public final Setting showEnderPearl;
    public final Setting showPotion;
    public final Setting showFireball;
    public final Setting dashLength;

    // ── Physics constants ─────────────────────────────────────────────────────
    private static final double DRAG           = 0.99;
    private static final double GRAVITY_ARROW  = 0.05;   
    private static final double GRAVITY_THROW  = 0.03;   
    private static final double GRAVITY_POTION = 0.05;   

    private static final int SIM_TICKS = 120;

    public ThrowPreviewModule() {
        super("Throw Preview", Category.COMBAT);

        new Setting(this, "Show For");
        this.showBow        = new Setting(this, "Bow").setDefault(true);
        this.showSnowball   = new Setting(this, "Snowball / Egg").setDefault(true);
        this.showEnderPearl = new Setting(this, "Ender Pearl").setDefault(true);
        this.showPotion     = new Setting(this, "Potion Throw").setDefault(true);
        this.showFireball   = new Setting(this, "Fireball").setDefault(true);

        new Setting(this, "Style");
        this.dashLength = new Setting(this, "Dash Length")
                .setDefault(2.5f).setRange(0.5f, 6.0f, 0.5f);

        ThrowPreviewModule.INSTANCE = this;
    }

    // ── Main render method ────────────────────────────────────────────────────

    public void onRenderWorld(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) return;
        if (!ModuleConfig.INSTANCE.isEnabled(this)) return;

        // Block rendering in Third-Person View
        if (mc.gameSettings.thirdPersonView != 0) return;

        EntityPlayer player = mc.thePlayer;
        ItemStack held = player.getCurrentEquippedItem();
        if (held == null) return;

        Item item = held.getItem();

        // ── Determine launch speed + gravity from item type ───────────────────
        double speed;
        double gravity;

        if (item == Items.bow) {
            if (!showBow.getBoolean()) return;
            if (!player.isUsingItem()) return;   

            int charge = held.getMaxItemUseDuration() - player.getItemInUseCount();
            float f = charge / 20.0f;
            f = (f * f + f * 2.0f) / 3.0f;
            if (f < 0.1f) return;   
            f = Math.min(f, 1.0f);
            speed   = f * 3.0; 
            gravity = GRAVITY_ARROW;

        } else if (item == Items.snowball || item == Items.egg) {
            if (!showSnowball.getBoolean()) return;
            speed   = 1.9;
            gravity = 0.02;

        } else if (item == Items.ender_pearl) {
            if (!showEnderPearl.getBoolean()) return;
            speed   = 1.5;
            gravity = GRAVITY_THROW;

        } else if (item instanceof ItemPotion && ItemPotion.isSplash(held.getItemDamage())) {
            if (!showPotion.getBoolean()) return;
            speed   = 0.5;
            gravity = GRAVITY_POTION;

        } else if (item == Items.fire_charge) {
            if (!showFireball.getBoolean()) return;
            speed   = 1.5;
            gravity = 0.0;

        } else {
            return;
        }

        // ── 1. FIXED CAMERA CALCULATION ───────────────────────────────────────
        // We calculate the exact camera coordinates directly from the view entity 
        // to prevent ANY desync issues caused by RenderManager lag.
        Entity view = mc.getRenderViewEntity() == null ? player : mc.getRenderViewEntity();
        double renderX = view.lastTickPosX + (view.posX - view.lastTickPosX) * partialTicks;
        double renderY = view.lastTickPosY + (view.posY - view.lastTickPosY) * partialTicks + view.getEyeHeight();
        double renderZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partialTicks;

        // Player look angles
        float yaw   = player.prevRotationYaw   + (player.rotationYaw   - player.prevRotationYaw)   * partialTicks;
        float pitch = player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks;

        // Origin of throw (slightly offset from player's exact position)
        double px = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks;
        double py = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks + player.getEyeHeight() - 0.1D;
        double pz = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks;

        px -= (double)(MathHelper.cos(yaw / 180.0F * (float)Math.PI) * 0.16F);
        pz -= (double)(MathHelper.sin(yaw / 180.0F * (float)Math.PI) * 0.16F);

        // Velocity math
        float throwOffset = 0.0f;
        if (item instanceof ItemPotion && ItemPotion.isSplash(held.getItemDamage())) {
            throwOffset = -20.0f;
        }

        double vx = (double)(-MathHelper.sin(yaw / 180.0F * (float)Math.PI) * MathHelper.cos(pitch / 180.0F * (float)Math.PI));
        double vy = (double)(-MathHelper.sin((pitch + throwOffset) / 180.0F * (float)Math.PI));
        double vz = (double)( MathHelper.cos(yaw / 180.0F * (float)Math.PI) * MathHelper.cos(pitch / 180.0F * (float)Math.PI));

        double length = MathHelper.sqrt_double(vx * vx + vy * vy + vz * vz);
        vx = (vx / length) * speed;
        vy = (vy / length) * speed;
        vz = (vz / length) * speed;

        // ── 2. Simulate trajectory ─────────────────────────────────────────────
        double[] pts     = new double[(SIM_TICKS + 1) * 3];
        int      nPts    = 0;
        double[] hitVec  = null;
        EnumFacing hitFace = null;

        pts[0] = px; pts[1] = py; pts[2] = pz;
        nPts = 1;

        // Record launch Y so the void-break is relative to the island height
        // (e.g. BedWars platforms at Y≈70).  Fixed Y<-10 was misleading for
        // floating-island maps: the preview dived 80+ blocks into the void,
        // making the initial direction look wrong.  60-block relative cap is
        // enough to show the full arc for any practical throw distance.
        final double startPy = py;

        for (int i = 0; i < SIM_TICKS; i++) {
            double prevPx = px, prevPy = py, prevPz = pz;

            px += vx;
            py += vy;
            pz += vz;
            vx *= DRAG;
            vz *= DRAG;
            vy  = vy * DRAG - gravity;

            Vec3 posBefore = new Vec3(prevPx, prevPy, prevPz);
            Vec3 posAfter  = new Vec3(px, py, pz);

            MovingObjectPosition mop = mc.theWorld.rayTraceBlocks(posBefore, posAfter, false, true, false);

            if (mop != null) {
                posAfter = new Vec3(mop.hitVec.xCoord, mop.hitVec.yCoord, mop.hitVec.zCoord);
            }

            List<Entity> list = mc.theWorld.getEntitiesWithinAABBExcludingEntity(mc.thePlayer, 
                new AxisAlignedBB(prevPx, prevPy, prevPz, px, py, pz).expand(1.0, 1.0, 1.0));
            
            double bestDist = 0;
            for (Entity e : list) {
                if (e.canBeCollidedWith() && e != mc.thePlayer) {
                    float size = 0.3f;
                    AxisAlignedBB aabb = e.getEntityBoundingBox().expand(size, size, size);
                    MovingObjectPosition intercept = aabb.calculateIntercept(posBefore, posAfter);
                    
                    if (intercept != null) {
                        double dist = posBefore.distanceTo(intercept.hitVec);
                        if (dist < bestDist || bestDist == 0) {
                            bestDist = dist;
                            mop = intercept;
                        }
                    }
                }
            }

            if (mop != null) {
                px = mop.hitVec.xCoord;
                py = mop.hitVec.yCoord;
                pz = mop.hitVec.zCoord;
                hitVec  = new double[]{px, py, pz};
                hitFace = mop.sideHit;
                pts[nPts * 3]     = px;
                pts[nPts * 3 + 1] = py;
                pts[nPts * 3 + 2] = pz;
                nPts++;
                break;
            }

            pts[nPts * 3]     = px;
            pts[nPts * 3 + 1] = py;
            pts[nPts * 3 + 2] = pz;
            nPts++;

            if (py < startPy - 60.0) break;  // cap vertical fall to 60 blocks below launch point
        }

        if (nPts < 2) return;

        // ── 3. Rendering ───────────────────────────────────────────────────────
        RenderManager rm = mc.getRenderManager();

        GlStateManager.pushMatrix();
        try {
            // We NO LONGER use glLoadIdentity() because it clears the world camera matrix.
            // Instead, we just translate relative to the current camera position.
            // (onRenderWorld is called after camera setup).
            
            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GlStateManager.depthMask(false);
            GlStateManager.enableDepth();
            GlStateManager.disableCull();
            GL11.glEnable(GL11.GL_LINE_SMOOTH);
            GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);

            GL11.glLineWidth(3.0f);
            GL11.glBegin(GL11.GL_LINE_STRIP);
            for (int i = 0; i < nPts; i++) {
                float prog  = (float) i / (nPts - 1);       
                float alpha = 1.0f - prog * 0.72f;          
                GlStateManager.color(1.0f, 0.08f + prog * 0.08f, 0.08f, alpha);
                // Render perfectly aligned to camera
                GL11.glVertex3d(pts[i * 3] - renderX, pts[i * 3 + 1] - renderY, pts[i * 3 + 2] - renderZ);
            }
            GL11.glEnd();

            if (hitVec != null && hitFace != null) {
                double hx = hitVec[0] - renderX;
                double hy = hitVec[1] - renderY;
                double hz = hitVec[2] - renderZ;
                final double HS  = 0.505;   
                final double NUD = 0.002;   

                GL11.glBegin(GL11.GL_QUADS);
                GlStateManager.color(1.0f, 0.18f, 0.18f, 0.35f);
                renderFaceQuad(hx, hy, hz, HS, NUD, hitFace);
                GL11.glEnd();

                GL11.glLineWidth(1.5f);
                GL11.glBegin(GL11.GL_LINE_LOOP);
                GlStateManager.color(1.0f, 0.30f, 0.30f, 0.90f);
                renderFaceQuad(hx, hy, hz, HS, NUD, hitFace);
                GL11.glEnd();
            }
        } finally {
            // ── 4. PREVENT GL LEAK (RED SCREEN FIX) ────────────────────────────────
            // Reset tất cả GL states về mặc định
            GL11.glPopAttrib();
            
            // Reset màu về trắng
            GlStateManager.resetColor();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            
            // Bật lại các states cần thiết cho rendering bình thường
            GlStateManager.enableCull();
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
            
            // Tắt blend và line smooth
            GlStateManager.disableBlend();
            GL11.glDisable(GL11.GL_LINE_SMOOTH);
            
            // Reset blend function về mặc định
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            
            // Reset line width về mặc định
            GL11.glLineWidth(1.0f);
            
            GlStateManager.popMatrix();
        }
    }

    private static void renderFaceQuad(double hx, double hy, double hz,
                                       double HS, double NUD, EnumFacing face) {
        // NOTE: avoid switch(EnumFacing) — it creates a synthetic $1 inner class that
        // fails to load under LaunchWrapper obfuscation (NoClassDefFoundError / NPE).
        if (face == EnumFacing.UP) {
            GL11.glVertex3d(hx - HS, hy + NUD, hz - HS);
            GL11.glVertex3d(hx + HS, hy + NUD, hz - HS);
            GL11.glVertex3d(hx + HS, hy + NUD, hz + HS);
            GL11.glVertex3d(hx - HS, hy + NUD, hz + HS);
        } else if (face == EnumFacing.DOWN) {
            GL11.glVertex3d(hx - HS, hy - NUD, hz - HS);
            GL11.glVertex3d(hx - HS, hy - NUD, hz + HS);
            GL11.glVertex3d(hx + HS, hy - NUD, hz + HS);
            GL11.glVertex3d(hx + HS, hy - NUD, hz - HS);
        } else if (face == EnumFacing.NORTH) {
            GL11.glVertex3d(hx - HS, hy - HS, hz - NUD);
            GL11.glVertex3d(hx + HS, hy - HS, hz - NUD);
            GL11.glVertex3d(hx + HS, hy + HS, hz - NUD);
            GL11.glVertex3d(hx - HS, hy + HS, hz - NUD);
        } else if (face == EnumFacing.SOUTH) {
            GL11.glVertex3d(hx - HS, hy - HS, hz + NUD);
            GL11.glVertex3d(hx - HS, hy + HS, hz + NUD);
            GL11.glVertex3d(hx + HS, hy + HS, hz + NUD);
            GL11.glVertex3d(hx + HS, hy - HS, hz + NUD);
        } else if (face == EnumFacing.WEST) {
            GL11.glVertex3d(hx - NUD, hy - HS, hz - HS);
            GL11.glVertex3d(hx - NUD, hy + HS, hz - HS);
            GL11.glVertex3d(hx - NUD, hy + HS, hz + HS);
            GL11.glVertex3d(hx - NUD, hy - HS, hz + HS);
        } else if (face == EnumFacing.EAST) {
            GL11.glVertex3d(hx + NUD, hy - HS, hz - HS);
            GL11.glVertex3d(hx + NUD, hy - HS, hz + HS);
            GL11.glVertex3d(hx + NUD, hy + HS, hz + HS);
            GL11.glVertex3d(hx + NUD, hy + HS, hz - HS);
        }
    }
}