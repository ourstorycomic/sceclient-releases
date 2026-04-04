package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.config.utils.AnchorPoint;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.gui.settings.GuiHUDEditor;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.utils.Setting;
import java.awt.Color;
import me.ethan.sceclient.features.Module;

/**
 * ChatModule — configures chat appearance and position.
 * Extends IModuleRenderer so it appears in the HUD Editor and can be
 * dragged to any corner of the screen, just like FPS / CPS modules.
 * The actual chat rendering is still done by vanilla (MixinGuiNewChat
 * applies a glTranslate to shift it to the saved position).
 */
public class ChatModule extends IModuleRenderer
{
    public static ChatModule INSTANCE;
    public final Setting color;
    public final Setting shadow;
    public final Setting infiniteHistory;
    public final Setting showBackground;

    // Fixed size for the HUD-editor placeholder rectangle.
    private static final int CHAT_W = 160;
    private static final int CHAT_H = 44;

    public final Setting topDown;

    public ChatModule() {
        super("Chat", Module.Category.HUD); // display name "Chat" -> icon "chat.png"
        new Setting(this, "Style Options");
        this.color           = new Setting(this, "Color").setDefault(new Color(0, 0, 0, 50).getRGB(), 0);
        this.shadow          = new Setting(this, "Shadow").setDefault(true);
        this.showBackground  = new Setting(this, "Show Background").setDefault(true);
        this.infiniteHistory = new Setting(this, "Infinite History").setDefault(true);
        this.topDown         = new Setting(this, "Top Down").setDefault(false);
        // Default: bottom-left, matching vanilla chat position (x=2, y=screenH-48).
        // Config load overrides this if the user already saved a custom position.
        ModuleConfig.INSTANCE.setPosition(this, AnchorPoint.BOTTOM_LEFT, 2f, -48f);
        ChatModule.INSTANCE = this;
    }

    @Override 
    public int getWidth()  { 
        if (mc.ingameGUI == null || mc.ingameGUI.getChatGUI() == null) return CHAT_W;
        return mc.ingameGUI.getChatGUI().getChatWidth(); 
    }
    
    @Override 
    public int getHeight() { 
        if (mc.ingameGUI == null || mc.ingameGUI.getChatGUI() == null) return CHAT_H;
        
        // --- STABILITY FIX: Use fixed height in Editor to prevent "jumping" ---
        if (mc.currentScreen instanceof GuiHUDEditor) {
            return CHAT_H; // Standard 44 pixels for a stable hitbox
        }

        // Use accessor interface to count actually drawn lines for a tight hitbox in the editor.
        try {
            if (mc.ingameGUI.getChatGUI() instanceof me.ethan.sceclient.utils.accessor.IGuiNewChat) {
                me.ethan.sceclient.utils.accessor.IGuiNewChat accessor = (me.ethan.sceclient.utils.accessor.IGuiNewChat) mc.ingameGUI.getChatGUI();
                int lines = accessor.getDrawnChatLines().size();
                if (lines > 0) {
                    // Each line is roughly 9 pixels high.
                    return Math.max(CHAT_H, lines * 9 + 4);
                }
            }
        } catch (Exception ignored) {}

        return CHAT_H; 
    }

    /**
     * Called only by the HUD editor's ElementLocation – draws a placeholder
     * so the user can see and drag the chat window.
     */
    @Override
    public void render(float x, float y) {
        if (!(mc.currentScreen instanceof GuiHUDEditor)) return;
        int w = getWidth();
        int h = getHeight();
        
        // Draw the selection box (semi-transparent)
        GLRectUtils.drawRect(x, y, x + w, y + h, new Color(0, 0, 0, 50).getRGB());
        
        // Indicate that this is the chat area
        String label = "Chat Box";
        mc.fontRendererObj.drawStringWithShadow(label, x + w / 2f - mc.fontRendererObj.getStringWidth(label) / 2f, y + h / 2f - 4, 0xFFFFFFFF);
        
        // Show current scale
        float sc = me.ethan.sceclient.config.ModuleConfig.INSTANCE.getScale(this);
        if (sc != 1.0f) {
            String scLabel = String.format("%.1fx", sc);
            mc.fontRendererObj.drawStringWithShadow(scLabel, x + 2, y + 2, 0xFFFFF000);
        }

        // Red dot at the bottom-left (Anchor Point = ActualX/ActualY for BOTTOM_LEFT)
        GLRectUtils.drawRect(x, y + h - 1, x + 2, y + h + 1, 0xFFFF0000);
    }
}
