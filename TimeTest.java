public class TimeTest {
    public static void main(String[] args) {
        java.util.TimeZone tz = java.util.TimeZone.getTimeZone("UTC");
        java.text.DateFormat df = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
        df.setTimeZone(tz);
        String iso = df.format(new java.util.Date(System.currentTimeMillis() - 300000));
        System.out.println("ISO: " + iso);
    }
}
