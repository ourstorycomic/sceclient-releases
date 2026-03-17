package me.ethan.sceclient.cosmetics;

import me.ethan.sceclient.*;
import me.ethan.sceclient.database.*;
import me.ethan.sceclient.network.ClientConnection;
import net.minecraft.util.*;
import java.sql.*;
import java.util.*;
import com.google.gson.*;
import com.google.common.collect.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import me.ethan.sceclient.cosmetics.clothes.*;
import me.ethan.sceclient.cosmetics.vest.*;
import me.ethan.sceclient.cosmetics.mask.*;
import me.ethan.sceclient.cosmetics.backpacks.*;


public class CosmeticManager
{
    public static final CosmeticManager INSTANCE = new CosmeticManager();
    public static final HashMap<String, CosmeticData> cosmetics;
    
    public final List<Cosmetic> clothes = new ArrayList<>();
    public final List<Cosmetic> vests = new ArrayList<>();
    public final List<Cosmetic> masks = new ArrayList<>();
    public final List<Cosmetic> backpacks = new ArrayList<>();
    public final List<Cosmetic> animations = new ArrayList<>();

    public Cosmetic selectedCloth = null;
    public Cosmetic selectedVest = null;
    public Cosmetic selectedMask = null;
    public Cosmetic selectedBackpack = null;
    public Cosmetic selectedAnimation = null;

    /** UUID -> cosmetics selected by other clients using SCE-Client. */
    public final java.util.concurrent.ConcurrentHashMap<String, SelectedCosmetics> playerCosmetics
            = new java.util.concurrent.ConcurrentHashMap<>();
    /** UUIDs currently being fetched from Supabase (prevents duplicate concurrent requests). */
    private final Set<String> fetchInProgress = Collections.synchronizedSet(new HashSet<>());
    /**
     * UUID -> timestamp (ms) of last failed fetch. We retry after FETCH_RETRY_MS.
     * Using a timed retry instead of a permanent blacklist prevents the race where
     * the first fetch runs before registerPlayer() has finished writing to Supabase
     * (registerPlayer has a 2-second startup delay), which would otherwise permanently
     * block fetching a player's cosmetics for the rest of the session.
     */
    private final java.util.concurrent.ConcurrentHashMap<String, Long> fetchFailedTime
            = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long FETCH_RETRY_MS = 30_000L; // retry failed fetches after 30 s

    public CosmeticManager() {
        registerCosmetics();
    }

    private void registerCosmetics() {
        // Default None option
        clothes.add(new Cosmetic("None", null, null));
        vests.add(new Cosmetic("None", null, null));
        masks.add(new Cosmetic("None", null, null));
        backpacks.add(new Cosmetic("None", null, null));
        animations.add(new Cosmetic("None", null, null));
        
        // Thêm các Animation Kills
        animations.add(new Cosmetic("Pistol Kill", null, null));
        animations.add(new Cosmetic("Tactical Kill", null, null));
        animations.add(new Cosmetic("Lightning", null, null));
        animations.add(new Cosmetic("Blood Explosion", null, null));

        clothes.add(new Cosmetic("USMC Marine", new ResourceLocation("sceclient:textures/models/usmc.png"), new USMC()));
        clothes.add(new Cosmetic("USMC Forest", new ResourceLocation("sceclient:textures/models/militaryuniformforest.png"), new USMC()));
        clothes.add(new Cosmetic("USMC Urban", new ResourceLocation("sceclient:textures/models/militaryuniformurban.png"), new USMC()));
        clothes.add(new Cosmetic("Spec Ops", new ResourceLocation("sceclient:textures/models/militaryuniformblack.png"), new SpecOps()));
        clothes.add(new Cosmetic("Ghillie", new ResourceLocation("sceclient:textures/models/ghillie.png"), new Ghillie()));
        clothes.add(new Cosmetic("Juggernaut", new ResourceLocation("sceclient:textures/models/juggernautsuit.png"), new JuggernautSuit()));
        clothes.add(new Cosmetic("Swat", new ResourceLocation("sceclient:textures/models/swat.png"), new Swat()));

        vests.add(new Cosmetic("M43A Harness", new ResourceLocation("sceclient:textures/models/m43achestharness.png"), new M43AChestHarness()));
        vests.add(new Cosmetic("USMC Vest", new ResourceLocation("sceclient:textures/models/usmc.png"), new USMCVest()));
        vests.add(new Cosmetic("Molle Default", new ResourceLocation("sceclient:textures/models/molleplatecarrier.png"), new MollePlateCarrier()));
        vests.add(new Cosmetic("Molle Black", new ResourceLocation("sceclient:textures/models/molleplatecarrier_black.png"), new MollePlateCarrier()));
        vests.add(new Cosmetic("Molle Green", new ResourceLocation("sceclient:textures/models/molleplatecarrier_green.png"), new MollePlateCarrier()));
        vests.add(new Cosmetic("Molle Urban", new ResourceLocation("sceclient:textures/models/molleplatecarrier_urban.png"), new MollePlateCarrier()));

        masks.add(new Cosmetic("JPNVG18", new ResourceLocation("sceclient:textures/models/jpnvg18.png"), new JPNVG18()));
        masks.add(new Cosmetic("Gas Mask", new ResourceLocation("sceclient:textures/models/m40gasmask.png"), new M40GasMask()));
        masks.add(new Cosmetic("Tactical", new ResourceLocation("sceclient:textures/models/tactical.png"), new Tactical()));

        backpacks.add(new Cosmetic("Assault Black", new ResourceLocation("sceclient:textures/models/assault_backpack_black.png"), new AssaultBackpack()));
        backpacks.add(new Cosmetic("Assault Forest", new ResourceLocation("sceclient:textures/models/assault_backpack_forest.png"), new AssaultBackpack()));
        backpacks.add(new Cosmetic("Assault Tan", new ResourceLocation("sceclient:textures/models/assault_backpack_tan.png"), new AssaultBackpack()));
        backpacks.add(new Cosmetic("Combat Black", new ResourceLocation("sceclient:textures/models/combat_sustainment_backpack_black.png"), new CombatSustainmentBackpack()));
        backpacks.add(new Cosmetic("Combat Forest", new ResourceLocation("sceclient:textures/models/combat_sustainment_backpack_forest.png"), new CombatSustainmentBackpack()));
        backpacks.add(new Cosmetic("Combat Tan", new ResourceLocation("sceclient:textures/models/combat_sustainment_backpack_tan.png"), new CombatSustainmentBackpack()));
        backpacks.add(new Cosmetic("Duffle Bag", new ResourceLocation("sceclient:textures/models/duffle_bag.png"), new Dufflebag()));
        backpacks.add(new Cosmetic("F5 Switchblade", new ResourceLocation("sceclient:textures/models/f5_switchblade_backpack.png"), new F5SwitchbladeBackpack()));
        backpacks.add(new Cosmetic("TruSpec Black", new ResourceLocation("sceclient:textures/models/tru_spec_cordura_backpack_black.png"), new TruSpecCorduraBackpack()));
        backpacks.add(new Cosmetic("TruSpec Forest", new ResourceLocation("sceclient:textures/models/tru_spec_cordura_backpack_forest.png"), new TruSpecCorduraBackpack()));
        backpacks.add(new Cosmetic("TruSpec Tan", new ResourceLocation("sceclient:textures/models/tru_spec_cordura_backpack_tan.png"), new TruSpecCorduraBackpack()));

    }
    
    public static void init() {
        Client.info("Initializing connection...", new Object[0]);
        final Database.Connection connection = Database.INSTANCE.initConnection();
        if (connection == null) {
            Client.error("Could not initialize database connection for cosmetics!");
            return;
        }
        try {
            final PreparedStatement statement = connection.prepareStatement("SELECT * FROM `cosmetics`");
            try {
                final ResultSet result = statement.executeQuery();
                try {
                    if (result != null) {
                        while (result.next()) {
                            final List<CosmeticList> cosmeticList = Lists.newArrayList();
                            for (final String cosmetic : result.getObject("id").toString().split(",")) {
                                cosmeticList.add(CosmeticList.valueOf(cosmetic));
                            }
                            final String data = result.getString("data");
                            final HashMap<String, CosmeticData> cosmetics = CosmeticManager.cosmetics;
                            final String string = result.getString("uuid");
                            final List<CosmeticList> cosmetics2 = cosmeticList;
                            final String data2 = data;
                            ResourceLocation capeTexture;
                            if (cosmeticList.contains(CosmeticList.CAPES)) {
                                final StringBuilder sb = new StringBuilder();
                                capeTexture = new ResourceLocation(sb.append("sceclient/capes/").append(getCapeName(data)).append(".png").toString());
                            }
                            else {
                                capeTexture = null;
                            }
                            cosmetics.put(string, new CosmeticData(cosmetics2, data2, capeTexture));
                        }
                    }
                }
                finally {
                    if (Collections.singletonList(result).get(0) != null) {
                        result.close();
                    }
                }
            }
            finally {
                if (Collections.singletonList(statement).get(0) != null) {
                    statement.close();
                }
            }
        }
        catch (SQLException throwables) {
            throwables.printStackTrace();
        }
        Database.INSTANCE.close();
        Client.info("Cosmetics fetched!", new Object[0]);
    }
    
    /**
     * Finds the first Cosmetic in {@code list} whose name equals {@code name}.
     * Falls back to the first entry ("None") when not found.
     */
    public Cosmetic findCosmetic(List<Cosmetic> list, String name) {
        if (name == null) return list.isEmpty() ? null : list.get(0);
        for (Cosmetic c : list) {
            if (c.name.equals(name)) return c;
        }
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * Called whenever the local player changes a cosmetic selection.
     * Persists to disk, broadcasts via WS, and syncs to Supabase.
     */
    public void onCosmeticsChanged() {
        CosmeticConfig.INSTANCE.saveConfig();
        broadcastCosmetics();
        // Async push to Supabase for persistence across sessions
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            SupabaseSync.pushCosmetics(
                mc.thePlayer.getUniqueID().toString(),
                mc.thePlayer.getName(),
                selectedCloth    != null ? selectedCloth.name    : "None",
                selectedVest     != null ? selectedVest.name     : "None",
                selectedMask     != null ? selectedMask.name     : "None",
                selectedBackpack != null ? selectedBackpack.name : "None",
                selectedAnimation != null ? selectedAnimation.name : "None"
            );
        }
        
        // Cập nhật TacticalKillManager nếu có liên quan
        me.ethan.sceclient.features.tacticalkill.TacticalKillManager.INSTANCE.updateFromSelection();
    }

    /** Sends current cosmetic selections to the WS server for relay to other clients. */
    public void broadcastCosmetics() {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.thePlayer == null) return;
            String uuid = mc.thePlayer.getUniqueID().toString();

            JsonObject msg = new JsonObject();
            msg.addProperty("type",     "cosmetics");
            msg.addProperty("uuid",     uuid);
            msg.addProperty("cloth",    selectedCloth    != null ? selectedCloth.name    : "None");
            msg.addProperty("vest",     selectedVest     != null ? selectedVest.name     : "None");
            msg.addProperty("mask",     selectedMask     != null ? selectedMask.name     : "None");
            msg.addProperty("backpack", selectedBackpack != null ? selectedBackpack.name : "None");
            msg.addProperty("animation", selectedAnimation != null ? selectedAnimation.name : "None");

            ClientConnection ws = Client.wsConnection;
            if (ws != null && ws.isOpen()) {
                ws.send(msg.toString());
            }
        } catch (Exception ignored) {}
    }

    /**
     * Handles an incoming cosmetic-sync message from another SCE-Client user.
     * Called from {@link ClientConnection#onMessage}.
     */
    public void handleIncomingCosmetics(JsonObject msg) {
        String uuid      = msg.has("uuid")     ? msg.get("uuid").getAsString()     : null;
        String cloth     = msg.has("cloth")    ? msg.get("cloth").getAsString()    : "None";
        String vest      = msg.has("vest")     ? msg.get("vest").getAsString()     : "None";
        String mask      = msg.has("mask")     ? msg.get("mask").getAsString()     : "None";
        String backpack  = msg.has("backpack") ? msg.get("backpack").getAsString() : "None";
        String animation = msg.has("animation") ? msg.get("animation").getAsString() : "None";
        if (uuid == null || uuid.isEmpty()) return;
        playerCosmetics.put(uuid, new SelectedCosmetics(cloth, vest, mask, backpack, animation));
    }

    /**
     * Called on S01PacketJoinGame (lobby → game transition).
     * Clears all cached remote-player cosmetics and retry-blacklists so that
     * players in the new world are re-fetched — which re-triggers markDetected()
     * in SceClientDetector and restores the SCE badge in nametags and tab list.
     */
    public void onWorldJoin() {
        playerCosmetics.clear();
        fetchFailedTime.clear();
        fetchInProgress.clear();
        // Re-announce cosmetics on the WS channel so other SCE users in this
        // new world receive our selections without waiting for the next change.
        broadcastCosmetics();
    }

    /**
     * Fetch cosmetics for a player UUID from Supabase if not already known.
     * Runs on a background thread; result is stored in playerCosmetics.
     * Also marks the player as an SCE-Client user in SceClientDetector so the
     * nametag badge appears — this is the fallback for servers that don't relay
     * the SCE|Detect plugin channel between players.
     */
    public void fetchCosmeticsAsync(String uuid) {
        if (playerCosmetics.containsKey(uuid)) return;   // already have data
        // Time-based retry: skip if we tried recently (prevents hammering Supabase every frame)
        Long failedAt = fetchFailedTime.get(uuid);
        if (failedAt != null && (System.currentTimeMillis() - failedAt) < FETCH_RETRY_MS) return;
        if (!fetchInProgress.add(uuid)) return;            // already in-flight
        new Thread(() -> {
            try {
                JsonObject row = SupabaseSync.fetchCosmetics(uuid);
                if (row == null) {
                    // Record failure time so we retry after FETCH_RETRY_MS instead of
                    // blacklisting permanently. This handles the race where the first
                    // fetch happens before registerPlayer() writes the row to Supabase.
                    fetchFailedTime.put(uuid, System.currentTimeMillis());
                    return;
                }
                String cloth    = row.has("cloth")    ? row.get("cloth").getAsString()    : "None";
                String vest     = row.has("vest")     ? row.get("vest").getAsString()     : "None";
                String mask     = row.has("mask")     ? row.get("mask").getAsString()     : "None";
                String backpack = row.has("backpack") ? row.get("backpack").getAsString() : "None";
                String animation = row.has("animation") ? row.get("animation").getAsString() : "None";
                playerCosmetics.put(uuid, new SelectedCosmetics(cloth, vest, mask, backpack, animation));
                // Mark as detected so the nametag badge renders (Supabase row = SCE-Client user)
                try {
                    me.ethan.sceclient.utils.SceClientDetector.INSTANCE.markDetected(
                            java.util.UUID.fromString(uuid));
                } catch (IllegalArgumentException ignored) {}
            } finally {
                fetchInProgress.remove(uuid);
            }
        }, "Cosmetic-Fetch-" + uuid.substring(0, 8)).start();
    }

    public static boolean hasCape(final String uuid) {
        return CosmeticManager.cosmetics.containsKey(uuid) && CosmeticManager.cosmetics.get(uuid).getCosmetics().stream().anyMatch(cosmetic -> cosmetic == CosmeticList.CAPES);
    }
    
    public static String getCapeName(final String json) {
        return new JsonParser().parse(json).getAsJsonObject().get("cape").getAsString();
    }
    
    static {
        cosmetics = Maps.newHashMap();
    }
    
    public static class Cosmetic {
        public final String name;
        public final ResourceLocation texture;
        public final ModelBiped model;

        public Cosmetic(String name, ResourceLocation texture, ModelBiped model) {
            this.name = name;
            this.texture = texture;
            this.model = model;
        }
    }
    
    enum CosmeticList
    {
        CAPES, 
        WINGS, 
        BACK_TOOL;
    }

    /** Holds the cosmetic name selections of a remote SCE-Client player. */
    public static class SelectedCosmetics {
        public final String clothName;
        public final String vestName;
        public final String maskName;
        public final String backpackName;
        public final String animationName;

        public SelectedCosmetics(String clothName, String vestName, String maskName, String backpackName, String animationName) {
            this.clothName    = clothName;
            this.vestName     = vestName;
            this.maskName     = maskName;
            this.backpackName = backpackName;
            this.animationName = animationName;
        }
    }
}
