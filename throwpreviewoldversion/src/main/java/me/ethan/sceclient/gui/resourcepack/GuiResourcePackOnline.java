package me.ethan.sceclient.gui.resourcepack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiResourcePackList;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.ResourcePackListEntry;

import java.util.List;

public class GuiResourcePackOnline extends GuiResourcePackList {
    
    public GuiResourcePackOnline(Minecraft mcIn, int width, int height, List<ResourcePackListEntry> entries) {
        super(mcIn, width, height, entries);
    }

    @Override
    protected String getListHeader() {
        return I18n.format("resourcePack.online.title", new Object[0]);
    }
}
