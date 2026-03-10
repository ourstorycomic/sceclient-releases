package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.Setting;

public class InvMoveModule extends Module {
    public static InvMoveModule INSTANCE;

    public InvMoveModule() {
        super("Inv Move");
        InvMoveModule.INSTANCE = this;
    }
}
