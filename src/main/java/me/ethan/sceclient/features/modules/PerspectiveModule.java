package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.*;
import me.ethan.sceclient.utils.*;
import net.minecraft.client.*;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.*;

public class PerspectiveModule extends Module
{
    public static PerspectiveModule INSTANCE;

    // ── Freelook ──────────────────────────────────────────────────────────
    private final Setting freelook;
    /** 0=Behind  1=In Front  2=Side */
    private final Setting freelookView;

    // ── In Front ──────────────────────────────────────────────────────────
    private final Setting inFront;
    /** 0=Behind  1=In Front  2=Side */
    private final Setting inFrontView;

    // ── Side View ─────────────────────────────────────────────────────────
    private final Setting sideView;
    /** 0=Behind  1=In Front  2=Side */
    private final Setting sideViewMode;

    // ── Camera state ──────────────────────────────────────────────────────
    public float cameraYaw;
    public float cameraPitch;
    private int previousView;
    private boolean wasDown;

    private int inFrontPrevView;
    private boolean inFrontWasDown;

    private int sidePrevView;
    private boolean sideWasDown;

    public PerspectiveModule() {
        super("Perspective", Category.COMBAT);
        INSTANCE = this;
        new Setting(this, "Freelook Options");
        this.freelook     = new Setting(this, "Keybind", "freelook.keybind").setDefault(new KeyBinding(47));
        this.freelookView = new Setting(this, "View", "freelook.view").setDefault(0).setRange("Behind", "In Front", "Side");
        new Setting(this, "In Front Options");
        this.inFront     = new Setting(this, "Keybind", "infront.keybind").setDefault(new KeyBinding(56));
        this.inFrontView = new Setting(this, "View", "infront.view").setDefault(1).setRange("Behind", "In Front", "Side");
        new Setting(this, "Side View Options");
        this.sideView     = new Setting(this, "Keybind", "sideview.keybind").setDefault(new KeyBinding(45));
        this.sideViewMode = new Setting(this, "View", "sideview.view").setDefault(2).setRange("Behind", "In Front", "Side");
        PerspectiveModule.INSTANCE = this;
    }

    // ── helpers ───────────────────────────────────────────────────────────

    private boolean isHypixel() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.getCurrentServerData() == null) return false;
        String ip = mc.getCurrentServerData().serverIP.toLowerCase();
        return ip.contains("hypixel.net") || ip.equalsIgnoreCase("hypixel.net");
    }

    /**
     * Apply a View-mode setting when a key is pressed.
     * 0=Behind (thirdPerson=1), 1=In Front (thirdPerson=1 + yaw+180), 2=Side (thirdPerson=1 + yaw+90)
     */
    private void applyView(Minecraft mc, int viewMode) {
        if (mc.thePlayer == null || isHypixel()) return;
        switch (viewMode) {
            case 1: // In Front – camera in front of player (yaw + 180 flips camera forward)
                mc.gameSettings.thirdPersonView = 1;
                this.cameraYaw   = mc.thePlayer.rotationYaw + 180f;
                this.cameraPitch = 0f;
                break;
            case 2: // Side – camera to the right of player
                mc.gameSettings.thirdPersonView = 1;
                this.cameraYaw   = mc.thePlayer.rotationYaw - 90f;
                this.cameraPitch = 0f;
                break;
            default: // Behind – camera directly behind player (raw rotationYaw = vanilla behind)
                mc.gameSettings.thirdPersonView = 1;
                this.cameraYaw   = mc.thePlayer.rotationYaw;
                this.cameraPitch = 0f;
                break;
        }
    }

    /** Returns true if the given SCE KeyBinding's key is physically held (uses LWJGL hardware poll). */
    private static boolean isPhysicallyDown(Setting s) {
        if (s == null || s.getObject() == null) return false;
        // Never activate perspective keys while any GUI (chat, inventory, etc.) is open
        if (Minecraft.getMinecraft().currentScreen != null) return false;
        int kc = ((KeyBinding) s.getObject()).getKeyCode();
        return kc > 0 && Keyboard.isKeyDown(kc);
    }

    /** Called every render tick; handles hold-key view changes for inFront and sideView. */
    public void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;

        // --- HYPIXEL PROTECTION ---
        if (isHypixel()) {
            if (this.inFrontWasDown) {
                mc.gameSettings.thirdPersonView = this.inFrontPrevView;
                this.inFrontWasDown = false;
            }
            if (this.sideWasDown) {
                mc.gameSettings.thirdPersonView = this.sidePrevView;
                this.sideWasDown = false;
            }
            return; // Disallow any perspective changes on Hypixel
        }

        // ── In Front key ─────────────────────────────────────────────────
        // Use direct LWJGL hardware poll so state can never get stuck from
        // missed key-UP events (e.g. pressing F5 + perspective simultaneously).
        boolean frontActive = isPhysicallyDown(this.inFront);
        if (this.inFrontWasDown != frontActive) {
            if (!(this.inFrontWasDown = frontActive)) {
                mc.gameSettings.thirdPersonView = this.inFrontPrevView;
            } else {
                this.inFrontPrevView = mc.gameSettings.thirdPersonView;
                applyView(mc, this.inFrontView.getInt());
            }
        }
        // Keep side-yaw locked if inFront is in Side mode and held
        if (this.inFrontWasDown && this.inFrontView.getInt() == 2) {
            this.cameraYaw = mc.thePlayer.rotationYaw - 90f;
        }

        // ── Side View key ─────────────────────────────────────────────────
        boolean sideActive = isPhysicallyDown(this.sideView);
        if (this.sideWasDown != sideActive) {
            if (!(this.sideWasDown = sideActive)) {
                mc.gameSettings.thirdPersonView = this.sidePrevView;
            } else {
                this.sidePrevView = mc.gameSettings.thirdPersonView;
                applyView(mc, this.sideViewMode.getInt());
            }
        }
        // Keep side-yaw locked if sideView is in Side mode and held
        if (this.sideWasDown && this.sideViewMode.getInt() == 2) {
            this.cameraYaw = mc.thePlayer.rotationYaw - 90f;
        }
    }

    /** Returns whether the freelook key is held; manages thirdPersonView accordingly. */
    public boolean isHeld() {
        if (isHypixel()) return false;
        if (this.freelook == null || this.freelook.getObject() == null) return false;
        if (Minecraft.getMinecraft().thePlayer == null) return false;
        // Never activate freelook while any GUI (chat, inventory, etc.) is open.
        if (Minecraft.getMinecraft().currentScreen != null) {
            if (this.wasDown) {
                this.wasDown = false;
                Minecraft.getMinecraft().gameSettings.thirdPersonView = this.previousView;
            }
            return this.sideWasDown || this.inFrontWasDown;
        }
        final KeyBinding keyBinding = (KeyBinding)this.freelook.getObject();
        // Use LWJGL hardware poll — immune to missed key-UP events.
        final int freelookKc = keyBinding.getKeyCode();
        final boolean active = freelookKc > 0 && Keyboard.isKeyDown(freelookKc);
        if (!active && !this.sideWasDown && !this.inFrontWasDown) {
            this.cameraYaw   = Minecraft.getMinecraft().thePlayer.rotationYaw;
            this.cameraPitch = Minecraft.getMinecraft().thePlayer.rotationPitch;
        }
        if (this.wasDown != active) {
            if (!(this.wasDown = active)) {
                Minecraft.getMinecraft().gameSettings.thirdPersonView = this.previousView;
            } else {
                this.previousView = Minecraft.getMinecraft().gameSettings.thirdPersonView;
                applyView(Minecraft.getMinecraft(), this.freelookView.getInt());
            }
        }
        return active || this.sideWasDown || this.inFrontWasDown;
    }

    public static boolean overrideMouse() {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null) return false;

            if (PerspectiveModule.INSTANCE == null) {
                // Module not initialized yet. Only run vanilla logic if player exists to avoid NPE.
                return mc.thePlayer != null;
            }
            
            if (mc.mouseHelper == null || mc.gameSettings == null || mc.renderGlobal == null || mc.thePlayer == null) return false;

            if (mc.inGameHasFocus && Display.isActive()) {
                if (!PerspectiveModule.INSTANCE.isHeld()) {
                    return true;
                }
                // Pure side/inFront with no freelook: side-mode keys don't consume mouse
                boolean freelookHeld  = PerspectiveModule.INSTANCE.wasDown;
                boolean sideHeld      = PerspectiveModule.INSTANCE.sideWasDown;
                boolean inFrontHeld   = PerspectiveModule.INSTANCE.inFrontWasDown;
                int sideMode    = PerspectiveModule.INSTANCE.sideViewMode.getInt();
                int inFrontMode = PerspectiveModule.INSTANCE.inFrontView.getInt();

                // If only a non-freelook key is held and it's in Side mode (pure orbit), don't eat the mouse
                if (!freelookHeld) {
                    boolean onlySide      = sideHeld   && sideMode   == 2;
                    boolean onlyInFront   = inFrontHeld && inFrontMode == 2;
                    if ((onlySide || onlyInFront) && !freelookHeld) return false;
                }

                mc.mouseHelper.mouseXYChange();
                final float f1 = mc.gameSettings.mouseSensitivity * 0.6f + 0.2f;
                final float f2 = f1 * f1 * f1 * 8.0f;
                final float f3 = mc.mouseHelper.deltaX * f2;
                final float f4 = mc.mouseHelper.deltaY * f2;
                PerspectiveModule.INSTANCE.cameraYaw   += f3 * 0.15f;
                PerspectiveModule.INSTANCE.cameraPitch += f4 * 0.15f;
                if (PerspectiveModule.INSTANCE.cameraPitch >  90.0f) PerspectiveModule.INSTANCE.cameraPitch =  90.0f;
                if (PerspectiveModule.INSTANCE.cameraPitch < -90.0f) PerspectiveModule.INSTANCE.cameraPitch = -90.0f;
                mc.renderGlobal.setDisplayListEntitiesDirty();
            }
            return false;
        } catch (Exception e) {
            return true;
        }
    }

    public static float getCameraYaw() {
        try {
            if (PerspectiveModule.INSTANCE == null || Minecraft.getMinecraft().thePlayer == null) {
                return Minecraft.getMinecraft().thePlayer != null ? Minecraft.getMinecraft().thePlayer.rotationYaw : 0f;
            }
            return PerspectiveModule.INSTANCE.isHeld()
                ? PerspectiveModule.INSTANCE.cameraYaw
                : Minecraft.getMinecraft().thePlayer.rotationYaw;
        } catch (Exception e) {
            return 0f;
        }
    }

    public static float getCameraPitch() {
        try {
            if (PerspectiveModule.INSTANCE == null || Minecraft.getMinecraft().thePlayer == null) {
                return Minecraft.getMinecraft().thePlayer != null ? Minecraft.getMinecraft().thePlayer.rotationPitch : 0f;
            }
            return PerspectiveModule.INSTANCE.isHeld()
                ? PerspectiveModule.INSTANCE.cameraPitch
                : Minecraft.getMinecraft().thePlayer.rotationPitch;
        } catch (Exception e) {
            return 0f;
        }
    }
}
