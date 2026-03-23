package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.modules.utils.*;
import me.ethan.sceclient.config.*;
import me.ethan.sceclient.features.*;

public class ToggleSprintModule extends DefaultModuleRenderer
{
    private boolean toggled;
    private int wasPressed;
    private int keyHoldTicks;
    private static ToggleSprintModule instance;
    
    public ToggleSprintModule() {
        super("Toggle Sprint", 16);
        this.keyHoldTicks = 7;
        ToggleSprintModule.instance = this;
    }
    
    @Override
    public String getFormat() {
        return "[%value%]";
    }
    
    @Override
    public Object getValue() {
        return this.getDisplayText();
    }
    
    @Override
    public Object getDummy() {
        return "Sprinting (Toggled)";
    }
    
    public void updateMovement() {
        // Never sprint while InvMove is active — sprinting while an inventory
        // is open triggers Polar's "movement during container" check, which
        // causes the server to reject C0E WindowClick (items snap back).
        boolean invMoveActive = false;
        if (invMoveActive) {
            this.mc.thePlayer.setSprinting(false);
            return;
        }
        if (ModuleConfig.INSTANCE.isEnabled(this)) {
            if (this.mc.gameSettings.keyBindSprint.isKeyDown()) {
                if (this.wasPressed == 0) {
                    if (this.toggled) {
                        this.wasPressed = -1;
                    }
                    else if (this.mc.thePlayer.capabilities.isFlying) {
                        this.wasPressed = this.keyHoldTicks + 1;
                    }
                    else {
                        this.wasPressed = 1;
                    }
                    this.toggled = !this.toggled;
                }
                else if (this.wasPressed > 0) {
                    ++this.wasPressed;
                }
            }
            else {
                if (this.keyHoldTicks > 0 && this.wasPressed > this.keyHoldTicks) {
                    this.toggled = false;
                }
                this.wasPressed = 0;
            }
        }
        else {
            this.toggled = false;
        }
        if (this.toggled) {
            // Legit Check: mimics vanilla EntityPlayerSP sprint conditions (moveForward >= 0.8, not blind, not using item, etc.)
            // prevents "OmniSprint" (sprinting while moving backwards/sideways) which is a major ban flag.
            boolean canSprint = this.mc.thePlayer.movementInput.moveForward >= 0.8f 
                             && !this.mc.thePlayer.isPotionActive(net.minecraft.potion.Potion.blindness)
                             && !this.mc.thePlayer.isCollidedHorizontally
                             && !this.mc.thePlayer.isSneaking()
                             && (this.mc.thePlayer.getFoodStats().getFoodLevel() > 6 || this.mc.thePlayer.capabilities.allowFlying);
            
            if (canSprint) {
                this.mc.thePlayer.setSprinting(true);
            }
        }
    }
    
    private String getDisplayText() {
        String displayText = null;
        final boolean isFlying = this.mc.thePlayer.capabilities.isFlying;
        final boolean isSprintHeld = this.mc.gameSettings.keyBindSprint.isKeyDown();
        final boolean isSprinting = this.mc.thePlayer.isSprinting();
        if (isFlying) {
            displayText = "Flying";
        }
        else if (this.toggled) {
            if (isSprintHeld) {
                displayText = "Sprinting (Key Held)";
            }
            else {
                displayText = "Sprinting (Toggled)";
            }
        }
        else if (isSprinting) {
            displayText = "Sprinting (Vanilla)";
        }
        return displayText;
    }
    
    public static ToggleSprintModule getInstance() {
        return ToggleSprintModule.instance;
    }
}
