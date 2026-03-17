package me.ethan.sceclient.features.tacticalkill;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Mouse;
import org.lwjgl.input.Keyboard;

/**
 * KillAnimationHandler - Handles input detection and animation lifecycle.
 * 
 * This class:
 * 1. Called from game tick to update animation state
 * 2. Monitors keyboard/mouse for instant cancel conditions
 * 3. Detects damage taken to cancel animation
 * 4. Handles render tick updates for smooth animation
 * 
 * Note: MCP 1.8.9 doesn't use Forge events. Call update() and onRenderTick()
 * from appropriate mixins (MixinMinecraft for ticks, MixinEntityRenderer for render).
 */
public class KillAnimationHandler {
    
    // Singleton instance
    public static final KillAnimationHandler INSTANCE = new KillAnimationHandler();
    
    // Movement keys (WASD)
    private KeyBinding forwardKey;
    private KeyBinding backKey;
    private KeyBinding leftKey;
    private KeyBinding rightKey;
    private KeyBinding attackKey;
    private KeyBinding useKey;
    
    // Track previous key states to detect key press (not just hold)
    private boolean wasForwardDown = false;
    private boolean wasBackDown = false;
    private boolean wasLeftDown = false;
    private boolean wasRightDown = false;
    private boolean wasAttackDown = false;
    private boolean wasUseDown = false;
    
    private boolean wasToggleKeyDown = false;
    private boolean wasTestKeyDown = false;
    
    // Track last health to detect damage taken
    private float lastHealth = -1.0f;
    
    private KillAnimationHandler() {
        // Initialize keys immediately
        initKeys();
    }
    
    /**
     * Initialize key bindings reference.
     */
    public void initKeys() {
        Minecraft mc = Minecraft.getMinecraft();
        this.forwardKey = mc.gameSettings.keyBindForward;
        this.backKey = mc.gameSettings.keyBindBack;
        this.leftKey = mc.gameSettings.keyBindLeft;
        this.rightKey = mc.gameSettings.keyBindRight;
        this.attackKey = mc.gameSettings.keyBindAttack;
        this.useKey = mc.gameSettings.keyBindUseItem;
    }
    
    /**
     * Called every client tick. Updates animation state and checks for cancel conditions.
     * Hook this into MixinMinecraft.runTick() or similar.
     */
    public void onClientTick() {
        TacticalKillManager manager = TacticalKillManager.INSTANCE;
        
        // Handle Keybind Toggle for Animation Kill
        try {
            if (me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKillKeybind != null) {
                Object kbObj = me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKillKeybind.getObject();
                int keyCode = 0;
                if (kbObj instanceof net.minecraft.client.settings.KeyBinding) {
                    keyCode = ((net.minecraft.client.settings.KeyBinding) kbObj).getKeyCode();
                } else if (kbObj instanceof Integer) {
                    keyCode = (Integer) kbObj;
                } else {
                    // Hỗ trợ custom class me.ethan.sceclient.utils.KeyBinding
                    try { keyCode = (Integer) kbObj.getClass().getMethod("getKeyCode").invoke(kbObj); }
                    catch (Exception e1) {
                        try { keyCode = (Integer) kbObj.getClass().getMethod("getCode").invoke(kbObj); }
                        catch (Exception e2) {
                            try { keyCode = (Integer) kbObj.getClass().getMethod("getKey").invoke(kbObj); }
                            catch (Exception e3) {}
                        }
                    }
                }
                
                if (keyCode > 0 && org.lwjgl.input.Keyboard.isKeyDown(keyCode)) {
                    if (!wasToggleKeyDown) {
                        boolean current = me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKill.getBoolean();
                        me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKill.setValue(!current);
                        wasToggleKeyDown = true;
                    }
                } else {
                    wasToggleKeyDown = false;
                }
            }
        } catch (Exception e) {}
        
        // Nhận diện phím Test Animation
        try {
            if (me.ethan.sceclient.features.SettingsManager.INSTANCE.testAnimKillKeybind != null) {
                Object kbObj = me.ethan.sceclient.features.SettingsManager.INSTANCE.testAnimKillKeybind.getObject();
                int keyCode = 0;
                if (kbObj instanceof net.minecraft.client.settings.KeyBinding) {
                    keyCode = ((net.minecraft.client.settings.KeyBinding) kbObj).getKeyCode();
                } else if (kbObj instanceof Integer) {
                    keyCode = (Integer) kbObj;
                } else {
                    // Hỗ trợ custom class me.ethan.sceclient.utils.KeyBinding
                    try { keyCode = (Integer) kbObj.getClass().getMethod("getKeyCode").invoke(kbObj); }
                    catch (Exception e1) {
                        try { keyCode = (Integer) kbObj.getClass().getMethod("getCode").invoke(kbObj); }
                        catch (Exception e2) {
                            try { keyCode = (Integer) kbObj.getClass().getMethod("getKey").invoke(kbObj); }
                            catch (Exception e3) {}
                        }
                    }
                }
                
                if (keyCode > 0 && org.lwjgl.input.Keyboard.isKeyDown(keyCode)) {
                    if (!wasTestKeyDown) {
                        manager.testAnimation();
                        wasTestKeyDown = true;
                    }
                } else {
                    wasTestKeyDown = false;
                }
            }
        } catch (Exception e) {}
        
        // Kiểm tra điều kiện ngắt Animation (bị đánh, di chuyển) cho BẢN THÂN
        if (manager.isAnimationActive()) {
            // Grace period: Bỏ qua cancel trong 0.5s đầu tiên
            // Tránh việc spam click PvP làm cancel animation ngay lập tức khi vừa kích hoạt
            if (manager.getAnimationTime() > 0.5f) {
                // Check for cancel conditions first
                if (shouldCancelAnimation()) {
                    manager.cancelAnimation();
                } else if (hasTakenDamage()) {
                    manager.cancelAnimation();
                }
            }
        }
        
        // [QUAN TRỌNG] LUÔN LUÔN gọi tick() mỗi frame để đếm thời gian cho TẤT CẢ người chơi.
        // Nếu để trong if(isAnimationActive()), người chơi khác sẽ bị kẹt vĩnh viễn ở frame cuối!
        manager.tick();
        
        // Update key state tracking
        updateKeyStates();
        
        // Update last health tracking even when not animating
        updateHealthTracking();
    }
    
    /**
     * Called every render tick for smooth animation updates.
     * This provides the partialTicks for interpolation.
     * Hook this into MixinEntityRenderer.updateCameraAndRender() or similar.
     * 
     * @param partialTicks Minecraft partial ticks (0.0 to 1.0)
     */
    public void onRenderTick(float partialTicks) {
        TacticalKillManager manager = TacticalKillManager.INSTANCE;
        
        if (manager.isAnimationActive()) {
            // Update with partial ticks for smooth interpolation
            manager.updateModel(partialTicks);
        }
    }
    
    /**
     * Called when the local player takes damage.
     * Hook this into MixinEntityLivingBase.attackEntityFrom() or similar.
     */
    public void onPlayerDamaged() {
        if (TacticalKillManager.INSTANCE.isAnimationActive()) {
            TacticalKillManager.INSTANCE.cancelAnimation();
        }
    }
    
    /**
     * Checks if any movement key or mouse button was pressed.
     * Instant Cancel triggers on:
     * - WASD key press
     * - Left/Right mouse click
     * 
     * @return true if animation should be cancelled
     */
    private boolean shouldCancelAnimation() {
        // Ensure keys are initialized
        if (forwardKey == null) {
            initKeys();
        }
        
        // Check for movement key presses (transition from up to down)
        boolean forwardPressed = forwardKey.isKeyDown() && !wasForwardDown;
        boolean backPressed = backKey.isKeyDown() && !wasBackDown;
        boolean leftPressed = leftKey.isKeyDown() && !wasLeftDown;
        boolean rightPressed = rightKey.isKeyDown() && !wasRightDown;
        
        if (forwardPressed || backPressed || leftPressed || rightPressed) {
            return true;
        }
        
        // Check for mouse button presses
        boolean attackPressed = Mouse.isButtonDown(0) && !wasAttackDown; // Left click
        boolean usePressed = Mouse.isButtonDown(1) && !wasUseDown;       // Right click
        
        if (attackPressed || usePressed) {
            return true;
        }
        
        return false;
    }
    
    /**
     * Checks if the player has taken damage by comparing current health to last recorded health.
     * 
     * @return true if damage was taken
     */
    private boolean hasTakenDamage() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            return false;
        }
        
        float currentHealth = mc.thePlayer.getHealth();
        
        // Initialize on first check
        if (lastHealth < 0) {
            lastHealth = currentHealth;
            return false;
        }
        
        // Check for health decrease (damage taken)
        if (currentHealth < lastHealth) {
            lastHealth = currentHealth;
            return true;
        }
        
        return false;
    }
    
    /**
     * Updates health tracking without triggering damage detection.
     * Call this every tick to keep health value current.
     */
    private void updateHealthTracking() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            lastHealth = mc.thePlayer.getHealth();
        }
    }
    
    /**
     * Updates the key state tracking for next frame.
     */
    private void updateKeyStates() {
        if (forwardKey == null) {
            initKeys();
            return;
        }
        
        wasForwardDown = forwardKey.isKeyDown();
        wasBackDown = backKey.isKeyDown();
        wasLeftDown = leftKey.isKeyDown();
        wasRightDown = rightKey.isKeyDown();
        wasAttackDown = Mouse.isButtonDown(0);
        wasUseDown = Mouse.isButtonDown(1);
    }
    
    /**
     * Call this from your main mod initialization.
     * Not strictly necessary for MCP, but kept for compatibility.
     */
    public static void register() {
        INSTANCE.initKeys();
    }
}
