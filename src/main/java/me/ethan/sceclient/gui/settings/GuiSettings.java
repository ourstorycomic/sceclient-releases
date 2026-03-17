package me.ethan.sceclient.gui.settings;

import java.awt.Color;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import me.ethan.sceclient.Client;
import me.ethan.sceclient.config.GeneralConfig;
import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.SettingsManager;
import me.ethan.sceclient.gui.elements.Element;
import me.ethan.sceclient.gui.elements.ElementTextfield;
import me.ethan.sceclient.gui.elements.settings.SettingElement;
import me.ethan.sceclient.gui.elements.settings.SettingElementCheckbox;
import me.ethan.sceclient.gui.elements.settings.SettingElementKeybind;
import me.ethan.sceclient.gui.elements.settings.SettingElementSlider;
import me.ethan.sceclient.utils.ColorObject;
import me.ethan.sceclient.gui.elements.settings.color.SettingElementColor;
import me.ethan.sceclient.gui.elements.settings.mode.SettingElementMode;
import me.ethan.sceclient.gui.utils.GuiUtils;
import me.ethan.sceclient.utils.MathUtil;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.gui.GuiScreen;

public class GuiSettings extends GuiSceBase
{
    private int row;
    private int column;
    private LinkedHashSet<Setting> visibleSettings;
    public static int scrollState;

    public GuiSettings(final GuiScreen parentScreen) {
        super(parentScreen);
        this.currentTab = 4; // SETTINGS tab
    }
    
    @Override
    protected void initContent() {
        this.updateSearch();
    }

    private void updateSearch() {
        this.row = 1;
        this.column = 1;
        this.elements.clear();
        this.components.clear();

        final String searchTxt = (this.search != null) ? this.search.getText().toLowerCase() : "";
        this.visibleSettings = Optional.ofNullable(SettingsManager.INSTANCE.settings).orElse(Collections.emptySet()).stream()
                .filter(s -> s != null && (searchTxt.isEmpty() || s.getDescription().toLowerCase().contains(searchTxt)))
                .collect(Collectors.toCollection(LinkedHashSet::new));

        // Tăng giới hạn 1 cột lên 480 để tránh chữ đè chéo
        int maxCols = (this.contentWidth < 480) ? 1 : 2;

        this.visibleSettings.forEach(setting -> {
            int colX = (this.column == 1) ? 20 : (this.contentWidth / 2 + 5);
            if (maxCols == 1) colX = 20;

            // Bắt đầu từ hàng 2 để chừa chỗ cho Title
            this.addSetting(setting, this.contentStartX + colX, this.contentStartY + this.getRowHeight(this.row + 1, 28));
            
            ++this.column;
            if (this.column > maxCols) {
                this.column = 1;
                ++this.row;
            }
        });
        
        int scrollBottom = this.startY + this.windowHeight - this.padding;
        this.registerScroll(new GuiModules.Scroll(this.visibleSettings, this.width, this.height,
                this.contentStartY, scrollBottom,
                28, this.startX + this.windowWidth - 6, maxCols));
        this.setScrollState(GuiSettings.scrollState);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        super.keyTyped(typedChar, keyCode);
        if (this.search != null && this.search.isFocused()) {
            this.updateSearch();
        }
    }

    protected void addSetting(final Setting setting, final int x, final int y) {
        if (setting == null) return; 
        if (setting.hasValue()) {
            int maxCols = (this.contentWidth < 480) ? 1 : 2;
            int colWidth = this.contentWidth / maxCols;
            Element element = null;
            Setting.Type t = setting.getType();
            if (t == null) t = Setting.Type.DEFAULT;
            switch (t) {
                case COLOR: {
                    final AtomicBoolean found = new AtomicBoolean(false);
                    element = new SettingElementColor(x + 1, y + 1, 10, 10, colWidth - 40, 0, setting, (mainElement, expanded) -> {
                        if (expanded) {
                            this.expandScroll(37);
                        } else {
                            this.expandScroll(-37);
                        }
                        this.elements.forEach(settingElement -> {
                            if ((settingElement instanceof SettingElement) && (settingElement == mainElement || found.get())) {
                                found.set(true);
                                if (settingElement != mainElement) {
                                    settingElement.addOffsetToY(expanded ? 34 : -34);
                                }
                            }
                        });
                    }, (module, settingElement) -> setting.setValue(new ColorObject(GuiUtils.getRGB(((SettingElementColor)settingElement).color, ((SettingElementColor)settingElement).alpha), ((SettingElementColor)settingElement).chroma.active, (int)((SettingElementColor)settingElement).chromaSpeed.getDenormalized())), this);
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
                    element = new SettingElementKeybind(x + 1, y + 1, 10, 10, setting, (s, settingElement) -> setting.setValue(new me.ethan.sceclient.utils.KeyBinding(((SettingElementKeybind) settingElement).keycode)), this);
                    element.setXOffset((int)(Client.titleRenderer.getWidth(setting.getDescription()) + 4.0f));
                    break;
                }
                case MODE: {
                    int mode = setting.getInt();
                    int maxIndex = setting.getValue().size() - 2; 
                    if (mode < 0) mode = 0;
                    if (mode > maxIndex) {
                        mode = Math.max(0, maxIndex);
                        setting.setValue(mode); 
                    }
                    element = new SettingElementMode(x + 1, y + 1, colWidth - 130, 100, 10, mode, setting, (module, settingElement) -> setting.setValue(((SettingElementMode) settingElement).mode), this);
                    break;
                }
                case DEFAULT: {
                    element = new ElementTextfield(x + 1, y + 1, colWidth - 40, 10, (setting.hasValue() ? setting.getObject().toString() : ""), this) {
                        @Override
                        public void keyTyped(char typedChar, int keyCode) {
                            super.keyTyped(typedChar, keyCode);
                            setting.setValue(this.getText());
                        }
                    };
                    break;
                }
            }
            if (element != null) {
                this.elements.add(element);
            }
        }
    }
    
    @Override
    protected void drawContent(final int mouseX, final int mouseY, final float partialTicks) {
        int sc = this.getScrollState();
        GuiSettings.scrollState = sc;
        
        // Cập nhật vị trí Element theo Scroll
        int i = 0;
        int maxCols = (this.contentWidth < 480) ? 1 : 2;
        for (Element e : this.elements) {
            int r = i / maxCols;
            int c = i % maxCols;
            int colX = (c == 0) ? 20 : (this.contentWidth / 2 + 5);
            if (maxCols == 1) colX = 20;
            
            e.setX(this.contentStartX + colX);
            e.setY(this.contentStartY + this.getRowHeight(r + 2, 28) - sc);
            i++;
        }
    }

    @Override
    protected void drawStatic(int mouseX, int mouseY, float partialTicks) {
        // Title hạ thấp 5px
        Client.titleRenderer2.drawString("GENERAL SETTINGS", 
                this.contentStartX + 20, this.contentStartY + 5, new Color(200, 200, 200, 255).getRGB());
        GuiUtils.drawRect(this.contentStartX + 10, this.contentStartY + 19, this.contentStartX + this.contentWidth - 10, this.contentStartY + 20, new Color(255, 255, 255, 30).getRGB());
    }

    @Override
    protected void mouseClickedContent(int mouseX, int mouseY, int mouseButton) throws IOException {
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        GeneralConfig.INSTANCE.saveConfig();
        ModuleConfig.INSTANCE.saveConfig();
    }
    
    private int getRowHeight(int row, final int buttonHeight) {
        --row;
        return 15 + row * buttonHeight;
    }

    static {
        GuiSettings.scrollState = 0;
    }
}
