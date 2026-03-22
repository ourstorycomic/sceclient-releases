package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.config.utils.AnchorPoint;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.gui.settings.GuiHUDEditor;
import me.ethan.sceclient.gui.utils.GLRectUtils;
import me.ethan.sceclient.utils.Setting;
import java.awt.Color;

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
        super("Chat");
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

    @Override public int getWidth()  { return CHAT_W; }
    @Override public int getHeight() { return CHAT_H; }

    /**
     * Called only by the HUD editor's ElementLocation – draws a placeholder
     * so the user can see and drag the chat window.
     * During normal gameplay Client.onRenderOverlay early-returns for HUD editor,
     * so vanilla chat rendering (shifted by MixinGuiNewChat) is used instead.
     */
    @Override
    public void render(float x, float y) {
        if (!(mc.currentScreen instanceof GuiHUDEditor)) return;
        GLRectUtils.drawRect(x, y, x + CHAT_W, y + CHAT_H, new Color(0, 0, 0, 80).getRGB());
        mc.fontRendererObj.drawStringWithShadow("Chat", x + 4, y + CHAT_H / 2f - 4, 0xFFFFFFFF);
    }
}
