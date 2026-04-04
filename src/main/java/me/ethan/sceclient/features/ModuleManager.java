package me.ethan.sceclient.features;

import com.google.common.collect.*;
import org.reflections.scanners.*;
import org.reflections.*;
import me.ethan.sceclient.features.modules.utils.*;
import me.ethan.sceclient.config.ModuleConfig;
import java.util.function.*;
import java.util.stream.*;
import java.util.*;

public class ModuleManager
{
    public static final ModuleManager INSTANCE;
    public LinkedHashSet<Module> modules;
    
    public ModuleManager() {
        this.modules = Sets.newLinkedHashSet();
    }
    
    public void init() {
        System.out.println("[SCE] ModuleManager.init() starting...");
        try {
            final Set<Class<? extends Module>> modules = new Reflections("me.ethan.sceclient.features.modules").getSubTypesOf(Module.class);
            modules.forEach(module -> {
                if (module == IModuleRenderer.class || module == DefaultModuleRenderer.class) {
                    return;
                }
                else {
                    try {
                        module.newInstance();
                    }
                    catch (InstantiationException | IllegalAccessException e) {
                        e.printStackTrace();
                    }
                    return;
                }
            });

            this.modules = this.modules.stream().sorted((o1, o2) -> {
                if (o1.isRender() && !o2.isRender()) {
                    return -1;
                }
                else if (!o1.isRender() && o2.isRender()) {
                    return 1;
                }
                else {
                    return o1.getKey().compareTo(o2.getKey());
                }
            }).collect(Collectors.toCollection(LinkedHashSet::new));

            // 3. Manually register modules that reflection consistently misses
            if (this.modules.stream().noneMatch(m -> m instanceof me.ethan.sceclient.features.modules.VoiceModule)) {
                new me.ethan.sceclient.features.modules.VoiceModule();
                System.out.println("VoiceModule registered manually.");
            }
            
            if (this.modules.stream().noneMatch(m -> m instanceof me.ethan.sceclient.features.modules.BowZoomModule)) {
                new me.ethan.sceclient.features.modules.BowZoomModule();
                System.out.println("BowZoomModule registered manually.");
            }


            if (this.modules.stream().noneMatch(m -> m instanceof me.ethan.sceclient.features.modules.ThrowPreviewModule)) {
                new me.ethan.sceclient.features.modules.ThrowPreviewModule();
                System.out.println("ThrowPreviewModule registered manually.");
            }

            if (this.modules.stream().noneMatch(m -> m instanceof me.ethan.sceclient.features.modules.TranslateChat)) {
                new me.ethan.sceclient.features.modules.TranslateChat();
                System.out.println("TranslateChat registered manually.");
            }

            if (this.modules.stream().noneMatch(m -> m instanceof me.ethan.sceclient.features.modules.MotionBlurModule)) {
                new me.ethan.sceclient.features.modules.MotionBlurModule();
                System.out.println("MotionBlurModule registered manually.");
            }

            if (this.modules.stream().noneMatch(m -> m instanceof me.ethan.sceclient.features.modules.PracticeModule)) {
                new me.ethan.sceclient.features.modules.PracticeModule();
                System.out.println("PracticeModule registered manually.");
            }

            if (this.modules.stream().noneMatch(m -> m instanceof me.ethan.sceclient.features.modules.ScopeGlintModule)) {
                new me.ethan.sceclient.features.modules.ScopeGlintModule();
                System.out.println("ScopeGlintModule registered manually.");
            }

            // VoidPracticeModule removed - no longer needed
        } catch (Throwable t) {
            System.err.println("[SCE] CRITICAL ERROR DURING MODULE INIT:");
            t.printStackTrace();
        }
    }

    /**
     * Convenience toggler by module key name.  Performs a fuzzy lookup and flips
     * its enabled state using the central ModuleConfig instance.
     */
    public void toggleModule(final String key) {
        getModuleFuzzy(key).ifPresent(m -> ModuleConfig.INSTANCE.setEnabled(m, !ModuleConfig.INSTANCE.isEnabled(m)));
    }

    /**
     * Lookup a module by its key (case‑insensitive).
     */
    public Optional<Module> getModule(final String key) {
        return this.modules.stream()
            .filter(m -> m.getKey().equalsIgnoreCase(key))
            .findFirst();
    }

    /**
     * Try to locate a module using a loose match.  If an exact key match fails,
     * look for modules whose display name or key contains the supplied string.
     * This allows commands like "enable CPS" to activate the "CPS Display"
     * module.
     */
    public Optional<Module> getModuleFuzzy(final String key) {
        if (key == null || key.isEmpty()) return Optional.empty();
        String norm = key.replace(" ", "").toUpperCase();
        // exact first
        Optional<Module> exact = getModule(key);
        if (exact.isPresent()) return exact;
        // drop some common words that users might speak so "fps counter" still matches
        String normStripped = norm.replace("COUNTER", "").replace("DISPLAY", "");

        // contains in key or display name
        return this.modules.stream()
            .filter(m -> m.getKey().contains(norm)
                      || m.displayName.toUpperCase().contains(norm)
                      || m.getKey().contains(normStripped)
                      || m.displayName.toUpperCase().contains(normStripped))
            .findFirst();
    }
    
    static {
        INSTANCE = new ModuleManager();
    }
}
