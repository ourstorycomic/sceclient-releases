package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.modules.utils.*;
import me.ethan.sceclient.utils.*;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.*;

public class CPSModule extends DefaultModuleRenderer
{
    private final Setting cpsMode;
    
    public CPSModule() {
        super("CPS Display");
        new Setting(this, "General Options");
        this.cpsMode = new Setting(this, "Mode").setDefault(2).setRange("Left", "Right", "Both", "Higher");
    }
    
    @Override
    public Object getValue() {
        switch (this.cpsMode.getInt()) {
            case 0: {
                return Client.left.getCPS();
            }
            case 1: {
                return Client.right.getCPS();
            }
            case 2: {
                return Client.left.getCPS() + " | " + Client.right.getCPS();
            }
            case 3: {
                return Math.max(Client.left.getCPS(), Client.right.getCPS());
            }
            default: {
                return null;
            }
        }
    }
    
    @Override
    public String getFormat() {
        return "[%value% CPS]";
    }

    @Override
    public net.minecraft.util.ResourceLocation getIcon() {
        return new net.minecraft.util.ResourceLocation("sceclient/icons/modules/cpsdisplay.png");
    }
}
