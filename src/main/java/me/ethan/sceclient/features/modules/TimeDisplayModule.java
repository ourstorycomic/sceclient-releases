package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.modules.utils.*;
import me.ethan.sceclient.utils.Setting;
import java.text.*;
import java.util.*;

/**
 * Time Display — shows the current real-world clock on the HUD.
 *
 * Settings:
 *   24h Mode    – toggle 12 h / 24 h format
 *   Show Seconds – append :ss to the time string
 *   Show Label   – prefix with "Time: "
 */
public class TimeDisplayModule extends DefaultModuleRenderer
{
    public static TimeDisplayModule INSTANCE;

    private final Setting use24h;
    private final Setting showSeconds;
    private final Setting showLabel;

    public TimeDisplayModule() {
        super("Time Display", 14);
        new Setting(this, "Format");
        this.use24h       = new Setting(this, "24h Mode").setDefault(false);
        this.showSeconds  = new Setting(this, "Show Seconds").setDefault(false);
        this.showLabel    = new Setting(this, "Show Label").setDefault(false);
        TimeDisplayModule.INSTANCE = this;
    }

    @Override
    public String getFormat() {
        return "%value%";
    }

    @Override
    public String getDummy() {
        return buildTimeString();
    }

    @Override
    public Object getValue() {
        return buildTimeString();
    }

    private String buildTimeString() {
        StringBuilder pattern = new StringBuilder();
        if (use24h.getBoolean()) {
            pattern.append("HH:mm");
        } else {
            pattern.append("hh:mm");
        }
        if (showSeconds.getBoolean()) {
            pattern.append(":ss");
        }
        if (!use24h.getBoolean()) {
            pattern.append(" a");
        }
        String time = new SimpleDateFormat(pattern.toString()).format(new Date());
        return showLabel.getBoolean() ? "Time: " + time : time;
    }
}
