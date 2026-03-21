package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.gui.Gui;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;

import java.awt.Color;

/**
 * HitDirectionModule
 * ==================
 * When the local player takes damage, a semicircular border is drawn around
 * the crosshair indicating the general direction of the attack.  The colour
 * and animation duration are configurable.
 */
public class HitDirectionModule extends Module {
    public static HitDirectionModule INSTANCE;

    public final Setting color;
    public final Setting duration;

    // runtime state
    private float lastYawOffset;
    private long lastHitTime;
    private int prevHurtTime;
    private double prevMotionX;
    private double prevMotionZ;

    public HitDirectionModule() {
        super("Hit Direction", Category.COMBAT);
        INSTANCE = this;

        new Setting(this, "Appearance");
        this.color    = new Setting(this, "Color").setDefault(new Color(255, 0, 0, 180).getRGB(), 0);
        this.duration = new Setting(this, "Duration").setDefault(400).setRange(100, 2000, 50);
    }

    /**
     * Tick handler used to capture the attackedAtYaw value when we first get hit.
     * Called from MixinMinecraft.runTick.
     */
    public void onTick() {
        if (!ModuleConfig.INSTANCE.isEnabled(this)) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            this.prevMotionX = 0;
            this.prevMotionZ = 0;
            return;
        }

        int hurt = mc.thePlayer.hurtTime;
        if (hurt > 0 && prevHurtTime == 0) {
            // This is the "just got hit" frame.
            this.lastYawOffset = mc.thePlayer.attackedAtYaw;
            this.lastHitTime = System.currentTimeMillis();

            // Fallback for servers (and vanilla) that don't provide a useful attackedAtYaw.
            // We calculate the direction from the change in the player's velocity (the knockback impulse).
            // This is more reliable than checking absolute velocity, as it works even if the player is moving.
            double knockbackX = mc.thePlayer.motionX - this.prevMotionX;
            double knockbackZ = mc.thePlayer.motionZ - this.prevMotionZ;

            // A small threshold to ensure we're detecting actual knockback, not just noise.
            if (knockbackX * knockbackX + knockbackZ * knockbackZ > 1.0E-4) {
                // The angle of the knockback impulse is AWAY from the attacker.
                // We want the angle TOWARDS the attacker, so we add 180 degrees.
                float knockbackYaw = (float) (Math.atan2(knockbackZ, knockbackX) * 180.0 / Math.PI);
                // Make the angle relative to the player's current view direction.
                float offset = net.minecraft.util.MathHelper.wrapAngleTo180_float(mc.thePlayer.rotationYaw - knockbackYaw - 90.0f);
                this.lastYawOffset = offset;
            }
        }
        prevHurtTime = hurt;
        this.prevMotionX = mc.thePlayer.motionX;
        this.prevMotionZ = mc.thePlayer.motionZ;
    }

    /**
     * Render the indicator if we are still within the configured duration.
     * Injected from MixinGuiIngame the same way that NightVisionModule is.
     */
    public void onRenderOverlay(float partialTicks) {
        if (!ModuleConfig.INSTANCE.isEnabled(this)) return;
        long now = System.currentTimeMillis();
        if (now - lastHitTime > duration.getInt()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;

        ScaledResolution sr = new ScaledResolution(mc);
        int cx = sr.getScaledWidth() / 2;
        int cy = sr.getScaledHeight() / 2;

        // attackedAtYaw provides the angle (in degrees) from the player's
        // look direction to the source of damage.  Positive means the hit came
        // from the right, negative from the left.  We simply rotate the texture
        // by this offset so that the graphic points toward the attacker.
        // Góc từ attackedAtYaw là tương đối so với hướng nhìn của người chơi.
        // Giá trị dương là từ bên phải. Phép xoay của GL là ngược chiều kim đồng hồ.
        // Vì vậy, chúng ta đảo ngược giá trị offset của yaw để có được phép xoay trên màn hình chính xác.
        float angle = -lastYawOffset;

        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, 0);
        GlStateManager.rotate(angle, 0, 0, 1);
        GlStateManager.enableBlend();
        mc.getTextureManager().bindTexture(new ResourceLocation("sceclient/icons/modules/Hit Direction.png"));
        int col = color.getColor();
        float a = ((col >> 24) & 0xFF) / 255f;
        float r = ((col >> 16) & 0xFF) / 255f;
        float g = ((col >> 8) & 0xFF) / 255f;
        float b = (col & 0xFF) / 255f;
        GlStateManager.color(r, g, b, a);

        int size = 64;
        Gui.drawModalRectWithCustomSizedTexture(-size/2, -size/2, 0, 0, size, size, size, size);

        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }
}
