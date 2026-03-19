package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Projectile Trail — draws a smooth line following arrows and snowballs.
 *
 * Rendering approach (mirrors ThrowPreviewModule which is known-correct):
 *  1. Push matrix, glLoadIdentity — start with a clean modelview.
 *  2. Apply INTERPOLATED camera rotations (prevPitch + delta*pt) — must match
 *     vanilla setupCameraTransform exactly, otherwise distant arrow appears offset.
 *  3. Camera origin = interpolated eye position (foot Y + getEyeHeight).
 *  4. Submit vertices as (worldPos - cameraEye) so they land in camera space.
 */
public class ProjectileTrailModule extends Module {

    public static ProjectileTrailModule INSTANCE;

    // ── Settings ─────────────────────────────────────────────────────────────
    public final Setting arrows;
    public final Setting snowballs;
    public final Setting trailColor;
    public final Setting rainbow;
    public final Setting width;
    public final Setting timeout;
    public final Setting occludeBlocks;

    // ── State ────────────────────────────────────────────────────────────────
    private static final int MAX_PTS        = 48;
    private static final int STATIONARY_MAX = 3;

    // double[3] = {x,y,z} — avoids Vec3 allocation per point
    private final Map<EntityArrow,    Deque<double[]>> arrowTrails = new ConcurrentHashMap<>(8);
    private final Map<EntityArrow,    int[]>            arrowStat   = new ConcurrentHashMap<>(8);
    private final Map<EntitySnowball, Deque<double[]>> snowTrails  = new ConcurrentHashMap<>(8);
    private final Map<EntitySnowball, int[]>            snowStat    = new ConcurrentHashMap<>(8);

    public ProjectileTrailModule() {
        super("Projectile Trail");
        new Setting(this, "Trail Options");
        this.arrows    = new Setting(this, "Arrows").setDefault(true);
        this.snowballs = new Setting(this, "Snowballs").setDefault(true);
        this.trailColor = new Setting(this, "Color")
                .setDefault(new Color(0, 170, 255).getRGB(), 0);
        this.rainbow   = new Setting(this, "Rainbow").setDefault(false);
        this.width     = new Setting(this, "Width").setDefault(2.0f).setRange(0.5f, 5.0f, 0.5f);
        this.timeout   = new Setting(this, "Length (s)").setDefault(3.0f).setRange(1.0f, 10.0f, 0.5f);
        this.occludeBlocks = new Setting(this, "Occlude Blocks").setDefault(true);
        ProjectileTrailModule.INSTANCE = this;
    }

    // ── Tick Logic (20 TPS) ──────────────────────────────────────────────────

    public void onTick(World world) {
        if (world == null || !ModuleConfig.INSTANCE.isEnabled(this)) {
            arrowTrails.clear(); arrowStat.clear();
            snowTrails.clear();  snowStat.clear();
            return;
        }

        if (arrows.getBoolean()) {
            for (Entity entity : world.loadedEntityList) {
                if (entity instanceof EntityArrow) {
                    EntityArrow a = (EntityArrow) entity;
                    if (!a.isDead) {
                        arrowTrails.putIfAbsent(a, new ArrayDeque<>(MAX_PTS + 2));
                        arrowStat.putIfAbsent(a, new int[]{0});
                    }
                }
            }
        }

        if (snowballs.getBoolean()) {
            for (Entity entity : world.loadedEntityList) {
                if (entity instanceof EntitySnowball) {
                    EntitySnowball s = (EntitySnowball) entity;
                    if (!s.isDead) {
                        snowTrails.putIfAbsent(s, new ArrayDeque<>(MAX_PTS + 2));
                        snowStat.putIfAbsent(s, new int[]{0});
                    }
                }
            }
        }
    }

    public void onWorldUnload() {
        arrowTrails.clear(); arrowStat.clear();
        snowTrails.clear();  snowStat.clear();
    }

    // ── Render Logic (Every Frame) ───────────────────────────────────────────

    public void onRenderWorld(World world, float pt) {
        if (world == null || !ModuleConfig.INSTANCE.isEnabled(this)) return;

        boolean doArrow  = arrows.getBoolean() && !arrowTrails.isEmpty();
        boolean doSnow   = snowballs.getBoolean() && !snowTrails.isEmpty();
        if (!doArrow && !doSnow) return;

        Minecraft mc = Minecraft.getMinecraft();
        // Fixed: Sử dụng prevPos để tránh lỗi private access của renderPosX/Y/Z
        // Camera eye: interpolated, same formula as vanilla setupCameraTransform.
        Entity view = mc.getRenderViewEntity() != null ? mc.getRenderViewEntity() : mc.thePlayer;
        double cx = view.prevPosX + (view.posX - view.prevPosX) * pt;
        double cy = view.prevPosY + (view.posY - view.prevPosY) * pt + view.getEyeHeight();
        double cz = view.prevPosZ + (view.posZ - view.prevPosZ) * pt;
        // Interpolated angles — vanilla setupCameraTransform uses these, NOT rm.playerViewX/Y.
        // rm.playerViewX/Y are non-interpolated; at distance even 1° off = ~0.5 block visual shift.
        float pitch = view.prevRotationPitch + (view.rotationPitch - view.prevRotationPitch) * pt;
        float yaw   = view.prevRotationYaw   + (view.rotationYaw   - view.prevRotationYaw)   * pt;

        if (doArrow) updateArrows(pt);
        if (doSnow)  updateSnowballs(pt);

        // recalc in case some lists emptied
        doArrow  = arrows.getBoolean() && !arrowTrails.isEmpty();
        doSnow   = snowballs.getBoolean() && !snowTrails.isEmpty();
        if (!doArrow && !doSnow) return;

        GlStateManager.pushMatrix();
        // Reconstruct the exact camera matrix vanilla uses in setupCameraTransform:
        //   Rx(interpolated_pitch) * Ry(interpolated_yaw + 180)
        // Vertices submitted as (worldPos - cameraEye) → correct camera-space position.
        GL11.glLoadIdentity();
        GlStateManager.rotate(pitch, 1.0f, 0.0f, 0.0f);
        GlStateManager.rotate(yaw + 180.0f, 0.0f, 1.0f, 0.0f);
        try {
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GlStateManager.enableDepth();
            GlStateManager.depthMask(false);
            GL11.glLineWidth(width.getFloat());
            GL11.glEnable(GL11.GL_LINE_SMOOTH);
            GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);

            int color = trailColor.getColor();
            float r = ((color >> 16) & 0xFF) / 255f;
            float g = ((color >> 8) & 0xFF) / 255f;
            float b = (color & 0xFF) / 255f;
            float a = ((color >> 24) & 0xFF) / 255f;
            boolean chroma = rainbow.getBoolean();

            if (doArrow)  renderTrails(arrowTrails, pt, cx, cy, cz, r, g, b, a, chroma);
            if (doSnow)   renderTrails(snowTrails,  pt, cx, cy, cz, r, g, b, a, chroma);
        } finally {
            GL11.glDisable(GL11.GL_LINE_SMOOTH);
            GlStateManager.depthMask(true);
            // Reset GlStateManager's color cache before restoring white — the trail
            // uses raw GL11.glColor4f() which bypasses GlStateManager's tracking,
            // so the cache still thinks the color is (1,1,1,1) and would skip the
            // actual glColor4f call, leaving the color dirty and causing the hotbar
            // to render dim/dark.
            GlStateManager.resetColor();
            GlStateManager.color(1f, 1f, 1f, 1f);
            GlStateManager.disableBlend();
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.popMatrix();
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    // Reflection to check if arrow is stuck
    private static Field inGroundField;
    static {
        try {
            inGroundField = EntityArrow.class.getDeclaredField("inGround");
        } catch (NoSuchFieldException e) {
            try { inGroundField = EntityArrow.class.getDeclaredField("field_70254_i"); } catch (Exception ignored) {}
        }
        if (inGroundField != null) inGroundField.setAccessible(true);
    }

    private boolean isArrowInGround(EntityArrow arrow) {
        try {
            return inGroundField != null && inGroundField.getBoolean(arrow);
        } catch (Exception e) { return false; }
    }

    private void updateArrows(float pt) {
        Iterator<Map.Entry<EntityArrow, Deque<double[]>>> it = arrowTrails.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<EntityArrow, Deque<double[]>> e = it.next();
            EntityArrow arrow = e.getKey();
            if (arrow.isDead || isArrowInGround(arrow)) {
                it.remove(); arrowStat.remove(arrow); continue;
            }
            // Remove when stationary — same as snowballs; previously this only did
            // `continue`, leaving a forever-frozen trail floating in the sky.
            if (checkStationary(e.getValue(), arrow, arrowStat)) {
                it.remove(); arrowStat.remove(arrow); continue;
            }
            addPoint(e.getValue(), arrow, pt);
        }
    }

    private void updateSnowballs(float pt) {
        Iterator<Map.Entry<EntitySnowball, Deque<double[]>>> it = snowTrails.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<EntitySnowball, Deque<double[]>> e = it.next();
            EntitySnowball s = e.getKey();
            if (s.isDead) { it.remove(); snowStat.remove(s); continue; }
            if (checkStationary(e.getValue(), s, snowStat)) { it.remove(); snowStat.remove(s); continue; }
            addPoint(e.getValue(), s, pt);
        }
    }

    private <T extends Entity> boolean checkStationary(Deque<double[]> trail, T e, Map<T, int[]> statMap) {
        // Entity is stationary if it didn't move during the last physics tick.
        if (Math.abs(e.posX - e.lastTickPosX) < 1e-5 && Math.abs(e.posY - e.lastTickPosY) < 1e-5
                && Math.abs(e.posZ - e.lastTickPosZ) < 1e-5) {
            int[] st = statMap.getOrDefault(e, new int[]{0});
            if (++st[0] >= STATIONARY_MAX) return true;
            statMap.put(e, st);
        } else {
            int[] st = statMap.getOrDefault(e, new int[]{0});
            st[0] = 0;
            statMap.put(e, st);
        }
        return false;
    }

    private void addPoint(Deque<double[]> trail, Entity e, float pt) {
        // Store current position (posX/Y/Z) which is the entity's actual position
        // This ensures the trail follows the projectile accurately
        if (!trail.isEmpty()) {
            double[] head = trail.peekFirst();
            // Check if position changed significantly
            if (Math.abs(e.posX - head[0]) < 1e-6
                    && Math.abs(e.posY - head[1]) < 1e-6
                    && Math.abs(e.posZ - head[2]) < 1e-6) return;
        }
        trail.addFirst(new double[]{e.posX, e.posY, e.posZ});
        long maxPts = (long) (timeout.getFloat() * 20);
        while (trail.size() > maxPts) trail.removeLast();
        while (trail.size() > MAX_PTS) trail.removeLast();
    }

    private <T extends Entity> void renderTrails(Map<T, Deque<double[]>> trails,
                                                  float pt,
                                                  double cx, double cy, double cz,
                                                  float r, float g, float b, float a,
                                                  boolean chroma) {
        long now = System.currentTimeMillis();
        Minecraft mc = Minecraft.getMinecraft();
        boolean occlude = occludeBlocks.getBoolean();
        
        for (Map.Entry<T, Deque<double[]>> entry : trails.entrySet()) {
            T ent   = entry.getKey();
            Deque<double[]> trail = entry.getValue();
            if (trail.isEmpty()) continue;

            // Vertex 0: live interpolated position
            double headX = ent.lastTickPosX + (ent.posX - ent.lastTickPosX) * pt;
            double headY = ent.lastTickPosY + (ent.posY - ent.lastTickPosY) * pt;
            double headZ = ent.lastTickPosZ + (ent.posZ - ent.lastTickPosZ) * pt;

            int total = trail.size() + 1;
            GL11.glBegin(GL11.GL_LINE_STRIP);
            
            // Check occlusion for head vertex
            boolean headVisible = true;
            if (occlude) {
                Vec3 camPos = new Vec3(cx, cy, cz);
                Vec3 headPos = new Vec3(headX, headY, headZ);
                MovingObjectPosition mop = mc.theWorld.rayTraceBlocks(camPos, headPos, false, true, false);
                headVisible = (mop == null || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK);
            }
            
            if (headVisible) {
                if (chroma) {
                    float hue = ((now % 3000L) / 3000f);
                    hue = ((hue % 1f) + 1f) % 1f;
                    Color c0 = new Color(Color.HSBtoRGB(hue, 1f, 1f));
                    GlStateManager.color(c0.getRed() / 255f, c0.getGreen() / 255f, c0.getBlue() / 255f, a);
                } else {
                    GlStateManager.color(r, g, b, a);
                }
                GL11.glVertex3d(headX - cx, headY - cy, headZ - cz);
            }

            // Render trail points with occlusion check
            int i = 1;
            double prevX = headX, prevY = headY, prevZ = headZ;
            boolean prevVisible = headVisible;
            
            for (double[] pos : trail) {
                boolean visible = true;
                if (occlude) {
                    Vec3 camPos = new Vec3(cx, cy, cz);
                    Vec3 pointPos = new Vec3(pos[0], pos[1], pos[2]);
                    MovingObjectPosition mop = mc.theWorld.rayTraceBlocks(camPos, pointPos, false, true, false);
                    visible = (mop == null || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK);
                }
                
                // If visibility changed, end current strip and start new one
                if (visible != prevVisible) {
                    GL11.glEnd();
                    if (visible) {
                        GL11.glBegin(GL11.GL_LINE_STRIP);
                    }
                }
                
                if (visible) {
                    float prog  = (float) i / total;
                    float alpha = a * (1.0f - prog);
                    if (chroma) {
                        float hue = ((now % 3000L) / 3000f) - prog * 0.25f;
                        hue = ((hue % 1f) + 1f) % 1f;
                        Color c = new Color(Color.HSBtoRGB(hue, 1f, 1f));
                        GlStateManager.color(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f, alpha);
                    } else {
                        GlStateManager.color(r, g, b, alpha);
                    }
                    GL11.glVertex3d(pos[0] - cx, pos[1] - cy, pos[2] - cz);
                }
                
                prevX = pos[0];
                prevY = pos[1];
                prevZ = pos[2];
                prevVisible = visible;
                i++;
            }
            GL11.glEnd();
        }
    }

}