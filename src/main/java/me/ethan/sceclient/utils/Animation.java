package me.ethan.sceclient.utils;

/**
 * A utility class to manage smooth animations using Exponential Ease-Out interpolation.
 * Optimized for Minecraft render loops where Delta Time is available.
 * 
 * @author Antigravity
 */
public class Animation {
    
    private float current;
    private float target;
    private float speed;

    /**
     * @param initialValue Starting value of the animation.
     * @param speed Speed of the animation (higher = faster).
     */
    public Animation(float initialValue, float speed) {
        this.current = initialValue;
        this.target = initialValue;
        this.speed = speed;
    }

    /**
     * Updates the current value towards the target based on delta time.
     * 
     * @param deltaTime The time elapsed since the last frame (usually 1.0 / FPS).
     */
    public void update(float deltaTime) {
        if (current == target) return;

        // Exponential Ease-Out formula: current = current + (target - current) * factor
        // Factor is adjusted by speed and delta time to remain frame-rate independent.
        float diff = target - current;
        float factor = (float) (1.0 - Math.pow(1.0 - speed, deltaTime * 60.0));
        
        // Clamp the factor to ensure we don't overshoot or behave weirdly at low FPS
        if (factor > 1.0f) factor = 1.0f;
        if (factor < 0.0f) factor = 0.0f;

        current += diff * factor;

        // Snapping to target if the difference is negligible
        if (Math.abs(target - current) < 0.001f) {
            current = target;
        }
    }

    /**
     * Static helper for smooth interpolation outside of an instance.
     */
    public static float interpolate(float current, float target, float speed, float deltaTime) {
        float diff = target - current;
        float factor = (float) (1.0 - Math.pow(1.0 - speed, deltaTime * 60.0));
        
        if (factor > 1.0f) factor = 1.0f;
        if (factor < 0.0f) factor = 0.0f;
        
        float result = current + diff * factor;
        if (Math.abs(target - result) < 0.001f) return target;
        
        return result;
    }

    public float getValue() {
        return current;
    }

    public void setTarget(float target) {
        this.target = target;
    }

    public float getTarget() {
        return target;
    }

    public float getSpeed() {
        return speed;
    }

    public void setSpeed(float speed) {
        this.speed = speed;
    }

    public void forceValue(float value) {
        this.current = value;
        this.target = value;
    }
}
