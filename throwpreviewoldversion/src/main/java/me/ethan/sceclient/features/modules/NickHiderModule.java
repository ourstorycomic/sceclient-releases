package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.utils.Setting;

public class NickHiderModule extends Module
{
    public static NickHiderModule INSTANCE;

    /** The fake name shown in tab, nametag, and chat instead of the real account name. */
    public final Setting nick;

    public NickHiderModule() {
        super("Nick Hider", Module.Category.UTILITY, 16);
        INSTANCE = this;
        this.nick = new Setting(this, "Nick Name", "nick.name").setDefault("Player");
    }
}
