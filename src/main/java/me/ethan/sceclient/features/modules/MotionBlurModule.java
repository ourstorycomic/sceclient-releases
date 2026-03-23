package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;
import me.ethan.sceclient.utils.MotionBlurShader;
import me.ethan.sceclient.config.ModuleConfig;

public class MotionBlurModule extends Module {
    public static MotionBlurModule INSTANCE;

    public final Setting strength;

    public MotionBlurModule() {
        super("Motion Blur", Module.Category.RENDER);
        INSTANCE = this;
        
        this.strength = new Setting(this, "Strength")
            .setDefault(5.0f)
            .setRange(0.1f, 10.0f, 0.1f);
    }
}
