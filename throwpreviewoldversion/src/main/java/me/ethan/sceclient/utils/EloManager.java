package me.ethan.sceclient.utils.elo;

import net.minecraft.entity.player.EntityPlayer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class EloManager {

    public static final EloManager INSTANCE = new EloManager();

    // Cache track số lần giết cùng 1 Victim: Map<KillerUUID, Map<VictimUUID, Số lần giết>>
    private final Map<UUID, Map<UUID, Integer>> killTrackerCache = new HashMap<>();

    private EloManager() {}

    // Placeholder Lấy HWID/IP của người chơi để check lớp 1
    private String getPlayerHWID(EntityPlayer player) {
        if (player == null) return "unknown";
        // Trong thực tế, bạn có thể lấy IP qua NetHandler hoặc HWID từ Custom Payload
        return player.getUniqueID().toString(); 
    }

    public EloResult processKill(EntityPlayer killer, EntityPlayer victim, int currentKillerElo, int currentVictimElo, boolean isVictimUsingClient, boolean isValidCombat) {
        // Lớp 3: Check Combat Tag (Victim đứng im cho giết)
        if (!isValidCombat) {
            System.out.println("[ELO] Invalid combat (AFK Farming). No ELO changed.");
            return new EloResult(0, 0, "Invalid Combat");
        }

        // Lớp 1: Check Trùng IP/HWID
        String killerHWID = getPlayerHWID(killer);
        String victimHWID = getPlayerHWID(victim);
        if (killerHWID != null && killerHWID.equals(victimHWID)) {
            System.out.println("[ELO] Same IP/HWID detected. No ELO changed.");
            return new EloResult(0, 0, "Same IP/HWID");
        }

        // Cơ chế Cold Start cho Non-Client
        int finalVictimElo = currentVictimElo;
        if (!isVictimUsingClient) {
            finalVictimElo = 1000; // Gán ELO ảo
            if (currentKillerElo >= RankTier.SPECIALIST.getMinElo()) {
                System.out.println("[ELO] Killer capped. Killing Non-Client yields 0 ELO.");
                return new EloResult(0, 0, "Cap reached for Non-Client");
            }
        }

        // Lớp 2: Diminishing Returns (Ngăn chặn farm 1 người liên tục)
        double eloMultiplier = 1.0;
        if (killer != null && victim != null) {
            UUID kUUID = killer.getUniqueID();
            UUID vUUID = victim.getUniqueID();
            
            killTrackerCache.putIfAbsent(kUUID, new HashMap<>());
            int killCount = killTrackerCache.get(kUUID).getOrDefault(vUUID, 0) + 1;
            killTrackerCache.get(kUUID).put(vUUID, killCount);

            if (killCount == 2) {
                eloMultiplier = 0.25; // Lần 2 chỉ nhận 25% ELO
            } else if (killCount >= 3) {
                return new EloResult(0, 0, "Diminishing Returns (Max)"); // Lần 3+ trở đi bằng 0
            }
        }

        // Tính toán ELO
        RankTier killerTier = RankTier.getTierByElo(currentKillerElo);
        RankTier victimTier = RankTier.getTierByElo(finalVictimElo);

        // Công thức ELO chuẩn: Expected_Score = 1 / (1 + 10 ^ ((Elo_Opponent - Elo_Self) / 400))
        double expectedKiller = 1.0 / (1.0 + Math.pow(10.0, (finalVictimElo - currentKillerElo) / 400.0));
        double expectedVictim = 1.0 / (1.0 + Math.pow(10.0, (currentKillerElo - finalVictimElo) / 400.0));

        int kWin = isVictimUsingClient ? killerTier.getKWin() : 2; // K_win = 2 nếu victim không dùng client
        int kLoss = victimTier.getKLoss();

        // Killer thắng (Actual = 1)
        int killerEloGain = (int) Math.round(kWin * (1.0 - expectedKiller) * eloMultiplier);

        // Victim thua (Actual = 0) (Chỉ trừ nếu họ dùng Client)
        int victimEloLoss = 0;
        if (isVictimUsingClient) {
            victimEloLoss = (int) Math.round(kLoss * (0.0 - expectedVictim));
            if (currentVictimElo + victimEloLoss < 0) victimEloLoss = -currentVictimElo; // Chống âm ELO
        }

        return new EloResult(killerEloGain, victimEloLoss, "Success");
    }
    
    public static class EloResult {
        public final int killerEloChange; public final int victimEloChange; public final String reason;
        public EloResult(int k, int v, String r) { this.killerEloChange = k; this.victimEloChange = v; this.reason = r; }
    }
}