package me.ethan.sceclient.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.world.storage.WorldInfo;
import net.minecraft.world.WorldSettings;
import net.minecraft.profiler.Profiler;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.EnumDifficulty;

/**
 * Simple holder to share a world instance between mixins without blowing
 * up mixin visibility rules.  Public static field is allowed in a normal class.
 */
public final class MenuWorldHolder {
    public static WorldClient world;
    public static final WorldClient dummy;

    static {
        // build a minimal dummy world that can safely be passed to renderers.
        WorldClient dw = null;
        try {
            WorldSettings ws = new WorldSettings(0L,
                    WorldSettings.GameType.SURVIVAL, true, false, WorldType.DEFAULT);
            EnumDifficulty diff = EnumDifficulty.PEACEFUL;
            Profiler profiler = new Profiler();
            dw = new WorldClient(null, ws, 0, diff, profiler);
            log("dummy world constructed successfully");
        } catch (Throwable t) {
            log("failed to construct dummy world: " + t);
            // if creation fails, leave dummy null and fall back to texture-only
        }
        dummy = dw;
    }

    private static void log(String msg) {
        try {
            java.nio.file.Files.write(java.nio.file.Paths.get("avatar_debug.txt"), (msg + "\n").getBytes(),
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (Exception ignored) {}
    }}
