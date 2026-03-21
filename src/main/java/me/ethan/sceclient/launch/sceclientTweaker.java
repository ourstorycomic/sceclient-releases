package me.ethan.sceclient.launch;

import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.LaunchClassLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;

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
        // Must exclude Mixin packages from LaunchClassLoader BEFORE MixinBootstrap.init()
        // so that Mixin classes are loaded by AppClassLoader (parent) only.
        // Without this, LaunchClassLoader may load Mixin classes twice causing
        // ClassCastException / LinkageError in production (installed) environments.
        // classLoader.addClassLoaderExclusion("org.spongepowered.asm.");
        // classLoader.addClassLoaderExclusion("org.spongepowered.tools.");

        MixinBootstrap.init();
        Mixins.addConfiguration("mixins.sceclient.json");
        MixinEnvironment.getDefaultEnvironment().setSide(MixinEnvironment.Side.CLIENT);

        logger.info("Injecting SceClient Transformers...");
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