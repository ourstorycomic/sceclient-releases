package me.ethan.sceclient.asm;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Forces OptiFine-patched net.minecraft.* classes (compiled into this jar /
 * build output dir) to be used instead of the vanilla versions from the
 * Minecraft jar.
 *
 * Works in both the production jar scenario and the ForgeGradle runClient
 * (dev) scenario where classes live in build/classes/java/main/.
 */
public class OptiFineClassTransformer implements IClassTransformer {

    private static final Logger logger = LogManager.getLogger("OptiFineTransformer");

    /** Packages whose compiled classes we want to override vanilla with. */
    private static final String[] PATCHED_PREFIXES = {
        "net/minecraft/",
        "net/optifine/",
        "net/minecraftforge/",
        "javax/vecmath/"
    };

    /** class binary name → patched bytecode */
    private static final Map<String, byte[]> patchedClasses = new HashMap<>();

    static {
        try {
            URL codeSource = OptiFineClassTransformer.class
                    .getProtectionDomain().getCodeSource().getLocation();
            if (codeSource == null) {
                logger.warn("[OptiFine] Code source URL is null; patching disabled.");
            } else {
                File source = resolveSourceFile(codeSource);
                if (source == null) {
                    logger.warn("[OptiFine] Could not resolve source file from URL: " + codeSource);
                } else if (source.isDirectory()) {
                    // Dev environment: build/classes/java/main or similar
                    loadFromDirectory(source);
                } else {
                    // Production: client jar
                    loadFromJar(source);
                }
            }
        } catch (Exception e) {
            logger.error("[OptiFine] Transformer init failed: " + e.getMessage(), e);
        }
    }

    /**
     * Resolves a URL (which may be a plain file:// URL or a jar: URL like
     * jar:file:/path/to/client.jar!/) to a File on disk.
     */
    private static File resolveSourceFile(URL url) {
        try {
            String proto = url.getProtocol();
            if ("file".equals(proto)) {
                return new File(url.toURI());
            } else if ("jar".equals(proto)) {
                // jar:file:/path/to/client.jar!/  → extract the file path
                String path = url.getPath(); // e.g. "file:/path/app.jar!/"
                int bang = path.indexOf('!');
                if (bang >= 0) path = path.substring(0, bang);
                return new File(new URL(path).toURI());
            }
        } catch (Exception e) {
            logger.warn("[OptiFine] resolveSourceFile error: " + e.getMessage());
        }
        return null;
    }

    // ---------------------------------------------------------------

    private static boolean isPatchedPath(String entryPath) {
        for (String prefix : PATCHED_PREFIXES) {
            if (entryPath.startsWith(prefix)) return true;
        }
        return false;
    }

    /** Load patched class bytes from the production JAR. */
    private static void loadFromJar(File jarFile) throws Exception {
        int count = 0;
        try (JarFile jar = new JarFile(jarFile)) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String path = entry.getName();
                if (!path.endsWith(".class") || !isPatchedPath(path)) continue;
                String className = path.replace('/', '.').replace(".class", "");
                try (InputStream is = jar.getInputStream(entry)) {
                    patchedClasses.put(className, readAll(is));
                    count++;
                }
            }
        }
        logger.info("[OptiFine] Loaded " + count + " patched classes from jar.");
    }

    /** Recursively load patched class bytes from a directory (dev mode). */
    private static void loadFromDirectory(File baseDir) throws Exception {
        int count = 0;
        for (String prefix : PATCHED_PREFIXES) {
            File pkgDir = new File(baseDir, prefix);
            if (!pkgDir.exists()) continue;
            count += loadDir(baseDir, pkgDir);
        }
        logger.info("[OptiFine] Loaded " + count + " patched classes from directory.");
    }

    private static int loadDir(File baseDir, File dir) throws Exception {
        int count = 0;
        File[] files = dir.listFiles();
        if (files == null) return 0;
        for (File f : files) {
            if (f.isDirectory()) {
                count += loadDir(baseDir, f);
            } else if (f.getName().endsWith(".class")) {
                String rel = baseDir.toURI().relativize(f.toURI()).getPath();
                String className = rel.replace('/', '.').replace(".class", "");
                try (InputStream is = new FileInputStream(f)) {
                    patchedClasses.put(className, readAll(is));
                    count++;
                }
            }
        }
        return count;
    }

    // ---------------------------------------------------------------

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        byte[] patched = patchedClasses.get(transformedName);
        if (patched != null) {
            return patched;
        }
        return basicClass;
    }

    private static byte[] readAll(InputStream is) throws Exception {
        byte[] buf = new byte[8192];
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int n;
        while ((n = is.read(buf)) != -1) {
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }
}
