package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.modules.utils.*;
import net.minecraft.client.network.NetworkPlayerInfo;

public class PingDisplayModule extends DefaultModuleRenderer
{
    public PingDisplayModule() {
        super("Ping Display", 18);
    }
    
    @Override
    public Object getValue() {
        if (this.mc.getNetHandler() != null && this.mc.thePlayer != null) {
            NetworkPlayerInfo info = this.mc.getNetHandler().getPlayerInfo(this.mc.thePlayer.getUniqueID());
            if (info != null) return info.getResponseTime();
        }
        return -1;
    }
    
    @Override
    public String getFormat() {
        return "[%value% ms]";
    }
}
