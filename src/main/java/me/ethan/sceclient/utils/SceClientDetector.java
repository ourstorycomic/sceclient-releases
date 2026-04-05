package me.ethan.sceclient.utils;

import net.minecraft.client.Minecraft;
import me.ethan.sceclient.database.SupabaseSync;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;

/**
 * Detects other players who are also running SCE Client by exchanging UUIDs
 * over a custom plugin channel ("SCE|Detect").
 *
 * Flow:
 *   1. On join: broadcast our UUID on "SCE|Detect" (C17 → server → relay to others).
 *   2. On receiving S3F on "SCE|Detect": decode UUID and mark as detected.
 *   3. On world unload: clear detected set.
 *
 * Note: works only on servers/proxies that relay plugin channel messages
 * between players (some BungeeCord/Velocity servers do this for client mods).
 */
public class SceClientDetector {

    public static final SceClientDetector INSTANCE = new SceClientDetector();

    private final Map<UUID, Integer> detectedUsers = new ConcurrentHashMap<>();
    private final Map<String, Integer> detectedUsersByName = new ConcurrentHashMap<>();

    private SceClientDetector() {
        startNetworkSync();
    }
    
    /**
     * Hệ thống đồng bộ thông qua Supabase (bỏ qua giới hạn của server Hypixel/3fmc)
     * Tự động gửi thông tin của bạn lên mạng lưới và tải về danh sách người chơi cùng Server.
     */
    private void startNetworkSync() {
        Thread t = new Thread(() -> {
            while (true) {
                try {
                    Minecraft mc = Minecraft.getMinecraft();
                    if (mc.getSession() != null) {
                        // 1. Cập nhật trạng thái bản thân ngay lập tức
                        sendAnnounce(mc);
                    }
                    
                    Thread.sleep(15000); // Wait for next heartbeat
                    
                    if (mc.getSession() != null) {
                        // 2. Chỉ lấy danh sách mạng lưới nếu đang ở trong một Server cụ thể
                        if (mc.theWorld != null && mc.getCurrentServerData() != null) {
                            String ip = mc.getCurrentServerData().serverIP.toLowerCase();
                            JsonArray players = SupabaseSync.fetchNetwork(ip);
                            if (players != null) {
                                StringBuilder uuidsForRoles = new StringBuilder();
                                int userCount = 0;
                                
                                for (JsonElement el : players) {
                                    try {
                                        JsonObject obj = el.getAsJsonObject();
                                        int mode = 0;
                                        if (obj.has("anim_mode") && !obj.get("anim_mode").isJsonNull()) {
                                            mode = obj.get("anim_mode").getAsInt();
                                        }
                                        
                                        if (obj.has("player_uuid") && !obj.get("player_uuid").isJsonNull()) {
                                            String puuid = obj.get("player_uuid").getAsString();
                                            if (puuid.length() == 32 && !puuid.contains("-")) {
                                                puuid = puuid.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
                                            }
                                            try { 
                                                UUID uuidObj = UUID.fromString(puuid);
                                                markDetected(uuidObj, mode); 
                                                if (userCount > 0) uuidsForRoles.append(",");
                                                uuidsForRoles.append(puuid);
                                                userCount++;
                                            } catch (Exception ignored) {}
                                        }
                                        
                                        if (obj.has("player_name") && !obj.get("player_name").isJsonNull()) {
                                            markDetected(obj.get("player_name").getAsString(), mode);
                                        }
                                    } catch (Exception rowEx) {}
                                }
                                
                                if (userCount > 0) {
                                    JsonArray rolesData = SupabaseSync.fetchRolesAndElo(uuidsForRoles.toString());
                                    if (rolesData != null) {
                                        for (JsonElement rEl : rolesData) {
                                            try {
                                                JsonObject rObj = rEl.getAsJsonObject();
                                                String rUuidStr = rObj.get("player_uuid").getAsString();
                                                if (rUuidStr.length() == 32 && !rUuidStr.contains("-")) {
                                                    rUuidStr = rUuidStr.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
                                                }
                                                int elo = rObj.has("elo") && !rObj.get("elo").isJsonNull() ? rObj.get("elo").getAsInt() : 1000;
                                                String role = rObj.has("role") && !rObj.get("role").isJsonNull() ? rObj.get("role").getAsString() : "Member";
                                                RoleManager.INSTANCE.updatePlayer(UUID.fromString(rUuidStr), role, elo);
                                            } catch (Exception ignored) {}
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (Exception e) {}
            }
        }, "SCE-Network-Sync");
        t.setDaemon(true);
        t.start();
    }

    public void markDetected(UUID uuid, int animMode) {
        detectedUsers.put(uuid, animMode);
    }
    
    public void markDetected(String name, int animMode) {
        detectedUsersByName.put(name.toLowerCase(), animMode);
    }
    
    public void markDetected(UUID uuid) {
        detectedUsers.put(uuid, 0); // Mặc định là 0 (Tactical)
    }

    public boolean isDetected(UUID uuid) {
        if (uuid == null) return false;
        return detectedUsers.containsKey(uuid);
    }
    
    public boolean isDetected(net.minecraft.entity.player.EntityPlayer player) {
        if (player == null) return false;
        if (detectedUsersByName.containsKey(player.getName().toLowerCase())) return true;
        return detectedUsers.containsKey(player.getUniqueID());
    }
    
    public int getAnimMode(UUID uuid) {
        return detectedUsers.getOrDefault(uuid, 0);
    }
    
    public int getAnimMode(net.minecraft.entity.player.EntityPlayer player) {
        if (player == null) return 0;
        if (detectedUsersByName.containsKey(player.getName().toLowerCase())) return detectedUsersByName.get(player.getName().toLowerCase());
        return detectedUsers.getOrDefault(player.getUniqueID(), 0);
    }

    public void clear() {
        detectedUsers.clear();
        detectedUsersByName.clear();
    }

    public void sendAnnounce(Minecraft mc) {
        if (mc.getSession() != null) {
            String ip = (mc.theWorld != null && mc.getCurrentServerData() != null) ? mc.getCurrentServerData().serverIP.toLowerCase() : "Main Menu";
            String uuidStr = mc.getSession().getPlayerID();
            String name = mc.getSession().getUsername();
            
            int animMode = 0;
            try {
                if ("Pistol Kill".equals(me.ethan.sceclient.features.tacticalkill.TacticalKillManager.currentAnimation)) {
                    animMode = 1;
                }
            } catch (Exception e) {}
            
            SupabaseSync.updatePresence(uuidStr, name, ip, animMode);
        }
    }
}
