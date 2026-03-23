package me.ethan.sceclient.utils;

import org.lwjgl.opengl.GL11;
import java.awt.Color;

/**
 * Example class demonstrating how to use the Animation utility in a Minecraft button.
 */
public class AnimationExample {

    // 1. Initialise the animations
    // Hover animation: 0.0 (idle) to 1.0 (hovered)
    private final Animation hoverAnimation = new Animation(0.0f, 0.15f);
    
    // Scale animation: 1.0 (normal) to 1.05 (hovered)
    private final Animation scaleAnimation = new Animation(1.0f, 0.15f);

    /**
     * Mock drawButton function to demonstrate implementation.
     * 
     * @param x X coordinate
     * @param y Y coordinate
     * @param width Button width
     * @param height Button height
     * @param mouseX Mouse X
     * @param mouseY Mouse Y
     * @param deltaTime Provide from your render loop (e.g. 1.0 / Minecraft.getDebugFPS())
     */
    public void drawButton(int x, int y, int width, int height, int mouseX, int mouseY, float deltaTime) {
        // 2. Continuous hover check
        boolean hovered = mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;

        // 3. Update target values
        hoverAnimation.setTarget(hovered ? 1.0f : 0.0f);
        scaleAnimation.setTarget(hovered ? 1.05f : 1.0f);

        // 4. Update the smoothed values using Delta Time
        hoverAnimation.update(deltaTime);
        scaleAnimation.update(deltaTime);

        // 5. Apply the values for rendering
        float hoverVal = hoverAnimation.getValue();
        float scaleVal = scaleAnimation.getValue();

        // Calculate animated alpha (e.g., from 100 to 200 alpha)
        int alpha = (int) (100 + (100 * hoverVal));
        Color buttonColor = new Color(50, 50, 50, alpha); // Dark grey with animated alpha

        GL11.glPushMatrix();
        
        // Apply smooth scaling from the center of the button
        float centerX = x + width / 2.0f;
        float centerY = y + height / 2.0f;
        
        GL11.glTranslatef(centerX, centerY, 0);
        GL11.glScalef(scaleVal, scaleVal, 1.0f);
        GL11.glTranslatef(-centerX, -centerY, 0);

        // Render the button (Simplified pseudo-code for typical GL calls)
        renderRect(x, y, width, height, buttonColor.getRGB());
        
        // If hovered, maybe draw a glow/border
        if (hoverVal > 0.01f) {
            int glowAlpha = (int) (150 * hoverVal);
            Color glowColor = new Color(255, 255, 255, glowAlpha);
            renderOutline(x, y, width, height, glowColor.getRGB());
        }

        GL11.glPopMatrix();
    }

    // Helper methods (Pseudo-code)
    private void renderRect(int x, int y, int w, int h, int color) { /* Logic to draw a solid rectangle */ }
    private void renderOutline(int x, int y, int w, int h, int color) { /* Logic to draw a rectangle border */ }
}
