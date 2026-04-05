package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import java.awt.Color;

import java.util.ConcurrentModificationException;

/**
 * RadarModule
 * ===========
 * Circular HUD radar with a rotating sweep line.
 * Displays nearby players as red blips that light up as the sweep crosses them.
 * The radar "North" (top) always points in the direction the player is facing.
 */
public class RadarModule extends IModuleRenderer {

    public static RadarModule INSTANCE;

    // ── Settings ─────────────────────────────────────────────────────────────
    public final Setting radarRange;
    public final Setting radarSize;
    public final Setting sweepSpeed;
    public final Setting showNames;
    public final Setting showBackground;
    public final Setting backgroundColor;
    public final Setting enemyColor;

    public RadarModule() {
        super("Radar", Category.COMBAT);
        INSTANCE = this;

        new Setting(this, "Radar Options");
        this.radarRange  = new Setting(this, "Range (blocks)").setDefault(80).setRange(20, 200, 10);
        this.radarSize   = new Setting(this, "Size (px)").setDefault(90).setRange(20, 140, 5);
        this.sweepSpeed  = new Setting(this, "Sweep Speed").setDefault(3.0f).setRange(1.0f, 8.0f, 0.5f);
        this.showNames   = new Setting(this, "Show Names").setDefault(false);
        this.showBackground = new Setting(this, "Show Background").setDefault(true);
        this.backgroundColor = new Setting(this, "Background Color").setDefault(new Color(10, 20, 10, 160).getRGB(), 0);
        this.enemyColor = new Setting(this, "Enemy Color").setDefault(new Color(255, 45, 45).getRGB(), 0);
    }

    @Override public int getWidth()  { return radarSize.getInt() * 2; }
    @Override public int getHeight() { return radarSize.getInt() * 2; }

    // ── Main render ───────────────────────────────────────────────────────────

    @Override
    public void render(float ox, float oy) {
        if (mc.theWorld == null || mc.thePlayer == null) return;

        int   radius = radarSize.getInt();
        float cx     = ox + radius;        // screen-space centre x
        float cy     = oy + radius;        // screen-space centre y
        float range  = radarRange.getInt();
        float spd    = sweepSpeed.getFloat();    // seconds per full revolution

        // Clockwise sweep angle in standard math convention (0 = right, CCW positive).
        // We offset by −π/2 so that 0 sweep = top (North facing direction of player).
        double sweepMath = ((System.currentTimeMillis() % (long)(spd * 1000.0))
                            / (spd * 1000.0)) * 2.0 * Math.PI - Math.PI / 2.0;

        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableDepth();
        GlStateManager.disableCull();
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);

        // Clip drawing to the circle using scissor-like stencil approach:
        // easier here — just don't clip, blips near edge are clamped manually.

        // ── Background circle ─────────────────────────────────────────────────
        if (showBackground.getBoolean()) {
            int bg = backgroundColor.getColor();
            float bgR = ((bg >> 16) & 0xFF) / 255f;
            float bgG = ((bg >> 8) & 0xFF) / 255f;
            float bgB = (bg & 0xFF) / 255f;
            float bgA = ((bg >> 24) & 0xFF) / 255f;
            drawFilledCircle(cx, cy, radius, bgR, bgG, bgB, bgA);
        }

        // ── Sweep sector (trailing wedge) ─────────────────────────────────────
        drawSweepSector(cx, cy, radius, sweepMath);

        // ── Range rings ───────────────────────────────────────────────────────
        GL11.glLineWidth(0.8f);
        GL11.glColor4f(0.2f, 0.55f, 0.2f, 0.40f);
        drawCircleOutline(cx, cy, radius / 2.0f, 64);
        GL11.glColor4f(0.2f, 0.55f, 0.2f, 0.25f);
        drawCircleOutline(cx, cy, radius, 96);

        // ── Cross-hair lines ──────────────────────────────────────────────────
        GL11.glLineWidth(0.7f);
        GL11.glColor4f(0.2f, 0.5f, 0.2f, 0.30f);
        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex2f(cx - radius, cy); GL11.glVertex2f(cx + radius, cy);
        GL11.glVertex2f(cx, cy - radius); GL11.glVertex2f(cx, cy + radius);
        GL11.glEnd();

        // Normalise player yaw to [0, 360)
        float playerYaw = ((mc.thePlayer.rotationYaw % 360f) + 360f) % 360f;

        // Cardinal labels: each label is placed at the screen angle corresponding
        // to that world direction relative to what the player is currently facing.
        //
        // CARD = {"N","E","S","W"} → world yaws {180,270,0,90} in MC convention.
        // World yaw for CARD[i] = ((i + 2) * 90) % 360.
        // Screen angle (top = -90°) = worldYaw - playerYaw - 90.
        //   = (i+2)*90 - playerYaw - 90 = (i+1)*90 - playerYaw
        final String[] CARD = {"N", "E", "S", "W"};
        GlStateManager.enableTexture2D();
        for (int i = 0; i < 4; i++) {
            double ang = Math.toRadians((i + 1) * 90.0 - playerYaw);
            float tx = cx + (float)(Math.cos(ang) * (radius - 5));
            float ty = cy + (float)(Math.sin(ang) * (radius - 5));
            boolean isNorth = i == 0;
            mc.fontRendererObj.drawString(CARD[i],
                tx - mc.fontRendererObj.getStringWidth(CARD[i]) / 2.0f,
                ty - 3.5f,
                isNorth ? 0xFFFF4444 : 0xFF88FF88, true);
        }
        GlStateManager.disableTexture2D();

        // ── Enemy blips ───────────────────────────────────────────────────────
        EntityPlayer self = mc.thePlayer;
        try {
            for (Object obj : mc.theWorld.playerEntities) {
                if (!(obj instanceof EntityPlayer)) continue;
                EntityPlayer target = (EntityPlayer) obj;
                if (target == self) continue;
                
                // Chỉ Admin mới thấy thực thể Tàng hình trên Radar
                if (target.isInvisible() && !me.ethan.sceclient.utils.RoleManager.INSTANCE.isLocalAdmin()) continue;

                if (isTeammate(self, target)) continue;

                double dx   = target.posX - self.posX;
                double dz   = target.posZ - self.posZ;
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > range) continue;

                double yawRad = Math.toRadians(playerYaw);
                // Rotate world delta by player yaw so forward (player's facing
                // direction) maps to UP on the radar (negative screen-Y).
                //
                // MC yaw convention: 0=South(+Z), 90=West(-X), 180=North(-Z), 270=East(+X)
                // forward in world = (-sin(yaw), cos(yaw)) in (x,z)
                // right  in world = (-cos(yaw), -sin(yaw)) in (x,z)  [strafe-right = -X when yaw=0]
                //
                // radar_x  = dot(delta_xz, right_dir)  = -(dx*cos + dz*sin)
                // radar_z  = dot(delta_xz, -forward)   =  dx*sin  - dz*cos
                double rx = -(dx * Math.cos(yawRad) + dz * Math.sin(yawRad));
                double rz =   dx * Math.sin(yawRad) - dz * Math.cos(yawRad);

                float sx = cx + (float)(rx / range * radius);
                float sz = cy + (float)(rz / range * radius);

                // Clamp to circle border if out-of-range on screen
                float dxS = sx - cx, dzS = sz - cy;
                double dr = Math.sqrt(dxS * dxS + dzS * dzS);
                float blipBound = radius - 4;
                if (dr > blipBound) {
                    sx = cx + (float)(dxS / dr * blipBound);
                    sz = cy + (float)(dzS / dr * blipBound);
                }

                // Brightness: lit brightly just after sweep crosses this blip
                double blipAng = Math.atan2(sz - cy, sx - cx);
                double delta = (sweepMath - blipAng + 4 * Math.PI) % (2.0 * Math.PI);
                // Fade out over 180 degrees (factor 2.0) for a longer, more visible trail
                float  bright = (float) Math.max(0.0, 1.0 - delta / (2.0 * Math.PI) * 2.0);

                int ec = enemyColor.getColor();
                float eR = ((ec >> 16) & 0xFF) / 255f;
                float eG = ((ec >> 8) & 0xFF) / 255f;
                float eB = (ec & 0xFF) / 255f;
                float eA = ((ec >> 24) & 0xFF) / 255f;

                // Flash effect when swept (mix with white based on brightness)
                float r = eR + (1f - eR) * bright * 0.5f;
                float g = eG + (1f - eG) * bright * 0.5f;
                float b = eB + (1f - eB) * bright * 0.5f;
                // Real radar: invisible (alpha 0) when not swept, fades in to max alpha
                float a = eA * bright;

                drawFilledCircle(sx, sz, 3.0f, r, g, b, a);

                if (showNames.getBoolean()) {
                    int textAlpha = (int)(255 * bright);
                    if (textAlpha > 4) {
                        GlStateManager.enableTexture2D();
                        mc.fontRendererObj.drawString(target.getName(),
                            sx - mc.fontRendererObj.getStringWidth(target.getName()) / 2.0f,
                            sz + 4f, (textAlpha << 24) | 0xFF88AA, true);
                        GlStateManager.disableTexture2D();
                    }
                }
            }
        } catch (ConcurrentModificationException ignored) {}

        // ── Self marker (solid green triangle → top) ──────────────────────────
        GL11.glColor4f(0.2f, 1.0f, 0.4f, 1.0f);
        GL11.glBegin(GL11.GL_TRIANGLES);
        GL11.glVertex2f(cx,      cy - 5.5f);
        GL11.glVertex2f(cx - 3f, cy + 3f);
        GL11.glVertex2f(cx + 3f, cy + 3f);
        GL11.glEnd();

        // ── Restore ───────────────────────────────────────────────────────────
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(1f);
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    // ── GL primitives ─────────────────────────────────────────────────────────

    private static void drawFilledCircle(float cx, float cy, float r,
                                          float red, float green, float blue, float alpha) {
        int segs = Math.max(24, (int)(r * 2));
        GL11.glColor4f(red, green, blue, alpha);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2f(cx, cy);
        for (int i = 0; i <= segs; i++) {
            double a = 2.0 * Math.PI * i / segs;
            GL11.glVertex2f(cx + (float)(Math.cos(a) * r),
                            cy + (float)(Math.sin(a) * r));
        }
        GL11.glEnd();
    }

    private static void drawCircleOutline(float cx, float cy, float r, int segs) {
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i <= segs; i++) {
            double a = 2.0 * Math.PI * i / segs;
            GL11.glVertex2f(cx + (float)(Math.cos(a) * r),
                            cy + (float)(Math.sin(a) * r));
        }
        GL11.glEnd();
    }

    /**
     * Sweeping ~90° sector in math convention (0 = right, CCW positive).
     * Fills from (sweepAngle−π/2) to sweepAngle with alpha ramping 0→0.28.
     * A bright line marks the leading edge.
     */
    private static void drawSweepSector(float cx, float cy, float r, double sweepAngle) {
        final double SECTOR = Math.PI / 2.0;
        final int    SEGS   = 32;
        double startAng = sweepAngle - SECTOR;
        double endAng   = sweepAngle;

        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glColor4f(0.05f, 0.85f, 0.15f, 0.0f);
        GL11.glVertex2f(cx, cy);
        for (int i = 0; i <= SEGS; i++) {
            double a     = startAng + (endAng - startAng) * i / SEGS;
            float  alpha = (float) i / SEGS * 0.22f;
            GL11.glColor4f(0.05f, 0.85f, 0.15f, alpha);
            GL11.glVertex2f(cx + (float)(Math.cos(a) * r),
                            cy + (float)(Math.sin(a) * r));
        }
        GL11.glEnd();

        // Bright leading edge
        GL11.glLineWidth(1.5f);
        GL11.glColor4f(0.3f, 1.0f, 0.3f, 0.78f);
        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex2f(cx, cy);
        GL11.glVertex2f(cx + (float)(Math.cos(endAng) * r),
                        cy + (float)(Math.sin(endAng) * r));
        GL11.glEnd();
    }

    private boolean isTeammate(EntityPlayer self, EntityPlayer target) {
        // Check Helmet (3) and Chestplate (2) for matching leather color
        return isSameTeamColor(self, target, 3) || isSameTeamColor(self, target, 2);
    }

    private boolean isSameTeamColor(EntityPlayer self, EntityPlayer target, int slot) {
        ItemStack selfStack = self.inventory.armorInventory[slot];
        ItemStack targetStack = target.inventory.armorInventory[slot];

        if (selfStack == null || targetStack == null) return false;
        if (!(selfStack.getItem() instanceof ItemArmor) || !(targetStack.getItem() instanceof ItemArmor)) return false;

        ItemArmor selfArmor = (ItemArmor) selfStack.getItem();
        ItemArmor targetArmor = (ItemArmor) targetStack.getItem();

        if (selfArmor.getArmorMaterial() != ItemArmor.ArmorMaterial.LEATHER 
                || targetArmor.getArmorMaterial() != ItemArmor.ArmorMaterial.LEATHER) return false;

        return selfArmor.getColor(selfStack) == targetArmor.getColor(targetStack);
    }
}
