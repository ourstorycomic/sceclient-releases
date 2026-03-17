package me.ethan.sceclient.features.tacticalkill.animation;

import java.util.Map;
import java.util.TreeMap;

/**
 * Stores keyframe data for a single bone in the animation.
 * Uses TreeMap to store keyframes sorted by time for efficient lookup.
 * 
 * Bedrock format stores rotations in degrees, but we convert to radians
 * for direct use with ModelRenderer which expects radians.
 */
public class BoneAnimation {
    
    // TreeMap automatically sorts by key (time), allowing O(log n) lookup
    // Key: time in seconds, Value: rotation/position as float array [x, y, z]
    private final TreeMap<Float, float[]> rotationKeyframes = new TreeMap<>();
    private final TreeMap<Float, float[]> positionKeyframes = new TreeMap<>();
    
    /**
     * Adds a rotation keyframe.
     * 
     * @param time Time in seconds
     * @param x Rotation X in degrees (will be converted to radians)
     * @param y Rotation Y in degrees (will be converted to radians)
     * @param z Rotation Z in degrees (will be converted to radians)
     */
    public void addRotationKeyframe(float time, float x, float y, float z) {
        // Convert degrees to radians: radians = degrees * (π / 180)
        float degToRad = (float) (Math.PI / 180.0);
        rotationKeyframes.put(time, new float[] { x * degToRad, y * degToRad, z * degToRad });
    }
    
    /**
     * Adds a position keyframe.
     * 
     * @param time Time in seconds
     * @param x Position X offset
     * @param y Position Y offset
     * @param z Position Z offset
     */
    public void addPositionKeyframe(float time, float x, float y, float z) {
        positionKeyframes.put(time, new float[] { x, y, z });
    }
    
    /**
     * Gets the interpolated rotation at a specific time.
     * Uses linear interpolation (lerp) between the two nearest keyframes.
     * 
     * Math explanation:
     * Given two keyframes at t0 and t1 with values v0 and v1,
     * and current time t where t0 ≤ t ≤ t1:
     * 
     * progress = (t - t0) / (t1 - t0)  [normalized 0.0 to 1.0]
     * result = v0 + (v1 - v0) * progress  [linear interpolation]
     * 
     * @param time Current animation time in seconds
     * @param partialTicks Minecraft's partial tick for smooth interpolation between ticks
     * @return float array [x, y, z] rotation in radians
     */
    public float[] getInterpolatedRotation(float time, float partialTicks) {
        return interpolate(rotationKeyframes, time, partialTicks);
    }
    
    /**
     * Gets the interpolated position at a specific time.
     * Uses linear interpolation between the two nearest keyframes.
     * 
     * @param time Current animation time in seconds
     * @param partialTicks Minecraft's partial tick for smooth interpolation
     * @return float array [x, y, z] position offset
     */
    public float[] getInterpolatedPosition(float time, float partialTicks) {
        return interpolate(positionKeyframes, time, partialTicks);
    }
    
    /**
     * Core linear interpolation logic.
     * 
     * @param keyframes TreeMap of time -> float[] values
     * @param time Current time
     * @param partialTicks Partial tick for sub-tick precision (0.0 to 1.0)
     * @return Interpolated float array
     */
    private float[] interpolate(TreeMap<Float, float[]> keyframes, float time, float partialTicks) {
        if (keyframes.isEmpty()) {
            return new float[] { 0.0f, 0.0f, 0.0f };
        }
        
        // Apply partial ticks for smooth animation independent of server tick rate
        // This makes animation run at the actual FPS, not 20 TPS
        float adjustedTime = time + partialTicks / 20.0f;
        
        // Exact match with a keyframe
        float[] exact = keyframes.get(adjustedTime);
        if (exact != null) {
            return exact.clone();
        }
        
        // Get the floor and ceiling keyframes
        Map.Entry<Float, float[]> floorEntry = keyframes.floorEntry(adjustedTime);
        Map.Entry<Float, float[]> ceilingEntry = keyframes.ceilingEntry(adjustedTime);
        
        // Before first keyframe: return first keyframe
        if (floorEntry == null) {
            return ceilingEntry.getValue().clone();
        }
        
        // After last keyframe: return last keyframe
        if (ceilingEntry == null) {
            return floorEntry.getValue().clone();
        }
        
        // Between two keyframes: perform linear interpolation
        float t0 = floorEntry.getKey();
        float t1 = ceilingEntry.getKey();
        float[] v0 = floorEntry.getValue();
        float[] v1 = ceilingEntry.getValue();
        
        // Calculate progress ratio between 0.0 and 1.0
        // progress = 0.0 at t0, progress = 1.0 at t1
        float progress = (adjustedTime - t0) / (t1 - t0);
        
        // Clamp progress to [0, 1] to prevent extrapolation
        progress = Math.max(0.0f, Math.min(1.0f, progress));
        
        // Linear interpolation formula: result = start + (end - start) * progress
        return new float[] {
            v0[0] + (v1[0] - v0[0]) * progress,
            v0[1] + (v1[1] - v0[1]) * progress,
            v0[2] + (v1[2] - v0[2]) * progress
        };
    }
    
    /**
     * Checks if this bone has any rotation keyframes.
     */
    public boolean hasRotation() {
        return !rotationKeyframes.isEmpty();
    }
    
    /**
     * Checks if this bone has any position keyframes.
     */
    public boolean hasPosition() {
        return !positionKeyframes.isEmpty();
    }
}
