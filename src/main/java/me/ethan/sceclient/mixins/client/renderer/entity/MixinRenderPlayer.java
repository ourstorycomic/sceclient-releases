package me.ethan.sceclient.mixins.client.renderer.entity;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.cosmetics.LayerCape;
import me.ethan.sceclient.cosmetics.LayerCosmetic;
import me.ethan.sceclient.features.modules.HealthIndicatorModule;
import me.ethan.sceclient.features.modules.PlayerInventoryViewerModule;
import me.ethan.sceclient.features.modules.ScopeGlintModule;
import me.ethan.sceclient.utils.KeyBinding;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.model.ModelBase;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

import java.util.Map;

/**
 * Two render hooks on top of RenderPlayer:
 *
 *  1. Health Indicator - 3-D billboard, always facing camera.
 *
 *  2. Inventory Viewer - "The Division" style holographic equipment HUD.
 *     Uses the same matrix convention as vanilla nametags:
 *       scale(-0.015f, -0.015f, 0.015f)   -- maps pixels to world units, flips upright
 *       translate(40f, -100f, 0f)          -- shifts panel to the right of nameplate
 *     Panel is drawn in a fixed 2-D pixel grid (0..170 x 0..130).
 */
@Mixin({ RenderPlayer.class })
public abstract class MixinRenderPlayer extends RendererLivingEntity<AbstractClientPlayer>
{
    public MixinRenderPlayer(final RenderManager renderManagerIn, final ModelBase modelBaseIn, final float shadowSizeIn) {
        super(renderManagerIn, modelBaseIn, shadowSizeIn);
    }

    @Inject(method = { "<init>(Lnet/minecraft/client/renderer/entity/RenderManager;Z)V" }, at = { @At("RETURN") })
    private void constructor(final RenderManager renderManager, final boolean useSmallArms, final CallbackInfo ci) {
        this.addLayer(new LayerCape());
        this.addLayer(new LayerCosmetic((RenderPlayer)(Object)this));
    }

    //  Main inject 

    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V", at = @At("HEAD"), cancellable = true)
    private void hidePlayersOnPractice(AbstractClientPlayer entity, double x, double y, double z, float entityYaw, float partialTicks, CallbackInfo ci) {
        me.ethan.sceclient.features.modules.PracticeModule practice = me.ethan.sceclient.features.modules.PracticeModule.INSTANCE;

        if (practice != null && practice.shouldHideRealPlayers()) {
            if (!(entity instanceof net.minecraft.client.entity.EntityPlayerSP)) {
                if (!practice.isPracticeNPC(entity.getEntityId())) {
                    ci.cancel();
                }
            }
        }
    }

    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V",
            at = @At("RETURN"), remap = false)
    private void onDoRenderReturn(AbstractClientPlayer entityIn, double x, double y,
                                  double z, float entityYaw, float partialTicks,
                                  CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();

        // 1. Health Indicator (External only)
        if (mc.theWorld != null && entityIn != mc.thePlayer && HealthIndicatorModule.INSTANCE != null
                && ModuleConfig.INSTANCE.isEnabled(HealthIndicatorModule.INSTANCE)) {
            EntityPlayer player = entityIn;
            float hp     = HealthIndicatorModule.INSTANCE.resolveHealth(player);
            float maxHp  = player.getMaxHealth();
            float absorb = player.getAbsorptionAmount();
            HealthIndicatorModule.INSTANCE.renderHealth3D(
                    mc, player, x, y, z, hp, maxHp, absorb, this.renderManager);
        }

        // 2. Inventory Viewer (External only)
        if (mc.theWorld != null && entityIn != mc.thePlayer && PlayerInventoryViewerModule.INSTANCE != null
                && ModuleConfig.INSTANCE.isEnabled(PlayerInventoryViewerModule.INSTANCE)) {
            KeyBinding kb = (KeyBinding) PlayerInventoryViewerModule.INSTANCE.keybind.getObject();
            if (kb.isKeyDown()) {
                render3DInventoryPanel(mc, entityIn, x, y, z);
            }
        }

        if (ScopeGlintModule.INSTANCE != null) {
            ScopeGlintModule.INSTANCE.renderGlint(entityIn, x, y, z, partialTicks);
        }
    }

    @Inject(method = "canRenderName", at = @At("HEAD"), cancellable = true)
    private void canRenderName(net.minecraft.entity.EntityLivingBase entity, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (entity == Minecraft.getMinecraft().thePlayer && me.ethan.sceclient.features.SettingsManager.INSTANCE.showName.getBoolean()) {
            cir.setReturnValue(true);
        }
    }

    //  3-D holographic equipment panel  (text-only, no item icons)
    //
    //  Single-column layout after translate(40, -80, 0):
    //
    //    y =  0  : "NAME // LOADOUT"  (cyan)
    //    y = 14  : WEAPON  <name>      (row 0)
    //    y = 23  :   <enchants>        (if any)
    //    y = 34  : HELMET  <name>      (row 1)
    //    ...     (20 px per slot)
    //
    //  Background: 15 % opaque black  so multiple overlapping panels
    //  do NOT compound into an opaque grey slab.
    //
    private void render3DInventoryPanel(Minecraft mc, AbstractClientPlayer entity,
                                        double x, double y, double z) {

        ItemStack   weapon = entity.getCurrentEquippedItem();
        ItemStack[] armor  = entity.inventory.armorInventory; // [0]=boots [3]=helmet

        //  Billboard matrix (same convention as vanilla nametags) 
        double pivotY = y + entity.height + 0.5;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, pivotY, z);
        GL11.glNormal3f(0f, 1f, 0f);
        GlStateManager.rotate(-this.renderManager.playerViewY, 0f, 1f, 0f);
        GlStateManager.rotate(this.renderManager.playerViewX,  1f, 0f, 0f);
        GlStateManager.scale(-0.015f, -0.015f, 0.015f);
        GlStateManager.translate(40.0f, -80.0f, 0.0f);

        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableCull();
        GlStateManager.disableLighting();
        net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

        // Very subtle background (15 % opaque) — stays light even when panels overlap
        int bgColor = PlayerInventoryViewerModule.INSTANCE.backgroundColor.getColor();
        drawFilledRect(-3, -3, 208, 118, bgColor);
        drawLineRect(-3, -3, 208, 118, PlayerInventoryViewerModule.INSTANCE.titleColor.getColor());

        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);

        //  Header 
        mc.fontRendererObj.drawStringWithShadow(
                entity.getName().toUpperCase() + "  //  LOADOUT",
                0, 0, PlayerInventoryViewerModule.INSTANCE.titleColor.getColor());

        //  One text row per slot 
        String[]    labels = { "WEAPON", "HELMET", "CHEST ", "LEGS  ", "BOOTS " };
        ItemStack[] stacks = { weapon, armor[3], armor[2], armor[1], armor[0] };

        int rowY = 14;
        for (int i = 0; i < 5; i++) {
            drawItemTextRow(mc, stacks[i], labels[i], 0, rowY);
            rowY += 20;
        }

        //  Restore GL state 
        GlStateManager.enableCull();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    //  Helper: one text row — "LABEL  Item Name"  then enchants on the line below.
    //
    //  Layout at (x, y):                     width budget: ~200 px
    //    y+0 :  LABEL  <item display name>   (label=orange, name=white)
    //    y+9 :  (indent)  Ench1  Ench2 …     (gold, all enchants space-separated)
    //
    private void drawItemTextRow(Minecraft mc, ItemStack stack, String label, int x, int y) {
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);

        // Slot label  (e.g. "WEAPON")
        mc.fontRendererObj.drawStringWithShadow(label.trim(), x, y, 0xFFFF8800);
        int labelW = mc.fontRendererObj.getStringWidth(label.trim());

        if (stack == null) {
            mc.fontRendererObj.drawStringWithShadow("(empty)", x + labelW + 4, y, 0xFF666666);
            return;
        }

        // Item display name + stack size
        String nameStr = stack.getDisplayName();
        if (stack.stackSize > 1) nameStr += " §7x" + stack.stackSize;
        mc.fontRendererObj.drawStringWithShadow(nameStr, x + labelW + 4, y, 0xFFFFFFFF);

        // Enchantments on the next line, all on one row separated by spaces
        Map<Integer, Integer> enchs = EnchantmentHelper.getEnchantments(stack);
        if (!enchs.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<Integer, Integer> e : enchs.entrySet()) {
                Enchantment ench = Enchantment.getEnchantmentById(e.getKey());
                if (ench == null) continue;
                if (sb.length() > 0) sb.append("  ");
                sb.append(ench.getTranslatedName(e.getValue()));
            }
            mc.fontRendererObj.drawStringWithShadow(
                    sb.toString(), x + labelW + 4, y + 9, 0xFFFFAA00);
        }
    }

    //  Helper: axis-aligned filled rectangle (current matrix space) 
    private static void drawFilledRect(int x1, int y1, int x2, int y2, int color) {
        float a = ((color >> 24) & 0xFF) / 255f;
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >>  8) & 0xFF) / 255f;
        float b = ( color        & 0xFF) / 255f;
        GlStateManager.disableTexture2D();
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(x1, y1, 0).color(r, g, b, a).endVertex();
        wr.pos(x1, y2, 0).color(r, g, b, a).endVertex();
        wr.pos(x2, y2, 0).color(r, g, b, a).endVertex();
        wr.pos(x2, y1, 0).color(r, g, b, a).endVertex();
        tess.draw();
        GlStateManager.enableTexture2D();
    }

    //  Helper: 1-pixel-wide border outline 
    private static void drawLineRect(int x1, int y1, int x2, int y2, int color) {
        drawFilledRect(x1, y1, x2, y1 + 1, color);  // top
        drawFilledRect(x1, y2 - 1, x2, y2, color);  // bottom
        drawFilledRect(x1, y1, x1 + 1, y2, color);  // left
        drawFilledRect(x2 - 1, y1, x2, y2, color);  // right
    }
}