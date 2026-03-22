package me.ethan.sceclient.features.tacticalkill.animation;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Parses Bedrock animation JSON files (format_version 1.8.0) into AnimationData objects.
 * 
 * Bedrock animation format structure:
 * {
 *   "format_version": "1.8.0",
 *   "animations": {
 *     "animation_name": {
 *       "loop": false,
 *       "animation_length": 3.0,
 *       "bones": {
 *         "bone_name": {
 *           "rotation": {
 *             "0.0": [x, y, z],
 *             "1.0": [x, y, z]
 *           },
 *           "position": {
 *             "0.0": [x, y, z],
 *             "1.0": [x, y, z]
 *           }
 *         }
 *       }
 *     }
 *   }
 * }
 */
public class AnimationParser {
    
    private static final Gson GSON = new Gson();
    
    /**
     * Parses a Bedrock animation JSON file from the resource location.
     * 
     * @param resourceLocation The resource location (e.g., "sceclient:animations/tactical_kill.animation.json")
     * @return AnimationData object containing all parsed keyframes
     * @throws Exception if parsing fails
     */
    public static AnimationData parseAnimation(ResourceLocation resourceLocation) throws Exception {
        InputStream inputStream = Minecraft.getMinecraft().getResourceManager().getResource(resourceLocation).getInputStream();
        
        try (InputStreamReader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8)) {
            JsonObject root = GSON.fromJson(reader, JsonObject.class);
            return parseFromJson(root);
        }
    }
    
    /**
     * Parses animation data from a JSON object.
     * 
     * @param root The root JSON object
     * @return AnimationData object
     */
    public static AnimationData parseFromJson(JsonObject root) {
        JsonObject animations = root.getAsJsonObject("animations");
        if (animations == null || animations.entrySet().isEmpty()) {
            throw new IllegalArgumentException("Animation file missing 'animations' object");
        }
        
        // Get the first (and usually only) animation
        Map.Entry<String, JsonElement> firstAnim = animations.entrySet().iterator().next();
        String animName = firstAnim.getKey();
        JsonObject animData = firstAnim.getValue().getAsJsonObject();
        
        // Parse animation properties
        boolean loop = false;
        if (animData.has("loop")) {
            JsonElement loopElem = animData.get("loop");
            if (loopElem.isJsonPrimitive()) {
                loop = loopElem.getAsBoolean();
            }
        }
        
        float length = 1.0f;
        if (animData.has("animation_length")) {
            length = animData.get("animation_length").getAsFloat();
        }
        
        AnimationData result = new AnimationData(animName, length, loop);
        
        // Parse bone animations
        if (animData.has("bones")) {
            JsonObject bones = animData.getAsJsonObject("bones");
            for (Map.Entry<String, JsonElement> boneEntry : bones.entrySet()) {
                String boneName = boneEntry.getKey();
                JsonObject boneData = boneEntry.getValue().getAsJsonObject();
                
                BoneAnimation boneAnim = parseBoneAnimation(boneData);
                result.addBoneAnimation(boneName, boneAnim);
            }
        }
        
        return result;
    }
    
    /**
     * Parses bone-specific animation data (rotation and position keyframes).
     * 
     * @param boneData JSON object containing bone animation data
     * @return BoneAnimation with parsed keyframes
     */
    private static BoneAnimation parseBoneAnimation(JsonObject boneData) {
        BoneAnimation boneAnim = new BoneAnimation();
        
        // Parse rotation keyframes
        if (boneData.has("rotation")) {
            JsonElement rotationElem = boneData.get("rotation");
            if (rotationElem.isJsonObject()) {
                for (Map.Entry<String, JsonElement> frameEntry : rotationElem.getAsJsonObject().entrySet()) {
                    float time = Float.parseFloat(frameEntry.getKey());
                    float[] vals = parseVector3(frameEntry.getValue());
                    boneAnim.addRotationKeyframe(time, vals[0], vals[1], vals[2]);
                }
            } else if (rotationElem.isJsonArray()) {
                float[] vals = parseVector3(rotationElem);
                boneAnim.addRotationKeyframe(0.0f, vals[0], vals[1], vals[2]);
            }
        }
        
        // Parse position keyframes
        if (boneData.has("position")) {
            JsonElement positionElem = boneData.get("position");
            if (positionElem.isJsonObject()) {
                for (Map.Entry<String, JsonElement> frameEntry : positionElem.getAsJsonObject().entrySet()) {
                    float time = Float.parseFloat(frameEntry.getKey());
                    float[] vals = parseVector3(frameEntry.getValue());
                    boneAnim.addPositionKeyframe(time, vals[0], vals[1], vals[2]);
                }
            } else if (positionElem.isJsonArray()) {
                float[] vals = parseVector3(positionElem);
                boneAnim.addPositionKeyframe(0.0f, vals[0], vals[1], vals[2]);
            }
        }
        
        return boneAnim;
    }
    
    /**
     * Parses a 3D vector from JSON (array of 3 numbers).
     * Handles both JsonArray format [x, y, z] and Lerp array format.
     * 
     * @param elem The JSON element to parse
     * @return float array [x, y, z]
     */
    private static float[] parseVector3(JsonElement elem) {
        if (elem.isJsonArray()) {
            JsonArray arr = elem.getAsJsonArray();
            if (arr.size() >= 3) {
                return new float[] {
                    arr.get(0).getAsFloat(),
                    arr.get(1).getAsFloat(),
                    arr.get(2).getAsFloat()
                };
            }
        } else if (elem.isJsonObject()) {
            JsonObject obj = elem.getAsJsonObject();
            JsonArray arr = null;
            
            if (obj.has("post") && obj.get("post").isJsonArray()) {
                arr = obj.getAsJsonArray("post");
            } else if (obj.has("pre") && obj.get("pre").isJsonArray()) {
                arr = obj.getAsJsonArray("pre");
            } else if (obj.has("vector") && obj.get("vector").isJsonArray()) {
                arr = obj.getAsJsonArray("vector");
            }
            
            if (arr != null && arr.size() >= 3) {
                return new float[] {
                    arr.get(0).getAsFloat(),
                    arr.get(1).getAsFloat(),
                    arr.get(2).getAsFloat()
                };
            }
        }
        
        // Fallback: return zero vector if parsing fails
        return new float[] { 0.0f, 0.0f, 0.0f };
    }
    
    /**
     * Converts degrees to radians.
     * Formula: radians = degrees * (π / 180)
     * 
     * @param degrees Angle in degrees
     * @return Angle in radians
     */
    public static float degreesToRadians(float degrees) {
        return degrees * (float) (Math.PI / 180.0);
    }
}
