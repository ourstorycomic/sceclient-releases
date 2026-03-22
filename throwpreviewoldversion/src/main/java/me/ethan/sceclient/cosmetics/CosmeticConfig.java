package me.ethan.sceclient.cosmetics;

import me.ethan.sceclient.config.utils.Config;
import com.google.gson.*;
import java.io.*;

/**
 * Saves / loads the locally-selected cosmetics by name so they survive
 * game restarts.  Stored in &lt;gameDir&gt;/sce Client/cosmetics.json.
 */
public class CosmeticConfig extends Config {

    public static final CosmeticConfig INSTANCE = new CosmeticConfig();

    public CosmeticConfig() {
        super("cosmetics", "json", 1.0);
    }

    @Override
    public void saveConfig() {
        createStructure();
        CosmeticManager cm = CosmeticManager.INSTANCE;

        JsonObject json = new JsonObject();
        json.addProperty("cloth",    cosmeticName(cm.selectedCloth));
        json.addProperty("vest",     cosmeticName(cm.selectedVest));
        json.addProperty("mask",     cosmeticName(cm.selectedMask));
        json.addProperty("backpack", cosmeticName(cm.selectedBackpack));
        json.addProperty("animation", cosmeticName(cm.selectedAnimation));

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(this.configFile))) {
            writer.write(new GsonBuilder().setPrettyPrinting().create().toJson(json));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void loadConfig() {
        createStructure();
        JsonObject json = loadJsonFile(this.configFile);
        if (json == null) return;

        CosmeticManager cm = CosmeticManager.INSTANCE;
        getNonNull(json, "cloth",    el -> cm.selectedCloth    = cm.findCosmetic(cm.clothes,   el.getAsString()));
        getNonNull(json, "vest",     el -> cm.selectedVest     = cm.findCosmetic(cm.vests,     el.getAsString()));
        getNonNull(json, "mask",     el -> cm.selectedMask     = cm.findCosmetic(cm.masks,     el.getAsString()));
        getNonNull(json, "backpack", el -> cm.selectedBackpack = cm.findCosmetic(cm.backpacks, el.getAsString()));
        getNonNull(json, "animation", el -> cm.selectedAnimation = cm.findCosmetic(cm.animations, el.getAsString()));
        
        // Sync to manager
        me.ethan.sceclient.features.tacticalkill.TacticalKillManager.INSTANCE.updateFromSelection();
    }

    private static String cosmeticName(CosmeticManager.Cosmetic c) {
        return c != null ? c.name : "None";
    }
}
