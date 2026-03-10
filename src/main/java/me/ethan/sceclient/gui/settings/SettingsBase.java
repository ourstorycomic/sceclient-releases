package me.ethan.sceclient.gui.settings;

import me.ethan.sceclient.gui.*;
import me.ethan.sceclient.gui.GuiScreen;
import net.minecraft.client.gui.*;
import me.ethan.sceclient.gui.components.*;
import me.ethan.sceclient.gui.utils.blur.*;
import java.awt.*;
import me.ethan.sceclient.gui.utils.*;
import me.ethan.sceclient.gui.elements.settings.color.*;
import java.util.concurrent.atomic.*;
import me.ethan.sceclient.gui.elements.*;
import me.ethan.sceclient.*;
import me.ethan.sceclient.gui.elements.settings.*;
import me.ethan.sceclient.utils.*;
import me.ethan.sceclient.gui.elements.settings.mode.*;
import org.lwjgl.input.Keyboard;

public abstract class SettingsBase extends GuiScreen
{
    private static int totalOffset;
    protected final net.minecraft.client.gui.GuiScreen parentScreen;
    protected ScaledResolution sr;
    private net.minecraft.client.gui.GuiScreen nextScreen;
    public static GuiScreen lastWindow;
    
    @Override
    public void initGui() {
        super.initGui();
        // allow keys to repeat when held (necessary for text fields)
        Keyboard.enableRepeatEvents(true);
        SettingsBase.totalOffset = 0;
        this.sr = new ScaledResolution(this.mc);
        // Clear before adding toolbar to prevent duplication on window resize
        this.components.clear();
        this.components.add(new ComponentToolbar(this.width / 2 - this.getWidth() / 2, this.height / 2 - this.getHeight() / 2, this.width / 2 - this.getWidth() / 2 + 16, this.height / 2 + this.getHeight() / 2, 3, 14, ComponentToolbar.Layout.VERTICAL).setOffset(1, 1).required(new ElementButtonIcon(14, 14, "icons/close.png", element -> this.nextGui(null)), ComponentToolbar.Position.POSITIVE).optional(new ElementButtonIcon(14, 14, "icons/home.png", element -> this.nextGui(this.parentScreen)), ComponentToolbar.Position.POSITIVE, this.parentScreen != null).optional(new ElementButtonIcon(14, 14, "icons/info.png", element -> {}), ComponentToolbar.Position.NEGATIVE, false).required(new ElementButtonIcon(14, 14, "modules/fps.png", element -> this.nextGui(new me.ethan.sceclient.cosmetics.gui.GuiCosmetics())), ComponentToolbar.Position.NEGATIVE).optional(new ElementButtonIcon(14, 14, "icons/settings.png", element -> this.nextGui(new GuiSettings(this))), ComponentToolbar.Position.NEGATIVE, !(this instanceof GuiSettings)).required(new ElementButtonIcon(14, 14, "icons/edit.png", element -> this.nextGui(new GuiHUDEditor(this))), ComponentToolbar.Position.NEGATIVE));
        BlurShader.INSTANCE.onGuiOpen(5.0f);
    }
    
    protected void drawBackground() {
        GuiUtils.drawRect(0, 0, this.width, this.height, new Color(0, 0, 0, 125).getRGB());
        GLRectUtils.drawRoundedRect(this.width / 2 - this.getWidth() / 2 + 18, this.height / 2 - this.getHeight() / 2, this.width / 2 + this.getWidth() / 2, this.height / 2 + this.getHeight() / 2, 5.0f, new Color(0, 0, 0, 140).getRGB());
        WatermarkRenderer.render(this.width, this.height);
    }
    
    @Override
    public void drawScreen(final int mouseX, final int mouseY, final float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
        this.enableInput = this.elements.stream().filter(element -> element instanceof SettingElementColor).noneMatch(element -> {
            final SettingElementColor color = (SettingElementColor) element;
            return color.colorPane.hovered || color.huePane.hovered || color.alphaPane.hovered;
        });
    }
    
    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        Keyboard.enableRepeatEvents(false);
        if (this.nextScreen == null || !(this.nextScreen instanceof SettingsBase) || this.nextScreen == this.parentScreen || this.parentScreen == null) {
            if (this.nextScreen != this.parentScreen) {
                GuiModules.scrollState = 0;
            }
            BlurShader.INSTANCE.onGuiClose();
        }
        SettingsBase.lastWindow = null;
        if (this instanceof GuiModuleSettings && this.nextScreen == null) {
            SettingsBase.lastWindow = this;
        }
        SettingsBase.totalOffset = 0;
    }
    
    protected void nextGui(final net.minecraft.client.gui.GuiScreen screen) {
        this.nextScreen = screen;
        this.mc.displayGuiScreen(screen);
    }
    
    protected int getWidth() {
        return Math.max(356, this.width - this.width / 3);
    }
    
    protected int getHeight() {
        return this.height - this.height / 3;
    }
    
    protected void addSetting(final Setting setting, final int x, final int y) {
        if (setting == null) return; // safety check
        if (setting.hasValue()) {
            Element element = null;
            Setting.Type t = setting.getType();
            if (t == null) t = Setting.Type.DEFAULT;
            switch (t) {
                case COLOR: {
                    final AtomicBoolean found = new AtomicBoolean(false);
                    element = new SettingElementColor(x + 1, y + 1, 10, 10, this.getWidth() - 100, 0, setting, (mainElement, expanded) -> {
                        if (expanded) {
                            SettingsBase.totalOffset += 34;
                            this.expandScroll(37);
                        }
                        else {
                            SettingsBase.totalOffset -= 34;
                            this.expandScroll(-37);
                        }
                        this.elements.forEach(settingElement -> {
                            if ((settingElement instanceof SettingElement || settingElement instanceof ElementCategory) && (settingElement == mainElement || found.get())) {
                                found.set(true);
                                if (settingElement != mainElement) {
                                    settingElement.addOffsetToY(expanded ? 34 : -34);
                                }
                            }
                        });
                    }, (module, settingElement) -> module.setValue(new ColorObject(GuiUtils.getRGB(((SettingElementColor)settingElement).color, ((SettingElementColor)settingElement).alpha), ((SettingElementColor)settingElement).chroma.active, (int)((SettingElementColor)settingElement).chromaSpeed.getDenormalized())), this);
                    break;
                }
                case CHECKBOX: {
                    element = new SettingElementCheckbox(x + 1, y + 1, 10, 10, setting, (module, settingElement) -> setting.setValue(!setting.getBoolean()), this);
                    break;
                }
                case INT_SLIDER: {
                    element = new SettingElementSlider(x + 1, y + 4, 75, 5, setting.getRange(0), setting.getRange(1), setting.getRange(2), setting.getInt(), setting, (module, settingElement) -> setting.setValue((int)MathUtil.denormalizeValue(((SettingElementSlider) settingElement).sliderValue, setting.getRange(0), setting.getRange(1), setting.getRange(2))), this);
                    element.setXOffset((int)Client.titleRenderer.getWidth(setting.getDescription()) + 6);
                    break;
                }
                case FLOAT_SLIDER: {
                    element = new SettingElementSlider(x + 1, y + 4, 75, 5, setting.getRange(0), setting.getRange(1), setting.getRange(2), setting.getFloat(), setting, (module, settingElement) -> setting.setValue(MathUtil.denormalizeValue(((SettingElementSlider) settingElement).sliderValue, setting.getRange(0), setting.getRange(1), setting.getRange(2))), this);
                    element.setXOffset((int)Client.titleRenderer.getWidth(setting.getDescription()) + 6);
                    break;
                }
                case KEYBIND: {
                    element = new SettingElementKeybind(x + 1, y + 1, 10, 10, setting, (module, settingElement) -> setting.setValue(new KeyBinding(((SettingElementKeybind) settingElement).keycode)), this);
                    element.setXOffset((int)(Client.titleRenderer.getWidth(setting.getDescription()) + 4.0f));
                    break;
                }
                case MODE: {
                    // ensure numeric index is within bounds (setting.value contains [index, choice0, choice1...])
                    int mode = setting.getInt();
                    int maxIndex = setting.getValue().size() - 2; // -1 for zero entry, -1 for zero-based
                    if (mode < 0) mode = 0;
                    if (mode > maxIndex) {
                        mode = Math.max(0, maxIndex);
                        setting.setValue(mode); // correct stored value
                    }
                    element = new SettingElementMode(x + 1, y + 1, this.getWidth() - 145, 100, 10, mode, setting, (module, settingElement) -> setting.setValue(((SettingElementMode) settingElement).mode), this);
                    break;
                }
                case DEFAULT: {
                    // generic text input; use ElementTextfield and sync on typing
                    element = new ElementTextfield(x + 1, y + 1, this.getWidth() - 50, 10, (setting.hasValue() ? setting.getObject().toString() : ""), this) {
                        @Override
                        public void keyTyped(char typedChar, int keyCode) {
                            super.keyTyped(typedChar, keyCode);
                            // update setting whenever text changes
                            setting.setValue(this.getText());
                        }
                    };
                    break;
                }
            }
            if (element == null) {
                return;
            }
            this.elements.add(element);
        }
        else {
            this.elements.add(new ElementCategory(x - 7, y + 3, 0, 10, setting.getDescription(), true));
        }
    }
    
    public SettingsBase(final net.minecraft.client.gui.GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }
}
