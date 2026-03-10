package me.ethan.sceclient.voice;

import okhttp3.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import me.ethan.sceclient.Client;
import me.ethan.sceclient.features.modules.VoiceModule;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class GroqAPIClient {
    private final OkHttpClient http;
    private final String apiKey;

    public GroqAPIClient() {
        http = new OkHttpClient.Builder()
                .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .build();

        String key = System.getenv("GROQ_API_KEY");
        if (key == null || key.isEmpty()) {
            key = System.getenv("GOOGLE_API_KEY");
            // if the value looks like a Google API key (AIza...), ignore it
            if (key != null && key.startsWith("AIza")) {
                Client.warn("GroqAPIClient: detected GOOGLE_API_KEY looks like a Google key, ignoring it");
                key = "";
            }
            if (key == null || key.isEmpty()) {
                key = System.getenv("GEMINI_API_KEY"); // legacy fallback
            }
        }
        if ((key == null || key.isEmpty()) && VoiceModule.INSTANCE != null) {
            Object obj = VoiceModule.INSTANCE.apiKey.getObject();
            if (obj != null) key = obj.toString();
        }
        apiKey = key;

        if (apiKey == null || apiKey.isEmpty()) {
            Client.warn("GroqAPIClient: no API key provided");
        } else {
            int len = apiKey.length();
            String snippet = apiKey.substring(0, Math.min(4, len)) + "..." + apiKey.substring(Math.max(0, len - 4));
            Client.info("GroqAPIClient: using API key (len {} snippet {})", len, snippet);
        }
    }

    /**
     * Convert audio bytes to text via Groq speech‑to‑text, then send result to
     * chat completion.  Returns the raw JSON string from the LLM
     * (choices[0].message.content) or an error object when something fails.
     */
    public String sendAudio(byte[] audioBytes) {
        String key = getEffectiveKey();
        if (key == null || key.isEmpty()) {
            return "{\"action\":\"\",\"reply\":\"No API key provided\"}";
        }

        String transcription;
        try {
            transcription = transcribeAudio(audioBytes, key);
        } catch (IOException e) {
            Client.error("GroqAPIClient: STT request failed", e);
            return "{\"action\":\"\",\"reply\":\"STT error\"}";
        }

        if (transcription == null || transcription.trim().isEmpty()) {
            // reply in Vietnamese since failure message is Vietnamese
            return "{\"action\":\"\",\"reply\":\"Không nghe rõ\",\"lang\":\"vi\"}";
        }

        try {
            String chat = chatCompletions(transcription, key);
            if (chat != null) {
                return chat;
            }
        } catch (IOException e) {
            Client.error("GroqAPIClient: chat request failed", e);
        }
        return "{\"action\":\"\",\"reply\":\"API error\"}";
    }

    /**
     * Shortcut when you already have text and just want the LLM result.
     */
    public String sendText(String text) {
        String key = getEffectiveKey();
        if (key == null || key.isEmpty()) {
            return "{\"action\":\"\",\"reply\":\"No API key provided\"}";
        }
        try {
            String chat = chatCompletions(text, key);
            if (chat != null) {
                return chat;
            }
        } catch (IOException e) {
            Client.error("GroqAPIClient: chat request failed", e);
        }
        return "{\"action\":\"\",\"reply\":\"API error\"}";
    }

    private String transcribeAudio(byte[] audioBytes, String key) throws IOException {
        RequestBody fileBody = RequestBody.create(MediaType.parse("audio/wav"), audioBytes);
        MultipartBody body = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", "audio.ogg", fileBody)
                .addFormDataPart("model", "whisper-large-v3")
                .build();

        Request request = new Request.Builder()
                .url("https://api.groq.com/openai/v1/audio/transcriptions")
                .header("Authorization", "Bearer " + key)
                .post(body)
                .build();

        Response resp = http.newCall(request).execute();
        String respStr = new String(resp.body().bytes(), StandardCharsets.UTF_8);
        if (!resp.isSuccessful()) {
            Client.warn("GroqAPIClient STT HTTP error {} body {}", resp.code(), respStr);
            return null;
        }

        try {
            JsonObject root = new JsonParser().parse(respStr).getAsJsonObject();
            if (root.has("text")) {
                return root.get("text").getAsString();
            }
        } catch (Exception e) {
            Client.error("GroqAPIClient STT parse failure", e);
        }
        return null;
    }

    private String chatCompletions(String userText, String key) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("model", "llama-3.3-70b-versatile");
        JsonArray messages = new JsonArray();
        JsonObject sys = new JsonObject();
        sys.addProperty("role", "system");
        /*
         * The assistant is expected to interpret voice commands directed at the
         * client.  The only output it should ever produce is a JSON object with
         * three keys:
         *   {"action":"<operation>", "reply":"<text>", "lang":"vi|en"}
         *
         * The <operation> string can be one of the following forms:
         *   "toggle <module>"            - flip the enabled state of a module
         *   "enable <module>"            - explicitly enable a module
         *   "disable <module>"           - explicitly disable a module
         *   "move <module> <direction>"  - reposition a HUD module on screen
         *
         * <direction> should be a short human description such as "left",
         * "top right" or "bottom center".  The code in VoiceManager will map
         * these keywords to AnchorPoint values.  The assistant may receive
         * Vietnamese or English input; it should still respond with one of the
         * above action strings.  Examples:
         *   {"action":"toggle cps","reply":"tắt cps rồi","lang":"vi"}
         *   {"action":"move cps left","reply":"đã chuyển sang trái","lang":"vi"}
         *
         * If no operation is required, the assistant may return an empty action
         * string.
         */
        sys.addProperty("content", "You are Echo 6, a helpful, witty, and intelligent AI assistant like J.A.R.V.I.S. Respond ONLY with JSON: {\\\"action\\\":\\\"<operation>\\\", \\\"reply\\\":\\\"<text>\\\", \\\"lang\\\":\\\"vi|en\\\"}.  Choose lang based on the language you detect in the user's speech (use 'vi' for Vietnamese, 'en' for English). Use action strings such as 'toggle <module>', 'enable <module>', 'disable <module>' or 'move <module> <direction>' where direction might be left/right/top/bottom/etc. Keep your conversational reply VERY CONCISE. Do not ramble.");
        messages.add(sys);
        JsonObject usr = new JsonObject();
        usr.addProperty("role", "user");
        usr.addProperty("content", userText);
        messages.add(usr);
        body.add("messages", messages);
        JsonObject rf = new JsonObject();
        rf.addProperty("type", "json_object");
        body.add("response_format", rf);

        RequestBody requestBody = RequestBody.create(MediaType.parse("application/json; charset=utf-8"), body.toString());
        Request request = new Request.Builder()
                .url("https://api.groq.com/openai/v1/chat/completions")
                .header("Authorization", "Bearer " + key)
                .header("Content-Type", "application/json")
                .post(requestBody)
                .build();

        Response resp = http.newCall(request).execute();
        String respStr = new String(resp.body().bytes(), StandardCharsets.UTF_8);
        if (!resp.isSuccessful()) {
            Client.warn("GroqAPIClient CHAT HTTP error {} body {}", resp.code(), respStr);
            return null;
        }
        try {
            JsonObject root = new JsonParser().parse(respStr).getAsJsonObject();
            if (root.has("choices")) {
                JsonArray choices = root.getAsJsonArray("choices");
                if (choices.size() > 0) {
                    JsonObject first = choices.get(0).getAsJsonObject();
                    if (first.has("message")) {
                        JsonObject msg = first.getAsJsonObject("message");
                        if (msg.has("content")) {
                            return msg.get("content").getAsString();
                        }
                    }
                }
            }
        } catch (Exception e) {
            Client.error("GroqAPIClient CHAT parse failure", e);
        }
        return null;
    }

    private String getEffectiveKey() {
        if (apiKey != null && !apiKey.isEmpty()) {
            return apiKey;
        }
        if (VoiceModule.INSTANCE != null) {
            Object obj = VoiceModule.INSTANCE.apiKey.getObject();
            if (obj != null) return obj.toString();
        }
        return null;
    }
}