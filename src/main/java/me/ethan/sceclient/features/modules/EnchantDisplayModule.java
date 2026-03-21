package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.utils.Setting;
import java.awt.Color;

/**
 * Enchant Display — tuỳ chỉnh hiệu ứng glint (ánh sáng) trên item/giáp có enchant.
 *
 * Modes:
 *  0 = Hide    — tắt hoàn toàn, giảm lag render.
 *  1 = Custom  — đổi sang màu tự chọn.
 *  2 = Rainbow — rainbow cycle.
 *
 * Tooltip/inventory vẫn hiển thị đầy đủ enchant vì đó là dữ liệu NBT, không phải render.
 */
public class EnchantDisplayModule extends Module {

    public static EnchantDisplayModule INSTANCE;

    public final Setting mode;
    public final Setting glintColor;
    public final Setting opacity;

    public EnchantDisplayModule() {
        super("Enchant Display", Category.RENDER);
        this.mode      = new Setting(this, "Mode")
                             .setDefault(0)
                             .setRange("Hide", "Custom Color", "Rainbow");
        this.glintColor = new Setting(this, "Color")
                             .setDefault(new Color(100, 100, 255, 255).getRGB(), 0);
        this.opacity   = new Setting(this, "Opacity")
                             .setDefault(100).setRange(10, 100, 5);
        EnchantDisplayModule.INSTANCE = this;
    }

    /** Module bật và đang chạy. */
    public static boolean isActive() {
        return INSTANCE != null && ModuleConfig.INSTANCE.isEnabled(INSTANCE);
    }

    /** 0=Hide, 1=Custom, 2=Rainbow */
    public int getMode() {
        return mode.getInt();
    }

    /** RGBA mảng [r,g,b,a] trong khoảng 0-1 cho GL. */
    public float[] getGlColor() {
        int c   = glintColor.getColor();
        float r, g, b;
        if (getMode() == 2) { // rainbow
            float hue = (System.currentTimeMillis() % 3000) / 3000.0f;
            Color hc = Color.getHSBColor(hue, 1f, 1f);
            r = hc.getRed()   / 255f;
            g = hc.getGreen() / 255f;
            b = hc.getBlue()  / 255f;
        } else {
            r = ((c >> 16) & 0xFF) / 255f;
            g = ((c >>  8) & 0xFF) / 255f;
            b = ( c        & 0xFF) / 255f;
        }
        float a = opacity.getInt() / 100f;
        return new float[]{r, g, b, a};
    }
}
