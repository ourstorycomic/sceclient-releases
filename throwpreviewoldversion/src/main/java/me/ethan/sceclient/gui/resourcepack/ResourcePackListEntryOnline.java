package me.ethan.sceclient.gui.resourcepack;

import me.ethan.sceclient.gui.utils.GLRectUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.ResourcePackListEntry;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Util;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.net.URI;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ResourcePackListEntryOnline extends ResourcePackListEntry {
    private static final Map<String, ResourceLocation> ICON_CACHE = new HashMap<>();
    private static final ExecutorService ICON_FETCH_SERVICE = Executors.newCachedThreadPool();
    private static final int AQUA_COLOR = 0xFF00B0FF;

    private final ModrinthPack pack;
    private ResourceLocation iconLocation;
    private boolean downloading = false;
    private float downloadProgress = 0.0F;

    public ResourcePackListEntryOnline(GuiScreenResourcePacks resourcePacksGUIIn, ModrinthPack pack) {
        super(resourcePacksGUIIn);
        this.pack = pack;
        loadIcon();
    }

    private void loadIcon() {
        if (pack.iconUrl == null || pack.iconUrl.isEmpty()) return;
        if (ICON_CACHE.containsKey(pack.iconUrl)) {
            this.iconLocation = ICON_CACHE.get(pack.iconUrl);
            return;
        }

        ICON_FETCH_SERVICE.execute(() -> {
            try {
                BufferedImage img = ImageIO.read(new URL(pack.iconUrl));
                if (img != null) {
                    Minecraft.getMinecraft().addScheduledTask(() -> {
                        DynamicTexture texture = new DynamicTexture(img);
                        ResourceLocation loc = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("modrinth_" + Math.abs(pack.iconUrl.hashCode()), texture);
                        ICON_CACHE.put(pack.iconUrl, loc);
                        this.iconLocation = loc;
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    @Override
    public void drawEntry(int slotIndex, int x, int y, int listWidth, int slotHeight, int mouseX, int mouseY, boolean isSelected) {
        // 1. Progress Bar Background
        if (downloading) {
            int progressWidth = (int) (listWidth * downloadProgress);
            Gui.drawRect(x, y, x + progressWidth, y + slotHeight, 0x4400B0FF);
        }

        // 2. Draw icon
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        if (iconLocation != null) {
            this.mc.getTextureManager().bindTexture(iconLocation);
        } else {
            Gui.drawRect(x, y, x + 32, y + 32, 0xFF444444);
        }
        Gui.drawModalRectWithCustomSizedTexture(x, y, 0.0F, 0.0F, 32, 32, 32.0F, 32.0F);

        // 3. Draw Title & Author
        String title = pack.getDisplayName();
        String author = pack.getDisplayAuthor();
        
        if (this.mc.fontRendererObj.getStringWidth(title) > 120) {
            title = this.mc.fontRendererObj.trimStringToWidth(title, 120 - this.mc.fontRendererObj.getStringWidth("...")) + "...";
        }
        
        this.mc.fontRendererObj.drawStringWithShadow(title, (float)(x + 32 + 4), (float)(y + 1), 0xFFFFFF);
        this.mc.fontRendererObj.drawStringWithShadow(author, (float)(x + 32 + 4), (float)(y + 12), 0xAAAAAA);

        // 4. Draw Buttons relative to right edge
        int bx = x + listWidth - 50;
        int by = y + 16;
        
        // Download Button (DL)
        boolean hoverDl = mouseX >= bx && mouseX < bx + 22 && mouseY >= by && mouseY < by + 12;
        int dlCol = downloading ? 0xFF888888 : (hoverDl ? AQUA_COLOR : 0xFF222222);
        GLRectUtils.drawRoundedRect(bx, by, bx + 22, by + 12, 1.0f, dlCol);
        String dlText = downloading ? (int)(downloadProgress * 100) + "%" : "DL";
        this.mc.fontRendererObj.drawString(dlText, bx + 11 - this.mc.fontRendererObj.getStringWidth(dlText) / 2, by + 2, 0xFFFFFF);

        // Info Button (?)
        int ix = bx + 24;
        boolean hoverInfo = mouseX >= ix && mouseX < ix + 22 && mouseY >= by && mouseY < by + 12;
        int infoCol = hoverInfo ? AQUA_COLOR : 0xFF222222;
        GLRectUtils.drawRoundedRect(ix, by, ix + 22, by + 12, 1.0f, infoCol);
        this.mc.fontRendererObj.drawString("?", ix + 11 - this.mc.fontRendererObj.getStringWidth("?") / 2, by + 2, 0xFFFFFF);

        // 5. Tooltip for Info Button
        if (hoverInfo) {
            String desc = pack.description != null ? pack.description : "No description available.";
            int tw = Math.min(mc.fontRendererObj.getStringWidth(desc), 150);
            List<String> lines = mc.fontRendererObj.listFormattedStringToWidth(desc, tw);
            
            int tx = mouseX + 10;
            int ty = mouseY - (lines.size() * 10) - 5;
            
            Gui.drawRect(tx - 3, ty - 3, tx + tw + 3, ty + (lines.size() * 10) + 3, 0xEE101010);
            for (int i = 0; i < lines.size(); i++) {
                mc.fontRendererObj.drawStringWithShadow(lines.get(i), tx, ty + (i * 10), 0xFFFFFF);
            }
        }
    }

    @Override
    public boolean mousePressed(int slotIndex, int mouseX, int mouseY, int mouseButton, int relativeX, int relativeY) {
        int lw = 200; // Expected width from GUI
        
        if (relativeY >= 16 && relativeY < 28) {
            // Download Button
            if (relativeX >= lw - 50 && relativeX < lw - 28) {
                if (!downloading) {
                    downloading = true;
                    ModrinthAPI.downloadPack(pack, new ModrinthAPI.DownloadCallback() {
                        @Override
                        public void onProgress(float progress) {
                            downloadProgress = progress;
                        }

                        @Override
                        public void onComplete() {
                            downloading = false;
                        }

                        @Override
                        public void onError(Exception e) {
                            downloading = false;
                            e.printStackTrace();
                        }
                    });
                }
                return true;
            }
            
            // Info Button
            if (relativeX >= lw - 26 && relativeX < lw - 4) {
                String projectUrl = "https://modrinth.com/resourcepack/" + pack.projectId;
                org.lwjgl.Sys.openURL(projectUrl);
                return true;
            }
        }
        
        return false;
    }

    @Override protected int func_183019_a() { return 1; }
    @Override protected String func_148311_a() { return pack.description; }
    @Override protected String func_148312_b() { return pack.getDisplayName(); }
    @Override protected void func_148313_c() {}
}
