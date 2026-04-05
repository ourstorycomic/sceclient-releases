package me.ethan.sceclient.utils;

import net.minecraft.util.ResourceLocation;
import me.ethan.sceclient.utils.elo.RankTier;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;

public class RoleManager {
    public static final RoleManager INSTANCE = new RoleManager();

    private final Map<UUID, PlayerRankInfo> cache = new ConcurrentHashMap<>();

    private static final ResourceLocation LOGO_ADMIN = new ResourceLocation("sceclient/icons/logo/admin.png");
    private static final ResourceLocation LOGO_MAG = new ResourceLocation("sceclient/icons/logo/mag.png");
    private static final ResourceLocation LOGO_DEFAULT = new ResourceLocation("sceclient/icons/logo/logo.png"); // Fallback

    private RoleManager() {}

    public void updatePlayer(UUID uuid, String role, int elo) {
        if (uuid == null) return;
        // Chống ghi đè Admin bằng Member nếu local đã biết là Admin (Cache bảo vệ)
        PlayerRankInfo existing = cache.get(uuid);
        if (existing != null && "Admin".equalsIgnoreCase(existing.role) && "Member".equalsIgnoreCase(role)) {
            // Chỉ cập nhật ELO, giữ nguyên Role Admin
            cache.put(uuid, new PlayerRankInfo("Admin", elo));
        } else {
            cache.put(uuid, new PlayerRankInfo(role, elo));
        }
    }

    public boolean isLocalAdmin() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return false;
        PlayerRankInfo info = cache.get(mc.thePlayer.getUniqueID());
        return info != null && "Admin".equalsIgnoreCase(info.role);
    }
    
    public PlayerRankInfo getInfo(UUID uuid) {
        if (uuid == null) return new PlayerRankInfo("Member", 1000);
        
        // Ưu tiên dữ liệu từ Supabase đã cache (Synced)
        if (Minecraft.getMinecraft().thePlayer != null && uuid.equals(Minecraft.getMinecraft().thePlayer.getUniqueID())) {
            PlayerRankInfo existing = cache.get(uuid);
            if (existing != null) return existing;
            
            // Fallback nếu chưa kịp sync từ cloud
            int myElo = KillTracker.getElo(Minecraft.getMinecraft().thePlayer.getName());
            return new PlayerRankInfo("Member", myElo);
        }

        return cache.getOrDefault(uuid, new PlayerRankInfo("Member", 1000));
    }

    public ResourceLocation getLogo(UUID uuid) {
        PlayerRankInfo info = getInfo(uuid);
        String r = info.role.toUpperCase();
        
        if (r.contains("ADMIN")) {
            return LOGO_ADMIN;
        } else if (r.contains("MAG") || r.contains("SPECIAL")) {
            return LOGO_MAG;
        } else {
            // ELO based Rank Tier
            RankTier tier = RankTier.getTierByElo(info.elo);
            switch (tier) {
                case FOXTROT: return new ResourceLocation("sceclient/icons/logo/foxtrot.png");
                case ECHO: return new ResourceLocation("sceclient/icons/logo/echo.png");
                case DELTA: return new ResourceLocation("sceclient/icons/logo/delta.png");
                case CHARLIE: return new ResourceLocation("sceclient/icons/logo/charlie.png");
                case BRAVO: return new ResourceLocation("sceclient/icons/logo/bravo.png");
                case SIERRA: return new ResourceLocation("sceclient/icons/logo/sierra.png");
                case ALPHA: return new ResourceLocation("sceclient/icons/logo/alpha.png");
                default: return LOGO_DEFAULT; // Fallback nếu chưa tải được ảnh
            }
        }
    }

    public static class PlayerRankInfo {
        public final String role;
        public final int elo;
        public PlayerRankInfo(String role, int elo) {
            this.role = role == null ? "Member" : role;
            this.elo = elo;
        }

        public String getRankString() {
            if ("Admin".equalsIgnoreCase(role)) return "Admin";
            if ("MAG".equalsIgnoreCase(role)) return "MAG";
            return RankTier.getTierByElo(elo).getName();
        }
    }
}
