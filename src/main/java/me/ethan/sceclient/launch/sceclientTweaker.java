package me.ethan.sceclient.launch;

import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class sceclientTweaker implements ITweaker {

    public static final Logger logger = LogManager.getLogger("SceClient");
    private final List<String> args = new ArrayList<>();

    @Override
    public void acceptOptions(List<String> args, File gameDir, File assetsDir, String profile) {
        this.args.addAll(args);
        if (gameDir != null) {
            this.args.add("--gameDir");
            this.args.add(gameDir.getAbsolutePath());
        }
        if (assetsDir != null) {
            this.args.add("--assetsDir");
            this.args.add(assetsDir.getAbsolutePath());
        }
        if (profile != null) {
            this.args.add("--version");
            this.args.add(profile);
        }
    }

    @Override
    public void injectIntoClassLoader(LaunchClassLoader classLoader) {
        logger.info("Injecting SceClient Transformers...");

        // Standard Mixin initialization via reflection.
        // We do NOT use addClassLoaderExclusion here because Mixin needs to be reachable
        // via LaunchClassLoader if it's not present on the system classpath (common in launchers).

        try {
            // Use reflection to initialize Mixin to prevent NoClassDefFoundError during Tweaker class loading.
            // This is safer on launchers that split classpaths like TLauncher.
            Class<?> bootstrapClass = Class.forName("org.spongepowered.asm.launch.MixinBootstrap", true, Launch.classLoader);
            bootstrapClass.getDeclaredMethod("init").invoke(null);

            Class<?> mixinsClass = Class.forName("org.spongepowered.asm.mixin.Mixins", true, Launch.classLoader);
            mixinsClass.getDeclaredMethod("addConfiguration", String.class).invoke(null, "mixins.sceclient.json");

            Class<?> envClass = Class.forName("org.spongepowered.asm.mixin.MixinEnvironment", true, Launch.classLoader);
            Object env = envClass.getDeclaredMethod("getDefaultEnvironment").invoke(null);
            Class<?> sideClass = Class.forName("org.spongepowered.asm.mixin.MixinEnvironment$Side", true, Launch.classLoader);
            Object sideClient = sideClass.getDeclaredMethod("valueOf", String.class).invoke(null, "CLIENT");
            envClass.getDeclaredMethod("setSide", sideClass).invoke(env, sideClient);
        } catch (Exception e) {
            logger.error("Failed to initialize Mixin via reflection!", e);
        }
        // OptiFine transformer MUST be registered first so it runs before other
        // transformers and ensures our patched net.minecraft.* classes are loaded
        // in place of the vanilla versions from the Minecraft jar.
        classLoader.registerTransformer("me.ethan.sceclient.asm.OptiFineClassTransformer");
        classLoader.registerTransformer("me.ethan.sceclient.asm.AccessTransformer");
        classLoader.registerTransformer("me.ethan.sceclient.asm.CameraTransformer");

        // Exclude javax.vecmath from transformation so matrix math works correctly
        classLoader.addTransformerExclusion("javax.vecmath.");
        logger.info("OptiFine integration active");
    }

    @Override
    public String getLaunchTarget() {
        return "net.minecraft.client.main.Main";
    }

    @Override
    public String[] getLaunchArguments() {
        return this.args.toArray(new String[0]);
    }
}