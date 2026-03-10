package me.ethan.sceclient.voice;

import me.ethan.sceclient.features.ModuleManager;
import me.ethan.sceclient.Client;
import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.config.utils.AnchorPoint;
import me.ethan.sceclient.config.utils.Position;
import net.minecraft.client.Minecraft;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class VoiceManager {
    private static VoiceManager instance;
    private final ExecutorService taskExecutor;
    private final MicrophoneHandler mic;
    private final GroqAPIClient apiClient;
    private volatile boolean listening;
    private volatile boolean isSpeaking = false;

    private VoiceManager() {
        taskExecutor = Executors.newCachedThreadPool(r -> new Thread(r, "VoiceAI-Task"));
        mic = new MicrophoneHandler();
        apiClient = new GroqAPIClient();
        listening = false;
    }

    public static synchronized VoiceManager getInstance() {
        if (instance == null) {
            instance = new VoiceManager();
        }
        return instance;
    }

    public void startListening() {
        listenAndProcess();
    }

    /**
     * Interpret an "action" string produced by the LLM.  Supported formats:
     *   toggle <module>        - flip state
     *   enable <module>        - explicitly enable
     *   disable <module>       - explicitly disable
     *   move <module> <dir>    - position HUD module
     */
    private void processAction(String action) {
        String a = action.trim();
        if (a.isEmpty()) return;

        // Pre-normalise some multi-word Vietnamese verbs so they look like a
        // single token.  This keeps the later split/breakdown logic simple.
        a = a.replaceAll("(?i)di chuyển", "move");
        a = a.replaceAll("(?i)chuyển", "move");
        a = a.replaceAll("(?i)qua", ""); // direction word handled separately

        // split first word
        String[] parts = a.split("\\s+", 2);
        String verb = parts[0].toLowerCase();
        String rest = parts.length > 1 ? parts[1].trim() : "";

        // sanitize the target module name a bit before lookup.  remove
        // punctuation/underscores and drop common words users might speak.
        if (!rest.isEmpty()) {
            rest = rest.replaceAll("[_\\W]+", " ").trim();
            rest = rest.replaceAll("(?i)counter", "").trim();
            rest = rest.replaceAll("(?i)display", "").trim();
            rest = rest.replaceAll("(?i)module", "").trim();
            rest = rest.replaceAll(" +", " "); // collapse spaces

            // map verbose phrases to simple keys
            String lr = rest.toLowerCase();
            if (lr.contains("click") && lr.contains("second")) {
                rest = "cps";
            } else if (lr.contains("frame") && lr.contains("second")) {
                rest = "fps";
            }
        }

        Client.debug("VoiceManager.processAction verb={} rest='{}'", verb, rest);

        // look up module once and reuse result
        Optional<Module> modOpt = rest.isEmpty() ? Optional.empty() : ModuleManager.INSTANCE.getModuleFuzzy(rest);
        if (!modOpt.isPresent() && !rest.isEmpty()) {
            Client.warn("VoiceManager.processAction: no module matched '{}'", rest);
        }

        switch (verb) {
            case "toggle":
            case "tắt":
            case "bật":
                if (modOpt.isPresent()) {
                    Module m = modOpt.get();
                    ModuleManager.INSTANCE.toggleModule(m.displayName);
                    ModuleConfig.INSTANCE.saveConfig();
                    sendModuleStateMessage(m);
                }
                return;
            case "enable":
            case "on":
                if (modOpt.isPresent()) {
                    Module m = modOpt.get();
                    ModuleConfig.INSTANCE.setEnabled(m, true);
                    ModuleConfig.INSTANCE.saveConfig();
                    sendModuleStateMessage(m);
                }
                return;
            case "disable":
            case "off":
                if (modOpt.isPresent()) {
                    Module m = modOpt.get();
                    ModuleConfig.INSTANCE.setEnabled(m, false);
                    ModuleConfig.INSTANCE.saveConfig();
                    sendModuleStateMessage(m);
                }
                return;
            case "move":
            case "di":
                if (!rest.isEmpty()) {
                    // rest should contain module name followed by direction words
                    String[] parts2 = rest.split("\\s+", 2);
                    if (parts2.length >= 1) {
                        String key = parts2[0];
                        String dir = parts2.length > 1 ? parts2[1].toLowerCase() : "";
                        // remove leading "to" if present
                        if (dir.startsWith("to ")) {
                            dir = dir.substring(3).trim();
                        }
                        AnchorPoint ap = anchorFromDirection(dir);
                        Client.debug("move direction parsed '{}' -> anchor {}", dir, ap);
                        if (ap != null) {
                            ModuleManager.INSTANCE.getModule(key).ifPresent(m -> {
                                // preserve existing offsets
                                Position pos = ModuleConfig.INSTANCE.getPosition(m);
                                ModuleConfig.INSTANCE.setPosition(m, ap, pos.getX(), pos.getY());
                                // chat feedback
                                if (Minecraft.getMinecraft().thePlayer != null) {
                                    Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("[Voice] moved " + m.displayName + " to " + ap.name() + " (offset " + pos.getX() + "," + pos.getY() + ")"));
                                }
                            });
                            ModuleConfig.INSTANCE.saveConfig();
                        } else {
                            Client.warn("VoiceManager.processAction: unknown direction '{}'", dir);
                        }
                    }
                }
                return;
            default:
                // no recognised verb, fall back to simple toggle by full string
                ModuleManager.INSTANCE.toggleModule(a);
        }
    }

    /**
     * Convert a human direction phrase to an AnchorPoint.  Supports a few
     * common English/Vietnamese variants.
     */
    private AnchorPoint anchorFromDirection(String dir) {
        if (dir == null) return null;
        dir = dir.trim().toLowerCase();
        switch (dir) {
            case "left":
            case "left side":
            case "left-hand":
            case "bên trái":
            case "trái":
                return AnchorPoint.CENTER_LEFT;
            case "right":
            case "right side":
            case "bên phải":
            case "phải":
                return AnchorPoint.CENTER_RIGHT;
            case "top":
            case "above":
            case "trên":
            case "lên trên":
                return AnchorPoint.TOP_CENTER;
            case "bottom":
            case "below":
            case "dưới":
            case "bên dưới":
                return AnchorPoint.BOTTOM_CENTER;
            case "top left":
            case "top-left":
            case "trên trái":
                return AnchorPoint.TOP_LEFT;
            case "top right":
            case "top-right":
            case "trên phải":
                return AnchorPoint.TOP_RIGHT;
            case "bottom left":
            case "bottom-left":
            case "dưới trái":
                return AnchorPoint.BOTTOM_LEFT;
            case "bottom right":
            case "bottom-right":
            case "dưới phải":
                return AnchorPoint.BOTTOM_RIGHT;
            case "center":
            case "middle":
            case "giữa":
                return AnchorPoint.CENTER;
            default:
                return null;
        }
    }

    public boolean isSpeaking() {
        return isSpeaking;
    }

    /**
     * This method should be called every game tick to check for wake-word activation.
     */
    public void onTick() {
        // Debug: Kiểm tra xem hàm này có được gọi không
        Client.debug("VoiceManager.onTick() running... (Module Instance: {})", (me.ethan.sceclient.features.modules.VoiceModule.INSTANCE != null));

        // Do nothing if the module is disabled in the config.
        if (me.ethan.sceclient.features.modules.VoiceModule.INSTANCE == null || !me.ethan.sceclient.config.ModuleConfig.INSTANCE.isEnabled(me.ethan.sceclient.features.modules.VoiceModule.INSTANCE)) {
            return;
        }
        // If we are already processing a command or the AI is speaking, don't listen for another one.
        if (listening || isSpeaking()) {
            return;
        }

        // Continuously check for a wake word (either by voice activity or the configured
        // keybind / 'V' fallback) and start listening when triggered.
        if (mic.checkForWakeWord()) {
            startListening();
        }
    }

    private void listenAndProcess() {
        if (listening) return;
        listening = true;
        if (Minecraft.getMinecraft().thePlayer != null) {
            Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("[Voice] processing audio..."));
        }
        Client.debug("VoiceManager: starting audio capture and send");
        // use lambdas for clarity and correct Supplier package
        CompletableFuture.supplyAsync(() -> {
            byte[] rawPcm = mic.captureAudio(3000); // 3 seconds capture
            // Wrap in WAV header so Groq API understands it (same audio requirement)
            byte[] wavData = mic.addWavHeader(rawPcm);
            
            // Debug: Save captured audio to file for testing
            try (java.io.FileOutputStream fos = new java.io.FileOutputStream("echo6_test_mic.ogg")) {
                fos.write(wavData);
                Client.info("VoiceManager: Saved debug audio to echo6_test_mic.ogg");
            } catch (Exception e) {
                Client.error("VoiceManager: Failed to save debug audio", e);
            }
            
            return apiClient.sendAudio(wavData);
        }, taskExecutor).thenAccept(json -> {
            Client.debug("VoiceManager: received response {}", json);
            handleResponse(json);
            // log to chat
            if (Minecraft.getMinecraft().thePlayer != null) {
                Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("[Voice] response: " + json));
            }
            listening = false;
            mic.flush(); // clear old audio from buffer
        }).exceptionally(e -> {
            Client.error("VoiceManager: error in processing loop", e);
            listening = false;
            return null;
        });
    }

    private void handleResponse(String json) {
        // existing code...
        if (json == null || json.isEmpty()) {
            if (Minecraft.getMinecraft().thePlayer != null) {
                Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("[Voice] no response from API (check key/network)"));
            }
            Client.warn("VoiceManager: empty JSON response");
            return;
        }

        // 1. Extract raw text from Groq response structure
        String rawText = json;
        try {
            JsonParser parser = new JsonParser();
            JsonObject root = parser.parse(json).getAsJsonObject();
            
            // Check for API errors (like 429 Quota Exceeded)
            if (root.has("error")) {
                JsonObject err = root.getAsJsonObject("error");
                String msg = err.has("message") ? err.get("message").getAsString() : "Unknown error";
                if (Minecraft.getMinecraft().thePlayer != null) {
                    Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("§c[Voice Error] " + msg));
                }
                return;
            }

            if (root.has("candidates")) {
                JsonArray candidates = root.getAsJsonArray("candidates");
                if (candidates.size() > 0) {
                    JsonObject content = candidates.get(0).getAsJsonObject().getAsJsonObject("content");
                    if (content != null && content.has("parts")) {
                        JsonArray parts = content.getAsJsonArray("parts");
                        if (parts.size() > 0) {
                            rawText = parts.get(0).getAsJsonObject().get("text").getAsString();
                        }
                    }
                }
            }
        } catch (Exception e) {
            Client.error("VoiceManager: failed to parse API response structure", e);
        }

        // 2. Clean Markdown code blocks if present
        if (rawText.contains("```json")) {
            rawText = rawText.replace("```json", "").replace("```", "");
        }
        rawText = rawText.trim();

        // 3. Parse Echo 6 JSON format
        String action = "";
        String reply = rawText;
        String lang = "en"; // default

        try {
            if (rawText.startsWith("{")) {
                JsonParser parser = new JsonParser();
                JsonObject echoObj = parser.parse(rawText).getAsJsonObject();
                action = echoObj.has("action") ? echoObj.get("action").getAsString() : "";
                reply = echoObj.has("reply") ? echoObj.get("reply").getAsString() : "";
                lang = echoObj.has("lang") ? echoObj.get("lang").getAsString() : "en";
            }
        } catch (Exception e) {
            Client.warn("VoiceManager: response was not valid JSON, using raw text");
        }

        // if language still default 'en' but reply contains Vietnamese characters,
        // assume Vietnamese so TTS uses correct voice.
        if ("en".equals(lang) && reply.matches(".*[\u00C0-\u017F].*")) {
            lang = "vi";
        }

        final String act = action;
        final String rep = reply;
        final String language = lang;

        // schedule on main thread
        Minecraft.getMinecraft().addScheduledTask(new Runnable() {
            @Override
            public void run() {
                if (act != null && !act.isEmpty()) {
                    processAction(act);
                }
                if (!rep.isEmpty()) {
                    // show reply text and play a small positive sound
                    if (Minecraft.getMinecraft().thePlayer != null) {
                        Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("[Echo 6] " + rep));
                    }
                    // Speak the reply using TTS
                    speak(rep, language);
                }
            }
        });
    }

    private void sendModuleStateMessage(Module m) {
        if (Minecraft.getMinecraft().thePlayer != null) {
            boolean enabled = ModuleConfig.INSTANCE.isEnabled(m);
            Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("[Voice] (internal) " + m.displayName + " = " + enabled));
        }
    }

    private void speak(String text, String lang) {
        taskExecutor.submit(() -> {
            try {
                isSpeaking = true;
                // Get volume setting (Default 100 if not set)
                // NOTE: You need to add 'public final Setting volume;' to your VoiceModule class!
                int vol = 100;
                if (me.ethan.sceclient.features.modules.VoiceModule.INSTANCE != null) {
                    vol = me.ethan.sceclient.features.modules.VoiceModule.INSTANCE.volume.getInt();
                }

                // Tiếng bíp UI khi AI bắt đầu nói
                Minecraft.getMinecraft().addScheduledTask(() -> {
                    if (Minecraft.getMinecraft().thePlayer != null) {
                        Minecraft.getMinecraft().thePlayer.playSound("gui.button.press", 1.0F, 2.0F);
                    }
                });

                // 1. DỌN DẸP TUYỆT ĐỐI ký tự xuống dòng và ngoặc kép - THỦ PHẠM GÂY CRASH
                String safeText = text.replace("\"", "'").replace("\n", " ").replace("\r", "").trim();
                
                // 2. Encode URL cho Google Translate TTS (Cloud TTS)
                String ttsLang = "en";
                if ("vi".equalsIgnoreCase(lang)) {
                    ttsLang = "vi";
                }
                String encodedText = java.net.URLEncoder.encode(safeText, "UTF-8");
                // client=tw-ob giúp bypass captcha cho các request đơn giản
                String ttsUrl = "https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob&tl=" + ttsLang + "&q=" + encodedText;

                java.io.File vbsFile = java.io.File.createTempFile("echo6_tts_cloud", ".vbs");
                vbsFile.deleteOnExit();
                
                // 3. Sử dụng VBScript + Windows Media Player Object để phát URL (MP3)
                java.io.OutputStreamWriter fw = new java.io.OutputStreamWriter(new java.io.FileOutputStream(vbsFile), java.nio.charset.StandardCharsets.UTF_16LE);
                fw.write("\uFEFF"); // Write BOM for UTF-16
                
                String vbsScript = 
                    "Dim oPlayer\n" +
                    "Set oPlayer = CreateObject(\"WMPlayer.OCX.7\")\n" +
                    "oPlayer.URL = \"" + ttsUrl + "\"\n" +
                    "oPlayer.settings.volume = " + vol + "\n" +
                    "oPlayer.controls.play\n" +
                    "WScript.Sleep 500\n" + // Đợi một chút để bắt đầu buffer
                    "While oPlayer.playState <> 1\n" + // 1 = Stopped. Vòng lặp giữ script chạy đến khi nói xong
                    "  WScript.Sleep 100\n" +
                    "Wend\n" +
                    "oPlayer.close";
                
                fw.write(vbsScript);
                fw.close();

                // Chạy ngầm VBScript
                ProcessBuilder pb = new ProcessBuilder("wscript", vbsFile.getAbsolutePath());
                pb.start().waitFor();
            } catch (Exception e) {
                e.printStackTrace();
                if (Minecraft.getMinecraft().thePlayer != null) {
                    Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("§c[Echo 6] TTS Error: " + e.getMessage()));
                }
            } finally {
                isSpeaking = false;
            }
        });
    }
}