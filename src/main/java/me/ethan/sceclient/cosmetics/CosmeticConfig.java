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
        JsonObject root = loadJsonFile(this.configFile);
        if (root == null || root.has("cloth")) root = new JsonObject(); // Clear legacy format if detected

        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
        if (mc.getSession() == null) return;
        String uuid = mc.getSession().getPlayerID();

        CosmeticManager cm = CosmeticManager.INSTANCE;
        JsonObject accountJson = new JsonObject();
        accountJson.addProperty("cloth",    cosmeticName(cm.selectedCloth));
        accountJson.addProperty("vest",     cosmeticName(cm.selectedVest));
        accountJson.addProperty("mask",     cosmeticName(cm.selectedMask));
        accountJson.addProperty("backpack", cosmeticName(cm.selectedBackpack));
        accountJson.addProperty("animation", cosmeticName(cm.selectedAnimation));

        root.add(uuid, accountJson);

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(this.configFile))) {
            writer.write(new GsonBuilder().setPrettyPrinting().create().toJson(root));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void loadConfig() {
        createStructure();
        JsonObject root = loadJsonFile(this.configFile);
        if (root == null) return;

        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
        if (mc.getSession() == null) return;
        String uuid = mc.getSession().getPlayerID();

        CosmeticManager cm = CosmeticManager.INSTANCE;

        if (!root.has(uuid)) {
            // reset to none for fresh accounts
            cm.selectedCloth = null; cm.selectedVest = null; cm.selectedMask = null;
            cm.selectedBackpack = null; cm.selectedAnimation = null;
            return;
        }

        JsonObject json = root.getAsJsonObject(uuid);
        getNonNull(json, "cloth",    el -> cm.selectedCloth    = cm.findCosmetic(cm.clothes,   el.getAsString()));
        getNonNull(json, "vest",     el -> cm.selectedVest     = cm.findCosmetic(cm.vests,     el.getAsString()));
        getNonNull(json, "mask",     el -> cm.selectedMask     = cm.findCosmetic(cm.masks,     el.getAsString()));
        getNonNull(json, "backpack", el -> cm.selectedBackpack = cm.findCosmetic(cm.backpacks, el.getAsString()));
        getNonNull(json, "animation", el -> cm.selectedAnimation = cm.findCosmetic(cm.animations, el.getAsString()));
        
        // Sync to manager
        me.ethan.sceclient.features.tacticalkill.TacticalKillManager.INSTANCE.updateFromSelection();
    }

    private static String cosmeticName(CosmeticManager.Cosmetic c) {
        return (c != null && c.name != null) ? c.name : "None";
    }
}
