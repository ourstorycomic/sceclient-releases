package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.utils.KeyBinding;
import me.ethan.sceclient.utils.Setting;
import me.ethan.sceclient.voice.VoiceManager;

import java.util.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentText;

public class VoiceModule extends IModuleRenderer {
    public static VoiceModule INSTANCE;
    public final Setting apiKey;
    public final Setting volume;
    public final Setting keybind;
    public final Setting model;

    // available endpoint map; order preserved
    public static final LinkedHashMap<String,String> MODEL_URLS;
    static {
        MODEL_URLS = new LinkedHashMap<>();
        // Groq model endpoints (replace with actual values as Groq publishes them)
        MODEL_URLS.put("groq-base", "https://api.groq.ai/v1/models/groq-base/outputs?key=");
        MODEL_URLS.put("groq-2-jumbo", "https://api.groq.ai/v1/models/groq-2-jumbo/outputs?key=");
        MODEL_URLS.put("groq-chat-lite", "https://api.groq.ai/v1/models/groq-chat-lite/outputs?key=");
        // additional Groq models can be added similarly
    }

    public VoiceModule() {
        super("Voice AI", Category.COMBAT);
        this.apiKey = new Setting(this, "API Key", "voice.apikey").setDefault("");
        this.volume = new Setting(this, "Volume").setDefault(100).setRange(0, 100, 1);
        this.keybind = new Setting(this, "Keybind", "voice.keybind").setDefault(new KeyBinding(Keyboard.KEY_V));
        new Setting(this, "Model Options");
        // store numeric index (0 = first entry) to satisfy existing GUI code
        this.model = new Setting(this, "Model", "voice.model").setDefault(0).setRange(VoiceModule.MODEL_URLS.keySet().toArray(new String[0]));
        VoiceModule.INSTANCE = this;
    }

    public void onTick() {
        // Guard: keybind and wake-word detection only work while in-game with no GUI open.
        // This blocks activation during main menu, chat, inventory, or any other screen.
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.currentScreen != null) return;

        VoiceManager.getInstance().onTick();
    }

    /**
     * Return the currently selected model endpoint (URL prefix including key parameter).
     * If the selection is invalid, fall back to the first available Groq URL.
     */
    public String getSelectedModelEndpoint() {
        String name = getSelectedModelName();
        if (name != null && MODEL_URLS.containsKey(name)) {
            return MODEL_URLS.get(name);
        }
        // default -> first entry in map
        if (!MODEL_URLS.isEmpty()) {
            return MODEL_URLS.values().iterator().next();
        }
        return "";
    }

    public String getSelectedModelName() {
        if (this.model != null) {
            Object obj = this.model.getObject();
            if (obj instanceof Number) {
                int idx = ((Number) obj).intValue();
                int i = 0;
                for (String k : MODEL_URLS.keySet()) {
                    if (i == idx) return k;
                    i++;
                }
            }
        }
        return null;
    }

    /**
     * Advance the model selection to the next available option (wraps).
     * Returns the new model name or null if something went wrong.
     */
    public String cycleModel() {
        if (this.model == null) return null;
        Object obj = this.model.getObject();
        int idx = 0;
        if (obj instanceof Number) idx = ((Number) obj).intValue();
        int size = MODEL_URLS.size();
        if (size == 0) return null;
        idx = (idx + 1) % size;
        this.model.setValue(idx);
        String newName = getSelectedModelName();
        if (Minecraft.getMinecraft().thePlayer != null) {
            Minecraft.getMinecraft().thePlayer.addChatMessage(new ChatComponentText("[Voice] switched model to " + newName));
        }
        return newName;
    }

    @Override
    public int getWidth() {
        return 100;
    }

    @Override
    public int getHeight() {
        return 20;
    }

    @Override
    public void render(float x, float y) {
        boolean speaking = VoiceManager.getInstance().isSpeaking();

        if (!speaking) {
            // Only show widget when AI is speaking; in HUD editor show dim baseline for positioning
            if (!(Minecraft.getMinecraft().currentScreen instanceof me.ethan.sceclient.gui.settings.GuiHUDEditor)) {
                return;
            }
            GlStateManager.pushMatrix();
            GlStateManager.enableBlend();
            GlStateManager.disableTexture2D();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            float centerY = y + getHeight() / 2.0f;
            Tessellator tessellator = Tessellator.getInstance();
            WorldRenderer worldrenderer = tessellator.getWorldRenderer();
            worldrenderer.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
            worldrenderer.pos(x + 2, centerY, 0.0D).color(0.0f, 0.7f, 0.8f, 0.35f).endVertex();
            worldrenderer.pos(x + getWidth() - 2, centerY, 0.0D).color(0.0f, 0.7f, 0.8f, 0.35f).endVertex();
            tessellator.draw();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
            return;
        }

        // Speaking: render pulsing sine waves
        long time = System.currentTimeMillis();
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        float centerY = y + getHeight() / 2.0f;
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 0.006f);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer worldrenderer = tessellator.getWorldRenderer();

        // Layer 1 – primary (cyan, full amplitude × pulse)
        worldrenderer.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        float phaseShift = (float)(time * 0.008f);
        for (int i = 0; i <= 60; i++) {
            float norm = i / 60.0f;
            float wx = x + 2 + norm * (getWidth() - 4);
            float taper = (float) Math.sin(norm * Math.PI);
            float waveY = (float) Math.sin(norm * (float)(Math.PI * 3) + phaseShift) * 7.0f * taper * pulse;
            worldrenderer.pos(wx, centerY + waveY, 0.0D).color(0.0f, 1.0f, 1.0f, 0.9f).endVertex();
        }
        tessellator.draw();

        // Layer 2 – secondary (lighter, faster phase)
        worldrenderer.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        float phase2 = (float)(time * 0.013f) + 1.5f;
        float pulse2 = 0.5f + 0.5f * (float) Math.sin(time * 0.006f + Math.PI * 0.7);
        for (int i = 0; i <= 60; i++) {
            float norm = i / 60.0f;
            float wx = x + 2 + norm * (getWidth() - 4);
            float taper = (float) Math.sin(norm * Math.PI);
            float waveY = (float) Math.sin(norm * (float)(Math.PI * 5) + phase2) * 4.0f * taper * pulse2;
            worldrenderer.pos(wx, centerY + waveY, 0.0D).color(0.3f, 0.9f, 1.0f, 0.5f).endVertex();
        }
        tessellator.draw();

        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    @Override
    public net.minecraft.util.ResourceLocation getIcon() {
        return new net.minecraft.util.ResourceLocation("sceclient/icons/modules/voice.png");
    }
}