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

    private void processAction(String action) {
        String a = action.trim();
        if (a.isEmpty()) return;

        a = a.replaceAll("(?i)di chuyển", "move");
        a = a.replaceAll("(?i)chuyển", "move");
        a = a.replaceAll("(?i)qua", "");

        String[] parts = a.split("\\s+", 2);
        String verb = parts[0].toLowerCase();
        String rest = parts.length > 1 ? parts[1].trim() : "";

        if (!rest.isEmpty()) {
            rest = rest.replaceAll("[_\\W]+", " ").trim();
            rest = rest.replaceAll("(?i)counter", "").trim();
            rest = rest.replaceAll("(?i)display", "").trim();
            rest = rest.replaceAll("(?i)module", "").trim();
            rest = rest.replaceAll(" +", " ");

            String lr = rest.toLowerCase();
            if (lr.contains("click") && lr.contains("second")) {
                rest = "cps";
            } else if (lr.contains("frame") && lr.contains("second")) {
                rest = "fps";
            }
        }

        Optional<Module> modOpt = rest.isEmpty() ? Optional.empty() : ModuleManager.INSTANCE.getModuleFuzzy(rest);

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
                    String[] parts2 = rest.split("\\s+", 2);
                    if (parts2.length >= 1) {
                        String key = parts2[0];
                        String dir = parts2.length > 1 ? parts2[1].toLowerCase() : "";
                        if (dir.startsWith("to ")) {
                            dir = dir.substring(3).trim();
                        }
                        AnchorPoint ap = anchorFromDirection(dir);
                        if (ap != null) {
                            ModuleManager.INSTANCE.getModule(key).ifPresent(m -> {
                                Position pos = ModuleConfig.INSTANCE.getPosition(m);
                                ModuleConfig.INSTANCE.setPosition(m, ap, pos.getX(), pos.getY());
                                if (Minecraft.getMinecraft().thePlayer != null) {
                                    Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("[Voice] moved " + m.displayName + " to " + ap.name() + " (offset " + pos.getX() + "," + pos.getY() + ")"));
                                }
                            });
                            ModuleConfig.INSTANCE.saveConfig();
                        }
                    }
                }
                return;
            default:
                ModuleManager.INSTANCE.toggleModule(a);
        }
    }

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

    public void onTick() {
        if (me.ethan.sceclient.features.modules.VoiceModule.INSTANCE == null || !me.ethan.sceclient.config.ModuleConfig.INSTANCE.isEnabled(me.ethan.sceclient.features.modules.VoiceModule.INSTANCE)) {
            return;
        }
        if (listening || isSpeaking()) {
            return;
        }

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
        CompletableFuture.supplyAsync(() -> {
            byte[] rawPcm = mic.captureAudio(3000);
            byte[] wavData = mic.addWavHeader(rawPcm);
            return apiClient.sendAudio(wavData);
        }, taskExecutor).thenAccept(json -> {
            handleResponse(json);
            listening = false;
            mic.flush();
        }).exceptionally(e -> {
            Client.error("VoiceManager: error in processing loop", e);
            listening = false;
            return null;
        });
    }

    private void handleResponse(String json) {
        if (json == null || json.isEmpty()) return;

        String rawText = json;
        try {
            JsonParser parser = new JsonParser();
            JsonObject root = parser.parse(json).getAsJsonObject();
            if (root.has("error")) return;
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
        } catch (Exception e) {}

        if (rawText.contains("```json")) {
            rawText = rawText.replace("```json", "").replace("```", "");
        }
        rawText = rawText.trim();

        String action = "";
        String reply = rawText;
        String lang = "en";

        try {
            if (rawText.startsWith("{")) {
                JsonParser parser = new JsonParser();
                JsonObject echoObj = parser.parse(rawText).getAsJsonObject();
                action = echoObj.has("action") ? echoObj.get("action").getAsString() : "";
                reply = echoObj.has("reply") ? echoObj.get("reply").getAsString() : "";
                lang = echoObj.has("lang") ? echoObj.get("lang").getAsString() : "en";
            }
        } catch (Exception e) {}

        if ("en".equals(lang) && reply.matches(".*[\u00C0-\u017F].*")) {
            lang = "vi";
        }

        final String act = action;
        final String rep = reply;
        final String language = lang;

        Minecraft.getMinecraft().addScheduledTask(() -> {
            if (act != null && !act.isEmpty()) {
                processAction(act);
            }
            if (!rep.isEmpty()) {
                if (Minecraft.getMinecraft().thePlayer != null) {
                    Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("[Echo 6] " + rep));
                }
                speak(rep, language);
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
                int vol = 100;
                if (me.ethan.sceclient.features.modules.VoiceModule.INSTANCE != null) {
                    vol = me.ethan.sceclient.features.modules.VoiceModule.INSTANCE.volume.getInt();
                }

                Minecraft.getMinecraft().addScheduledTask(() -> {
                    if (Minecraft.getMinecraft().thePlayer != null) {
                        Minecraft.getMinecraft().thePlayer.playSound("gui.button.press", 1.0F, 2.0F);
                    }
                });

                String safeText = text.replace("\"", "'").replace("\n", " ").replace("\r", "").trim();
                String ttsLang = "en";
                if ("vi".equalsIgnoreCase(lang)) ttsLang = "vi";
                String encodedText = java.net.URLEncoder.encode(safeText, "UTF-8");
                String ttsUrl = "https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob&tl=" + ttsLang + "&q=" + encodedText;

                java.io.File vbsFile = java.io.File.createTempFile("echo6_tts_cloud", ".vbs");
                vbsFile.deleteOnExit();
                
                java.io.OutputStreamWriter fw = new java.io.OutputStreamWriter(new java.io.FileOutputStream(vbsFile), java.nio.charset.StandardCharsets.UTF_16LE);
                fw.write("\uFEFF");
                
                String vbsScript = 
                    "Dim oPlayer\n" +
                    "Set oPlayer = CreateObject(\"WMPlayer.OCX.7\")\n" +
                    "oPlayer.URL = \"" + ttsUrl + "\"\n" +
                    "oPlayer.settings.volume = " + vol + "\n" +
                    "oPlayer.controls.play\n" +
                    "WScript.Sleep 500\n" +
                    "While oPlayer.playState <> 1\n" +
                    "  WScript.Sleep 100\n" +
                    "Wend\n" +
                    "oPlayer.close";
                
                fw.write(vbsScript);
                fw.close();

                ProcessBuilder pb = new ProcessBuilder("wscript", vbsFile.getAbsolutePath());
                pb.start().waitFor();
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                isSpeaking = false;
            }
        });
    }
}
