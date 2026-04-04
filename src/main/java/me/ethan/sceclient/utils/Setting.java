package me.ethan.sceclient.utils;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.*;
import java.util.function.*;
import java.security.*;
import java.util.*;
import com.google.common.collect.*;

public class Setting
{
    private final Module module;
    private final String description;
    private final String key;
    private final List<Object> value;
    private Object defaultValue; // For "Reset to Default" feature
    private Type type;
    private Consumer<Setting> consumer;
    
    public Setting(final Module module, final String description) {
        this(module, description, description.replace(" ", "").toUpperCase());
    }
    
    /** Reset the setting to its original default value. */
    public void reset() {
        if (defaultValue != null) {
            this.setValue(defaultValue);
        }
    }

    /** Check if current value matches default. */
    public boolean isDefault() {
        if (defaultValue == null) return true;
        Object current = this.getObject();
        if (current instanceof ColorObject && defaultValue instanceof ColorObject) {
            ColorObject c1 = (ColorObject) current;
            ColorObject c2 = (ColorObject) defaultValue;
            return c1.getColor() == c2.getColor() && c1.isChroma() == c2.isChroma() && c1.getChromaSpeed() == c2.getChromaSpeed();
        }
        return Objects.equals(current, defaultValue);
    }
    
    public Setting onValueChanged(final Consumer<Setting> consumer) {
        this.consumer = consumer;
        return this;
    }
    
    public Setting setDefault(final int color, final int chromaSpeed) {
        this.type = Type.COLOR;
        ColorObject co = new ColorObject(color, chromaSpeed != 0, chromaSpeed);
        this.replaceIndex(0, co);
        this.defaultValue = new ColorObject(color, chromaSpeed != 0, chromaSpeed); // Store copy
        return this;
    }
    
    public Setting setDefault(final KeyBinding keyBinding) {
        this.type = Type.KEYBIND;
        this.replaceIndex(0, keyBinding);
        this.defaultValue = keyBinding;
        return this;
    }
    
    public Setting setDefault(final String s) {
        this.type = Type.DEFAULT;
        this.replaceIndex(0, s);
        this.defaultValue = s;
        return this;
    }
    
    public Setting setDefault(final Number n) {
        this.replaceIndex(0, n);
        this.defaultValue = n;
        return this;
    }
    
    public Setting setDefault(final boolean b) {
        this.type = Type.CHECKBOX;
        this.replaceIndex(0, b);
        this.defaultValue = b;
        return this;
    }
    
    public Setting setValue(final Object value) {
        this.replaceIndex(0, value);
        if (this.consumer != null) {
            this.consumer.accept(this);
        }
        return this;
    }

    /**
     * Update the stored value WITHOUT firing the onValueChanged consumer.
     * Used during config load so that consumers that require a fully
     * initialised game (e.g. ones that access mc.fontRendererObj) do not
     * crash before Minecraft finishes starting up.
     */
    public Setting setValueSilent(final Object value) {
        this.replaceIndex(0, value);
        return this;
    }
    
    public Object getObject() {
        return this.value.get(0);
    }
    
    public int getInt() {
        Object v = this.value.get(0);
        if (v instanceof Number)  return ((Number) v).intValue();
        if (v instanceof me.ethan.sceclient.utils.KeyBinding) return ((me.ethan.sceclient.utils.KeyBinding) v).getKeyCode();
        if (v instanceof ColorObject) return ((ColorObject) v).getColor();
        if (v instanceof String)  { try { return Integer.parseInt(((String) v).trim()); } catch (NumberFormatException e) { return 0; } }
        return (int) v;
    }
    
    public float getFloat() {
        Object v = this.value.get(0);
        if (v instanceof Number)  return ((Number) v).floatValue();
        if (v instanceof String)  { try { return Float.parseFloat(((String) v).trim()); } catch (NumberFormatException e) { return 0f; } }
        return (float) v;
    }
    
    public boolean getBoolean() {
        Object v = this.value.get(0);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof String)  return Boolean.parseBoolean((String) v);
        return (boolean) v;
    }

    public String getString() {
        return String.valueOf(this.value.get(0));
    }
    
    public boolean hasValue() {
        return this.value.size() > 0;
    }
    
    public Setting setRange(final int min, final int max, final int step) {
        this.type = Type.INT_SLIDER;
        this.value.add(min);
        this.value.add(max);
        this.value.add(step);
        return this;
    }
    
    public Setting setRange(final float min, final float max, final float step) {
        this.type = Type.FLOAT_SLIDER;
        this.value.add(min);
        this.value.add(max);
        this.value.add(step);
        return this;
    }
    
    public Setting setRange(final String... display) {
        if (display.length == 0) {
            throw new InvalidParameterException("Supplied parameter has an insufficient length!");
        }
        this.type = Type.MODE;
        Collections.addAll(this.value, display);
        return this;
    }
    
    public float getRange(final int i) {
        return Float.parseFloat(String.valueOf(this.value.get(i + 1)));
    }
    
    public ColorObject getColorObject() {
        return (ColorObject) this.value.get(0);
    }
    
    public int getColor() {
        final ColorObject color = this.getColorObject();
        if (color.isChroma() && color.getChromaSpeed() != 0) {
            return color.getChromaColor();
        }
        return color.getColor();
    }
    
    private void replaceIndex(final int index, final Object value) {
        if (this.value.size() > 0) {
            this.value.remove(index);
        }
        this.value.add(index, value);
    }
    
    public Setting(final Module module, final String description, final String key) {
        this.value = (List<Object>)Lists.newArrayList();
        this.module = module;
        this.description = description;
        this.key = key;
        this.module.settings.add(this);
    }
    
    public String getDescription() {
        return this.description;
    }
    
    public String getKey() {
        return this.key;
    }
    
    public List<Object> getValue() {
        return this.value;
    }
    
    public Type getType() {
        return (this.type == null) ? Type.DEFAULT : this.type;
    }
    
    public enum Type
    {
        COLOR, 
        INT_SLIDER, 
        FLOAT_SLIDER, 
        CHECKBOX, 
        KEYBIND, 
        MODE, 
        DEFAULT;
    }
}
