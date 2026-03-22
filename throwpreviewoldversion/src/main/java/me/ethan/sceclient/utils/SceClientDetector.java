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
                    Thread.sleep(10000); // Cứ 10 giây đồng bộ 1 lần
                    Minecraft mc = Minecraft.getMinecraft();
                    
                    if (mc.theWorld != null && mc.getCurrentServerData() != null && mc.getSession() != null) {
                        String ip = mc.getCurrentServerData().serverIP.toLowerCase();
                        
                        // 1. Cập nhật trạng thái bản thân (hoạt động như 1 ping giữ kết nối)
                        sendAnnounce(mc);
                        
                        // 2. Lấy danh sách những người cũng đang ở server này
                        JsonArray players = SupabaseSync.fetchNetwork(ip);
                        if (players != null) {
                            for (JsonElement el : players) {
                                try {
                                    JsonObject obj = el.getAsJsonObject();
                                    
                                    // Parse Mode an toàn chống Crash (Nếu ai đó bị Null sẽ gán mặc định là 0)
                                    int mode = 0;
                                    if (obj.has("anim_mode") && !obj.get("anim_mode").isJsonNull()) {
                                        mode = obj.get("anim_mode").getAsInt();
                                    }
                                    
                                    if (obj.has("player_uuid") && !obj.get("player_uuid").isJsonNull()) {
                                        String puuid = obj.get("player_uuid").getAsString();
                                        if (!puuid.contains("-") && puuid.length() == 32) {
                                            puuid = puuid.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
                                        }
                                        try { markDetected(UUID.fromString(puuid), mode); } catch (Exception ignored) {}
                                    }
                                    
                                    // FIX LỖI SERVER CRACK: Ánh xạ thêm bằng Tên hiển thị
                                    if (obj.has("player_name") && !obj.get("player_name").isJsonNull()) {
                                        markDetected(obj.get("player_name").getAsString(), mode);
                                    }
                                } catch (Exception rowEx) {
                                    // Bỏ qua row bị lỗi để không làm hỏng toàn bộ vòng lặp của người khác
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
        if (mc.theWorld != null && mc.getCurrentServerData() != null && mc.getSession() != null) {
            String ip = mc.getCurrentServerData().serverIP.toLowerCase();
            String uuidStr = mc.getSession().getPlayerID();
            String name = mc.getSession().getUsername();
            
            int animMode = 0;
            try {
                if ("Pistol Kill".equals(me.ethan.sceclient.features.tacticalkill.TacticalKillManager.currentAnimation)) {
                    animMode = 1;
                }
            } catch (Exception e) {}
            
            // Gửi dữ liệu Animation hiện tại lên Supabase thay vì gửi qua Packet C17
            SupabaseSync.updatePresence(uuidStr, name, ip, animMode);
        }
    }
}
