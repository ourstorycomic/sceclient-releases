package me.ethan.sceclient.mixins.client.renderer.entity;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.ItemPhysicsModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderEntityItem;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

/**
 * Item Physics — cancels vanilla entity-item rendering and replaces it with
 * a physics-style render based on the Hyperium ClientPhysic approach:
 *
 *   1. Lay the item flat  : glRotate(90°, X)
 *   2. Face a random dir  : glRotate(entity.rotationYaw, Z)   ← after X-rotation, Z = world-up
 *   3. Tumble while flying: glRotate(entity.rotationPitch, X) ← 0 when on ground
 *
 * 3D models (ibakedmodel.isGui3d() == true) are scaled at 0.5 and offset
 * deeper into Z so they sit naturally.  Flat (2D) items use the user-controlled
 * size setting and a thinner Z offset.
 *
 * Stack-size visual: stacked items render 1–5 copies, each randomly offset for
 * the "pile" appearance identical to Hyperium's getModelCount helper.
 */
@Mixin(RenderEntityItem.class)
public class MixinRenderEntityItem {

    /** Per-item-type random seed so the same item always has the same pile offsets. */
    private static final Random RAND = new Random();

    @Inject(
        method = "doRender(Lnet/minecraft/entity/item/EntityItem;DDDFF)V",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void physicsDoRender(EntityItem entity, double x, double y, double z,
                                  float entityYaw, float partialTicks, CallbackInfo ci) {
        if (!ModuleConfig.INSTANCE.isEnabled(ItemPhysicsModule.INSTANCE)) return;

        ItemStack stack = entity.getEntityItem();
        if (stack == null || stack.getItem() == null) { ci.cancel(); return; }

        Minecraft mc = Minecraft.getMinecraft();
        IBakedModel model = mc.getRenderItem().getItemModelMesher().getItemModel(stack);
        if (model == null) return;

        ci.cancel();

        boolean is3D  = model.isGui3d();
        int     count = getModelCount(stack);
        float   s     = ItemPhysicsModule.INSTANCE.size.getFloat();

        // Seed random with item type so pile offsets are deterministic per item type
        RAND.setSeed((long) Item.getIdFromItem(stack.getItem()) + stack.getMetadata());

        // ── tumbling angle (tick-rate independent) ────────────────────────────
        // On ground: no tilt (item rests flat).
        // In the air: tumble based on entity age so speed is consistent
        //             regardless of frame rate (uses partialTicks for sub-tick smoothness).
        float time = partialTicks + entity.worldObj.getTotalWorldTime();
        if (entity.onGround) { 
            entity.rotationPitch = 0.0f;
        } else {
            // Fixed: Sử dụng getAge() thay vì biến age (private)
            entity.rotationPitch = (entity.getAge() + partialTicks) * 4.0f;
        }

        // ── texture / blend state ─────────────────────────────────────────────
        mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        mc.getTextureManager().getTexture(TextureMap.locationBlocksTexture)
                .setBlurMipmap(false, false);

        GlStateManager.enableRescaleNormal();
        GlStateManager.alphaFunc(516, 0.1f);
        GlStateManager.enableBlend();
        RenderHelper.enableStandardItemLighting();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.pushMatrix();

        // ── position & scale ──────────────────────────────────────────────────
        GlStateManager.translate((float) x, (float) y, (float) z);
        if (is3D) {
            GlStateManager.scale(s * 0.5f, s * 0.5f, s * 0.5f);
        }

        // ── lay item flat, then spin to face its random spawn direction ────────
        GL11.glRotatef(90.0f, 1.0f, 0.0f, 0.0f);                     // item lies flat
        GL11.glRotatef(entity.rotationYaw, 0.0f, 0.0f, 1.0f);         // face random dir

        // ── depth offset & flat-item scale ────────────────────────────────────
        if (is3D) {
            GlStateManager.translate(0.0f, 0.0f, -0.08f);
        } else {
            GlStateManager.translate(0.0f, 0.0f, -0.04f);
            GlStateManager.scale(s, s, s);
        }

        // ── apply tumble rotation (0 when on ground) ──────────────────────────
        GlStateManager.rotate(entity.rotationPitch, 1.0f, 0.0f, 0.0f);

        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

        // ── render each copy in the pile ──────────────────────────────────────
        for (int k = 0; k < count; k++) {
            if (is3D) {
                GlStateManager.pushMatrix();
                if (k > 0) {
                    // Randomly offset additional copies to form a "pile"
                    float fx = (RAND.nextFloat() * 2.0f - 1.0f) * 0.15f;
                    float fy = (RAND.nextFloat() * 2.0f - 1.0f) * 0.15f;
                    float fz = (RAND.nextFloat() * 2.0f - 1.0f) * 0.15f;
                    GlStateManager.translate(fx, fy, fz);
                }
                mc.getRenderItem().renderItem(stack, model);
                GlStateManager.popMatrix();
            } else {
                // Flat item: each layer is pushed 0.05375 units deeper in Z
                GlStateManager.pushMatrix();
                mc.getRenderItem().renderItem(stack, model);
                GlStateManager.popMatrix();
                GlStateManager.translate(0.0f, 0.0f, 0.05375f);
            }
        }

        // ── restore state ────────────────────────────────────────────────────
        GlStateManager.popMatrix();
        GlStateManager.disableRescaleNormal();
        GlStateManager.disableBlend();
        mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        mc.getTextureManager().getTexture(TextureMap.locationBlocksTexture)
                .restoreLastBlurMipmap();
    }

    /** Mirror of Hyperium's getModelCount — determines how many item copies to draw. */
    private static int getModelCount(ItemStack stack) {
        int size = stack.stackSize;
        if (size > 48) return 5;
        if (size > 32) return 4;
        if (size > 16) return 3;
        if (size > 1)  return 2;
        return 1;
    }
}
