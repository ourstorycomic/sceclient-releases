package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;

public class ItemPhysicsModule extends Module {
    public static ItemPhysicsModule INSTANCE;

    /** Render scale for dropped items (vanilla ≈ 0.25). */
    public final Setting size;

    public ItemPhysicsModule() {
        super("Item Physics");
        new Setting(this, "Physics Options");
        this.size = new Setting(this, "Size").setDefault(0.75f).setRange(0.1f, 1.5f, 0.05f);
        ItemPhysicsModule.INSTANCE = this;
    }
}
