package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.util.AxisAlignedBB;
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

    private final Map<EntityArrow,    Deque<double[]>> arrowTrails = new ConcurrentHashMap<>(8);
    private final Map<EntityArrow,    int[]>            arrowStat   = new ConcurrentHashMap<>(8);
    private final Map<EntitySnowball, Deque<double[]>> snowTrails  = new ConcurrentHashMap<>(8);
    private final Map<EntitySnowball, int[]>            snowStat    = new ConcurrentHashMap<>(8);

    public ProjectileTrailModule() {
        super("Projectile Trail", Category.COMBAT);
        INSTANCE = this;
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

    public void onRenderWorld(World world, float pt) {
        if (world == null || !ModuleConfig.INSTANCE.isEnabled(this)) return;

        boolean doArrow  = arrows.getBoolean() && !arrowTrails.isEmpty();
        boolean doSnow   = snowballs.getBoolean() && !snowTrails.isEmpty();
        if (!doArrow && !doSnow) return;

        Minecraft mc = Minecraft.getMinecraft();
        Entity view = mc.getRenderViewEntity() != null ? mc.getRenderViewEntity() : mc.thePlayer;
        double cx = view.prevPosX + (view.posX - view.prevPosX) * pt;
        double cy = view.prevPosY + (view.posY - view.prevPosY) * pt + view.getEyeHeight();
        double cz = view.prevPosZ + (view.posZ - view.prevPosZ) * pt;
        
        float pitch = view.prevRotationPitch + (view.rotationPitch - view.prevRotationPitch) * pt;
        float yaw   = view.prevRotationYaw   + (view.rotationYaw   - view.prevRotationYaw)   * pt;

        if (doArrow) updateArrows(pt);
        if (doSnow)  updateSnowballs(pt);

        // recalc in case some lists emptied
        doArrow  = arrows.getBoolean() && !arrowTrails.isEmpty();
        doSnow   = snowballs.getBoolean() && !snowTrails.isEmpty();
        if (!doArrow && !doSnow) return;

        GlStateManager.pushMatrix();
        try {
            GL11.glLoadIdentity();
            GlStateManager.rotate(pitch, 1.0f, 0.0f, 0.0f);
            GlStateManager.rotate(yaw + 180.0f, 0.0f, 1.0f, 0.0f);
            
            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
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
                GL11.glPopAttrib();
            }
        } finally {
            // Restore color and blend state properly
            GlStateManager.resetColor();
            GlStateManager.color(1f, 1f, 1f, 1f);
            GL11.glColor4f(1f, 1f, 1f, 1f);
            
            // Ensure blend is disabled for sky rendering
            GlStateManager.disableBlend();
            
            GlStateManager.popMatrix();
        }
    }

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
        if (!trail.isEmpty()) {
            double[] head = trail.peekFirst();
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

            double headX = ent.lastTickPosX + (ent.posX - ent.lastTickPosX) * pt;
            double headY = ent.lastTickPosY + (ent.posY - ent.lastTickPosY) * pt;
            double headZ = ent.lastTickPosZ + (ent.posZ - ent.lastTickPosZ) * pt;

            int total = trail.size() + 1;
            
            boolean headVisible = true;
            if (occlude) {
                Vec3 camPos = new Vec3(cx, cy, cz);
                Vec3 headPos = new Vec3(headX, headY, headZ);
                MovingObjectPosition mop = mc.theWorld.rayTraceBlocks(camPos, headPos, false, true, false);
                headVisible = (mop == null || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK);
            }
            
            boolean drawing = false;
            if (headVisible) {
                GL11.glBegin(GL11.GL_LINE_STRIP);
                drawing = true;
                if (chroma) {
                    float hue = ((now % 3000L) / 3000f);
                    Color c0 = new Color(Color.HSBtoRGB(hue, 1f, 1f));
                    GlStateManager.color(c0.getRed() / 255f, c0.getGreen() / 255f, c0.getBlue() / 255f, a);
                } else {
                    GlStateManager.color(r, g, b, a);
                }
                GL11.glVertex3d(headX - cx, headY - cy, headZ - cz);
            }

            int i = 1;
            boolean prevVisible = headVisible;
            for (double[] pos : trail) {
                boolean visible = true;
                if (occlude) {
                    Vec3 camPos = new Vec3(cx, cy, cz);
                    Vec3 ptPos = new Vec3(pos[0], pos[1], pos[2]);
                    MovingObjectPosition mop = mc.theWorld.rayTraceBlocks(camPos, ptPos, false, true, false);
                    visible = (mop == null || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK);
                }
                
                if (visible != prevVisible) {
                    if (drawing) { GL11.glEnd(); drawing = false; }
                    if (visible) { GL11.glBegin(GL11.GL_LINE_STRIP); drawing = true; }
                }
                
                if (visible) {
                    if (!drawing) { GL11.glBegin(GL11.GL_LINE_STRIP); drawing = true; }
                    float prog = (float) i / total;
                    float alpha = a * (1.0f - prog);
                    if (chroma) {
                        float hue = ((now % 3000L) / 3000f) - prog * 0.25f;
                        Color c = new Color(Color.HSBtoRGB(hue, 1f, 1f));
                        GlStateManager.color(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f, alpha);
                    } else {
                        GlStateManager.color(r, g, b, alpha);
                    }
                    GL11.glVertex3d(pos[0] - cx, pos[1] - cy, pos[2] - cz);
                }
                prevVisible = visible;
                i++;
            }
            if (drawing) GL11.glEnd();
        }
    }
}