package me.ethan.sceclient.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * WorldBillboardRenderer
 * ======================
 * Renders any 2-D pixel-space content as a 3-D billboard floating in world
 * space.  The billboard is:
 *
 *   - Positioned at:  <entityPos> + (0.5 blocks forward along entityYaw)
 *                     + <headOffset> up the Y axis.
 *   - Oriented so it always faces the camera (standard MC nametag billboarding).
 *   - Scaled so 1 integer unit inside begin/end == 1 GUI pixel at nametag
 *     reference scale, multiplied by the caller-supplied `scale` factor.
 *
 * Inside begin/endBillboard() you may freely use:
 *   Gui.drawRect(...)
 *   mc.fontRendererObj.drawString(...)
 *   drawTexQuad(...)  — for any raw ResourceLocation
 *   drawItem(...)     — for ItemStack rendering
 *
 * Usage:
 *   WorldBillboardRenderer.beginBillboard(x, y, z, yaw, height, rm, 1.0f);
 *   Gui.drawRect(-40, -30, 40, 30, 0xAA000000);     // background
 *   mc.fontRendererObj.drawString("Hello", -20, 0, 0xFFFFFF);
 *   WorldBillboardRenderer.endBillboard();
 *
 * Coordinate system inside begin/end:
 *   +X  = camera-right
 *   +Y  = screen-down  (same as Minecraft 2-D GUI — origin top-left)
 *   depth (Z) = towards camera (positive = in front)
 *
 * NOTE: This MUST be called inside the 3-D render pass (e.g. from a
 * doRender hook), NOT during a 2-D HUD pass.
 */
public final class WorldBillboardRenderer {

    /**
     * World-units per GUI pixel at the reference scale (same as vanilla
     * nametag font rendering). Adjust `scale` in beginBillboard for size.
     */
    private static final float PIXEL_SCALE = 0.016666668f * 1.6f; // ≈ 0.02667 wu/px

    private WorldBillboardRenderer() {}

    // ── Public API ────────────────────────────────────────────────────────

    /**
     * Sets up the billboard GL matrix.
     *
     * @param ex           Camera-relative X of entity feet (from doRender args)
     * @param ey           Camera-relative Y of entity feet
     * @param ez           Camera-relative Z of entity feet
     * @param entityYaw    Entity's rotationYaw (world degrees) — used to compute
     *                     the "in front" direction
     * @param entityHeight Entity's bounding-box height (entity.height)
     * @param rm           RenderManager (provides playerViewY / playerViewX)
     * @param scale        Additional size multiplier (1.0 = nametag reference size)
     */
    public static void beginBillboard(double ex, double ey, double ez,
                                      float entityYaw, float entityHeight,
                                      RenderManager rm, float scale) {
        final float f = PIXEL_SCALE * scale;

        // ── Pivot point ──────────────────────────────────────────────────
        // Head position: eye-level  (≈85 % of bounding-box height)
        final double pivotY = ey + entityHeight * 0.85 + 0.35; // slightly above eye

        // 0.5 blocks in front, along the entity's facing (yaw) direction.
        // In Minecraft: yaw=0 → facing +Z, yaw=90 → facing -X.
        final double rad = Math.toRadians(entityYaw);
        final double dx  = -Math.sin(rad) * 0.5;
        final double dz  =  Math.cos(rad) * 0.5;

        GlStateManager.pushMatrix();
        GlStateManager.translate(ex + dx, pivotY, ez + dz);

        // ── Billboard rotations ──────────────────────────────────────────
        // Undo the camera's horizontal rotation, then the vertical pitch,
        // so the billboard always faces the viewer.
        GL11.glNormal3f(0f, 1f, 0f);
        GlStateManager.rotate(-rm.playerViewY, 0f, 1f, 0f);
        GlStateManager.rotate( rm.playerViewX, 1f, 0f, 0f);

        // ── Pixel scale ──────────────────────────────────────────────────
        // Positive X → camera-right (no mirroring for item icons).
        // Negative Y → pixel +Y grows downward on screen (GUI convention).
        GlStateManager.scale(f, -f, f);

        // ── GL state ─────────────────────────────────────────────────────
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
                GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.depthMask(false);
        // Keep depth test ON so the panel occludes correctly with world geometry,
        // but it won't write to the depth buffer (panels behind a wall are hidden).
    }

    /** Restores all GL state set by beginBillboard. */
    public static void endBillboard() {
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }

    // ── Drawing helpers (call between begin/end) ──────────────────────────

    /**
     * Draws a solid-colour rectangle at pixel coordinates (x0,y0)→(x1,y1).
     * Color format: 0xAARRGGBB.
     */
    public static void drawRect(int x0, int y0, int x1, int y1, int argb) {
        Gui.drawRect(x0, y0, x1, y1, argb);
    }

    /**
     * Draws a textured quad mapped to the full (0,0)→(1,1) UV range of
     * the given ResourceLocation.
     *
     * @param texture  Any ResourceLocation (e.g. "textures/gui/icons.png")
     * @param x        Left pixel coordinate
     * @param y        Top pixel coordinate
     * @param w        Width in pixels
     * @param h        Height in pixels
     */
    public static void drawTexQuad(Minecraft mc, ResourceLocation texture,
                                   int x, int y, int w, int h) {
        drawTexQuad(mc, texture, x, y, w, h, 0f, 0f, 1f, 1f);
    }

    /**
     * Draws a textured quad with explicit UV coordinates.
     *
     * @param u0,v0  Top-left UV (0..1)
     * @param u1,v1  Bottom-right UV (0..1)
     */
    public static void drawTexQuad(Minecraft mc, ResourceLocation texture,
                                   int x, int y, int w, int h,
                                   float u0, float v0, float u1, float v1) {
        mc.getTextureManager().bindTexture(texture);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);

        Tessellator        tess = Tessellator.getInstance();
        WorldRenderer       wr  = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        wr.pos(x,     y + h, 0).tex(u0, v1).endVertex();
        wr.pos(x + w, y + h, 0).tex(u1, v1).endVertex();
        wr.pos(x + w, y,     0).tex(u1, v0).endVertex();
        wr.pos(x,     y,     0).tex(u0, v0).endVertex();
        tess.draw();
    }

    /**
     * Draws a Gui.drawTexturedModalRect-style region from a 256×256 sprite sheet.
     * This replicates the standard MC 256-pixel texture atlas sampling.
     *
     * @param textureX Source X on the 256×256 atlas
     * @param textureY Source Y on the 256×256 atlas
     * @param srcW     Width to copy (pixels)
     * @param srcH     Height to copy (pixels)
     */
    public static void drawTexturedRect(Minecraft mc, ResourceLocation texture,
                                        int dstX, int dstY, int dstW, int dstH,
                                        int textureX, int textureY,
                                        int srcW, int srcH) {
        final float inv = 1f / 256f;
        drawTexQuad(mc, texture,
                dstX, dstY, dstW, dstH,
                textureX * inv, textureY * inv,
                (textureX + srcW) * inv, (textureY + srcH) * inv);
    }

    /**
     * Renders an ItemStack icon at pixel position (x, y) inside the billboard.
     * The icon is 16×16 pixels (standard MC GUI slot size).
     *
     * This temporarily adjusts GL state to suit RenderItem, then restores the
     * billboard blend state.
     *
     * @param stack  ItemStack to render — may be null (renders nothing if null)
     * @param x      Left pixel coordinate of the 16×16 slot
     * @param y      Top pixel coordinate of the 16×16 slot
     */
    public static void drawItem(Minecraft mc, ItemStack stack, int x, int y) {
        if (stack == null) return;

        // RenderItem needs standard GUI lighting; temporarily enable it.
        GlStateManager.disableLighting();
        RenderHelper.enableStandardItemLighting();
        GlStateManager.enableRescaleNormal();
        GlStateManager.colorMask(true, true, true, false);

        try {
            mc.getRenderItem().renderItemAndEffectIntoGUI(stack, x, y);
        } catch (Exception ignored) {}

        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();

        // Restore billboard blend state
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
                GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /**
     * Draws a centred string at pixel position (centreX, y) using the MC font.
     *
     * @param centreX  X-centre of the string in billboard pixel coordinates
     * @param y        Top-Y of the string in billboard pixel coordinates
     * @param argb     Text colour (0xAARRGGBB)
     */
    public static void drawCentredString(Minecraft mc, String text, int centreX, int y, int argb) {
        int lx = centreX - mc.fontRendererObj.getStringWidth(text) / 2;
        mc.fontRendererObj.drawStringWithShadow(text, lx, y, argb);
    }

    /**
     * Draws a left-aligned string.
     *
     * @param x    Left-X in billboard pixel coordinates
     * @param y    Top-Y
     * @param argb Text colour (0xAARRGGBB)
     */
    public static void drawString(Minecraft mc, String text, int x, int y, int argb) {
        mc.fontRendererObj.drawStringWithShadow(text, x, y, argb);
    }

    /**
     * Draws a left-aligned string scaled down by {@code scale}.
     * Uses push/translate/scale/pop so the surrounding matrix is not affected.
     *
     * @param bx   Billboard X of the top-left corner (before scaling)
     * @param by   Billboard Y of the top-left corner (before scaling)
     */
    public static void drawScaledString(Minecraft mc, String text,
                                        int bx, int by, int argb, float scale) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(bx, by, 0f);
        GlStateManager.scale(scale, scale, 1f);
        mc.fontRendererObj.drawStringWithShadow(text, 0, 0, argb);
        GlStateManager.popMatrix();
    }

    /**
     * Draws a horizontally centred string at the given scale.
     *
     * @param centreX Billboard X of the horizontal centre
     * @param by      Billboard Y of the top of the text
     */
    public static void drawScaledCentredString(Minecraft mc, String text,
                                               int centreX, int by, int argb, float scale) {
        int scaledHalfW = (int) (mc.fontRendererObj.getStringWidth(text) * scale / 2f);
        drawScaledString(mc, text, centreX - scaledHalfW, by, argb, scale);
    }

    /**
     * Draws a hollow rectangle outline using GL_LINE_LOOP.
     * Temporarily disables texture and lighting so the colour is applied cleanly.
     *
     * @param lineWidth OpenGL line width in pixels
     * @param argb      Border colour (0xAARRGGBB)
     */
    public static void drawBorderRect(int x0, int y0, int x1, int y1,
                                      int argb, float lineWidth) {
        float a = ((argb >> 24) & 0xFF) / 255f;
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >>  8) & 0xFF) / 255f;
        float b = ( argb        & 0xFF) / 255f;

        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
        GL11.glLineWidth(lineWidth);

        GL11.glBegin(GL11.GL_LINE_LOOP);
        GL11.glColor4f(r, g, b, a);
        GL11.glVertex2f(x0, y0);
        GL11.glVertex2f(x1, y0);
        GL11.glVertex2f(x1, y1);
        GL11.glVertex2f(x0, y1);
        GL11.glEnd();

        GL11.glLineWidth(1f);
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /**
     * Variant of beginBillboard that places the pivot at the entity's
     * nameplate height (top of bounding box + 0.5 blocks) with NO forward
     * offset so the panel floats directly above the head.  Callers then use
     * a positive {@code px} in pixel-space to shift the panel to the right of
     * the nameplate in camera-right direction.
     *
     * @param entityHeight entity.height (bounding-box height)
     */
    public static void beginBillboardRight(double ex, double ey, double ez,
                                           float entityHeight,
                                           RenderManager rm, float scale) {
        final float f = PIXEL_SCALE * scale;
        // Nameplate reference height — same as vanilla /name/ rendering
        final double pivotY = ey + entityHeight + 0.5;

        GlStateManager.pushMatrix();
        GlStateManager.translate(ex, pivotY, ez);

        GL11.glNormal3f(0f, 1f, 0f);
        GlStateManager.rotate(-rm.playerViewY, 0f, 1f, 0f);
        GlStateManager.rotate( rm.playerViewX, 1f, 0f, 0f);

        // +X = camera-right, -Y = screen-down, +Z = toward viewer
        GlStateManager.scale(f, -f, f);

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
                GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.depthMask(false);
    }

    /**
     * Renders an ItemStack icon CENTRED at pixel coordinate ({@code cx},{@code cy})
     * at {@code iconScale} times standard 16×16 size.
     *
     * <p>Examples:
     * <ul>
     *   <li>iconScale=1.0 → 16×16 px slot (same as {@link #drawItem})
     *   <li>iconScale=1.5 → 24×24 px slot
     *   <li>iconScale=2.0 → 32×32 px slot
     * </ul>
     *
     * @param cx      Centre X in billboard pixel coordinates
     * @param cy      Centre Y in billboard pixel coordinates
     * @param iconScale Size multiplier (1.0 = standard 16px)
     */
    public static void drawItemScaled(Minecraft mc, ItemStack stack,
                                      int cx, int cy, float iconScale) {
        if (stack == null) return;
        int half = (int)(8f * iconScale);   // half of (16 * iconScale)

        GlStateManager.pushMatrix();
        GlStateManager.translate(cx - half, cy - half, 0f);
        GlStateManager.scale(iconScale, iconScale, 1f);

        GlStateManager.disableLighting();
        RenderHelper.enableStandardItemLighting();
        GlStateManager.enableRescaleNormal();
        GlStateManager.colorMask(true, true, true, false);
        try {
            mc.getRenderItem().renderItemAndEffectIntoGUI(stack, 0, 0);
        } catch (Exception ignored) {}
        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
                GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }
}
