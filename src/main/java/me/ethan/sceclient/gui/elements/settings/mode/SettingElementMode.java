package me.ethan.sceclient.gui.elements.settings.mode;

import me.ethan.sceclient.gui.elements.settings.*;
import me.ethan.sceclient.utils.*;
import java.util.function.*;
import me.ethan.sceclient.gui.*;
import me.ethan.sceclient.*;

public class SettingElementMode extends SettingElement
{
    private final SettingElementModeButton prev;
    private final SettingElementModeButton next;
    public int mode;
    
    public SettingElementMode(final int x, final int y, final int xOffset, final int width, final int height, final int mode, final Setting setting, final BiConsumer<Setting, SettingElement> consumer, final GuiScreen parent) {
        super(x, y, width, height, setting, consumer, parent);
        this.mode = mode;
        this.setXOffset(xOffset);
        this.setXOffset(xOffset);
        this.front = true;
        
        // Căn giữa nút prev/next theo chiều dọc (height 10/10)
        int btnY = this.getY() + (height - 10) / 2;
        this.prev = new SettingElementModeButton(this.getX(), btnY, 10, 10, false, setting, (n, n1) -> {
            --this.mode;
            this.updateMode();
            if (this.consumer != null && n1 instanceof SettingElementModeButton) {
                this.consumer.accept(this.setting, this);
            }
        });
        this.next = new SettingElementModeButton(this.getX() + width - 10, btnY, 10, 10, true, setting, (n, n1) -> {
            ++this.mode;
            this.updateMode();
            if (this.consumer != null && n1 instanceof SettingElementModeButton) {
                this.consumer.accept(this.setting, this);
            }
        });
        this.updateMode();
    }
    
    @Override
    public void renderElement(final float partialTicks) {
        String text = (String) this.setting.getValue().get(this.mode + 1);
        int textX = this.prev.getX() + 10 + ((this.next.getX() - (this.prev.getX() + 10)) - (int)Client.titleRenderer.getWidth(text)) / 2;
        Client.titleRenderer.drawString(text, textX, this.getY() + (this.height - 10) / 2, 0xFFFFFFFF);
        
        // Render buttons manually
        this.prev.render(this.mouseX, this.mouseY, partialTicks);
        this.next.render(this.mouseX, this.mouseY, partialTicks);
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.prev.mouseClicked(mouseX, mouseY, mouseButton)) return true;
        if (this.next.mouseClicked(mouseX, mouseY, mouseButton)) return true;
        return super.mouseClicked(mouseX, mouseY, mouseButton);
    }
    
    @Override
    public void renderBackground(final float partialTicks) {
    }
    
    @Override
    public void update() {
    }
    
    @Override
    public void setY(int y) {
        super.setY(y);
        if (this.prev != null && this.next != null) {
            int btnY = this.getY() + (this.height - 10) / 2;
            this.prev.setY(btnY);
            this.next.setY(btnY);
        }
    }

    @Override
    public void setX(int x) {
        super.setX(x);
        this.updateBtnPositions();
    }

    private void updateBtnPositions() {
        if (this.prev != null && this.next != null) {
            String text = (String) this.setting.getValue().get(this.mode + 1);
            int titleW = (int) Client.titleRenderer.getWidth(this.setting.getDescription());
            int startX = this.x + titleW + 15;
            this.prev.setX(startX);
            this.next.setX(startX + 14 + (int) Client.titleRenderer.getWidth(text));
        }
    }

    private void updateMode() {
        if (this.mode <= 0) {
            this.mode = 0;
            this.prev.enabled = false;
        }
        else {
            this.prev.enabled = true;
        }
        if (this.mode >= this.setting.getValue().size() - 2) {
            this.mode = this.setting.getValue().size() - 2;
            this.next.enabled = false;
        }
        else {
            this.next.enabled = true;
        }
        this.updateBtnPositions();
    }
}
