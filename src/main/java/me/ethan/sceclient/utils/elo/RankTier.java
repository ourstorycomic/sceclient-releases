package me.ethan.sceclient.utils.elo;

public enum RankTier {
    FOXTROT("Foxtrot", 0, 999, 50, 10),
    ECHO("Echo", 1000, 1199, 40, 20),
    DELTA("Delta", 1200, 1499, 32, 32),
    CHARLIE("Charlie", 1500, 1899, 28, 36),
    BRAVO("Bravo", 1900, 2399, 24, 42),
    SIERRA("Sierra", 2400, 2999, 18, 50),
    ALPHA("Alpha", 3000, Integer.MAX_VALUE, 12, 60);

    private final String name;
    private final int minElo;
    private final int maxElo;
    private final int kWin;
    private final int kLoss;

    RankTier(String name, int minElo, int maxElo, int kWin, int kLoss) {
        this.name = name;
        this.minElo = minElo;
        this.maxElo = maxElo;
        this.kWin = kWin;
        this.kLoss = kLoss;
    }

    public String getName() {
        return name;
    }

    public int getMinElo() {
        return minElo;
    }

    public int getMaxElo() {
        return maxElo;
    }

    public int getKWin() {
        return kWin;
    }

    public int getKLoss() {
        return kLoss;
    }

    public static RankTier getTierByElo(int elo) {
        for (RankTier tier : values()) {
            if (elo >= tier.minElo && elo <= tier.maxElo) {
                return tier;
            }
        }
        return FOXTROT; // Trả về Rank thấp nhất nếu có lỗi
    }
}