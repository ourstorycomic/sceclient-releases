package me.ethan.sceclient.utils;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.config.*;
import me.ethan.sceclient.config.utils.*;

public class BoxUtils
{
    public static float getOffsetX(final Module module, final float width) {
        switch (ModuleConfig.INSTANCE.getPosition(module).getAnchorPoint()) {
            case TOP_CENTER:
            case CENTER:
            case BOTTOM_CENTER: {
                return width / 2f;
            }
            case CENTER_RIGHT:
            case BOTTOM_RIGHT:
            case TOP_RIGHT: {
                return width;
            }
            default: {
                return 0f;
            }
        }
    }
    
    public static float getOffsetY(final Module module, final float height) {
        switch (ModuleConfig.INSTANCE.getPosition(module).getAnchorPoint()) {
            case CENTER:
            case CENTER_RIGHT:
            case CENTER_LEFT: {
                return height / 2f;
            }
            case BOTTOM_CENTER:
            case BOTTOM_RIGHT:
            case BOTTOM_LEFT: {
                return height;
            }
            default: {
                return 0f;
            }
        }
    }
    
    public static float getBoxOffX(final Module module, final float x, final float width) {
        switch (ModuleConfig.INSTANCE.getPosition(module).getAnchorPoint()) {
            case TOP_CENTER:
            case CENTER:
            case BOTTOM_CENTER: {
                return x - width / 2f;
            }
            case CENTER_RIGHT:
            case BOTTOM_RIGHT:
            case TOP_RIGHT: {
                return x - width;
            }
            default: {
                return x;
            }
        }
    }
    
    public static float getBoxOffY(final Module module, final float y, final float height) {
        switch (ModuleConfig.INSTANCE.getPosition(module).getAnchorPoint()) {
            case CENTER:
            case CENTER_RIGHT:
            case CENTER_LEFT: {
                return y - height / 2f;
            }
            case BOTTOM_CENTER:
            case BOTTOM_RIGHT:
            case BOTTOM_LEFT: {
                return y - height;
            }
            default: {
                return y;
            }
        }
    }

    public static float getAnchorX(final Module module, final float left, final float width) {
        switch (ModuleConfig.INSTANCE.getPosition(module).getAnchorPoint()) {
            case TOP_CENTER:
            case CENTER:
            case BOTTOM_CENTER: return left + width / 2f;
            case CENTER_RIGHT:
            case BOTTOM_RIGHT:
            case TOP_RIGHT: return left + width;
            default: return left;
        }
    }

    public static float getAnchorY(final Module module, final float top, final float height) {
        switch (ModuleConfig.INSTANCE.getPosition(module).getAnchorPoint()) {
            case CENTER:
            case CENTER_RIGHT:
            case CENTER_LEFT: return top + height / 2f;
            case BOTTOM_CENTER:
            case BOTTOM_RIGHT:
            case BOTTOM_LEFT: return top + height;
            default: return top;
        }
    }
}
