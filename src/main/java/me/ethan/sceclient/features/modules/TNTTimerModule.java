package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;

/**
 * TNT Timer — shows a countdown above primed TNT.
 * Rendering hook is in MixinRenderTNTPrimed.
 */
public class TNTTimerModule extends Module {
    public static TNTTimerModule INSTANCE;

    public final Setting shadow;
    /** 0 = color by time (green→yellow→red), 1 = always white */
    public final Setting colorMode;

    public TNTTimerModule() {
        super("TNT Timer", Category.COMBAT);
        new Setting(this, "Display Options");
        this.shadow    = new Setting(this, "Shadow").setDefault(true);
        this.colorMode = new Setting(this, "Color Mode").setDefault(0).setRange("Dynamic", "White");
        TNTTimerModule.INSTANCE = this;
    }

    @Override
    public net.minecraft.util.ResourceLocation getIcon() {
        return new net.minecraft.util.ResourceLocation("sceclient/icons/modules/tnttimer.png");
    }

    /**
     * Returns the ARGB text colour for the given remaining fuse ticks.
     * Green (full fuse ≈80t) → Yellow → Red (about to explode ≤20t).
     */
    public int getColor(int fuseTicks) {
        if (colorMode.getInt() == 1) return 0xFFFFFFFF;
        float fraction = Math.min(1f, fuseTicks / 80f);
        int r, g;
        if (fraction > 0.5f) {
            r = (int)((1f - fraction) * 2f * 255);
            g = 255;
        } else {
            r = 255;
            g = (int)(fraction * 2f * 255);
        }
        return 0xFF000000 | (r << 16) | (g << 8);
    }
}
