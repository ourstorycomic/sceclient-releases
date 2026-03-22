package me.ethan.sceclient.features.modules.keystrokes;

import me.ethan.sceclient.features.modules.utils.*;
import me.ethan.sceclient.utils.*;
import me.ethan.sceclient.features.*;
import java.awt.*;

import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.opengl.*;
import java.util.*;
import me.ethan.sceclient.features.modules.keystrokes.keys.*;
import net.minecraft.client.settings.*;

public class KeystrokesModule extends IModuleRenderer
{
    public final int gap = 2;

    /*
     * Single keystroke display supporting WASD, spacebar and mouse buttons.
     * Only this module remains after removing its simpler sibling; visibility
     * of each group can now be toggled independently.
     */
    public KeyLayoutBuilder builder;
    public final Setting boxColor;
    public final Setting boxPressedColor;
    public final Setting boxSize;
    public final Setting boxFade;
    public final Setting showCPS;
    public final Setting textColor;
    public final Setting pressedTextColor;
    public final Setting outline;
    public final Setting outlineColor;

    // visibility toggles added per user request
    public final Setting showWASD;
    public final Setting showSpace;
    public final Setting showLMB;
    public final Setting showRMB;

    public float offset;
    
    public KeystrokesModule() {
        super("Keystrokes");
        new Setting(this, "Box Options");
        this.boxColor = new Setting(this, "Box Color").setDefault(new Color(0, 0, 0, 50).getRGB(), 0);
        this.boxPressedColor = new Setting(this, "Box Pressed Color").setDefault(new Color(255, 255, 255, 100).getRGB(), 0);
        this.boxSize = new Setting(this, "Box Size").setDefault(20.0f).setRange(10.0f, 30.0f, 0.1f).onValueChanged(setting -> this.builder = this.createLayout());
        this.boxFade = new Setting(this, "Fade").setDefault(250).setRange(0, 500, 1);
        this.showCPS = new Setting(this, "Show CPS").setDefault(true);
        this.textColor = new Setting(this, "Text Color").setDefault(new Color(255, 255, 255, 255).getRGB(), 0);
        this.pressedTextColor = new Setting(this, "Pressed Text Color").setDefault(new Color(0, 0, 0, 255).getRGB(), 0);
        this.outline = new Setting(this, "Outline").setDefault(false);
        this.outlineColor = new Setting(this, "Outline Color").setDefault(new Color(0, 0, 0, 100).getRGB(), 0);

        // visibility group
        new Setting(this, "Visibility");
        this.showWASD = new Setting(this, "Show WASD").setDefault(true).onValueChanged(s -> this.builder = this.createLayout());
        this.showSpace = new Setting(this, "Show Space").setDefault(true).onValueChanged(s -> this.builder = this.createLayout());
        this.showLMB = new Setting(this, "Show LMB").setDefault(true).onValueChanged(s -> this.builder = this.createLayout());
        this.showRMB = new Setting(this, "Show RMB").setDefault(true).onValueChanged(s -> this.builder = this.createLayout());
    }
    
    @Override
    public int getWidth() {
        if (this.builder == null) {
            this.builder = this.createLayout();
        }
        return (int)this.builder.getWidth();
    }
    
    @Override
    public int getHeight() {
        return (int)this.builder.getHeight();
    }
    
    @Override
    public void render(final float x, final float y) {
        if (this.builder == null) {
            this.builder = this.createLayout();
        }
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0.0f);
        for (final Rows row : this.builder.rows) {
            GL11.glPushMatrix();
            for (final Key key : row.getKeys()) {
                key.render();
                final double offset = row.getWidth() + this.builder.getGapSize();
                this.offset += key.getHeight();
                GL11.glTranslated(offset, 0.0, 0.0);
            }
            GL11.glPopMatrix();
            GL11.glTranslated(0.0, row.getHeight() + this.builder.getGapSize(), 0.0);
            this.offset = 0.0f;
        }
        GL11.glPopMatrix();
    }
    
    private KeyLayoutBuilder createLayout() {
        final FillerKey filler = new FillerKey(2, this);
        final Key keyW = this.create(this.mc.gameSettings.keyBindForward, this);
        final Key keyA = this.create(this.mc.gameSettings.keyBindLeft, this);
        final Key keyS = this.create(this.mc.gameSettings.keyBindBack, this);
        final Key keyD = this.create(this.mc.gameSettings.keyBindRight, this);
        final Key keyLMB = new KeyMouse(2, this.mc.gameSettings.keyBindAttack, this).setLeft();
        final Key keyRMB = new KeyMouse(2, this.mc.gameSettings.keyBindUseItem, this).setRight();
        final Key keySpace = new KeySpacebar(2, this.mc.gameSettings.keyBindJump, this);

        KeyLayoutBuilder builder = new KeyLayoutBuilder().setGapSize(2)
                // width remains constant so layout calculations continue to work even
                // if some rows are hidden. 3 keys wide ensures reasonable spacing.
                .setWidth(this.boxSize.getFloat() * 3.0f + 4.0f);

        if (this.showWASD.getBoolean()) {
            builder.addRow(filler, keyW, filler);
            builder.addRow(keyA, keyS, keyD);
        }

        if (this.showLMB.getBoolean() || this.showRMB.getBoolean()) {
            if (this.showLMB.getBoolean() && this.showRMB.getBoolean()) {
                builder.addRow(keyLMB, keyRMB);
            } else if (this.showLMB.getBoolean()) {
                builder.addRow(keyLMB);
            } else {
                builder.addRow(keyRMB);
            }
        }

        if (this.showSpace.getBoolean()) {
            builder.addRow(keySpace);
        }

        return builder.build();
    }
    
    private Key create(final KeyBinding keyBinding, final KeystrokesModule keystrokesModule) {
        return new Key(2, keyBinding, keystrokesModule);
    }
}
