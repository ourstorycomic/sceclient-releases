package me.ethan.sceclient.utils;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.Session;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/**
 * Microsoft/Xbox Live OAuth2 device-code auth for Minecraft 1.8.9.
 *
 * Flow:
 *   1) requestDeviceCode()   → user_code + verification_uri to show on screen
 *   2) pollAndAuthenticate() → polls MS, runs XBL→XSTS→MC chain, returns SessionResult
 *   3) refreshSession()      → silently refreshes using a stored refresh_token
 */
public class MicrosoftAuthService {

    // Official Xbox Live Windows app – uses the old Live.com endpoint (always available)
    private static final String CLIENT_ID  = "00000000402b5328";
    private static final String DC_URL     = "https://login.live.com/oauth20_connect.srf";
    private static final String TOKEN_URL  = "https://login.live.com/oauth20_token.srf";

    // -------------------------------------------------------------------------
    // Public result types
    // -------------------------------------------------------------------------

    public static class DeviceCodeResult {
        public final String deviceCode;
        public final String userCode;
        public final String verificationUri;
        public final int    expiresIn;
        public final int    interval;

        DeviceCodeResult(String deviceCode, String userCode, String verificationUri,
                         int expiresIn, int interval) {
            this.deviceCode      = deviceCode;
            this.userCode        = userCode;
            this.verificationUri = verificationUri;
            this.expiresIn       = expiresIn;
            this.interval        = interval;
        }
    }

    /** Carries both the Minecraft Session and the MS refresh_token for later silent re-auth. */
    public static class SessionResult {
        public final Session session;
        public final String  refreshToken;

        SessionResult(Session session, String refreshToken) {
            this.session      = session;
            this.refreshToken = refreshToken;
        }
    }

    // -------------------------------------------------------------------------
    // Step 1 – device code request
    // -------------------------------------------------------------------------

    public static DeviceCodeResult requestDeviceCode() throws Exception {
        String body = "client_id=" + enc(CLIENT_ID)
                + "&scope=" + enc("service::user.auth.xboxlive.com::MBI_SSL")
                + "&response_type=device_code";
        JsonObject json = postForm(DC_URL, body);
        assertNoError(json, "Device code request");
        return new DeviceCodeResult(
                json.get("device_code").getAsString(),
                json.get("user_code").getAsString(),
                json.get("verification_uri").getAsString(),
                json.get("expires_in").getAsInt(),
                json.get("interval").getAsInt());
    }

    // -------------------------------------------------------------------------
    // Step 2 – poll until authenticated
    // -------------------------------------------------------------------------

    /**
     * Blocks the calling thread until the user completes device auth or the code expires.
     *
     * @param dc        result from {@link #requestDeviceCode()}
     * @param onWaiting called on each "authorization_pending" iteration (may be null)
     */
    public static SessionResult pollAndAuthenticate(DeviceCodeResult dc, Runnable onWaiting)
            throws Exception {
        long deadline = System.currentTimeMillis() + (long) dc.expiresIn * 1000L;
        int  interval = dc.interval;

        while (System.currentTimeMillis() < deadline) {
            Thread.sleep(interval * 1000L);

            String tokenBody = "grant_type=" + enc("urn:ietf:params:oauth:grant-type:device_code")
                    + "&client_id=" + enc(CLIENT_ID)
                    + "&device_code=" + enc(dc.deviceCode);

            JsonObject tokenJson = postForm(TOKEN_URL, tokenBody);

            if (tokenJson.has("access_token")) {
                String msToken  = tokenJson.get("access_token").getAsString();
                String msRefresh = tokenJson.has("refresh_token")
                        ? tokenJson.get("refresh_token").getAsString() : null;
                return authenticateWithMsToken(msToken, msRefresh);
            }

            if (tokenJson.has("error")) {
                String error = tokenJson.get("error").getAsString();
                if ("authorization_pending".equals(error)) {
                    if (onWaiting != null) onWaiting.run();
                    continue;
                }
                if ("slow_down".equals(error)) {
                    interval += 5;
                    continue;
                }
                String desc = tokenJson.has("error_description")
                        ? tokenJson.get("error_description").getAsString() : error;
                throw new Exception(desc);
            }
        }
        throw new Exception("Login timed out – please try again.");
    }

    // -------------------------------------------------------------------------
    // Silent refresh (uses stored MS refresh_token)
    // -------------------------------------------------------------------------

    /**
     * Silently obtain a new Minecraft session using a previously stored MS refresh token.
     * Call from a background thread.
     */
    public static SessionResult refreshSession(String msRefreshToken) throws Exception {
        String body = "grant_type=refresh_token"
                + "&client_id=" + enc(CLIENT_ID)
                + "&refresh_token=" + enc(msRefreshToken)
                + "&scope=" + enc("service::user.auth.xboxlive.com::MBI_SSL");

        JsonObject tokenJson = postForm(TOKEN_URL, body);
        assertNoError(tokenJson, "Token refresh");

        String msToken   = tokenJson.get("access_token").getAsString();
        String newRefresh = tokenJson.has("refresh_token")
                ? tokenJson.get("refresh_token").getAsString() : msRefreshToken;
        return authenticateWithMsToken(msToken, newRefresh);
    }

    // -------------------------------------------------------------------------
    // Internal auth chain: MS access_token → XBL → XSTS → MC token → Profile
    // -------------------------------------------------------------------------

    private static SessionResult authenticateWithMsToken(String msToken,
                                                          String msRefreshToken) throws Exception {
        // 1. Xbox Live (XBL)
        String xblBody = "{"
                + "\"Properties\":{"
                +   "\"AuthMethod\":\"RPS\","
                +   "\"SiteName\":\"user.auth.xboxlive.com\","
                +   "\"RpsTicket\":\"t=" + msToken + "\""
                + "},"
                + "\"RelyingParty\":\"http://auth.xboxlive.com\","
                + "\"TokenType\":\"JWT\""
                + "}";
        JsonObject xblResp = postJson("https://user.auth.xboxlive.com/user/authenticate",
                xblBody, null);
        if (!xblResp.has("Token"))
            throw new Exception("XBL auth failed – bad response: " + xblResp);
        String xblToken = xblResp.get("Token").getAsString();
        String uhs = xblResp.getAsJsonObject("DisplayClaims")
                .getAsJsonArray("xui").get(0)
                .getAsJsonObject().get("uhs").getAsString();

        // 2. XSTS
        String xstsBody = "{"
                + "\"Properties\":{"
                +   "\"SandboxId\":\"RETAIL\","
                +   "\"UserTokens\":[\"" + xblToken + "\"]"
                + "},"
                + "\"RelyingParty\":\"rp://api.minecraftservices.com/\","
                + "\"TokenType\":\"JWT\""
                + "}";
        JsonObject xstsResp = postJson("https://xsts.auth.xboxlive.com/xsts/authorize",
                xstsBody, null);
        if (xstsResp.has("XErr")) {
            long xerr = xstsResp.get("XErr").getAsLong();
            if (xerr == 2148916233L)
                throw new Exception("This Microsoft account has no Xbox profile.\nVisit xbox.com to create one first.");
            if (xerr == 2148916235L)
                throw new Exception("Xbox Live is not available in your country/region.");
            if (xerr == 2148916236L || xerr == 2148916237L)
                throw new Exception("Your account requires age verification.\nSign in on xbox.com first.");
            if (xerr == 2148916238L)
                throw new Exception("This is a child account – parental consent required.");
            throw new Exception("Xbox XSTS error: " + xerr);
        }
        if (!xstsResp.has("Token"))
            throw new Exception("XSTS auth failed – bad response: " + xstsResp);
        String xstsToken = xstsResp.get("Token").getAsString();

        // 3. Minecraft token
        String mcBody = "{\"identityToken\":\"XBL3.0 x=" + uhs + ";" + xstsToken + "\"}";
        JsonObject mcResp = postJson(
                "https://api.minecraftservices.com/authentication/login_with_xbox", mcBody, null);
        if (!mcResp.has("access_token"))
            throw new Exception("MC login failed – bad response: " + mcResp);
        String mcToken = mcResp.get("access_token").getAsString();

        // 4. Minecraft profile (also verifies game ownership)
        JsonObject profile = getJson("https://api.minecraftservices.com/minecraft/profile",
                mcToken);
        if (profile.has("error") || !profile.has("id")) {
            String err = profile.has("errorMessage")
                    ? profile.get("errorMessage").getAsString() : "Account does not own Minecraft.";
            throw new Exception(err);
        }
        String rawUuid = profile.get("id").getAsString();
        String name    = profile.get("name").getAsString();
        String uuid    = rawUuid.replaceAll(
                "(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");

        return new SessionResult(new Session(name, uuid, mcToken, "mojang"), msRefreshToken);
    }

    // -------------------------------------------------------------------------
    // HTTP helpers
    // -------------------------------------------------------------------------

    private static String enc(String s) throws UnsupportedEncodingException {
        return URLEncoder.encode(s, "UTF-8");
    }

    private static void assertNoError(JsonObject json, String context) throws Exception {
        if (json.has("error")) {
            String desc = json.has("error_description")
                    ? json.get("error_description").getAsString()
                    : json.get("error").getAsString();
            throw new Exception(context + " failed: " + desc);
        }
    }

    private static JsonObject postForm(String urlStr, String body) throws Exception {
        HttpURLConnection conn = open(urlStr, "POST");
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        writeBody(conn, body.getBytes(StandardCharsets.UTF_8));
        return parseResponse(conn);
    }

    private static JsonObject postJson(String urlStr, String jsonBody,
                                       String bearerToken) throws Exception {
        HttpURLConnection conn = open(urlStr, "POST");
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Accept",       "application/json");
        if (bearerToken != null)
            conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
        writeBody(conn, jsonBody.getBytes(StandardCharsets.UTF_8));
        return parseResponse(conn);
    }

    private static JsonObject getJson(String urlStr, String bearerToken) throws Exception {
        HttpURLConnection conn = open(urlStr, "GET");
        conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
        return parseResponse(conn);
    }

    private static HttpURLConnection open(String urlStr, String method) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(12_000);
        conn.setReadTimeout(20_000);
        conn.setRequestProperty("User-Agent", "SCE-Client/1.2 Java/1.8");
        if (!"GET".equals(method)) conn.setDoOutput(true);
        return conn;
    }

    private static void writeBody(HttpURLConnection conn, byte[] data) throws IOException {
        try (OutputStream os = conn.getOutputStream()) {
            os.write(data);
        }
    }

    private static JsonObject parseResponse(HttpURLConnection conn) throws Exception {
        int code;
        try { code = conn.getResponseCode(); } catch (IOException e) { code = -1; }
        InputStream is = null;
        try {
            is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        } catch (IOException ignored) {}
        String resp = readStream(is);
        if (resp.isEmpty()) throw new Exception("Empty response from server (HTTP " + code + ")");
        try {
            return new JsonParser().parse(resp).getAsJsonObject();
        } catch (Exception e) {
            throw new Exception("Non-JSON response (HTTP " + code + "): "
                    + resp.substring(0, Math.min(200, resp.length())));
        }
    }

    private static String readStream(InputStream is) throws IOException {
        if (is == null) return "";
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        }
    }
}
