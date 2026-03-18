public class VersionTest {
    public static void main(String[] args) {
        test("1.5.1", "1.6.0-beta.1", true);   // Old client numeric -> New beta (numeric)
        test("1.5.1", "beta-1.0", false);       // 1.5.1 > 0.0 (beta normalized as 0)
        test("beta-1.0", "beta-1.1", true);     // Beta sequential
        test("1.6.0-beta.1", "1.6.0", true);    // Beta -> Final (Corrected!)
        test("1.6.0", "1.6.0-beta.1", false);   // Final -> Beta (Downgrade)
        test("1.5.1", "1.5.1", false);          // Same
        test("2.0", "1.0", false);              // Lower
        test("1.0", "2.0", true);               // Higher
    }

    private static void test(String current, String latest, boolean expected) {
        boolean result = isNewerVersion(current, latest);
        System.out.println(current + " -> " + latest + ": " + result + " (Expected: " + expected + ") " + (result == expected ? "PASS" : "FAIL"));
    }

    private static boolean isNewerVersion(String current, String latest) {
        if (current == null || latest == null) return false;
        if (current.equals(latest)) return false;

        try {
            String currentBase = current.split("-")[0];
            String latestBase = latest.split("-")[0];

            String[] currentParts = currentBase.split("\\.");
            String[] latestParts = latestBase.split("\\.");
            
            for (int i = 0; i < Math.max(currentParts.length, latestParts.length); i++) {
                int currentNum = 0;
                int latestNum = 0;

                try {
                    currentNum = i < currentParts.length ? Integer.parseInt(currentParts[i].replaceAll("[^0-9]", "")) : 0;
                } catch (NumberFormatException e) {
                }

                try {
                    latestNum = i < latestParts.length ? Integer.parseInt(latestParts[i].replaceAll("[^0-9]", "")) : 0;
                } catch (NumberFormatException e) {
                }
                
                if (latestNum > currentNum) return true;
                if (latestNum < currentNum) return false;
            }

            boolean currentIsPre = current.contains("-");
            boolean latestIsPre = latest.contains("-");

            if (currentIsPre && !latestIsPre) return true;
            if (!currentIsPre && latestIsPre) return false;

            return latest.compareTo(current) > 0;
        } catch (Exception e) {
            return !current.equals(latest);
        }
    }
}
