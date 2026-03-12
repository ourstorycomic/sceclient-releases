// Quick test để kiểm tra auto-update
public class TestUpdateCheck {
    public static void main(String[] args) {
        try {
            java.net.URL url = new java.net.URL("https://api.github.com/repos/ourstorycomic/sceclient-releases/releases/latest");
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestProperty("User-Agent", "SCEClient-Test");
            
            if (conn.getResponseCode() == 200) {
                java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(conn.getInputStream()));
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.contains("tag_name")) {
                        System.out.println("✅ Latest release found: " + line);
                        break;
                    }
                }
                reader.close();
            } else {
                System.out.println("❌ API call failed: " + conn.getResponseCode());
            }
        } catch (Exception e) {
            System.out.println("❌ Error: " + e.getMessage());
        }
    }
}