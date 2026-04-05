package me.ethan.sceclient.utils;

import net.minecraft.client.renderer.*;
import net.minecraft.client.*;
import me.ethan.sceclient.gui.utils.*;
import org.lwjgl.opengl.GL11;

public class WatermarkRenderer
{
    // Actual logo.png dimensions
    private static final int LOGO_SIZE = 350;

    public static void render(final int screenWidth, final int screenHeight) {
        // Scale logo relative to screen height: ~9% of height, clamped 56..96 px
        int size = Math.max(56, Math.min(96, screenHeight / 10));
        float scale = (float) size / LOGO_SIZE;
        int drawX = screenWidth - size - 5;
        int drawY = screenHeight - size - 5;
        GlStateManager.pushMatrix();

        // Explicitly reset all relevant GL state so previous draw calls
        // (rounded rects, colored quads, etc.) cannot tint or dim the logo.
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableLighting();
        GlStateManager.disableColorMaterial();
        GlStateManager.disableAlpha();           // disable alpha-test; rely solely on blending
        GlStateManager.blendFunc(770, 771);      // GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);  // pure white — no tint, full brightness

        GlStateManager.translate(drawX, drawY, 0.0f);
        GlStateManager.scale(scale, scale, 1.0f);
        
        java.util.UUID uuid = Minecraft.getMinecraft().getSession().getProfile().getId();
        net.minecraft.util.ResourceLocation logo = me.ethan.sceclient.utils.RoleManager.INSTANCE.getLogo(uuid);
        
        // Nếu là Member (không có rank đặc biệt), có thể giữ nguyên Logo SCE hoặc đổi sang logo mặc định
        Minecraft.getMinecraft().getTextureManager().bindTexture(logo);
        
        // Kích thước texture thực tế của rank logo là bao nhiêu? RoleManager dùng những file nhỏ.
        // Tuy nhiên hàm này sẽ tự động scale texture để lấp đầy vùng (LOGO_SIZE, LOGO_SIZE).
        GuiUtils.drawModalRectWithCustomSizedTexture(0, 0, 0.0f, 0.0f, LOGO_SIZE, LOGO_SIZE, LOGO_SIZE, LOGO_SIZE);

        // Restore MC default state
        GlStateManager.enableAlpha();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.popMatrix();
    }
}
