package me.ethan.sceclient.gui.settings;

import me.ethan.sceclient.Client;
import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.gui.elements.Element;
import me.ethan.sceclient.gui.elements.ElementTextfield;
import me.ethan.sceclient.gui.elements.settings.SettingElement;
import me.ethan.sceclient.gui.elements.settings.SettingElementCheckbox;
import me.ethan.sceclient.gui.elements.settings.SettingElementKeybind;
import me.ethan.sceclient.gui.elements.settings.SettingElementSlider;
import me.ethan.sceclient.gui.elements.settings.color.SettingElementColor;
import me.ethan.sceclient.utils.ColorObject;
import me.ethan.sceclient.gui.elements.settings.mode.SettingElementMode;
import me.ethan.sceclient.gui.utils.GuiUtils;
import me.ethan.sceclient.utils.MathUtil;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.gui.GuiScreen;
import java.awt.Color;
import java.io.IOException;
import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

public class GuiModuleSettings extends GuiSceBase
{
    private final Module module;
    private int row;
    private int column;

    private int gridLeft;
    private int gridTop;
    
    public GuiModuleSettings(final Module module, final GuiScreen parentScreen) {
        super(parentScreen);
        this.module = module;
        this.currentTab = 0; 
    }
    
    @Override
    protected void initContent() {
        this.row = 1;
        this.column = 1;
        this.elements.clear();
        this.components.clear();
        
        // Tăng giới hạn 1 cột lên 480 để tránh các text setting bị chồng chéo
        int maxCols = (this.contentWidth < 480) ? 1 : 2;

        Optional.ofNullable(this.module.settings).orElse(Collections.emptySet()).forEach(setting -> {
            if (setting == null) return;
            int colX = (this.column == 1) ? 30 : (this.contentWidth / 2 + 15);
            if (maxCols == 1) colX = 20;

            // Bắt đầu từ hàng 2 để chừa chỗ cho Title (Hàng 1 là title + separator)
            this.addSetting(setting, this.contentStartX + colX, this.contentStartY + this.getRowHeight(this.row + 1, 28));
            
            ++this.column;
            if (this.column > maxCols) {
                this.column = 1;
                ++this.row;
            }
        });
        
        int scrollBottom = this.startY + this.windowHeight - this.padding;
        this.registerScroll(new GuiModules.Scroll(this.elements, this.width, this.height,
                this.contentStartY + 25, scrollBottom,
                24, this.startX + this.windowWidth - 6, maxCols));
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
                    element = new SettingElementColor(x + 1, y + 1, 10, 10, 10, 0, setting, (mainElement, expanded) -> {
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
                    element.setXOffset(170);
                    break;
                }
                case CHECKBOX: {
                    element = new SettingElementCheckbox(x + 1, y + 6, 40, 13, setting, (module, settingElement) -> setting.setValue(!setting.getBoolean()), this);
                    element.setXOffset(150);
                    break;
                }
                case INT_SLIDER: {
                    element = new SettingElementSlider(x + 1, y + 9, 75, 5, setting.getRange(0), setting.getRange(1), setting.getRange(2), setting.getInt(), setting, (module, settingElement) -> setting.setValue((int)MathUtil.denormalizeValue(((SettingElementSlider) settingElement).sliderValue, setting.getRange(0), setting.getRange(1), setting.getRange(2))), this);
                    element.setXOffset(150);
                    break;
                }
                case FLOAT_SLIDER: {
                    element = new SettingElementSlider(x + 1, y + 9, 75, 5, setting.getRange(0), setting.getRange(1), setting.getRange(2), setting.getFloat(), setting, (module, settingElement) -> setting.setValue(MathUtil.denormalizeValue(((SettingElementSlider) settingElement).sliderValue, setting.getRange(0), setting.getRange(1), setting.getRange(2))), this);
                    element.setXOffset(150);
                    break;
                }
                case KEYBIND: {
                    element = new SettingElementKeybind(x + 1, y + 6, 10, 13, setting, (s, settingElement) -> setting.setValue(new me.ethan.sceclient.utils.KeyBinding(((SettingElementKeybind) settingElement).keycode)), this);
                    element.setXOffset(150);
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
                    element = new SettingElementMode(x + 1, y + 2, 150, 85, 20, mode, setting, (s, settingElement) -> setting.setValue(((SettingElementMode) settingElement).mode), this);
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
                    ((ElementTextfield)element).setShowIcon(false);
                    element.setXOffset(170);
                    break;
                }
            }
            if (element != null) {
                this.elements.add(element);
            }
        }
    }

    private static final net.minecraft.util.ResourceLocation RESET_ICON = new net.minecraft.util.ResourceLocation("sceclient/icons/reset.png");

    @Override
    protected void drawStatic(int mouseX, int mouseY, float partialTicks) {
        // Title hạ thấp xuống 5px so với mép Content Area để không bị Header che
        int titleY = 5; 
        // Lấy tên module - trim nếu quá dài
        String modName = this.mc.fontRendererObj.trimStringToWidth(this.module.displayName.toUpperCase() + " SETTINGS", this.contentWidth - 60);
        Client.titleRenderer2.drawString(modName, 
                this.contentStartX + 20, this.contentStartY + titleY, new Color(200, 200, 200, 255).getRGB());
        
        // --- GLOBAL RESET BUTTON ---
        int resetX = this.contentStartX + this.contentWidth - 30;
        int resetY = this.contentStartY + titleY + 2;
        this.mc.getTextureManager().bindTexture(RESET_ICON);
        boolean hovered = mouseX >= resetX && mouseX <= resetX + 12 && mouseY >= resetY && mouseY <= resetY + 12;
        GuiUtils.setGlColor(hovered ? Client.getMainColor(255) : 0xAAFFFFFF);
        GuiUtils.drawModalRectWithCustomSizedTexture(resetX, resetY, 0, 0, 12, 12, 12, 12);
        if (hovered) {
            this.drawToolTip("Reset all settings to default", mouseX, mouseY);
        }

        GuiUtils.drawRect(this.contentStartX + 10, this.contentStartY + titleY + 14, this.contentStartX + this.contentWidth - 10, this.contentStartY + titleY + 15, new Color(255, 255, 255, 30).getRGB());
    }

    @Override
    protected void drawContent(final int mouseX, final int mouseY, final float partialTicks) {
        int sc = this.getScrollState();
        // Cập nhật vị trí Element theo Scroll
        int i = 0;
        int maxCols = (this.contentWidth < 480) ? 1 : 2;
        for (Element e : this.elements) {
            int r = i / maxCols;
            int c = i % maxCols;
            int colX = (c == 0) ? 30 : (this.contentWidth / 2 + 15);
            if (maxCols == 1) colX = 20;
            
            e.setX(this.contentStartX + colX);
            // r + 1 thay vì r + 2 vì Scroll Top đã account cho 25px Title rồi
            e.setY(this.contentStartY + 25 + r * 24 - sc);
            i++;
        }
        
        if (this.module instanceof me.ethan.sceclient.features.modules.CrosshairModule) {
            me.ethan.sceclient.features.modules.CrosshairModule cm = (me.ethan.sceclient.features.modules.CrosshairModule)this.module;
            int cell = cm.customCellSize.getInt();
            int total = cell * 5;
            int panelRight  = this.startX + this.windowWidth;
            int panelBottom = this.startY + this.windowHeight;
            this.gridLeft = panelRight - total - 20;
            this.gridTop  = panelBottom - total - 25 - sc; 
            
            if (this.gridTop > this.contentStartY + 40) { // Chỉ vẽ nếu không bay quá Header
                Client.textRenderer.drawString("Custom Shape", this.gridLeft, this.gridTop - Client.textRenderer.FONT_HEIGHT - 2, new Color(180, 180, 180, 200).getRGB());
                GuiUtils.drawRect(this.gridLeft - 2, this.gridTop - 2, this.gridLeft + total + 2, this.gridTop + total + 2, new Color(20, 20, 20, 230).getRGB());
                for (int r = 0; r < 5; r++) {
                    for (int cl = 0; cl < 5; cl++) {
                        int gx = this.gridLeft + cl * cell;
                        int gy = this.gridTop + r * cell;
                        GuiUtils.drawRect(gx + 1, gy + 1, gx + cell - 1, gy + cell - 1, new Color(55, 55, 55, 240).getRGB());
                        if (cm.customPattern[r][cl]) {
                            GuiUtils.drawRect(gx + 1, gy + 1, gx + cell - 1, gy + cell - 1, new Color(240, 240, 240, 255).getRGB());
                        }
                        if (mouseX >= gx && mouseX < gx + cell && mouseY >= gy && mouseY < gy + cell) {
                            GuiUtils.drawRect(gx + 1, gy + 1, gx + cell - 1, gy + cell - 1, new Color(255, 255, 255, 40).getRGB());
                        }
                    }
                }
            }
        }
    }

    @Override
    protected void mouseClickedContent(int mouseX, int mouseY, int mouseButton) throws IOException {
        // --- GLOBAL RESET CLICK ---
        if (mouseButton == 0) {
            int resetX = this.contentStartX + this.contentWidth - 30;
            int resetY = this.contentStartY + 5 + 2; // Aligned with header icon
            if (mouseX >= resetX && mouseX <= resetX + 12 && mouseY >= resetY && mouseY <= resetY + 12) {
                this.module.resetSettings();
                this.mc.thePlayer.playSound("gui.button.press", 1, 1);
                this.initContent(); // Refresh elements to reflect new values
                return;
            }
        }

        if (this.module instanceof me.ethan.sceclient.features.modules.CrosshairModule && mouseButton == 0) {
            me.ethan.sceclient.features.modules.CrosshairModule cm = (me.ethan.sceclient.features.modules.CrosshairModule)this.module;
            int cell = cm.customCellSize.getInt();
            int total = cell * 5;
            if (mouseX >= this.gridLeft && mouseX < this.gridLeft + total && mouseY >= this.gridTop && mouseY < this.gridTop + total) {
                int col = (mouseX - this.gridLeft) / cell;
                int row = (mouseY - this.gridTop) / cell;
                if (row < 5 && col < 5) {
                    cm.customPattern[row][col] = !cm.customPattern[row][col];
                }
            }
        }
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        ModuleConfig.INSTANCE.saveConfig();
    }
    
    private int getRowHeight(int row, final int buttonHeight) {
        --row;
        return 15 + row * buttonHeight;
    }
}
