package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.config.utils.AnchorPoint;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ItemHighlightModule - Ultimate High-Visibility Labels.
 * - Renders 5 blocks above items.
 * - Massive scaling.
 * - Custom colors + Shadows.
 * - Solid (Opaque) rendering.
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

    // World-space floating label settings
    public final Setting worldLabel;
    public final Setting worldLabelScale;
    public final Setting worldLabelFilter;
    public final Setting worldLabelColor;
    public final Setting showHUD;

    private int lastW = 80;
    private int lastH = 20;

    private static final Pattern PAT_DIAMOND = Pattern.compile("diamond[s]?[:\\s]+(?:in\\s*)?(\\d+(?::\\d+)?s?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PAT_EMERALD = Pattern.compile("emerald[s]?[:\\s]+(?:in\\s*)?(\\d+(?::\\d+)?s?)", Pattern.CASE_INSENSITIVE);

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
        new Setting(this, "HUD Display");
        this.showHUD         = new Setting(this, "Show HUD List").setDefault(false);
        new Setting(this, "World Label");
        this.worldLabel      = new Setting(this, "World Label").setDefault(true);
        this.worldLabelScale = new Setting(this, "Label Scale").setDefault(10.0f).setRange(1.0f, 50.0f, 1.0f);
        this.worldLabelFilter= new Setting(this, "Filter Only").setDefault(true);
        this.worldLabelColor = new Setting(this, "Label Color").setDefault(new Color(255, 255, 255).getRGB(), 0);
        new Setting(this, "Distance");
        this.maxDistance     = new Setting(this, "Max Distance").setDefault(128).setRange(8, 256, 1);
        
        ModuleConfig.INSTANCE.setPosition(this, AnchorPoint.TOP_LEFT, 5, 40);
        INSTANCE = this;
    }

    public boolean shouldShowLabel(ItemStack stack) {
        if (!worldLabel.getBoolean()) return false;
        if (!worldLabelFilter.getBoolean()) return true;
        Item it = stack.getItem();
        if (it == Items.diamond    && showDiamond.getBoolean()) return true;
        if (it == Items.emerald    && showEmerald.getBoolean()) return true;
        if (it == Items.iron_ingot && showIron.getBoolean())    return true;
        if (it == Items.gold_ingot && showGold.getBoolean())    return true;
        return false;
    }

    public void onRenderWorld(float partialTicks) {
        if (!worldLabel.getBoolean()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) return;

        RenderManager rm = mc.getRenderManager();
        double maxDistSq = Math.pow(maxDistance.getInt(), 2);
        float scaleSetting = worldLabelScale.getFloat();

        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityItem)) continue;
            EntityItem ei = (EntityItem) entity;
            ItemStack stack = ei.getEntityItem();
            if (stack == null || stack.getItem() == null) continue;

            if (!shouldShowLabel(stack)) continue;

            double distSq = ei.getDistanceSqToEntity(mc.thePlayer);
            if (distSq > maxDistSq) continue;

            double rx = (ei.lastTickPosX + (ei.posX - ei.lastTickPosX) * partialTicks) - rm.viewerPosX;
            double ry = (ei.lastTickPosY + (ei.posY - ei.lastTickPosY) * partialTicks) - rm.viewerPosY;
            double rz = (ei.lastTickPosZ + (ei.posZ - ei.lastTickPosZ) * partialTicks) - rm.viewerPosZ;

            // Massive scaling (2.5x baseline multiplier)
            float f = 0.016666668f * 2.5f * scaleSetting;

            GlStateManager.pushMatrix();
            // Translate to 5.0 blocks above item position
            GlStateManager.translate((float)rx, (float)ry + 5.0f, (float)rz);
            
            GL11.glNormal3f(0.0f, 1.0f, 0.0f);
            GlStateManager.rotate(-rm.playerViewY, 0.0f, 1.0f, 0.0f);
            GlStateManager.rotate(rm.playerViewX, 1.0f, 0.0f, 0.0f);
            GlStateManager.scale(-f, -f, f);

            GlStateManager.disableLighting();
            GlStateManager.depthMask(false);
            GlStateManager.disableDepth();
            // Solid text: Disable blending so it's opaque against world background
            GlStateManager.disableBlend();
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

            String tag = getItemName(stack.getItem()) + " x" + stack.stackSize;
            int textW = mc.fontRendererObj.getStringWidth(tag);
            int halfW = textW / 2;

            // Render Text directly with shadow for maximum readability
            mc.fontRendererObj.drawStringWithShadow(tag, -halfW, 0, worldLabelColor.getColor());

            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.enableLighting();
            GlStateManager.popMatrix();
        }
    }

    @Override public int getWidth()  { return lastW; }
    @Override public int getHeight() { return lastH; }

    @Override
    public void render(float x, float y) {
        if (mc.theWorld == null || mc.thePlayer == null || !showHUD.getBoolean()) return;

        final Item[] TYPES = { Items.diamond, Items.emerald, Items.iron_ingot, Items.gold_ingot };
        final boolean[] ON = { showDiamond.getBoolean(), showEmerald.getBoolean(), showIron.getBoolean(), showGold.getBoolean() };
        int[] cnt = new int[4];

        for (Entity e : mc.theWorld.loadedEntityList) {
            if (!(e instanceof EntityItem)) continue;
            ItemStack s = ((EntityItem)e).getEntityItem();
            if (s == null) continue;
            for (int i=0; i<4; i++) if (ON[i] && s.getItem() == TYPES[i]) cnt[i] += s.stackSize;
        }

        List<String> gen = showGenTimers.getBoolean() ? readGenTimers(mc) : new ArrayList<>();
        float s = scale.getFloat();
        int iconSz = (int)(16 * s);
        int pad = 3, gap = 4, rowH = iconSz + pad * 2;
        int bgColor = backgroundColor.getColor();
        float ox = x, oy = y;
        final float startOy = oy;

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableDepth();

        for (int i=0; i<4; i++) {
            if (cnt[i] == 0) continue;
            String text = getItemName(TYPES[i]) + " : " + cnt[i];
            int textW = showLabels.getBoolean() ? mc.fontRendererObj.getStringWidth(text) : 0;
            int rowW = pad + iconSz + (showLabels.getBoolean() ? gap + textW : 0) + pad;
            if (rowW > lastW) lastW = rowW;
            GLRectUtils.drawRect(ox, oy, ox + rowW, oy + rowH, bgColor);
            
            RenderHelper.enableGUIStandardItemLighting();
            mc.getRenderItem().renderItemAndEffectIntoGUI(new ItemStack(TYPES[i]), (int)(ox + pad), (int)(oy + pad));
            RenderHelper.disableStandardItemLighting();

            if (showLabels.getBoolean()) {
                mc.fontRendererObj.drawStringWithShadow(text, ox + pad + iconSz + gap, oy + (rowH - mc.fontRendererObj.FONT_HEIGHT)/2f, getItemColor(TYPES[i]));
            }
            oy += rowH + 2;
        }
        for (String line : gen) {
            int rowW = mc.fontRendererObj.getStringWidth(line) + pad*2;
            GLRectUtils.drawRect(ox, oy, ox + rowW, oy + mc.fontRendererObj.FONT_HEIGHT + pad*2, bgColor);
            mc.fontRendererObj.drawStringWithShadow(line, ox + pad, oy + pad, -1);
            oy += mc.fontRendererObj.FONT_HEIGHT + pad*2 + 2;
        }
        GlStateManager.popMatrix();
        lastH = (int)(oy - startOy);
    }

    private String getItemName(Item it) {
        if (it == Items.diamond) return "Diamond";
        if (it == Items.emerald) return "Emerald";
        if (it == Items.iron_ingot) return "Iron";
        if (it == Items.gold_ingot) return "Gold";
        return "?";
    }

    private int getItemColor(Item it) {
        if (it == Items.diamond) return 0xFF55FFFF;
        if (it == Items.emerald) return 0xFF55FF55;
        if (it == Items.iron_ingot) return 0xFFAAAAAA;
        if (it == Items.gold_ingot) return 0xFFFFAA00;
        return -1;
    }

    private List<String> readGenTimers(Minecraft mc) {
        List<String> lines = new ArrayList<>();
        if (mc.theWorld == null) return lines;
        Scoreboard sb = mc.theWorld.getScoreboard();
        ScoreObjective sidebar = sb.getObjectiveInDisplaySlot(1);
        if (sidebar != null) {
            for (Score s : sb.getSortedScores(sidebar)) {
                String p = s.getPlayerName().replaceAll("§[0-9a-fklmnorA-FKLMNOR]", "").trim();
                Matcher m1 = PAT_DIAMOND.matcher(p); if (m1.find()) lines.add("§bDiamond: §f" + m1.group(1));
                Matcher m2 = PAT_EMERALD.matcher(p); if (m2.find()) lines.add("§aEmerald: §f" + m2.group(1));
            }
        }
        return lines;
    }
}
