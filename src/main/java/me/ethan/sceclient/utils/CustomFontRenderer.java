package me.ethan.sceclient.utils;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

import java.io.*;
import org.lwjgl.*;
import org.lwjgl.opengl.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.*;
import java.util.*;

public class CustomFontRenderer
{
    private final int[] colorCodes;
    protected CharData[] charData = new CharData[8192];
    protected Font font;
    protected boolean antiAlias;
    protected boolean fractionalMetrics;
    protected DynamicTexture tex;
    protected int texID;
    private int textureSize = 1024;
    
    // Scaling factors for high-res rendering
    private float drawScale = 1.0f;
    private float fontHeight = -1;
    private int fontPixelHeight = 0;
    public final int FONT_HEIGHT = 9; // Default fallback
    
    public CustomFontRenderer(final String fontName, final float fontSize) {
        this.colorCodes = new int[32];
        
        // 2. High-Res Generation: Load font at massive size (32px) for smoothness
        // 32px is large enough for good anti-aliasing but small enough to fit all 8192 Unicode chars in a 4096x4096 texture!
        float highResSize = 32.0f;
        this.drawScale = fontSize / highResSize;
        
        Font tempFont;
        try {
            tempFont = getFontByName(fontName).deriveFont(highResSize);
        }
        catch (Exception e) {
            tempFont = new Font("Arial", Font.PLAIN, (int) highResSize);
        }
        
        this.font = tempFont;
        this.antiAlias = true;
        this.fractionalMetrics = true;
        
        this.tex = setupTexture(this.font, this.antiAlias, this.fractionalMetrics, this.charData);
        this.setupColorCodes();
    }
    
    public CustomFontRenderer(final Font font) {
        this(font.getFontName(), font.getSize());
    }
    
    public CustomFontRenderer(final String fontName, final int fontType, final int size) {
        this(fontName, (float) size);
    }
    
    private Font getFontByName(final String name) throws IOException, FontFormatException {
        // try to load a font file directly matching the name
        String[] extensions = {".otf", ".ttf"};
        for (String ext : extensions) {
            try {
                return this.getFontFromInput("/assets/minecraft/sceclient/fonts/" + name + ext);
            } catch (Exception ignored) {}
        }

        // try with hyphens instead of spaces
        String hyphenated = name.replace(" ", "-");
        for (String ext : extensions) {
            try {
                return this.getFontFromInput("/assets/minecraft/sceclient/fonts/" + hyphenated + ext);
            } catch (Exception ignored) {}
        }

        // legacy support for Roboto
        if (name.equalsIgnoreCase("roboto hairline") || name.equalsIgnoreCase("roboto light")) {
            return this.getFontFromInput("/assets/minecraft/sceclient/fonts/Roboto-Light.ttf");
        }
        if (name.equalsIgnoreCase("roboto black")) {
            return this.getFontFromInput("/assets/minecraft/sceclient/fonts/Roboto-Black.ttf");
        }
        if (name.equalsIgnoreCase("roboto bold")) {
            return this.getFontFromInput("/assets/minecraft/sceclient/fonts/Roboto-Bold.ttf");
        }
        if (name.equalsIgnoreCase("roboto-regular") || name.equalsIgnoreCase("roboto regular") || name.equalsIgnoreCase("roboto")) {
            return this.getFontFromInput("/assets/minecraft/sceclient/fonts/Roboto-Regular.ttf");
        }
        // default
        return this.getFontFromInput("/assets/minecraft/sceclient/fonts/Roboto-Regular.ttf");
    }
    
    private Font getFontFromInput(final String path) throws IOException, FontFormatException {
        File extracted = me.ethan.sceclient.Client.getFileFromResource(path);
        if (extracted != null && extracted.exists()) {
            return Font.createFont(Font.TRUETYPE_FONT, extracted);
        }
        
        // Fallback to stream if extraction fails (though extraction is preferred for robustness)
        InputStream is = CustomFontRenderer.class.getResourceAsStream(path);
        if (is == null) return new Font("Arial", Font.PLAIN, 64);
        return Font.createFont(Font.TRUETYPE_FONT, is);
    }

    protected DynamicTexture setupTexture(Font font, boolean antiAlias, boolean fractionalMetrics, CharData[] chars) {
        BufferedImage img = generateFontImage(font, antiAlias, fractionalMetrics, chars);
        try {
            DynamicTexture tex = new DynamicTexture(img);
            this.texID = tex.getGlTextureId();
            
            // 3. OpenGL Filtering: Ensure GL_LINEAR for smooth scaling
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.texID);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            
            return tex;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    protected BufferedImage generateFontImage(Font font, boolean antiAlias, boolean fractionalMetrics, CharData[] chars) {
        // Use 4096 to safely hold all 8192 characters at 32px size without vertical UV overflow.
        this.textureSize = 4096;
        BufferedImage bufferedImage = new BufferedImage(this.textureSize, this.textureSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = (Graphics2D) bufferedImage.getGraphics();
        
        g.setFont(font);
        g.setColor(new Color(255, 255, 255, 0));
        g.fillRect(0, 0, this.textureSize, this.textureSize);
        g.setColor(Color.WHITE);
        
        // 1. Aggressive Anti-Aliasing
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, fractionalMetrics ? RenderingHints.VALUE_FRACTIONALMETRICS_ON : RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, antiAlias ? RenderingHints.VALUE_TEXT_ANTIALIAS_ON : RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, antiAlias ? RenderingHints.VALUE_ANTIALIAS_ON : RenderingHints.VALUE_ANTIALIAS_OFF);

        FontMetrics fontMetrics = g.getFontMetrics();
        int charHeight = 0;
        int positionX = 0;
        int positionY = 0;

        for (int i = 0; i < chars.length; i++) {
            char ch = (char) i;
            if (!font.canDisplay(ch) && i > 255) continue; // Optimization: skip empty glyphs but keep basic ASCII

            CharData charData = new CharData();
            Rectangle2D dimensions = fontMetrics.getStringBounds(String.valueOf(ch), g);
            
            charData.width = (float) dimensions.getWidth() + 8; // Padding
            charData.height = (float) dimensions.getHeight();
            
            if (positionX + charData.width >= this.textureSize) {
                positionX = 0;
                positionY += charHeight;
                charHeight = 0;
            }
            
            if (charData.height > charHeight) {
                charHeight = (int) charData.height;
            }
            
            charData.storedX = positionX;
            charData.storedY = positionY;
            
            if (charData.height > this.fontPixelHeight) {
                this.fontPixelHeight = (int) charData.height;
            }
            
            chars[i] = charData;
            g.drawString(String.valueOf(ch), positionX + 2, positionY + fontMetrics.getAscent());
            positionX += charData.width;
        }
        
        // Calculate effective height for external use
        this.fontHeight = this.fontPixelHeight * this.drawScale;
        
        return bufferedImage;
    }
    
    public void drawStringScaled(final String text, final int givenX, final int givenY, final int color, final double givenScale) {
        GL11.glPushMatrix();
        GL11.glTranslated((double)givenX, (double)givenY, 0.0);
        GL11.glScaled(givenScale, givenScale, givenScale);
        this.drawString(text, 0, 0, color);
        GL11.glPopMatrix();
    }
    
    public void drawStringScaled(final String text, final float givenX, final float givenY, final int color, final double givenScale) {
        GL11.glPushMatrix();
        GL11.glTranslated((double)givenX, (double)givenY, 0.0);
        GL11.glScaled(givenScale, givenScale, givenScale);
        this.drawString(text, 0, 0, color);
        GL11.glPopMatrix();
    }
    
    public int drawString(final String text, final int x, final int y, final int color) {
        return this.drawString(text, x, (float)y, color);
    }
    
    public int drawString(final String text, float x, float y, int color) {
        if (text == null) {
            return 0;
        }

        if ((color & 0xFC000000) == 0) {
            color |= 0xFF000000;
        }

        int drawColor = color;
        
        // Ensure white base color before drawing to prevent leftover tinting
        GlStateManager.color(1f, 1f, 1f, 1f);
        
        // 4. Draw Method: Scale down the massive texture
        // Ensure the starting color is exactly what the caller requested
        drawColor = color;

        GlStateManager.pushMatrix();
        GlStateManager.scale(this.drawScale, this.drawScale, 1.0f);
        
        // Adjust coordinates to local high-res space
        x /= this.drawScale;
        y /= this.drawScale;
        float startX = x;

        float alphaVal = (drawColor >> 24 & 0xFF) / 255.0f;
        // Reverting alpha-boost: User reports it makes non-text UI elements solid (opaque) and ugly.
        // Standard transparency must be maintained for a premium feel.
        // if (alphaVal < 0.5f && alphaVal > 0.0f) alphaVal = Math.min(1.0f, alphaVal * 4.5f);

        GlStateManager.color((drawColor >> 16 & 0xFF) / 255.0f, (drawColor >> 8 & 0xFF) / 255.0f, (drawColor & 0xFF) / 255.0f, alphaVal);
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(this.texID);
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(770, 771);
        
        // Character style state
        boolean bold = false;
        boolean italic = false;
        boolean underline = false;
        boolean strikethrough = false;
        
        // Clean character edges and preserve faint/translucent scoreboard colors
        GlStateManager.enableAlpha();
        // GL_ALWAYS (519) ensures we keep every single anti-aliased pixel for the custom font
        GlStateManager.alphaFunc(519, 0.0f);
        
        // Temporarily disable depth to ensure text is always on top of the UI part it belongs to.
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        
        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00A7' && i + 1 < text.length()) {
                int colorIndex = "0123456789abcdefklmnor".indexOf(text.toLowerCase().charAt(i + 1));
                if (colorIndex != -1) {
                    if (colorIndex < 16) {
                        bold = false; italic = false; underline = false; strikethrough = false;
                        GL11.glEnd();
                        int colorCode = this.colorCodes[colorIndex];
                        GlStateManager.color((colorCode >> 16 & 0xFF) / 255.0f, (colorCode >> 8 & 0xFF) / 255.0f, (colorCode & 0xFF) / 255.0f, alphaVal);
                        GL11.glBegin(GL11.GL_TRIANGLES);
                    } else if (colorIndex == 17) { bold = true;
                    } else if (colorIndex == 18) { strikethrough = true;
                    } else if (colorIndex == 19) { underline = true;
                    } else if (colorIndex == 20) { italic = true;
                    } else if (colorIndex == 21) { 
                        bold = false; italic = false; underline = false; strikethrough = false;
                        GL11.glEnd();
                        GlStateManager.color((drawColor >> 16 & 0xFF) / 255.0f, (drawColor >> 8 & 0xFF) / 255.0f, (drawColor & 0xFF) / 255.0f, alphaVal);
                        GL11.glBegin(GL11.GL_TRIANGLES);
                    }
                }
                i++;
            } else if (c < charData.length && c >= 0 && charData[c] != null) {
                if (italic) {
                    GL11.glEnd();
                    GlStateManager.pushMatrix();
                    // Manual skew matrix for italics: [1, 0.25, 0, 0,  0, 1, 0, 0,  ...]
                    java.nio.FloatBuffer skew = BufferUtils.createFloatBuffer(16).put(new float[]{
                        1, 0, 0, 0, 
                        0.25f, 1, 0, 0, 
                        0, 0, 1, 0, 
                        0, 0, 0, 1
                    });
                    skew.flip();
                    GL11.glMultMatrix(skew);
                    GL11.glBegin(GL11.GL_TRIANGLES);
                }
                
                drawChar(charData, c, x, y);
                if (bold) {
                    // Bold effect: Render again with 0.75f offset (scaled)
                    drawChar(charData, c, x + 0.75f, y);
                }
                
                if (strikethrough) {
                    GL11.glEnd();
                    GlStateManager.disableTexture2D();
                    GL11.glBegin(GL11.GL_LINES);
                    GL11.glVertex2f(x, y + charData[c].height / 2.0f);
                    GL11.glVertex2f(x + charData[c].width - 8, y + charData[c].height / 2.0f);
                    GL11.glEnd();
                    GlStateManager.enableTexture2D();
                    GL11.glBegin(GL11.GL_TRIANGLES);
                }
                
                if (underline) {
                    GL11.glEnd();
                    GlStateManager.disableTexture2D();
                    GL11.glBegin(GL11.GL_LINES);
                    GL11.glVertex2f(x, y + charData[c].height - 1.0f);
                    GL11.glVertex2f(x + charData[c].width - 8, y + charData[c].height - 1.0f);
                    GL11.glEnd();
                    GlStateManager.enableTexture2D();
                    GL11.glBegin(GL11.GL_TRIANGLES);
                }
                
                if (italic) {
                    GL11.glEnd();
                    GlStateManager.popMatrix();
                    GL11.glBegin(GL11.GL_TRIANGLES);
                }
                
                x += charData[c].width - 8;
            }
        }
        GL11.glEnd();
        
        // Restore GL states for sub-sequent 3D rendering (like Profile skins and Inventory items)
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        // Restore Minecraft vanilla alpha testing threshold (GL_GREATER 0.1)
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1f);
        
        GlStateManager.popMatrix();
        // Reset color to pure white so next UI elements don't inherit text tint
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        return (int) ((x - startX) * this.drawScale);
    }

    public void drawChar(CharData[] chars, char c, float x, float y) throws ArrayIndexOutOfBoundsException {
        try {
            drawQuad(x, y, chars[c].width, chars[c].height, chars[c].storedX, chars[c].storedY, chars[c].width, chars[c].height);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    public int drawStringWithShadow(final String text, final float x, final float y, final int color) {
        // Shadow alpha should be subtle for high-res fonts
        int alpha = (color >> 24 & 0xFF);
        // Using a smaller offset (0.6f instead of 1.0f) to prevent ghosting on high-res displays
        int shadowColor = (color & 0xFCFCFC) >> 2 | (alpha / 2 << 24);
        this.drawString(text, x + 0.6f, y + 0.6f, shadowColor);
        return this.drawString(text, x, y, color);
    }
    
    public void drawCenteredString(final String text, final float x, final float y, final int color) {
        this.drawString(text, x - ((int)this.getWidth(text) >> 1), y, color);
    }
    
    public void drawCenteredTextScaled(final String text, final int givenX, final int givenY, final int color, final double givenScale) {
        GL11.glPushMatrix();
        GL11.glTranslated((double)givenX, (double)givenY, 0.0);
        GL11.glScaled(givenScale, givenScale, givenScale);
        this.drawCenteredString(text, 0.0f, 0.0f, color);
        GL11.glPopMatrix();
    }
    
    public void drawCenteredStringWithShadow(final String text, final float x, final float y, final int color) {
        this.drawCenteredString(StringUtils.stripControlCodes(text), x + 0.5f, y + 0.5f, color);
        this.drawCenteredString(text, x, y, color);
    }
    
    public float getWidth(final String text) {
        if (text == null) return 0;
        float width = 0;
        char[] chars = text.toCharArray();
        for (int i = 0; i < chars.length; i++) {
            char c = chars[i];
            if (c == '\u00A7' && i + 1 < chars.length) {
                i++; // Skip formatting code
                continue;
            }
            if (c < charData.length && c >= 0 && charData[c] != null) {
                width += charData[c].width - 8;
            }
        }
        return width * this.drawScale;
    }
    
    public float getCharWidth(final char c) {
        return (charData[c].width - 8) * this.drawScale;
    }
    
    public float getHeight(final String s) {
        return this.fontHeight;
    }
    
    public Font getFont() {
        return this.font;
    }
    
    public void drawSplitString(final ArrayList<String> lines, final int x, final int y, final int color) {
        this.drawString(String.join("\n\r", lines), x, y, color);
    }
    
    public List<String> splitString(final String text, final int wrapWidth) {
        final List<String> lines = new ArrayList<String>();
        final String[] splitText = text.split(" ");
        StringBuilder currentString = new StringBuilder();
        for (final String word : splitText) {
            final String potential = (Object)currentString + " " + word;
            if (this.getWidth(potential) >= wrapWidth) {
                lines.add(currentString.toString());
                currentString = new StringBuilder();
            }
            currentString.append(word).append(" ");
        }
        lines.add(currentString.toString());
        return lines;
    }
    
    public String trimStringToWidth(final String text, final int width) {
        return this.trimStringToWidth(text, width, false);
    }
    
    public String trimStringToWidth(final String text, final int width, final boolean reverse) {
        final StringBuilder stringbuilder = new StringBuilder();
        int i = 0;
        final int j = reverse ? (text.length() - 1) : 0;
        final int k = reverse ? -1 : 1;
        boolean flag = false;
        boolean flag2 = false;
        for (int l = j; l >= 0 && l < text.length() && i < width; l += k) {
            final char c0 = text.charAt(l);
            final float i2 = this.getCharWidth(c0);
            if (flag) {
                flag = false;
                if (c0 != 'l' && c0 != 'L') {
                    if (c0 == 'r' || c0 == 'R') {
                        flag2 = false;
                    }
                }
                else {
                    flag2 = true;
                }
            }
            else if (i2 < 0.0f) {
                flag = true;
            }
            else {
                i += (int)i2;
                if (flag2) {
                    ++i;
                }
            }
            if (i > width) {
                break;
            }
            if (reverse) {
                stringbuilder.insert(0, c0);
            }
            else {
                stringbuilder.append(c0);
            }
        }
        return stringbuilder.toString();
    }
    
    protected void drawQuad(float x, float y, float width, float height, float srcX, float srcY, float srcWidth, float srcHeight) {
        float renderSRCX = srcX / (float)this.textureSize;
        float renderSRCY = srcY / (float)this.textureSize;
        float renderSRCWidth = srcWidth / (float)this.textureSize;
        float renderSRCHeight = srcHeight / (float)this.textureSize;
        
        GL11.glTexCoord2f(renderSRCX + renderSRCWidth, renderSRCY);
        GL11.glVertex2d(x + width, y);
        GL11.glTexCoord2f(renderSRCX, renderSRCY);
        GL11.glVertex2d(x, y);
        GL11.glTexCoord2f(renderSRCX, renderSRCY + renderSRCHeight);
        GL11.glVertex2d(x, y + height);
        GL11.glTexCoord2f(renderSRCX, renderSRCY + renderSRCHeight);
        GL11.glVertex2d(x, y + height);
        GL11.glTexCoord2f(renderSRCX + renderSRCWidth, renderSRCY + renderSRCHeight);
        GL11.glVertex2d(x + width, y + height);
        GL11.glTexCoord2f(renderSRCX + renderSRCWidth, renderSRCY);
        GL11.glVertex2d(x + width, y);
    }

    private void setupColorCodes() {
        for (int i = 0; i < 32; i++) {
            int no = (i >> 3 & 0x1) * 85;
            int red = (i >> 2 & 0x1) * 170 + no;
            int green = (i >> 1 & 0x1) * 170 + no;
            int blue = (i >> 0 & 0x1) * 170 + no;
            if (i == 6) red += 85;
            if (i >= 16) {
                red /= 4;
                green /= 4;
                blue /= 4;
            }
            this.colorCodes[i] = (red & 0xFF) << 16 | (green & 0xFF) << 8 | (blue & 0xFF);
        }
    }


    
    protected class CharData {
        public float width;
        public float height;
        public float storedX;
        public float storedY;
    }
}
