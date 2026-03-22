package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;

public class FullBrightModule extends Module {
    public static FullBrightModule INSTANCE;

    private float prevGamma = 1.0f;
    private boolean wasEnabled = false;

    public FullBrightModule() {
        super("Full Bright", Module.Category.UTILITY);
        FullBrightModule.INSTANCE = this;
    }

    public float getPrevGamma() { return prevGamma; }
    public void setPrevGamma(float g) { this.prevGamma = g; }
    public boolean wasEnabled() { return wasEnabled; }
    public void setWasEnabled(boolean b) { this.wasEnabled = b; }
}
