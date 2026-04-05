package me.ethan.sceclient.features;

import java.util.*;
import me.ethan.sceclient.utils.*;
import com.google.common.collect.*;
import net.minecraft.util.*;
import net.minecraft.client.*;
import me.ethan.sceclient.features.modules.utils.*;

public abstract class Module
{
    public enum Category {
        HUD, COMBAT, RENDER, COSMETICS, UTILITY
    }

    public final String displayName;
    public final Category category;
    private final String iconName;
    private final int textureIndex;
    public final Set<Setting> settings;
    private Boolean textureExists;

    /** Default constructor - category = HUD */
    public Module(final String displayName) {
        this(displayName, Category.HUD, -1, true);
    }

    public Module(final String displayName, final int textureIndex) {
        this(displayName, Category.HUD, textureIndex, true);
    }

    public Module(final String displayName, final int textureIndex, final boolean autoadd) {
        this(displayName, Category.HUD, textureIndex, autoadd);
    }

    /** Constructor with explicit category */
    public Module(final String displayName, final Category category) {
        this(displayName, category, -1, true);
    }

    public Module(final String displayName, final Category category, final int textureIndex) {
        this(displayName, category, textureIndex, true);
    }

    public Module(final String displayName, final Category category, final int textureIndex, final boolean autoadd) {
        this.settings = Sets.newLinkedHashSet();
        this.displayName = displayName;
        this.category = (category != null) ? category : Category.HUD;
        this.iconName = displayName.replace(" ", "").toLowerCase();
        this.textureIndex = textureIndex;
        if (autoadd) {
            ModuleManager.INSTANCE.modules.add(this);
        }
    }

    public String getKey() {
        return this.displayName.replace(" ", "").toUpperCase();
    }

    public ResourceLocation getIcon() {
        return new ResourceLocation("sceclient/icons/modules/" + this.iconName + ".png");
    }

    public boolean isVisible() {
        return true;
    }

    public boolean hasIcon() {
        if (this.textureExists == null) {
            this.textureExists = false;
            try {
                Minecraft.getMinecraft().getResourceManager().getAllResources(this.getIcon());
                this.textureExists = true;
            }
            catch (Exception ex) {}
        }
        return this.iconName != null && !this.iconName.isEmpty() && this.getIcon() != null && this.textureExists != null && this.textureExists;
    }

    public boolean isRender() {
        return this instanceof IModuleRenderer;
    }

    public int getTextureIndex() {
        return this.textureIndex;
    }

    public void resetSettings() {
        this.settings.forEach(me.ethan.sceclient.utils.Setting::reset);
    }
}

