package me.ethan.sceclient.cosmetics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;

public class LayerCosmetic implements LayerRenderer<AbstractClientPlayer> {
    private final RenderPlayer renderPlayer;
    private final Set<ResourceLocation> loadedTextures = new HashSet<>();
    private final Set<ResourceLocation> failedTextures = new HashSet<>();

    public LayerCosmetic(RenderPlayer renderPlayer) {
        this.renderPlayer = renderPlayer;
    }

    @Override
    public void doRenderLayer(AbstractClientPlayer entitylivingbaseIn, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        if (entitylivingbaseIn.isInvisible()) return;

        boolean wearingArmor = isWearingArmor(entitylivingbaseIn);

        if (entitylivingbaseIn == Minecraft.getMinecraft().thePlayer && !entitylivingbaseIn.getClass().getName().contains("GuiProfile$DummyPlayer")) {
            // Local player: use directly-selected cosmetics
            if (!wearingArmor) {
                renderCosmetic(CosmeticManager.INSTANCE.selectedCloth,    entitylivingbaseIn, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale, true);
                renderCosmetic(CosmeticManager.INSTANCE.selectedVest,     entitylivingbaseIn, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale, false);
                renderCosmetic(CosmeticManager.INSTANCE.selectedBackpack, entitylivingbaseIn, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale, false);
            }
            // Mask is always shown regardless of armor
            renderCosmetic(CosmeticManager.INSTANCE.selectedMask, entitylivingbaseIn, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale, false);
        } else {
            // Remote player: look up their selections from the sync map
            String uuid = entitylivingbaseIn.getUniqueID().toString();
            CosmeticManager.SelectedCosmetics sel = CosmeticManager.INSTANCE.playerCosmetics.get(uuid);
            if (sel == null) {
                // Not yet fetched — trigger an async Supabase lookup and skip this frame
                CosmeticManager.INSTANCE.fetchCosmeticsAsync(uuid);
                return;
            }

            CosmeticManager cm = CosmeticManager.INSTANCE;
            if (!wearingArmor) {
                renderCosmetic(cm.findCosmetic(cm.clothes,   sel.clothName),    entitylivingbaseIn, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale, true);
                renderCosmetic(cm.findCosmetic(cm.vests,     sel.vestName),     entitylivingbaseIn, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale, false);
                renderCosmetic(cm.findCosmetic(cm.backpacks, sel.backpackName), entitylivingbaseIn, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale, false);
            }
            renderCosmetic(cm.findCosmetic(cm.masks, sel.maskName), entitylivingbaseIn, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale, false);
        }
    }

    /**
     * Returns true if the player is wearing at least one piece of armor
     * (helmet, chestplate, leggings, or boots).
     * Uses inventory.armorInventory[0..3]: 0=boots, 1=leggings, 2=chestplate, 3=helmet.
     */
    private static boolean isWearingArmor(AbstractClientPlayer player) {
        for (int slot = 0; slot < 4; slot++) {
            ItemStack stack = player.inventory.armorInventory[slot];
            if (stack != null && stack.getItem() instanceof ItemArmor) return true;
        }
        return false;
    }

    /** Loads texture from classpath into TextureManager. Returns true if ready to bind. */
    private boolean ensureTextureLoaded(ResourceLocation loc) {
        if (loadedTextures.contains(loc)) return true;
        if (failedTextures.contains(loc)) return false;
        String path = "/assets/" + loc.getResourceDomain() + "/" + loc.getResourcePath();
        try (InputStream is = LayerCosmetic.class.getResourceAsStream(path)) {
            if (is == null) { failedTextures.add(loc); return false; }
            BufferedImage img = ImageIO.read(is);
            if (img == null) { failedTextures.add(loc); return false; }
            Minecraft.getMinecraft().getTextureManager().loadTexture(loc, new DynamicTexture(img));
            loadedTextures.add(loc);
            return true;
        } catch (IOException e) {
            failedTextures.add(loc);
            return false;
        }
    }

    private void renderCosmetic(CosmeticManager.Cosmetic cosmetic, AbstractClientPlayer player,
            float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
            float netHeadYaw, float headPitch, float scale, boolean isCloth) {
        if (cosmetic == null || cosmetic.model == null) return;

        // If texture is specified but fails to load, skip rendering entirely
        if (cosmetic.texture != null && !ensureTextureLoaded(cosmetic.texture)) return;

        // Polygon offset: push cosmetic geometry slightly toward the camera so it always
        // wins depth tests against the skin's overlay layer (jacket, hat, etc.) whose
        // surface is depth-coincident with the cosmetic's attachment plane.
        GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glPolygonOffset(-1.0f, -1.0f);

        // Save cull-face state and force back-face culling so inner cosmetic faces
        // are never visible through the player body (fixes "see-through" in GUI preview).
        boolean cullWasEnabled = GL11.glGetBoolean(GL11.GL_CULL_FACE);
        int savedCullMode = GL11.glGetInteger(GL11.GL_CULL_FACE_MODE);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glCullFace(GL11.GL_BACK);
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);

        GlStateManager.pushMatrix();
        try {
            if (cosmetic.texture != null) {
                Minecraft.getMinecraft().getTextureManager().bindTexture(cosmetic.texture);
            }

            ModelBiped playerModel = renderPlayer.getMainModel();
            cosmetic.model.setModelAttributes(playerModel);
            // partialTicks is required here (not ageInTicks) for smooth limb animation sync
            cosmetic.model.setLivingAnimations(player, limbSwing, limbSwingAmount, partialTicks);

            cosmetic.model.render(player, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
        } catch (Exception e) {
            // ignore render errors
        } finally {
            GlStateManager.popMatrix();
            GL11.glPolygonOffset(0.0f, 0.0f);
            GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
            // Restore cull state
            GL11.glCullFace(savedCullMode);
            if (!cullWasEnabled) GL11.glDisable(GL11.GL_CULL_FACE);
            else GL11.glEnable(GL11.GL_CULL_FACE);
        }
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}