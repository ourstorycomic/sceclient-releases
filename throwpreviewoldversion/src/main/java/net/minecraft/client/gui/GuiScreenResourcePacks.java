package net.minecraft.client.gui;

import com.google.common.collect.Lists;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import me.ethan.sceclient.gui.resourcepack.GuiResourcePackOnline;
import me.ethan.sceclient.gui.resourcepack.ModrinthAPI;
import me.ethan.sceclient.gui.resourcepack.ModrinthPack;
import me.ethan.sceclient.gui.resourcepack.ResourcePackListEntryOnline;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.mixins.accessor.ResourcePackListEntryAccessor;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.ResourcePackListEntry;
import net.minecraft.client.resources.ResourcePackListEntryDefault;
import net.minecraft.client.resources.ResourcePackListEntryFound;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.util.Util;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.Sys;
import org.lwjgl.input.Keyboard;

public class GuiScreenResourcePacks extends GuiScreen
{
    private static final Logger logger = LogManager.getLogger();
    private final GuiScreen parentScreen;
    private List<ResourcePackListEntry> availableResourcePacks;
    private List<ResourcePackListEntry> selectedResourcePacks;
    private List<ResourcePackListEntry> onlineResourcePacks = Lists.newArrayList();
    private List<ResourcePackListEntry> filteredLocalPacks = Lists.newArrayList();
    
    private GuiResourcePackAvailable availableResourcePacksList;
    private GuiResourcePackOnline onlineResourcePacksList;
    private GuiResourcePackSelected selectedResourcePacksList;
    
    private GuiTextField searchField;
    private boolean onlineMode = false;
    private boolean changed = false;

    private int currentOffset = 0;
    
    public GuiScreenResourcePacks(GuiScreen parentScreenIn)
    {
        this.parentScreen = parentScreenIn;
    }

    public void initGui()
    {
        this.filteredLocalPacks.clear();
        this.buttonList.add(new GuiOptionButton(2, this.width / 2 - 154, this.height - 48, I18n.format("resourcePack.openFolder", new Object[0])));
        this.buttonList.add(new GuiOptionButton(1, this.width / 2 + 4, this.height - 48, I18n.format("gui.done", new Object[0])));

        // Tabs
        this.buttonList.add(new GuiButton(10, this.width / 2 - 204, 30, 100, 20, "Local"));
        this.buttonList.add(new GuiButton(11, this.width / 2 - 104, 30, 100, 20, "Online"));

        // Search & Pagination
        this.searchField = new GuiTextField(12, this.fontRendererObj, this.width / 2 - 204, 55, 160, 20);
        this.searchField.setCanLoseFocus(true);
        this.searchField.setText("");
        
        this.buttonList.add(new GuiButton(13, this.width / 2 - 40, 55, 20, 20, "<"));
        this.buttonList.add(new GuiButton(14, this.width / 2 - 20, 55, 20, 20, ">"));

        if (!this.changed)
        {
            this.availableResourcePacks = Lists.<ResourcePackListEntry>newArrayList();
            this.selectedResourcePacks = Lists.<ResourcePackListEntry>newArrayList();
            ResourcePackRepository resourcepackrepository = this.mc.getResourcePackRepository();
            resourcepackrepository.updateRepositoryEntriesAll();
            List<ResourcePackRepository.Entry> list = Lists.newArrayList(resourcepackrepository.getRepositoryEntriesAll());
            list.removeAll(resourcepackrepository.getRepositoryEntries());

            for (ResourcePackRepository.Entry resourcepackrepository$entry : list)
            {
                this.availableResourcePacks.add(new ResourcePackListEntryFound(this, resourcepackrepository$entry));
            }

            for (ResourcePackRepository.Entry resourcepackrepository$entry1 : Lists.reverse(resourcepackrepository.getRepositoryEntries()))
            {
                this.selectedResourcePacks.add(new ResourcePackListEntryFound(this, resourcepackrepository$entry1));
            }

            this.selectedResourcePacks.add(new ResourcePackListEntryDefault(this));
            this.filteredLocalPacks.addAll(this.availableResourcePacks);
        }

        // Responsive Layout
        int padding = 10;
        int maxListWidth = 200;
        int listWidth = (this.width / 2) - padding - 4;
        if (listWidth > maxListWidth) listWidth = maxListWidth;
        
        int centerOffset = 5;
        int leftListX = this.width / 2 - listWidth - centerOffset;
        int rightListX = this.width / 2 + centerOffset;

        this.availableResourcePacksList = new GuiResourcePackAvailable(this.mc, listWidth, this.height, this.filteredLocalPacks);
        this.availableResourcePacksList.setDimensions(listWidth, this.height, 80, this.height - 50);
        this.availableResourcePacksList.setSlotXBoundsFromLeft(leftListX);
        this.availableResourcePacksList.registerScrollButtons(7, 8);
        
        this.onlineResourcePacksList = new GuiResourcePackOnline(this.mc, listWidth, this.height, this.onlineResourcePacks);
        this.onlineResourcePacksList.setDimensions(listWidth, this.height, 80, this.height - 50);
        this.onlineResourcePacksList.setSlotXBoundsFromLeft(leftListX);
        this.onlineResourcePacksList.registerScrollButtons(7, 8);

        this.selectedResourcePacksList = new GuiResourcePackSelected(this.mc, listWidth, this.height, this.selectedResourcePacks);
        this.selectedResourcePacksList.setDimensions(listWidth, this.height, 80, this.height - 50);
        this.selectedResourcePacksList.setSlotXBoundsFromLeft(rightListX);
        this.selectedResourcePacksList.registerScrollButtons(7, 8);
        
        // Center buttons under lists
        this.buttonList.clear();
        this.buttonList.add(new GuiOptionButton(2, leftListX + (listWidth - 150) / 2, this.height - 48, I18n.format("resourcePack.openFolder", new Object[0])));
        this.buttonList.add(new GuiOptionButton(1, rightListX + (listWidth - 150) / 2, this.height - 48, I18n.format("gui.done", new Object[0])));
        
        // Tabs & Search (re-add with proper positions)
        this.buttonList.add(new GuiButton(10, leftListX, 30, listWidth / 2 - 2, 20, "Local"));
        this.buttonList.add(new GuiButton(11, leftListX + listWidth / 2 + 2, 30, listWidth / 2 - 2, 20, "Online"));
        
        this.searchField = new GuiTextField(12, this.fontRendererObj, leftListX, 55, listWidth - 44, 20);
        this.searchField.setCanLoseFocus(true);
        this.searchField.setText("");
        
        this.buttonList.add(new GuiButton(13, leftListX + listWidth - 40, 55, 20, 20, "<"));
        this.buttonList.add(new GuiButton(14, leftListX + listWidth - 20, 55, 20, 20, ">"));

        // Disable vanilla headers
        this.availableResourcePacksList.setHasListHeader(false, 0);
        this.onlineResourcePacksList.setHasListHeader(false, 0);
        this.selectedResourcePacksList.setHasListHeader(false, 0);
    }

    public void handleMouseInput() throws IOException
    {
        super.handleMouseInput();
        this.selectedResourcePacksList.handleMouseInput();
        if (onlineMode) {
            this.onlineResourcePacksList.handleMouseInput();
        } else {
            this.availableResourcePacksList.handleMouseInput();
        }
    }

    public boolean hasResourcePackEntry(ResourcePackListEntry p_146961_1_)
    {
        return this.selectedResourcePacks.contains(p_146961_1_);
    }

    public List<ResourcePackListEntry> getListContaining(ResourcePackListEntry p_146962_1_)
    {
        if (this.selectedResourcePacks.contains(p_146962_1_)) return this.selectedResourcePacks;
        if (this.onlineResourcePacks.contains(p_146962_1_)) return this.onlineResourcePacks;
        return this.availableResourcePacks;
    }

    public List<ResourcePackListEntry> getAvailableResourcePacks()
    {
        return this.availableResourcePacks;
    }

    public List<ResourcePackListEntry> getSelectedResourcePacks()
    {
        return this.selectedResourcePacks;
    }

    protected void actionPerformed(GuiButton button) throws IOException
    {
        if (button.enabled)
        {
            if (button.id == 2)
            {
                File file1 = this.mc.getResourcePackRepository().getDirResourcepacks();
                String s = file1.getAbsolutePath();

                if (Util.getOSType() == Util.EnumOS.OSX)
                {
                    try
                    {
                        logger.info(s);
                        Runtime.getRuntime().exec(new String[] {"/usr/bin/open", s});
                        return;
                    }
                    catch (IOException ioexception1)
                    {
                        logger.error((String)"Couldn\'t open file", (Throwable)ioexception1);
                    }
                }
                else if (Util.getOSType() == Util.EnumOS.WINDOWS)
                {
                    String s1 = String.format("cmd.exe /C start \"Open file\" \"%s\"", new Object[] {s});

                    try
                    {
                        Runtime.getRuntime().exec(s1);
                        return;
                    }
                    catch (IOException ioexception)
                    {
                        logger.error((String)"Couldn\'t open file", (Throwable)ioexception);
                    }
                }

                boolean flag = false;

                try
                {
                    Class<?> oclass = Class.forName("java.awt.Desktop");
                    Object object = oclass.getMethod("getDesktop", new Class[0]).invoke((Object)null, new Object[0]);
                    oclass.getMethod("browse", new Class[] {URI.class}).invoke(object, new Object[] {file1.toURI()});
                }
                catch (Throwable throwable)
                {
                    logger.error("Couldn\'t open link", throwable);
                    flag = true;
                }

                if (flag)
                {
                    logger.info("Opening via system class!");
                    Sys.openURL("file://" + s);
                }
            }
            else if (button.id == 1)
            {
                if (this.changed)
                {
                    List<ResourcePackRepository.Entry> list = Lists.<ResourcePackRepository.Entry>newArrayList();

                    for (ResourcePackListEntry resourcepacklistentry : this.selectedResourcePacks)
                    {
                        if (resourcepacklistentry instanceof ResourcePackListEntryFound)
                        {
                            list.add(((ResourcePackListEntryFound)resourcepacklistentry).func_148318_i());
                        }
                    }

                    Collections.reverse(list);
                    this.mc.getResourcePackRepository().setRepositories(list);
                    this.mc.gameSettings.resourcePacks.clear();
                    this.mc.gameSettings.incompatibleResourcePacks.clear();

                    for (ResourcePackRepository.Entry entry : list)
                    {
                        this.mc.gameSettings.resourcePacks.add(entry.getResourcePackName());

                        if (entry.func_183027_f() != 1)
                        {
                            this.mc.gameSettings.incompatibleResourcePacks.add(entry.getResourcePackName());
                        }
                    }

                    this.mc.gameSettings.saveOptions();
                    this.mc.refreshResources();
                }

                this.mc.displayGuiScreen(this.parentScreen);
            }
            else if (button.id == 10) // Local Tab
            {
                this.onlineMode = false;
                this.currentOffset = 0;
                refreshLists();
                updateSearch();
            }
            else if (button.id == 11) // Online Tab
            {
                this.onlineMode = true;
                this.currentOffset = 0;
                refreshLists();
                updateSearch();
            }
            else if (button.id == 13) // Previous Page
            {
                if (currentOffset >= 10) {
                    currentOffset -= 10;
                    updateSearch();
                }
            }
            else if (button.id == 14) // Next Page
            {
                currentOffset += 10;
                updateSearch();
            }
        }
    }

    private void updateSearch() {
        String query = searchField.getText().toLowerCase();
        if (onlineMode) {
            onlineResourcePacks.clear();
            ModrinthAPI.searchPacks(query, currentOffset, new ModrinthAPI.SearchCallback() {
                @Override
                public void onResult(List<ModrinthPack> packs) {
                    mc.addScheduledTask(() -> {
                        for (ModrinthPack p : packs) {
                            onlineResourcePacks.add(new ResourcePackListEntryOnline(GuiScreenResourcePacks.this, p));
                        }
                    });
                }
                @Override
                public void onError(Exception e) {
                    e.printStackTrace();
                }
            });
        } else {
            refreshLists();
        }
    }

    public void refreshLists() {
        this.filteredLocalPacks.clear();
        String query = searchField.getText().toLowerCase();
        for (ResourcePackListEntry entry : availableResourcePacks) {
            String name = ((ResourcePackListEntryAccessor)entry).getResourcePackName();
            if (name.toLowerCase().contains(query)) {
                filteredLocalPacks.add(entry);
            }
        }
    }

    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException
    {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        this.searchField.mouseClicked(mouseX, mouseY, mouseButton);
        if (onlineMode) {
            this.onlineResourcePacksList.mouseClicked(mouseX, mouseY, mouseButton);
        } else {
            this.availableResourcePacksList.mouseClicked(mouseX, mouseY, mouseButton);
        }
        this.selectedResourcePacksList.mouseClicked(mouseX, mouseY, mouseButton);
    }

    protected void mouseReleased(int mouseX, int mouseY, int state)
    {
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (searchField.isFocused()) {
            searchField.textboxKeyTyped(typedChar, keyCode);
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_ESCAPE) {
                searchField.setFocused(false);
            }
            updateSearch();
        } else {
            super.keyTyped(typedChar, keyCode);
        }
    }

    public void drawScreen(int mouseX, int mouseY, float partialTicks)
    {
        this.drawDefaultBackground();
        
        if (onlineMode) {
            this.onlineResourcePacksList.drawScreen(mouseX, mouseY, partialTicks);
        } else {
            this.availableResourcePacksList.drawScreen(mouseX, mouseY, partialTicks);
        }
        
        this.selectedResourcePacksList.drawScreen(mouseX, mouseY, partialTicks);
        
        // Removed main title string drawing to avoid mess/overlap
        // String title = I18n.format("resourcePack.title", new Object[0]);
        // this.drawCenteredString(this.fontRendererObj, title, this.width / 2, 10, 16777215);

        // Styling tabs
        for (GuiButton btn : this.buttonList) {
            if (btn.id == 10 || btn.id == 11) {
                boolean active = (btn.id == 10 && !onlineMode) || (btn.id == 11 && onlineMode);
                if (active) {
                    GLRectUtils.drawRoundedOutline(btn.xPosition, btn.yPosition, btn.xPosition + btn.width, btn.yPosition + btn.height, 2.0f, 2.0f, 0xFF00B0FF);
                }
            }
        }

        this.searchField.drawTextBox();
        if (!searchField.isFocused() && searchField.getText().isEmpty()) {
            this.fontRendererObj.drawStringWithShadow("Search packs...", searchField.xPosition + 5, searchField.yPosition + 6, 0x888888);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    public void markChanged()
    {
        this.changed = true;
        refreshLists();
    }
}
