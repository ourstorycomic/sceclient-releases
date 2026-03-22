package me.ethan.sceclient.voice;

import me.ethan.sceclient.features.modules.VoiceModule;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;

public class GroqAPIClient {
    public String sendAudio(byte[] wavData) {
        try {
            String endpoint = VoiceModule.INSTANCE.getSelectedModelEndpoint();
            String apiKey = VoiceModule.INSTANCE.apiKey.getString();
            
            if (apiKey.isEmpty()) return "{\"error\": \"API Key missing\"}";
            
            URL url = new URL(endpoint + apiKey);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "audio/wav");
            
            try (OutputStream os = conn.getOutputStream()) {
                os.write(wavData);
            }
            
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            
            if (is == null) return "{\"error\": \"No response\"}";
            
            BufferedReader br = new BufferedReader(new InputStreamReader(is));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        } catch (Exception e) {
            return "{\"error\": \"" + e.getMessage() + "\"}";
        }
    }
}
