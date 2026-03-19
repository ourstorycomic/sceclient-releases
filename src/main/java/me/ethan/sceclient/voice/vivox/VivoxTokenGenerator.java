package me.ethan.sceclient.voice.vivox;

import com.google.gson.JsonObject;
import me.ethan.sceclient.Client;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Generates Vivox Access Tokens (JWT) signed with HMAC-SHA256.
 *
 * Note: We keep this in Java (instead of vx_debug_generate_token) because
 * your native bridge token helper currently crashes in some environments.
 */
public class VivoxTokenGenerator {

    private final String issuer;
    private final String domain;
    private final String tokenKey;

    private int vxi = 1;

    public VivoxTokenGenerator(String issuer, String domain, String tokenKey) {
        this.issuer = issuer;
        this.domain = domain;
        this.tokenKey = tokenKey;
    }

    /**
     * Generates a token for logging into the Vivox service.
     */
    public String generateLoginToken(String playerName) {
        String userUri = String.format("sip:.%s.%s.@%s", issuer, playerName, domain);
        return generateToken(userUri, userUri, "login");
    }

    /**
     * Generates a token for joining a 3D positional channel.
     */
    public String generateJoinPositionalToken(String playerName, String roomHash) {
        String channelUri = String.format("sip:confctl-g-%s@%s", roomHash, domain);
        String userUri = String.format("sip:.%s.%s.@%s", issuer, playerName, domain);
        return generateToken(userUri, channelUri, "join");
    }

    private String generateToken(String fromUri, String toUri, String sub) {
        try {
            // Header
            JsonObject header = new JsonObject();
            header.addProperty("typ", "JWT");
            header.addProperty("alg", "HS256");

            // Payload
            JsonObject payload = new JsonObject();
            payload.addProperty("iss", issuer);
            payload.addProperty("exp", (System.currentTimeMillis() / 1000) + 3600); // 1 hour expiry
            payload.addProperty("vxi", vxi++);
            payload.addProperty("f", fromUri);
            payload.addProperty("t", toUri);
            if (sub != null) payload.addProperty("sub", sub);

            String encodedHeader = base64UrlEncode(header.toString().getBytes(StandardCharsets.UTF_8));
            String encodedPayload = base64UrlEncode(payload.toString().getBytes(StandardCharsets.UTF_8));

            String message = encodedHeader + "." + encodedPayload;
            String signature = hmacSha256(tokenKey, message);

            return message + "." + signature;
        } catch (Exception e) {
            Client.error("[Vivox] Token generation failed: " + e.getMessage());
            return null;
        }
    }

    private String hmacSha256(String key, String message) throws Exception {
        Mac sha256_HMAC = Mac.getInstance("HmacSHA256");
        SecretKeySpec secret_key = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        sha256_HMAC.init(secret_key);
        byte[] hash = sha256_HMAC.doFinal(message.getBytes(StandardCharsets.UTF_8));
        return base64UrlEncode(hash);
    }

    private String base64UrlEncode(byte[] data) {
        // Vivox uses Base64URL (no padding, replaces + with - and / with _)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }
}
