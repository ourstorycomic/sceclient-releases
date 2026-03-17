package me.ethan.sceclient.features.tacticalkill.animation;

import java.util.HashMap;
import java.util.Map;

/**
 * Container for all animation data parsed from the Bedrock animation JSON.
 * Maps bone names to their respective animation data.
 */
public class AnimationData {
    
    private final String name;
    private final float length;
    private final boolean loop;
    private final Map<String, BoneAnimation> boneAnimations;
    
    public AnimationData(String name, float length, boolean loop) {
        this.name = name;
        this.length = length;
        this.loop = loop;
        this.boneAnimations = new HashMap<>();
    }
    
    /**
     * Adds animation data for a specific bone.
     * 
     * @param boneName The name of the bone (e.g., "Head", "RightArm")
     * @param animation The BoneAnimation containing keyframes
     */
    public void addBoneAnimation(String boneName, BoneAnimation animation) {
        boneAnimations.put(boneName, animation);
    }
    
    /**
     * Gets the animation data for a specific bone.
     * 
     * @param boneName The bone name
     * @return BoneAnimation or null if not found
     */
    public BoneAnimation getBoneAnimation(String boneName) {
        return boneAnimations.get(boneName);
    }
    
    /**
     * Gets the interpolated rotation for a bone at the specified time.
     * 
     * @param boneName Name of the bone
     * @param time Current animation time
     * @param partialTicks Minecraft partial ticks for smooth interpolation
     * @return float array [x, y, z] or [0, 0, 0] if bone not found
     */
    public float[] getRotation(String boneName, float time, float partialTicks) {
        BoneAnimation anim = boneAnimations.get(boneName);
        if (anim == null || !anim.hasRotation()) {
            return new float[] { 0.0f, 0.0f, 0.0f };
        }
        return anim.getInterpolatedRotation(time, partialTicks);
    }
    
    /**
     * Gets the interpolated position for a bone at the specified time.
     * 
     * @param boneName Name of the bone
     * @param time Current animation time
     * @param partialTicks Minecraft partial ticks for smooth interpolation
     * @return float array [x, y, z] or [0, 0, 0] if bone not found
     */
    public float[] getPosition(String boneName, float time, float partialTicks) {
        BoneAnimation anim = boneAnimations.get(boneName);
        if (anim == null || !anim.hasPosition()) {
            return new float[] { 0.0f, 0.0f, 0.0f };
        }
        return anim.getInterpolatedPosition(time, partialTicks);
    }
    
    /**
     * Checks if this bone exists in the animation.
     */
    public boolean hasBone(String boneName) {
        return boneAnimations.containsKey(boneName);
    }
    
    public String getName() {
        return name;
    }
    
    public float getLength() {
        return length;
    }
    
    public boolean isLoop() {
        return loop;
    }
    
    public Map<String, BoneAnimation> getAllBoneAnimations() {
        return new HashMap<>(boneAnimations);
    }
}
