package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;

/**
 * Lean Module — nghiêng người trái/phải như game bắn súng.
 *
 * - Camera roll: xoay camera quanh trục Z (tilt) để dễ nhắm bow khi peeking
 * - Physical offset: đẩy nhân vật nhẹ về hướng nghiêng để né arrow
 * - Smooth lerp: animation mượt mà khi nhấn/thả phím
 *
 * Keybinds mặc định: Q = trái, E = phải
 */
public class LeanModule extends Module {

    public static LeanModule INSTANCE;

    public final Setting keyLeft;
    public final Setting keyRight;
    public final Setting maxRoll;    // Góc nghiêng tối đa (degrees)
    public final Setting moveOffset; // Khoảng cách nhân vật dịch chuyển ngang (blocks/s)
    public final Setting physicalLean; // Bật/tắt dịch chuyển vật lý (có thể bị ban trên server)
    public final Setting leanSpeed;  // Tốc độ lean animation (cao = nhanh hơn)

    /** Roll angle hiện tại (degrees). Âm = trái, dương = phải. */
    private float currentRoll = 0f;
    /** Roll angle frame trước, dùng để interpolate khi render. */
    private float prevRoll    = 0f;
    /** Trạng thái lean frame trước: -1 trái, 0 đứng yên, +1 phải */
    private int prevLeanState = 0;

    /** Vị trí gốc lúc bắt đầu lean (để kéo về khi thả). */
    private double originX = 0, originZ = 0;
    private boolean hasOrigin = false;

    public LeanModule() {
        super("Lean", Category.COMBAT);

        this.keyLeft    = new Setting(this, "Lean Left")
                .setDefault(new me.ethan.sceclient.utils.KeyBinding(Keyboard.KEY_Q));
        this.keyRight   = new Setting(this, "Lean Right")
                .setDefault(new me.ethan.sceclient.utils.KeyBinding(Keyboard.KEY_E));
        this.maxRoll    = new Setting(this, "Max Roll")
                .setDefault(14f).setRange(2f, 30f, 1f);
        this.moveOffset   = new Setting(this, "Move Offset")
                .setDefault(0.4f).setRange(0f, 1.5f, 0.05f); // 0.4 blocks of side-peek by default
        this.physicalLean = new Setting(this, "Physical Lean")
                .setDefault(false); // KEEP FALSE FOR SAFETY - visual only by default
        this.leanSpeed    = new Setting(this, "Lean Speed")
                .setDefault(12f).setRange(3f, 30f, 1f);

        LeanModule.INSTANCE = this;
    }

    /**
     * Gọi từ MixinEntityRenderer.renderWorldPass mỗi frame.
     * Cập nhật smooth roll và xử lý dịch chuyển vật lý.
     */
    public void onTick(float partialTicks) {
        prevRoll = currentRoll;

        if (!ModuleConfig.INSTANCE.isEnabled(this)) {
            currentRoll *= 0.7f;
            if (Math.abs(currentRoll) < 0.05f) currentRoll = 0f;
            prevRoll = currentRoll;
            prevLeanState = 0;
            hasOrigin = false;
            return;
        }

        boolean left  = isKeyDown(keyLeft);
        boolean right = isKeyDown(keyRight);

        float target = 0f;
        if (left  && !right) target = -maxRoll.getFloat();
        else if (right && !left) target =  maxRoll.getFloat();

        float speed = leanSpeed.getFloat();
        float lerpFactor = Math.min(1f, speed * 0.016f);
        currentRoll += (target - currentRoll) * lerpFactor;
        if (Math.abs(currentRoll) < 0.05f && target == 0f) currentRoll = 0f;

        int leanState = (left && !right) ? -1 : (right && !left) ? 1 : 0;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null) {
            prevLeanState = leanState;
            return;
        }

        // Lưu vị trí gốc ngay khi bắt đầu lean
        if (leanState != 0 && !hasOrigin) {
            originX = mc.thePlayer.posX;
            originZ = mc.thePlayer.posZ;
            hasOrigin = true;
        }

        float offset = moveOffset.getFloat();
        if (offset > 0f && physicalLean.getBoolean() && hasOrigin) {
            // Vector sang phải theo hướng nhìn của player
            float yawRad = (float) Math.toRadians(mc.thePlayer.rotationYaw);
            double rightX = -Math.cos(yawRad);
            double rightZ = -Math.sin(yawRad);

            // Tỷ lệ dịch = currentRoll / maxRoll (từ -1 đến +1) * offset
            float ratio = (maxRoll.getFloat() != 0f) ? currentRoll / maxRoll.getFloat() : 0f;
            double targetX = originX + rightX * ratio * offset;
            double targetZ = originZ + rightZ * ratio * offset;

            // Lerp vị trí player đến target mượt mà
            mc.thePlayer.posX += (targetX - mc.thePlayer.posX) * Math.min(1f, speed * 0.016f * 2f);
            mc.thePlayer.posZ += (targetZ - mc.thePlayer.posZ) * Math.min(1f, speed * 0.016f * 2f);
            mc.thePlayer.setPosition(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
        }

        // Khi thả phím và đã trở về gần origin, xóa origin
        if (leanState == 0 && hasOrigin) {
            double dx = mc.thePlayer.posX - originX;
            double dz = mc.thePlayer.posZ - originZ;
            if (dx * dx + dz * dz < 0.0001) {
                mc.thePlayer.posX = originX;
                mc.thePlayer.posZ = originZ;
                mc.thePlayer.setPosition(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
                hasOrigin = false;
            }
        }

        prevLeanState = leanState;
    }

    /**
     * Trả về góc roll đã interpolate để render mượt.
     * @param partialTicks interpolation fraction (0..1)
     */
    public float getRoll(float partialTicks) {
        if (!ModuleConfig.INSTANCE.isEnabled(this)) return 0f;
        return prevRoll + (currentRoll - prevRoll) * partialTicks;
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private static boolean isKeyDown(Setting keySetting) {
        Object obj = keySetting.getObject();
        if (obj instanceof me.ethan.sceclient.utils.KeyBinding) {
            int code = ((me.ethan.sceclient.utils.KeyBinding) obj).getKeyCode();
            return code > 0 && Keyboard.isKeyDown(code);
        }
        return false;
    }
}
