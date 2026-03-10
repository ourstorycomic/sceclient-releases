package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.ModuleManager;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.gui.utils.FontUtils;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.renderer.GlStateManager;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Sidebar (Array-List) HUD — shows all currently-enabled modules as a
 * vertically stacked list.  Entries are sorted by display-name length
 * (longest first) so the list forms a clean staircase shape.
 *
 * Settings:
 *   Background        – toggle background rect
 *   Background Color  – RGBA color of the background pad per entry
 *   Text Shadow       – enable drop shadow on each name
 *   Text Color        – RGBA color used for the module name text
 *   Line Height       – vertical spacing between entries (px)
 *   Padding           – horizontal padding on each side (px)
 *   Show Numbers      – prefix each entry with its rank number
 *   Sort by Length    – longest name on top (good staircase look)
 */
public class ModuleListModule extends IModuleRenderer {
    public static ModuleListModule INSTANCE;

    public final Setting showBg;
    public final Setting bgColor;
    public final Setting textShadow;
    public final Setting textColor;
    public final Setting lineHeight;
    public final Setting padding;
    public final Setting showNumbers;
    public final Setting sortByLength;

    /** Line height computed each render frame, used by getHeight(). */
    private int cachedLineH   = 10;
    private int cachedLineCount = 1;
    private int cachedMaxWidth  = 40;

    public ModuleListModule() {
        super("Module List", 16);
        new Setting(this, "Background");
        this.showBg   = new Setting(this, "Show Background").setDefault(true);
        this.bgColor  = new Setting(this, "Background Color")
                .setDefault(new Color(0, 0, 0, 80).getRGB(), 0);
        new Setting(this, "Text");
        this.textShadow = new Setting(this, "Text Shadow").setDefault(true);
        this.textColor  = new Setting(this, "Text Color")
                .setDefault(new Color(255, 255, 255, 255).getRGB(), 0);
        new Setting(this, "Layout");
        this.lineHeight  = new Setting(this, "Line Height").setDefault(12).setRange(8, 20, 1);
        this.padding     = new Setting(this, "Padding").setDefault(3).setRange(1, 8, 1);
        this.showNumbers = new Setting(this, "Show Numbers").setDefault(false);
        this.sortByLength= new Setting(this, "Sort by Length").setDefault(true);
        ModuleListModule.INSTANCE = this;
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private List<String> buildEntries() {
        List<String> names = new ArrayList<>();
        for (Module m : ModuleManager.INSTANCE.modules) {
            if (m == this) continue;                         // don't list self
            if (!ModuleConfig.INSTANCE.isEnabled(m)) continue;
            names.add(m.displayName);
        }
        if (sortByLength.getBoolean()) {
            Collections.sort(names, new Comparator<String>() {
                @Override
                public int compare(String s1, String s2) {
                    int lenDiff = s2.length() - s1.length();
                    if (lenDiff != 0) return lenDiff;
                    return s1.compareTo(s2);
                }
            });
        } else {
            Collections.sort(names);
        }
        if (showNumbers.getBoolean()) {
            List<String> numbered = new ArrayList<>(names.size());
            for (int i = 0; i < names.size(); i++) {
                numbered.add((i + 1) + ". " + names.get(i));
            }
            return numbered;
        }
        return names;
    }

    // ── IModuleRenderer ───────────────────────────────────────────────────────

    @Override
    public int getWidth()  { return cachedMaxWidth + padding.getInt() * 2; }

    @Override
    public int getHeight() { return cachedLineCount * cachedLineH; }

    @Override
    public void render(final float x, final float y) {
        List<String> entries = buildEntries();
        if (entries.isEmpty()) return;

        int lh  = lineHeight.getInt();
        int pad = padding.getInt();
        int tc  = textColor.getColor();

        // find max text width this frame
        int maxW = 2;
        for (String e : entries) {
            int w = mc.fontRendererObj.getStringWidth(e);
            if (w > maxW) maxW = w;
        }
        cachedMaxWidth  = maxW;
        cachedLineH     = lh;
        cachedLineCount = Math.max(1, entries.size());

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        for (int i = 0; i < entries.size(); i++) {
            String name = entries.get(i);
            int entryW  = mc.fontRendererObj.getStringWidth(name);
            float rowY  = y + i * lh;

            if (showBg.getBoolean()) {
                // Background spans the full max-width so entries are left-aligned
                // inside a uniform rect, giving the array-list staircase look when
                // sortByLength is on.
                GLRectUtils.drawRect(x, rowY, x + maxW + pad * 2, rowY + lh - 1,
                        bgColor.getColor());
            }

            FontUtils.drawString(name,
                    x + pad,
                    rowY + (lh - mc.fontRendererObj.FONT_HEIGHT) / 2f,
                    tc, textShadow.getBoolean());
        }

        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }
}
