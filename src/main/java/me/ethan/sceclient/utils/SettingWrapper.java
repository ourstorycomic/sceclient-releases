package me.ethan.sceclient.utils;

import me.ethan.sceclient.Client;

import com.google.gson.*;

public class SettingWrapper
{
    public static void setValue(final Setting setting, final JsonElement element) {
        if (setting == null || setting.getType() == null || element == null || element.isJsonNull()) return;
        switch (setting.getType()) {
            case COLOR: {
                final JsonObject colorProperties = element.getAsJsonObject();
                int chromaSpeed = 0;
                if (colorProperties.get("chromaSpeed") != null) {
                    chromaSpeed = colorProperties.get("chromaSpeed").getAsInt();
                }
                setting.setDefault(colorProperties.get("value").getAsInt(), chromaSpeed);
                break;
            }
            case INT_SLIDER: {
                // Use setValueSilent() — avoids re-adding to module.settings (CME)
                // AND avoids firing onValueChanged consumers before MC is initialised.
                setting.setValueSilent(element.getAsInt());
                break;
            }
            case MODE: {
                // MODE stores an integer index in value[0], but some old configs may
                // have saved the string name instead.  Attempt to parse int first,
                // otherwise map string to index via existing choices.
                if (element.isJsonPrimitive()) {
                    JsonPrimitive prim = element.getAsJsonPrimitive();
                    if (prim.isNumber()) {
                        setting.setValueSilent(prim.getAsInt());
                        break;
                    }
                    else if (prim.isString()) {
                        String name = prim.getAsString();
                        // find matching index among mode options (which start at index 1)
                        for (int i = 1; i < setting.getValue().size(); i++) {
                            if (name.equals(setting.getValue().get(i))) {
                                setting.setValueSilent(i - 1);
                                break;
                            }
                        }
                        break;
                    }
                }
                // fallback, try int conversion (will throw if not numeric)
                setting.setValueSilent(element.getAsInt());
                break;
            }
            case FLOAT_SLIDER: {
                setting.setValueSilent(element.getAsFloat());
                break;
            }
            case CHECKBOX: {
                // MUST use setValueSilent, not setDefault — setDefault(boolean) calls
                // module.settings.add(this) which mutates the list while it is being
                // iterated (CME), silently preventing later settings from loading.
                // setValueSilent also avoids firing consumers that need a fully-init MC.
                setting.setValueSilent(element.getAsBoolean());
                break;
            }
            case KEYBIND: {
                // Saved as an integer keycode; guard against old configs that saved
                // this slot as an empty string (was previously DEFAULT type).
                if (element.isJsonPrimitive()) {
                    JsonPrimitive prim = element.getAsJsonPrimitive();
                    int kc = -1;
                    if (prim.isNumber()) {
                        kc = prim.getAsInt();
                    } else if (prim.isString()) {
                        String s = prim.getAsString().trim();
                        if (!s.isEmpty()) {
                            try { kc = Integer.parseInt(s); } catch (NumberFormatException ignored) {}
                        }
                    }
                    if (kc > 0) {
                        setting.setValueSilent(new KeyBinding(kc));
                    }
                    // else: leave at default keycode
                }
                break;
            }
            case DEFAULT: {
                // store string value; if not primitive, just use empty string
                String val = "";
                if (element.isJsonPrimitive()) {
                    try {
                        val = element.getAsString();
                    } catch (Exception e) {
                        Client.warn("SettingWrapper: unable to convert element to string, using empty", e);
                    }
                }
                setting.setValueSilent(val);
                break;
            }
            default: {
                throw new IllegalStateException("Unexpected value: " + setting.getType());
            }
        }
    }
    
    public static void addKey(final JsonObject jsonObject, final String key, final Object value) {
        addProperty(jsonObject, key, value);
    }
    
    public static void addSettingKey(final JsonObject jsonObject, final Setting setting, final Object value) {
        if (setting.getType() == Setting.Type.COLOR) {
            final JsonObject colorProperties = new JsonObject();
            final ColorObject color = setting.getColorObject();
            colorProperties.addProperty("value", (Number)color.getColor());
            if (color.isChroma()) {
                colorProperties.addProperty("chromaSpeed", (Number)color.getChromaSpeed());
            }
            addProperty(jsonObject, setting.getKey(), colorProperties);
        }
        else {
            addProperty(jsonObject, setting.getKey(), value);
        }
    }
    
    private static void addProperty(final JsonObject object, final String key, final Object value) {
        if (value instanceof String) {
            object.addProperty(key, (String)value);
        }
        else if (value instanceof Number) {
            object.addProperty(key, (Number)value);
        }
        else if (value instanceof Boolean) {
            object.addProperty(key, (Boolean)value);
        }
        else if (value instanceof KeyBinding) {
            object.addProperty(key, (Number)((KeyBinding)value).getKeyCode());
        }
        else if (value instanceof JsonObject) {
            object.add(key, (JsonElement)value);
        }
    }
}
