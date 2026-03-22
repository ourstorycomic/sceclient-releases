package me.ethan.sceclient.features.modules;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.utils.ChatColor;
import me.ethan.sceclient.utils.KeyBinding;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.CompletableFuture;

public class TranslateChat extends Module {
    public static TranslateChat INSTANCE;
    
    public final Setting targetLanguage;
    public final Setting translateKey;
    
    // Mapping display names to API language codes
    private static final String[] LANGUAGES = {"Vietnamese", "English", "Chinese", "Korean", "Japanese", "Spanish"};
    private static final String[] CODES = {"vi", "en", "zh-CN", "ko", "ja", "es"};

    public TranslateChat() {
        super("Translate Chat", Category.UTILITY);
        INSTANCE = this;
        
        this.targetLanguage = new Setting(this, "Target Language").setDefault("Vietnamese").setRange(LANGUAGES);
        this.translateKey = new Setting(this, "Translate Key").setDefault(new KeyBinding(0));
    }

    public void translate(String text) {
        if (text == null || text.trim().isEmpty()) return;

        // Strip color codes before sending to API
        String cleanText = ChatColor.stripColor(text);
        
        // Get target language code from setting
        String selectedLang = this.targetLanguage.getString();
        String targetCode = "vi"; // Default
        for (int i = 0; i < LANGUAGES.length; i++) {
            if (LANGUAGES[i].equalsIgnoreCase(selectedLang)) {
                targetCode = CODES[i];
                break;
            }
        }

        final String finalTargetCode = targetCode;
        final String finalSelectedLang = selectedLang;

        CompletableFuture.runAsync(() -> {
            try {
                String encodedText = URLEncoder.encode(cleanText, "UTF-8");
                String urlString = String.format("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=%s&dt=t&q=%s", 
                        finalTargetCode, encodedText);
                
                URL url = new URL(urlString);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");

                if (conn.getResponseCode() == 200) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    JsonElement jsonElement = new JsonParser().parse(reader);
                    
                    if (jsonElement != null && jsonElement.isJsonArray()) {
                        JsonArray outerArray = jsonElement.getAsJsonArray();
                        if (outerArray.size() > 0 && outerArray.get(0).isJsonArray()) {
                            JsonArray innerArray = outerArray.get(0).getAsJsonArray();
                            StringBuilder translatedResult = new StringBuilder();
                            
                            for (JsonElement element : innerArray) {
                                if (element.isJsonArray() && element.getAsJsonArray().size() > 0) {
                                    JsonElement resultPart = element.getAsJsonArray().get(0);
                                    if (!resultPart.isJsonNull()) {
                                        translatedResult.append(resultPart.getAsString());
                                    }
                                }
                            }
                            
                            String result = translatedResult.toString();
                            if (!result.isEmpty()) {
                                Minecraft.getMinecraft().addScheduledTask(() -> {
                                    if (Minecraft.getMinecraft().thePlayer != null) {
                                        String prefix = EnumChatFormatting.GRAY + "[" + EnumChatFormatting.AQUA + "Translate" + 
                                                EnumChatFormatting.GRAY + " - " + EnumChatFormatting.WHITE + finalSelectedLang + 
                                                EnumChatFormatting.GRAY + "] " + EnumChatFormatting.RESET;
                                        Minecraft.getMinecraft().thePlayer.addChatMessage(new ChatComponentText(prefix + result));
                                    }
                                });
                            }
                        }
                    }
                    reader.close();
                } else if (conn.getResponseCode() == 429) {
                    showError("Lỗi: Thao tác quá nhanh (HTTP 429)!");
                } else {
                    showError("Lỗi: Server trả về mã " + conn.getResponseCode());
                }
                conn.disconnect();
            } catch (Exception e) {
                showError("Lỗi: Thao tác quá nhanh hoặc không có kết nối!");
                e.printStackTrace();
            }
        });
    }

    private void showError(String message) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            if (Minecraft.getMinecraft().thePlayer != null) {
                Minecraft.getMinecraft().thePlayer.addChatMessage(new ChatComponentText(EnumChatFormatting.RED + "[Translate] " + message));
            }
        });
    }
}
