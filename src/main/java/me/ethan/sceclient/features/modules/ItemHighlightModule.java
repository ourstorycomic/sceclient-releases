package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.config.utils.AnchorPoint;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ItemHighlightModule - 2D HUD overlay showing icon + count for nearby
 * diamond, emerald, iron, and gold item drops.
 * Also shows BedWars gen-timer lines read from the scoreboard sidebar.
 * Extends IModuleRenderer so the HUD editor lets the player drag its position.
 */
public class ItemHighlightModule extends IModuleRenderer {
    public static ItemHighlightModule INSTANCE;

    public final Setting showDiamond;
    public final Setting showEmerald;
    public final Setting showIron;
    public final Setting showGold;
    public final Setting showGenTimers;
    public final Setting showLabels;
    public final Setting scale;
    public final Setting backgroundColor;
    public final Setting maxDistance;

    // Last-rendered size reported to the HUD editor for drag-box hit-testing
    private int lastW = 80;
    private int lastH = 20;

    // Patterns for BW scoreboard gen lines (strip Â§X codes first):
    // "Diamonds in 8s"  /  "Diamond: 8s"  /  "Diamonds: 00:08"
    // "Emeralds in 25s" /  "Emerald: 25s" /  "Emeralds: 00:25"
    private static final Pattern PAT_DIAMOND = Pattern.compile(
            "diamond[s]?[:\\s]+(?:in\\s*)?(\\d+(?::\\d+)?s?)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PAT_EMERALD = Pattern.compile(
            "emerald[s]?[:\\s]+(?:in\\s*)?(\\d+(?::\\d+)?s?)",
            Pattern.CASE_INSENSITIVE);

    public ItemHighlightModule() {
        super("Item Highlight");
        new Setting(this, "Show Types");
        this.showDiamond     = new Setting(this, "Diamond").setDefault(true);
        this.showEmerald     = new Setting(this, "Emerald").setDefault(true);
        this.showIron        = new Setting(this, "Iron").setDefault(true);
        this.showGold        = new Setting(this, "Gold").setDefault(true);
        this.showGenTimers   = new Setting(this, "Gen Timers").setDefault(true);
        new Setting(this, "Appearance");
        this.showLabels      = new Setting(this, "Show Labels").setDefault(true);
        this.scale           = new Setting(this, "Scale").setDefault(1.5f).setRange(0.5f, 3.0f, 0.25f);
        this.backgroundColor = new Setting(this, "BG Color").setDefault(new Color(0, 0, 0, 120).getRGB(), 0);
        new Setting(this, "Distance");
        this.maxDistance     = new Setting(this, "Max Distance").setDefault(64).setRange(8, 128, 1);
        // Default HUD position: top-left corner, 5px in, 40px down.
        // This is only used when no saved position exists in the config.
        ModuleConfig.INSTANCE.setPosition(this, AnchorPoint.TOP_LEFT, 5, 40);
        INSTANCE = this;
    }

    // ── IModuleRenderer contract ────────────────────────────────────────────
    @Override public int getWidth()  { return lastW; }
    @Override public int getHeight() { return lastH; }

    // -----------------------------------------------------------------------
    private String getItemName(Item item) {
        if (item == Items.diamond)    return "Diamond";
        if (item == Items.emerald)    return "Emerald";
        if (item == Items.iron_ingot) return "Iron";
        if (item == Items.gold_ingot) return "Gold";
        return "?";
    }

    private int getItemColor(Item item) {
        if (item == Items.diamond)    return 0xFF55FFFF; // aqua
        if (item == Items.emerald)    return 0xFF55FF55; // green
        if (item == Items.iron_ingot) return 0xFFAAAAAA; // silver
        if (item == Items.gold_ingot) return 0xFFFFAA00; // gold
        return 0xFFFFFFFF;
    }

    // -----------------------------------------------------------------------
    /** Reads the sidebar scoreboard and returns gen-timer label strings. */
    private List<String> readGenTimers(Minecraft mc) {
        List<String> lines = new ArrayList<>();
        if (mc.theWorld == null) return lines;
        Scoreboard sb = mc.theWorld.getScoreboard();
        if (sb == null) return lines;
        ScoreObjective sidebar = sb.getObjectiveInDisplaySlot(1); // slot 1 = sidebar
        if (sidebar == null) return lines;

        Collection<Score> scores = sb.getSortedScores(sidebar);
        for (Score score : scores) {
            String raw = score.getPlayerName();
            if (raw == null) continue;
            // Strip Minecraft colour/format codes
            String plain = raw.replaceAll("Â§[0-9a-fklmnorA-FKLMNOR]", "").trim();

            Matcher md = PAT_DIAMOND.matcher(plain);
            if (md.find()) {
                lines.add("Â§bDiamond Gen: " + md.group(1));
                continue;
            }
            Matcher me = PAT_EMERALD.matcher(plain);
            if (me.find()) {
                lines.add("Â§2Emerald Gen: " + me.group(1));
            }
        }
        return lines;
    }

    // -----------------------------------------------------------------------
    /**
     * Called by Client.onRenderOverlay() (through the IModuleRenderer loop) and
     * also by GuiHUDEditor (through ElementLocation) so the player can drag it.
     * Position is managed by ModuleConfig / GuiHUDEditor instead of manual settings.
     */
    @Override
    public void render(float x, float y) {
        Minecraft mc = this.mc;

        // ── Placeholder shown while in the HUD editor (no live world data) ──
        if (mc.theWorld == null || mc.thePlayer == null) {
            String label = "Item Highlight";
            int textW = mc.fontRendererObj.getStringWidth(label);
            lastW = textW + 8;
            lastH = mc.fontRendererObj.FONT_HEIGHT + 6;
            GlStateManager.pushMatrix();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.disableDepth();
            GLRectUtils.drawRect(x, y, x + lastW, y + lastH, new Color(0, 0, 0, 100).getRGB());
            mc.fontRendererObj.drawStringWithShadow(label, x + 4, y + 3, 0xFFFFFFFF);
            GlStateManager.enableDepth();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
            return;
        }

        // Use 1.0 as partialTicks; items move slowly so interpolation is not critical.
        final float partialTicks = 1.0f;

        final Item[]    TYPES = { Items.diamond, Items.emerald, Items.iron_ingot, Items.gold_ingot };
        final boolean[] ON    = {
            showDiamond.getBoolean(), showEmerald.getBoolean(),
            showIron.getBoolean(),    showGold.getBoolean()
        };

        Entity view = mc.getRenderViewEntity() != null ? mc.getRenderViewEntity() : mc.thePlayer;
        double camX = view.prevPosX + (view.posX - view.prevPosX) * partialTicks;
        double camY = view.prevPosY + (view.posY - view.prevPosY) * partialTicks + view.getEyeHeight();
        double camZ = view.prevPosZ + (view.posZ - view.prevPosZ) * partialTicks;
        double maxDistSq = (double) maxDistance.getInt() * maxDistance.getInt();

        // Aggregate counts per type within range (all directions)
        int[] cnt = new int[4];
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityItem)) continue;
            EntityItem ei    = (EntityItem) entity;
            ItemStack  stack = ei.getEntityItem();
            if (stack == null) continue;

            Item it   = stack.getItem();
            int  slot = -1;
            for (int i = 0; i < 4; i++) { if (ON[i] && it == TYPES[i]) { slot = i; break; } }
            if (slot < 0) continue;

            double ex = ei.lastTickPosX + (ei.posX - ei.lastTickPosX) * partialTicks;
            double ey = ei.lastTickPosY + (ei.posY - ei.lastTickPosY) * partialTicks;
            double ez = ei.lastTickPosZ + (ei.posZ - ei.lastTickPosZ) * partialTicks;
            double dx = ex - camX, dy = ey - camY, dz = ez - camZ;
            double distSq = dx*dx + dy*dy + dz*dz;
            if (distSq > maxDistSq) continue;

            cnt[slot] += stack.stackSize;
        }

        // Gen timers from scoreboard (distance-independent)
        List<String> genTimers = showGenTimers.getBoolean() ? readGenTimers(mc) : new ArrayList<>();

        // Nothing to draw?
        boolean any = false;
        for (int i = 0; i < 4; i++) if (cnt[i] > 0) { any = true; break; }
        if (!any && genTimers.isEmpty()) return;

        // â”€â”€ Render HUD rows â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
        float s       = scale.getFloat();
        int   iconSz  = (int)(16 * s);
        int   pad     = 3;
        int   gap     = 4;
        int   rowH    = iconSz + pad * 2;
        int   fontH   = mc.fontRendererObj.FONT_HEIGHT;
        int   bgColor = backgroundColor.getColor();

        // Position comes from ModuleConfig (set via GuiHUDEditor drag or saved config)
        float ox = x;
        float oy = y;
        final float startOy = oy; // track for lastH update

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableDepth();

        // Item count rows
        for (int i = 0; i < 4; i++) {
            if (cnt[i] == 0) continue;
            String label = getItemName(TYPES[i]) + " : " + cnt[i];
            int    color = getItemColor(TYPES[i]);
            boolean doLabels = showLabels.getBoolean();
            int    textW = doLabels ? mc.fontRendererObj.getStringWidth(label) : 0;
            int    rowW  = pad + iconSz + (doLabels ? gap + textW : 0) + pad;
            if (rowW > lastW) lastW = rowW; // track max width for HUD editor

            // Background rect
            GLRectUtils.drawRect(ox, oy, ox + rowW, oy + rowH, bgColor);

            // Item icon
            GlStateManager.enableDepth();
            GlStateManager.enableRescaleNormal();
            RenderHelper.enableGUIStandardItemLighting();
            GlStateManager.pushMatrix();
            GlStateManager.translate(ox + pad, oy + pad, 0);
            GlStateManager.scale(s, s, 1.0f);
            GlStateManager.translate(0, 0, 32);
            mc.getRenderItem().zLevel = 200.0f;
            mc.getRenderItem().renderItemAndEffectIntoGUI(new ItemStack(TYPES[i]), 0, 0);
            mc.getRenderItem().zLevel = 0.0f;
            GlStateManager.popMatrix();
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableDepth();

            // Label text (vertically centered in row)
            if (doLabels) {
                float tx = ox + pad + iconSz + gap;
                float ty = oy + (rowH - fontH) / 2.0f;
                mc.fontRendererObj.drawStringWithShadow(label, tx, ty, color);
            }

            oy += rowH + 2;
        }

        // Gen timer rows (text only, no icon)
        if (!genTimers.isEmpty()) {
            int timerRowH = fontH + pad * 2;
            for (String timerLine : genTimers) {
                // Strip colour codes for width calculation; draw with them for colour
                String plain = timerLine.replaceAll("Â§[0-9a-fklmnorA-FKLMNOR]", "");
                int    textW = mc.fontRendererObj.getStringWidth(plain);
                int    rowW  = pad + textW + pad;
                GLRectUtils.drawRect(ox, oy, ox + rowW, oy + timerRowH, bgColor);
                mc.fontRendererObj.drawStringWithShadow(timerLine, ox + pad, oy + pad, 0xFFFFFFFF);
                oy += timerRowH + 2;
            }
        }

        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();

        // Update size so the HUD editor drag box stays accurate
        lastH = (int)(oy - startOy);
    }
}
