package me.ethan.sceclient.gui;

import net.minecraft.client.gui.*;
import java.util.function.*;
import net.minecraft.client.*;
import org.lwjgl.input.*;
import net.minecraft.util.*;

public abstract class GuiScrolling extends GuiSlot
{
    protected float target;
    protected long start;
    protected long duration;
    private static final Function<Double, Double> easingMethod;
    
    public GuiScrolling(final Minecraft mcIn, final int width, final int height, final int topIn, final int bottomIn, final int slotHeightIn) {
        super(mcIn, width, height, topIn, bottomIn, slotHeightIn);
    }

    public int getTop() { return this.top; }
    public int getBottom() { return this.bottom; }

    @Override
    public int getScrollBarX() {
        return super.getScrollBarX();
    }

    public void handleJump(int mX, int mY) {
        int maxScroll = this.func_148135_f();
        if (maxScroll <= 0) return;

        int trackHeight = this.bottom - this.top;
        int thumbHeight = MathHelper.clamp_int(trackHeight * trackHeight / this.getContentHeight(), 32, trackHeight - 8);

        float scrollPercent = (float)(mY - this.top - thumbHeight / 2) / (float)(trackHeight - thumbHeight);
        float jumpTarget = MathHelper.clamp_float(scrollPercent * (float)maxScroll, 0.0f, (float)maxScroll);
        
        // Use smooth scrolling target system
        this.scrollTo(jumpTarget, true); // Smooth jump for click

        this.initialClickY = mY;
        this.scrollMultiplier = -((float)maxScroll / (float)(trackHeight - thumbHeight));
    }
    
    public void drawScroll(final int i, final int j) {
    }
    
    @Override
    public void handleMouseInput() {
        // 1. Check Button Clicks
        if (this.isMouseYWithinSlotBounds(this.mouseY)) {
            if (Mouse.getEventButton() == 0 && Mouse.getEventButtonState() && this.mouseY >= this.top && this.mouseY <= this.bottom) {
                final int i2 = (this.width - this.getListWidth()) / 2;
                final int j2 = (this.width + this.getListWidth()) / 2;
                final int k2 = this.mouseY - this.top - this.headerPadding + (int)this.amountScrolled - 4;
                final int l2 = k2 / this.slotHeight;
                if (l2 < this.getSize() && this.mouseX >= i2 && this.mouseX <= j2 && l2 >= 0 && k2 >= 0) {
                    this.elementClicked(l2, false, this.mouseX, this.mouseY);
                    this.selectedElement = l2;
                }
                else if (this.mouseX >= i2 && this.mouseX <= j2 && k2 < 0) {
                    this.func_148132_a(this.mouseX - i2, this.mouseY - this.top + (int)this.amountScrolled - 4);
                }
            }
        }

        // 2. Handle Dragging
        if (Mouse.isButtonDown(0) && this.getEnabled()) {
            if (this.initialClickY != -1) {
                if (this.initialClickY >= 0) {
                    this.amountScrolled -= (this.mouseY - this.initialClickY) * this.scrollMultiplier;
                    this.initialClickY = this.mouseY;
                }
            } else {
                if (this.mouseY >= this.top && this.mouseY <= this.bottom) {
                    final int j2 = (this.width - this.getListWidth()) / 2;
                    final int k2 = (this.width + this.getListWidth()) / 2;
                    final int l2 = this.mouseY - this.top - this.headerPadding + (int)this.amountScrolled - 4;
                    final int i3 = l2 / this.slotHeight;
                    boolean flag1 = true;

                    if (i3 < this.getSize() && this.mouseX >= j2 && this.mouseX <= k2 && i3 >= 0 && l2 >= 0) {
                        final boolean flag2 = i3 == this.selectedElement && Minecraft.getSystemTime() - this.lastClicked < 250L;
                        this.elementClicked(i3, flag2, this.mouseX, this.mouseY);
                        this.selectedElement = i3;
                        this.lastClicked = Minecraft.getSystemTime();
                    }
                    else if (this.mouseX >= j2 && this.mouseX <= k2 && l2 < 0) {
                        this.func_148132_a(this.mouseX - j2, this.mouseY - this.top + (int)this.amountScrolled - 4);
                        flag1 = false;
                    }

                    final int i4 = this.getScrollBarX();
                    final int j3 = i4 + 6;
                    if (this.mouseX >= i4 && this.mouseX <= j3) {
                        this.scrollMultiplier = -1.0f;
                        int k3 = this.func_148135_f();
                        if (k3 < 1) k3 = 1;
                        int contentHeight = Math.max(1, this.getContentHeight());
                        int l3 = (this.bottom - this.top) * (this.bottom - this.top) / contentHeight;
                        l3 = MathHelper.clamp_int(l3, 32, this.bottom - this.top - 8);
                        this.scrollMultiplier /= (float)(this.bottom - this.top - l3) / (float)k3;
                    }
                    else {
                        this.scrollMultiplier = 1.0f;
                    }

                    if (flag1) {
                        this.initialClickY = this.mouseY;
                    }
                    else {
                        this.initialClickY = -2;
                    }
                }
                else {
                    this.initialClickY = -2;
                }
            }
        }
        else {
            this.initialClickY = -1;
        }

        // 3. Handle Mouse Wheel (Work anywhere in GUI)
        if (!Mouse.isButtonDown(0)) {
            int wheel = Mouse.getEventDWheel();
            if (wheel != 0) {
                if (wheel > 0) {
                    wheel = -1;
                }
                else if (wheel < 0) {
                    wheel = 1;
                }
                this.offset(19.0f * wheel, true);
            }
        }
    }
    
    public void drawScreen(final int mouseXIn, final int mouseYIn, final float p_148128_3_) {
        final float[] targetValue = { this.target };
        this.amountScrolled = this.handleScrollingPos(targetValue, this.amountScrolled, this.func_148135_f(), 20.0f / Minecraft.getDebugFPS(), this.start, this.duration);
        this.target = targetValue[0];
        this.amountScrolled = MathHelper.clamp_float(this.amountScrolled, -300.0f, (float)(this.func_148135_f() + 300));
        this.target = MathHelper.clamp_float(this.target, -300.0f, (float)(this.func_148135_f() + 300));
        this.bindAmountScrolled();
        this.drawScroll(this.getScrollBarX(), this.getScrollBarX() + 3);
    }
    
    public void offset(final float value, final boolean animated) {
        this.scrollTo(this.target + value, animated);
    }
    
    public void scrollTo(final float value, final boolean animated) {
        this.scrollTo(value, animated, 600L);
    }
    
    public void scrollTo(final float value, final boolean animated, final long duration) {
        this.target = MathHelper.clamp_float(value, -300.0f, (float)(this.func_148135_f() + 300));
        if (animated) {
            this.start = System.currentTimeMillis();
            this.duration = duration;
        }
        else {
            this.amountScrolled = this.target;
        }
    }
    
    private float handleScrollingPos(final float[] target, final float scroll, final float maxScroll, final float delta, final double start, final double duration) {
        final float bounce = 0.44f;
        target[0] = MathHelper.clamp_float(target[0], -300.0f, maxScroll + 300.0f);
        if (target[0] < 0.0f) {
            target[0] -= target[0] * (1.0f - bounce) * delta / 3.0f;
        }
        else if (target[0] > maxScroll) {
            target[0] = (target[0] - maxScroll) * (1.0f - (1.0f - bounce) * delta / 3.0f) + maxScroll;
        }
        if (!Precision.almostEquals(scroll, target[0], 0.001f)) {
            return expoEase(scroll, target[0], Math.min((System.currentTimeMillis() - start) / duration * delta * 3.0, 1.0));
        }
        return target[0];
    }
    
    public static float expoEase(final float start, final float end, final double amount) {
        return start + (end - start) * GuiScrolling.easingMethod.apply(amount).floatValue();
    }
    
    static {
        easingMethod = (v -> v);
    }
    
    private static class Precision
    {
        public static boolean almostEquals(final float value1, final float value2, final float acceptableDifference) {
            return Math.abs(value1 - value2) <= acceptableDifference;
        }
    }
}
